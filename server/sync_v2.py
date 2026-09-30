"""Clock-independent, compare-and-swap sync. All methods use the caller's transaction.

No payload is discarded on a revision mismatch. Conflict snapshots and operation
receipts are deliberately retained; pruning needs an explicit retention policy.
"""
from __future__ import annotations

import hashlib
import json
import sqlite3
import uuid


class SyncError(ValueError):
    def __init__(self, code: str, status: int = 409):
        super().__init__(code)
        self.status = status


def encoded(value):
    return json.dumps(value, sort_keys=True, separators=(",", ":"), ensure_ascii=False)


class SyncEngine:
    def __init__(self, specs):
        # kind -> (primary key, validated column names)
        self.specs = specs

    def install(self, conn):
        conn.execute("CREATE TABLE IF NOT EXISTS sync_v2_meta (name TEXT PRIMARY KEY, value TEXT NOT NULL)")
        conn.execute("INSERT OR IGNORE INTO sync_v2_meta VALUES ('dataset', ?)", (str(uuid.uuid4()),))
        conn.execute("CREATE TABLE IF NOT EXISTS sync_v2_changes (seq INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, row_id TEXT NOT NULL)")
        conn.execute("CREATE INDEX IF NOT EXISTS sync_v2_row_revision ON sync_v2_changes(kind,row_id,seq)")
        conn.execute("CREATE TABLE IF NOT EXISTS sync_v2_operations (client_id TEXT, operation_id TEXT, request_hash TEXT NOT NULL, response TEXT NOT NULL, PRIMARY KEY(client_id,operation_id))")
        conn.execute("""CREATE TABLE IF NOT EXISTS sync_v2_conflicts (
            id TEXT PRIMARY KEY, client_id TEXT NOT NULL, kind TEXT NOT NULL, row_id TEXT NOT NULL,
            input_id TEXT NOT NULL, local_payload TEXT NOT NULL, server_payload TEXT NOT NULL,
            server_revision INTEGER NOT NULL, client_fingerprint TEXT NOT NULL,
            resolution TEXT, resolution_operation TEXT, resolution_hash TEXT)""")
        conflict_columns = {row[1] for row in conn.execute("PRAGMA table_info(sync_v2_conflicts)")}
        for name, type in (("review_local_payload", "TEXT"), ("review_server_payload", "TEXT"), ("review_server_revision", "INTEGER")):
            if name not in conflict_columns:
                conn.execute(f"ALTER TABLE sync_v2_conflicts ADD COLUMN {name} {type}")
        conn.execute("CREATE INDEX IF NOT EXISTS sync_v2_conflict_client ON sync_v2_conflicts(client_id)")
        for kind, (primary, columns) in self.specs.items():
            changed = " OR ".join(f'OLD."{c}" IS NOT NEW."{c}"' for c in columns)
            for action, condition in (("INSERT", ""), ("UPDATE", "WHEN " + changed)):
                conn.execute(f"""CREATE TRIGGER IF NOT EXISTS sync_v2_{kind}_{action.lower()}
                    AFTER {action} ON {kind} {condition} BEGIN
                    INSERT INTO sync_v2_changes(kind,row_id) VALUES ('{kind}',NEW.{primary}); END""")
            # Seed only rows with no revision; safe across repeated startup/migration.
            conn.execute(f"""INSERT INTO sync_v2_changes(kind,row_id)
                SELECT ?, t.{primary} FROM {kind} t WHERE NOT EXISTS
                (SELECT 1 FROM sync_v2_changes c WHERE c.kind=? AND c.row_id=t.{primary})
                ORDER BY t.{primary}""", (kind, kind))

    def state(self, conn):
        return {"protocol": 2, "dataset_id": conn.execute("SELECT value FROM sync_v2_meta WHERE name='dataset'").fetchone()[0],
                "head": conn.execute("SELECT COALESCE(MAX(seq),0) FROM sync_v2_changes").fetchone()[0]}

    def check_dataset(self, conn, dataset):
        if dataset != self.state(conn)["dataset_id"]:
            raise SyncError("DATASET_CHANGED")

    def revision(self, conn, kind, row_id):
        return conn.execute("SELECT COALESCE(MAX(seq),0) FROM sync_v2_changes WHERE kind=? AND row_id=?", (kind, row_id)).fetchone()[0]

    def row(self, conn, kind, row_id):
        if kind not in self.specs:
            raise SyncError("UNKNOWN_KIND", 422)
        primary, columns = self.specs[kind]
        row = conn.execute(f"SELECT {','.join(columns)} FROM {kind} WHERE {primary}=?", (row_id,)).fetchone()
        return dict(zip(columns, row)) if row else None

    def canonical(self, conn, kind, payload):
        primary, _ = self.specs[kind]
        incoming = payload[primary]
        existing = None
        if kind == "transactions" and payload.get("dedupe_key"):
            existing = conn.execute("SELECT id FROM transactions WHERE dedupe_key=?", (payload["dedupe_key"],)).fetchone()
        elif kind == "learning_rules":
            existing = conn.execute("SELECT id FROM learning_rules WHERE match_type=? AND match_value=? ORDER BY created_at,id LIMIT 1",
                                    (payload["match_type"], payload["match_value"])).fetchone()
        canonical = existing[0] if existing else incoming
        if canonical != incoming and self.row(conn, kind, incoming) is not None:
            # Never silently retire a separately edited legacy row.
            raise SyncError("LEGACY_ID_COLLISION")
        return incoming, canonical, {**payload, primary: canonical}

    def validate_numbers(self, payload):
        for value in payload.values():
            if isinstance(value, int) and not -(2**63) <= value < 2**63:
                raise SyncError("INTEGER_OUT_OF_RANGE", 422)

    def write(self, conn, kind, payload):
        self.validate_numbers(payload)
        if kind == "goal_movements":
            if payload["amount_toman"] == 0:
                raise SyncError("ZERO_MOVEMENT", 422)
            parent = self.row(conn, "financial_goals", payload["goal_id"])
            if parent is None or (parent.get("deleted_at") is not None and payload.get("deleted_at") is None):
                raise SyncError("GOAL_UNAVAILABLE")
        primary, columns = self.specs[kind]
        updates = ",".join(f"{c}=excluded.{c}" for c in columns if c != primary)
        conn.execute(f"INSERT INTO {kind} ({','.join(columns)}) VALUES ({','.join('?' for _ in columns)}) "
                     f"ON CONFLICT({primary}) DO UPDATE SET {updates}", [payload.get(c) for c in columns])

    @staticmethod
    def equivalent(left, right):
        # Identity is canonicalized before comparison. Wall clocks are informational.
        return {k: v for k, v in left.items() if k not in {"created_at", "updated_at"}} == {
            k: v for k, v in right.items() if k not in {"created_at", "updated_at"}}

    def push(self, conn, client, dataset, rows):
        self.check_dataset(conn, dataset)
        outcomes = []
        for item in rows:
            operation = item["operation_id"]
            digest = hashlib.sha256(encoded(item).encode()).hexdigest()
            receipt = conn.execute("SELECT request_hash,response FROM sync_v2_operations WHERE client_id=? AND operation_id=?", (client, operation)).fetchone()
            if receipt:
                if receipt[0] != digest:
                    raise SyncError("OPERATION_REUSED")
                result = json.loads(receipt[1])
                # The client may already have advanced its pull cursor while its
                # local edit was dirty. Return the latest row with a replayed ACK
                # so a later server edit cannot be stranded behind that cursor.
                outcomes.append(self.with_latest(conn, result))
                continue
            kind = item["kind"]
            if kind not in self.specs:
                raise SyncError("UNKNOWN_KIND", 422)
            self.validate_numbers(item["payload"])
            incoming, row_id, payload = self.canonical(conn, kind, item["payload"])
            current = self.row(conn, kind, row_id)
            revision = self.revision(conn, kind, row_id)
            outcome = {"kind": kind, "input_id": incoming, "row_id": row_id}
            if current is not None and self.equivalent(payload, current):
                outcome.update(status="unchanged", revision=revision, payload=current)
            elif item["base_revision"] == revision:
                try:
                    self.write(conn, kind, payload)
                except SyncError as exc:
                    if str(exc) != "GOAL_UNAVAILABLE":
                        raise
                    # Dependency deferral is not an acknowledgement. Keep other
                    # rows moving and let the same operation retry after recovery.
                    outcome.update(status="deferred", reason="GOAL_UNAVAILABLE", revision=revision)
                    outcomes.append(outcome)
                    continue
                outcome.update(status="applied", revision=self.revision(conn, kind, row_id), payload=self.row(conn, kind, row_id))
            else:
                conflict_id = str(uuid.uuid4())
                conn.execute("INSERT INTO sync_v2_conflicts (id,client_id,kind,row_id,input_id,local_payload,server_payload,server_revision,client_fingerprint) VALUES (?,?,?,?,?,?,?,?,?)",
                             (conflict_id, client, kind, row_id, incoming, encoded(payload), encoded(current), revision, item["client_fingerprint"]))
                outcome.update(status="conflict", revision=revision, conflict_id=conflict_id)
            conn.execute("INSERT INTO sync_v2_operations VALUES (?,?,?,?)", (client, operation, digest, encoded(outcome)))
            outcomes.append(outcome)
        return {"dataset_id": dataset, "outcomes": outcomes}

    def with_latest(self, conn, result):
        if result.get("status") == "conflict":
            return result
        return {**result, "latest_payload": self.row(conn, result["kind"], result["row_id"]),
                "latest_revision": self.revision(conn, result["kind"], result["row_id"])}

    def pull(self, conn, dataset, cursor, limit=500):
        self.check_dataset(conn, dataset)
        head = self.state(conn)["head"]
        if cursor < 0 or cursor > head:
            raise SyncError("CURSOR_AHEAD")
        events = conn.execute("SELECT seq,kind,row_id FROM sync_v2_changes WHERE seq>? ORDER BY seq LIMIT ?", (cursor, max(1, min(limit, 500)))).fetchall()
        entries = []
        for seq, kind, row_id in events:
            payload = self.row(conn, kind, row_id)
            if payload is None:
                # Financial deletion MUST be a tombstone. Refuse silent loss if an
                # administrator physically deleted a row outside supported APIs.
                raise SyncError("PHYSICAL_DELETE_REQUIRES_RECOVERY")
            entries.append({"kind": kind, "row_id": row_id, "revision": self.revision(conn, kind, row_id), "payload": payload})
        next_cursor = events[-1][0] if events else cursor
        return {"dataset_id": dataset, "entries": entries, "next_cursor": next_cursor, "has_more": next_cursor < head}

    def conflict(self, conn, client, conflict_id):
        conn.row_factory = sqlite3.Row
        row = conn.execute("SELECT * FROM sync_v2_conflicts WHERE client_id=? AND id=?", (client, conflict_id)).fetchone()
        if row is None:
            raise SyncError("CONFLICT_NOT_FOUND", 404)
        return {"id": row["id"], "kind": row["kind"], "row_id": row["row_id"], "input_id": row["input_id"],
                "local_payload": json.loads(row["local_payload"]), "server_snapshot": json.loads(row["server_payload"]),
                "server_payload": self.row(conn, row["kind"], row["row_id"]),
                "server_revision": self.revision(conn, row["kind"], row["row_id"]),
                "client_fingerprint": row["client_fingerprint"],
                "review_local_payload": json.loads(row["review_local_payload"]) if row["review_local_payload"] else None,
                "review_server_payload": json.loads(row["review_server_payload"]) if row["review_server_payload"] else None,
                "review_server_revision": row["review_server_revision"],
                "resolution": self.with_latest(conn, json.loads(row["resolution"])) if row["resolution"] else None}

    def conflicts(self, conn, client, after_id="", limit=100):
        ids = conn.execute("SELECT id FROM sync_v2_conflicts WHERE client_id=? AND resolution IS NULL AND id>? ORDER BY id LIMIT ?", (client, after_id, max(1, min(limit, 100)))).fetchall()
        return {"conflicts": [self.conflict(conn, client, row[0]) for row in ids]}

    def resolve(self, conn, client, dataset, conflict_id, body):
        self.check_dataset(conn, dataset)
        record = self.conflict(conn, client, conflict_id)
        if record["resolution"]:
            # Recovery after a lost response returns the actual chosen version,
            # never applies a second choice to an already resolved conflict.
            return record["resolution"]
        if body["expected_revision"] != record["server_revision"]:
            raise SyncError("CONFLICT_CHANGED")
        kind, row_id = record["kind"], record["row_id"]
        payload = body.get("payload") or record["local_payload"]
        self.validate_numbers(payload)
        primary, _ = self.specs[kind]
        # Preserve the versions actually reviewed, including device edits made
        # after the original conflict. Choosing server must retain that new local
        # version too, before the client replaces it.
        original = record["local_payload"]
        natural = ("dedupe_key",) if kind == "transactions" else ("match_type", "match_value") if kind == "learning_rules" else (primary,)
        if any(payload.get(k) != original.get(k) for k in natural):
            raise SyncError("IDENTITY_CHANGED", 422)
        payload = {**payload, primary: row_id}
        if body["choice"] == "local":
            self.write(conn, kind, payload)
        elif body["choice"] != "server":
            raise SyncError("INVALID_CHOICE", 422)
        result = {"kind": kind, "row_id": row_id, "input_id": record["input_id"], "payload": self.row(conn, kind, row_id),
                  "revision": self.revision(conn, kind, row_id), "choice": body["choice"],
                  "client_fingerprint": body["client_fingerprint"]}
        conn.execute("UPDATE sync_v2_conflicts SET resolution=?, resolution_operation=?, resolution_hash=?, review_local_payload=?, review_server_payload=?, review_server_revision=? WHERE id=?",
                     (encoded(result), body["operation_id"], hashlib.sha256(encoded(body).encode()).hexdigest(),
                      encoded(payload), encoded(record["server_payload"]), record["server_revision"], conflict_id))
        return result
