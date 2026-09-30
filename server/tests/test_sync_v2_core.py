"""Run without third-party dependencies: python -m unittest discover -s server/tests -p test_sync_v2_core.py -v.

Executes the production SQLite initializer and SyncEngine. HTTP/Pydantic integration
is a separate test suite; parsing main.py here avoids importing FastAPI on minimal hosts.
"""
import ast
from contextlib import closing, contextmanager
import json
from pathlib import Path
import sqlite3
import sys
import tempfile
import threading
import unittest

SERVER = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(SERVER))
from sync_v2 import SyncEngine, SyncError


def production_schema(conn):
    tree = ast.parse((SERVER / "main.py").read_text(encoding="utf-8"))
    columns = {node.targets[0].id: ast.literal_eval(node.value) for node in tree.body
               if isinstance(node, ast.Assign) and isinstance(node.targets[0], ast.Name) and node.targets[0].id.endswith("_COLUMNS")}
    specs = {kind: (primary, columns[name]) for kind, primary, name in (
        ("transactions", "id", "TRANSACTION_COLUMNS"), ("learning_rules", "id", "RULE_COLUMNS"),
        ("budgets", "category", "BUDGET_COLUMNS"), ("wealth_items", "id", "WEALTH_COLUMNS"),
        ("financial_goals", "id", "GOAL_COLUMNS"), ("goal_movements", "id", "GOAL_MOVEMENT_COLUMNS"))}
    engine = SyncEngine(specs)
    @contextmanager
    def db():
        with conn:
            yield conn
    scope = {"sqlite3": sqlite3, "db": db, "SYNC_V2": engine}
    funcs = [node for node in tree.body if isinstance(node, ast.FunctionDef) and node.name in {"_ensure_column", "init_db"}]
    exec(compile(ast.Module(body=funcs, type_ignores=[]), str(SERVER / "main.py"), "exec"), scope)
    scope["init_db"]()
    return engine


class RevisionSyncTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.path = Path(self.temp.name) / "test.db"
        self.conn = sqlite3.connect(self.path)
        self.conn.row_factory = sqlite3.Row
        self.engine = production_schema(self.conn)
        self.dataset = self.engine.state(self.conn)["dataset_id"]

    def tearDown(self):
        self.conn.close()
        self.temp.cleanup()

    def budget(self, amount=100, stamp=1000, category="food", deleted=None):
        return {"category": category, "monthly_limit_toman": amount, "enabled": True,
                "created_at": 100, "updated_at": stamp, "deleted_at": deleted}

    def item(self, payload, base=0, operation="op", kind="budgets"):
        return {"kind": kind, "payload": payload, "base_revision": base,
                "operation_id": operation, "client_fingerprint": "fingerprint-" + operation}

    def push(self, item, client="A"):
        with self.conn:
            self.conn.execute("BEGIN IMMEDIATE")
            return self.engine.push(self.conn, client, self.dataset, [item])["outcomes"][0]

    def test_backdated_update_is_a_new_revision(self):
        first = self.push(self.item(self.budget(stamp=999999)))
        second = self.push(self.item(self.budget(200, -99), first["revision"], "backdated"))
        self.assertEqual(second["status"], "applied")
        self.assertGreater(second["revision"], first["revision"])
        with self.conn:
            self.conn.execute("BEGIN")
            feed = self.engine.pull(self.conn, self.dataset, first["revision"])
        self.assertEqual(feed["entries"][0]["payload"]["monthly_limit_toman"], 200)

    def test_new_backdated_record_and_tombstone_are_delivered(self):
        first = self.push(self.item(self.budget(stamp=999999)))
        second = self.push(self.item(self.budget(200, 1, "travel"), operation="new"))
        deleted = self.push(self.item(self.budget(100, 0, deleted=0), first["revision"], "delete"))
        feed = self.engine.pull(self.conn, self.dataset, first["revision"])
        self.assertEqual({row["row_id"] for row in feed["entries"]}, {"food", "travel"})
        self.assertEqual(deleted["payload"]["deleted_at"], 0)
        self.assertGreater(second["revision"], first["revision"])

    def test_equal_timestamp_edits_preserve_both_versions(self):
        first = self.push(self.item(self.budget()))
        win = self.push(self.item(self.budget(200), first["revision"], "win"))
        lose = self.push(self.item(self.budget(300), first["revision"], "lose"), "B")
        self.assertEqual(lose["status"], "conflict")
        record = self.engine.conflict(self.conn, "B", lose["conflict_id"])
        self.assertEqual(record["local_payload"]["monthly_limit_toman"], 300)
        self.assertEqual(record["server_snapshot"]["monthly_limit_toman"], 200)
        self.assertEqual(self.engine.row(self.conn, "budgets", "food")["monthly_limit_toman"], 200)
        self.assertEqual(win["status"], "applied")

    def make_conflict(self):
        first = self.push(self.item(self.budget()))
        self.push(self.item(self.budget(200), first["revision"], "win"))
        result = self.push(self.item(self.budget(300), first["revision"], "lose"), "B")
        return result["conflict_id"]

    def resolution(self, conflict, choice="local"):
        return {"choice": choice, "expected_revision": conflict["server_revision"],
                "operation_id": "resolution", "client_fingerprint": "current-device"}

    def test_user_can_choose_local_and_snapshots_survive(self):
        id = self.make_conflict()
        conflict = self.engine.conflict(self.conn, "B", id)
        with self.conn:
            result = self.engine.resolve(self.conn, "B", self.dataset, id, self.resolution(conflict))
        self.assertEqual(result["payload"]["monthly_limit_toman"], 300)
        archived = self.engine.conflict(self.conn, "B", id)
        self.assertEqual(archived["server_snapshot"]["monthly_limit_toman"], 200)
        self.assertEqual(archived["local_payload"]["monthly_limit_toman"], 300)
        self.assertIsNotNone(archived["resolution"])
        self.assertEqual(self.engine.conflicts(self.conn, "B")["conflicts"], [])

    def test_user_can_choose_server_without_changing_revision(self):
        id = self.make_conflict()
        conflict = self.engine.conflict(self.conn, "B", id)
        with self.conn:
            result = self.engine.resolve(self.conn, "B", self.dataset, id, self.resolution(conflict, "server"))
        self.assertEqual(result["payload"]["monthly_limit_toman"], 200)
        self.assertEqual(result["revision"], conflict["server_revision"])

    def test_third_device_edit_rejects_stale_user_choice(self):
        id = self.make_conflict()
        conflict = self.engine.conflict(self.conn, "B", id)
        self.push(self.item(self.budget(400), conflict["server_revision"], "third"), "C")
        with self.assertRaisesRegex(SyncError, "CONFLICT_CHANGED"):
            with self.conn:
                self.engine.resolve(self.conn, "B", self.dataset, id, self.resolution(conflict))
        self.assertEqual(self.engine.row(self.conn, "budgets", "food")["monthly_limit_toman"], 400)
        self.assertIsNone(self.engine.conflict(self.conn, "B", id)["resolution"])

    def test_lost_push_ack_replay_does_not_overwrite_newer_edit(self):
        item = self.item(self.budget())
        first = self.push(item)
        self.push(self.item(self.budget(200), first["revision"], "newer"), "B")
        replay = self.push(item)
        self.assertEqual({key: replay[key] for key in first}, first)
        self.assertEqual(replay["latest_payload"]["monthly_limit_toman"], 200)
        self.assertGreater(replay["latest_revision"], first["revision"])
        self.assertEqual(self.engine.row(self.conn, "budgets", "food")["monthly_limit_toman"], 200)

    def test_lost_conflict_ack_does_not_duplicate_conflict(self):
        self.push(self.item(self.budget()))
        stale = self.item(self.budget(300), operation="stale")
        one, two = self.push(stale, "B"), self.push(stale, "B")
        self.assertEqual(one["conflict_id"], two["conflict_id"])
        self.assertEqual(len(self.engine.conflicts(self.conn, "B")["conflicts"]), 1)

    def test_resolution_receipt_recovers_after_lost_ack(self):
        id = self.make_conflict()
        conflict = self.engine.conflict(self.conn, "B", id)
        body = self.resolution(conflict)
        with self.conn:
            first = self.engine.resolve(self.conn, "B", self.dataset, id, body)
        self.push(self.item(self.budget(400), first["revision"], "later"), "C")
        with self.conn:
            replay = self.engine.resolve(self.conn, "B", self.dataset, id, body)
        self.assertEqual({key: replay[key] for key in first}, first)
        self.assertEqual(replay["latest_payload"]["monthly_limit_toman"], 400)
        self.assertEqual(self.engine.row(self.conn, "budgets", "food")["monthly_limit_toman"], 400)

    def test_receipt_reuse_with_different_data_is_rejected(self):
        self.push(self.item(self.budget()))
        with self.assertRaisesRegex(SyncError, "OPERATION_REUSED"):
            self.push(self.item(self.budget(200)))

    def test_legacy_write_is_visible_even_with_old_clock(self):
        self.push(self.item(self.budget()))
        cursor = self.engine.state(self.conn)["head"]
        with self.conn:
            self.conn.execute("UPDATE budgets SET monthly_limit_toman=222,updated_at=-50 WHERE category='food'")
        feed = self.engine.pull(self.conn, self.dataset, cursor)
        self.assertEqual(feed["entries"][0]["payload"]["monthly_limit_toman"], 222)

    def test_bootstrap_is_idempotent(self):
        self.push(self.item(self.budget()))
        before = self.engine.state(self.conn)
        with self.conn:
            self.engine.install(self.conn)
        self.assertEqual(self.engine.state(self.conn), before)

    def test_migrating_existing_rows_seeds_each_once(self):
        with self.conn:
            self.conn.execute("DROP TRIGGER sync_v2_budgets_insert")
            self.conn.execute("INSERT INTO budgets VALUES ('old',20,1,1,1,NULL)")
        with self.conn:
            self.engine.install(self.conn)
        self.assertGreater(self.engine.revision(self.conn, "budgets", "old"), 0)
        head = self.engine.state(self.conn)["head"]
        with self.conn:
            self.engine.install(self.conn)
        self.assertEqual(self.engine.state(self.conn)["head"], head)

    def test_pagination_never_uses_device_timestamp(self):
        with self.conn:
            for i in range(507):
                self.conn.execute("INSERT INTO budgets VALUES (?,?,1,1,1,NULL)", (f"row-{i:04}", i+1))
        first = self.engine.pull(self.conn, self.dataset, 0)
        second = self.engine.pull(self.conn, self.dataset, first["next_cursor"])
        self.assertEqual(len(first["entries"]), 500)
        self.assertEqual(len(second["entries"]), 7)
        self.assertFalse(second["has_more"])
        self.assertEqual(len({r["row_id"] for r in first["entries"] + second["entries"]}), 507)

    def test_unknown_dataset_and_cursor_ahead_are_rejected(self):
        with self.assertRaisesRegex(SyncError, "DATASET_CHANGED"):
            self.engine.pull(self.conn, "another-server", 0)
        with self.assertRaisesRegex(SyncError, "CURSOR_AHEAD"):
            self.engine.pull(self.conn, self.dataset, 100)

    def test_sqlite_integer_overflow_is_validation_failure(self):
        with self.assertRaisesRegex(SyncError, "INTEGER_OUT_OF_RANGE"):
            self.push(self.item(self.budget(2**63)))
        self.assertEqual(self.engine.state(self.conn)["head"], 0)

    def test_conflicts_are_scoped_to_client(self):
        id = self.make_conflict()
        with self.assertRaisesRegex(SyncError, "CONFLICT_NOT_FOUND"):
            self.engine.conflict(self.conn, "C", id)
        self.assertEqual(self.engine.conflicts(self.conn, "C")["conflicts"], [])

    def test_atomic_batch_rolls_back_on_invalid_later_row(self):
        with self.assertRaises(SyncError):
            with self.conn:
                self.conn.execute("BEGIN IMMEDIATE")
                self.engine.push(self.conn, "A", self.dataset, [self.item(self.budget()), self.item(self.budget(2**63, category="bad"), operation="bad")])
        self.assertIsNone(self.engine.row(self.conn, "budgets", "food"))
        self.assertEqual(self.engine.state(self.conn)["head"], 0)

    def transaction(self, id="tx-a", note="first"):
        payload = dict.fromkeys(self.engine.specs["transactions"][1])
        payload.update(id=id, dedupe_key="same-sms", type="EXPENSE", amount=100,
                       amount_unit="TOMAN", sender="bank", raw_sms="", transaction_at=1,
                       received_at=1, status="CONFIRMED", source="SMS", confidence=1.0,
                       created_at=1, updated_at=1, note=note)
        return payload

    def test_transaction_alias_uses_canonical_id_and_keeps_changes(self):
        first = self.push(self.item(self.transaction(), kind="transactions"))
        second = self.push(self.item(self.transaction("tx-b", "changed"), first["revision"], "alias", "transactions"), "B")
        self.assertEqual((second["input_id"], second["row_id"]), ("tx-b", "tx-a"))
        self.assertEqual(second["payload"]["note"], "changed")
        self.assertIsNone(self.engine.row(self.conn, "transactions", "tx-b"))

    def test_stale_transaction_alias_produces_conflict_not_a_delete(self):
        self.push(self.item(self.transaction(), kind="transactions"))
        result = self.push(self.item(self.transaction("tx-b", "changed"), operation="alias", kind="transactions"), "B")
        record = self.engine.conflict(self.conn, "B", result["conflict_id"])
        self.assertEqual(record["local_payload"]["id"], "tx-a")
        self.assertEqual(record["input_id"], "tx-b")
        self.assertEqual(record["server_snapshot"]["note"], "first")

    def test_legacy_id_collision_refuses_silent_retirement(self):
        first = self.push(self.item(self.transaction(), kind="transactions"))
        other = {**self.transaction("tx-b", "independent-edit"), "dedupe_key": None}
        self.push(self.item(other, operation="other", kind="transactions"))
        with self.assertRaisesRegex(SyncError, "LEGACY_ID_COLLISION"):
            self.push(self.item(self.transaction("tx-b", "alias"), first["revision"], "alias", "transactions"))
        self.assertEqual(self.engine.row(self.conn, "transactions", "tx-b")["note"], "independent-edit")

    def test_rule_alias_and_boolean_round_trip(self):
        rule = dict(id="r-a", match_type="merchant", match_value="shop", display_value="Shop",
                    category="food", reason=None, confirmations=1, corrections=0, confidence=1.0,
                    created_at=1, updated_at=1, deleted_at=None)
        first = self.push(self.item(rule, kind="learning_rules"))
        second = self.push(self.item({**rule, "id": "r-b"}, operation="same", kind="learning_rules"), "B")
        self.assertEqual(second["status"], "unchanged")
        self.assertEqual(second["row_id"], "r-a")
        budget = self.push(self.item(self.budget(), operation="budget"))
        unchanged = self.push(self.item(self.budget(stamp=999), operation="same-budget"), "B")
        self.assertEqual(unchanged["revision"], budget["revision"])
        self.assertEqual(unchanged["status"], "unchanged")

    def test_goal_dependency_and_goal_updates_preserve_movements(self):
        goal = dict(id="g", title="Goal", category="saving", target_amount_toman=1000,
                    target_date_at=None, priority="HIGH", status="ACTIVE", created_at=1, updated_at=1, deleted_at=None)
        move = dict(id="m", goal_id="g", amount_toman=100, note=None, occurred_at=1,
                    created_at=1, updated_at=1, deleted_at=None)
        deferred = self.push(self.item(move, operation="move", kind="goal_movements"))
        self.assertEqual(deferred["status"], "deferred")
        self.assertEqual(self.engine.state(self.conn)["head"], 0)
        first = self.push(self.item(goal, operation="goal-create", kind="financial_goals"))
        self.push(self.item(move, operation="move", kind="goal_movements"))
        self.push(self.item({**goal, "title": "Revised"}, first["revision"], "goal-edit", "financial_goals"))
        self.assertEqual(self.engine.row(self.conn, "goal_movements", "m")["amount_toman"], 100)
        kinds = {row["kind"] for row in self.engine.pull(self.conn, self.dataset, 0)["entries"]}
        self.assertEqual(kinds, {"financial_goals", "goal_movements"})

    def test_missing_parent_deferral_does_not_roll_back_other_rows(self):
        move = dict(id="m", goal_id="missing", amount_toman=100, note=None, occurred_at=1,
                    created_at=1, updated_at=1, deleted_at=None)
        with self.conn:
            result = self.engine.push(self.conn, "A", self.dataset, [
                self.item(move, operation="move", kind="goal_movements"), self.item(self.budget(), operation="budget")])
        self.assertEqual([row["status"] for row in result["outcomes"]], ["deferred", "applied"])
        self.assertIsNone(self.engine.row(self.conn, "goal_movements", "m"))
        self.assertIsNotNone(self.engine.row(self.conn, "budgets", "food"))

    def test_wealth_conflict_keeps_deleted_and_live_versions(self):
        wealth = dict(id="w", kind="ASSET", title="Cash", category="cash", amount_toman=100,
                      note=None, include_in_net_worth=True, created_at=1, updated_at=1, deleted_at=None)
        first = self.push(self.item(wealth, kind="wealth_items"))
        self.push(self.item({**wealth, "deleted_at": 1}, first["revision"], "delete", "wealth_items"))
        result = self.push(self.item({**wealth, "amount_toman": 200}, first["revision"], "edit", "wealth_items"), "B")
        record = self.engine.conflict(self.conn, "B", result["conflict_id"])
        self.assertEqual(record["server_snapshot"]["deleted_at"], 1)
        self.assertIsNone(record["local_payload"]["deleted_at"])

    def test_local_resolution_accepts_latest_device_edit(self):
        id = self.make_conflict()
        conflict = self.engine.conflict(self.conn, "B", id)
        body = {**self.resolution(conflict), "payload": self.budget(350)}
        with self.conn:
            result = self.engine.resolve(self.conn, "B", self.dataset, id, body)
        self.assertEqual(result["payload"]["monthly_limit_toman"], 350)
        self.assertEqual(self.engine.conflict(self.conn, "B", id)["local_payload"]["monthly_limit_toman"], 300)
        self.assertEqual(self.engine.conflict(self.conn, "B", id)["review_local_payload"]["monthly_limit_toman"], 350)

    def test_server_choice_archives_latest_reviewed_device_version(self):
        id = self.make_conflict()
        conflict = self.engine.conflict(self.conn, "B", id)
        with self.conn:
            self.engine.resolve(self.conn, "B", self.dataset, id,
                                {**self.resolution(conflict, "server"), "payload": self.budget(350)})
        record = self.engine.conflict(self.conn, "B", id)
        self.assertEqual(record["review_local_payload"]["monthly_limit_toman"], 350)
        self.assertEqual(record["review_server_payload"]["monthly_limit_toman"], 200)
        self.assertEqual(record["server_payload"]["monthly_limit_toman"], 200)

    def test_resolution_cannot_move_identity(self):
        id = self.make_conflict()
        conflict = self.engine.conflict(self.conn, "B", id)
        with self.assertRaisesRegex(SyncError, "IDENTITY_CHANGED"):
            with self.conn:
                self.engine.resolve(self.conn, "B", self.dataset, id,
                                    {**self.resolution(conflict), "payload": self.budget(300, category="other")})

    def test_physical_delete_never_silently_advances_cursor(self):
        self.push(self.item(self.budget()))
        with self.conn:
            self.conn.execute("DELETE FROM budgets")
        with self.assertRaisesRegex(SyncError, "PHYSICAL_DELETE_REQUIRES_RECOVERY"):
            self.engine.pull(self.conn, self.dataset, 0)

    def test_concurrent_clients_one_wins_one_conflicts(self):
        first = self.push(self.item(self.budget()))
        results, errors = [], []
        barrier = threading.Barrier(2)
        def worker(client, amount):
            try:
                with closing(sqlite3.connect(self.path, timeout=10)) as conn:
                    with conn:
                        barrier.wait()
                        conn.execute("BEGIN IMMEDIATE")
                        result = self.engine.push(conn, client, self.dataset, [self.item(self.budget(amount), first["revision"], client)])
                        results.append(result["outcomes"][0]["status"])
            except Exception as exc:
                errors.append(exc)
        workers = [threading.Thread(target=worker, args=("B", 200)), threading.Thread(target=worker, args=("C", 300))]
        for worker in workers: worker.start()
        for worker in workers: worker.join(15)
        self.assertFalse(errors)
        self.assertEqual(sorted(results), ["applied", "conflict"])


if __name__ == "__main__":
    unittest.main()
