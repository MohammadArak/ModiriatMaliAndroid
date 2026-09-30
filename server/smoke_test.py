from __future__ import annotations

import os
import tempfile
from pathlib import Path


def make_tx(index: int, updated_at: int, *, dedupe: str | None = None, tx_id: str | None = None) -> dict:
    tx_id = tx_id or f"tx-{index:04d}"
    return {
        "id": tx_id,
        "dedupe_key": dedupe or f"dedupe-{index:04d}",
        "type": "EXPENSE",
        "amount": 770000,
        "amount_unit": "RIAL",
        "balance_after": 1509097,
        "balance_unit": "RIAL",
        "bank_name": "بانک ملت",
        "account_hint": "••8431",
        "sender": "BankMellat",
        "raw_sms": f"حساب...برداشت770,000 #{index}",
        "transaction_at": updated_at,
        "received_at": updated_at,
        "category": "حمل‌ونقل",
        "subcategory": None,
        "note": "اسنپ",
        "status": "CONFIRMED",
        "source": "SMS",
        "confidence": 0.99,
        "merchant_name": "اسنپ",
        "counterparty_hint": None,
        "context_kind": "PURCHASE",
        "context_amount": 770000,
        "context_amount_unit": "RIAL",
        "fee_amount": None,
        "suggested_category": "حمل‌ونقل",
        "suggested_reason": "هزینه رفت‌وآمد با اسنپ",
        "suggestion_confidence": 0.96,
        "created_at": updated_at,
        "updated_at": updated_at,
        "deleted_at": None,
    }


def main() -> None:
    with tempfile.TemporaryDirectory(prefix="modiriat-mali-") as temp:
        root = Path(temp)
        os.environ["FINANCE_DATA_DIR"] = str(root / "data")
        os.environ["FINANCE_DB_PATH"] = str(root / "data" / "finance.db")
        os.environ["FINANCE_BACKUP_DIR"] = str(root / "backups")
        os.environ["FINANCE_API_KEY"] = "test-secret"
        os.environ["FINANCE_ADMIN_API_KEY"] = "test-admin-secret"
        # Explicitly exercise the optional old-client compatibility mode.
        os.environ["ALLOW_LEGACY_SYNC"] = "true"

        from fastapi.testclient import TestClient
        import main as api

        api.init_db()
        headers = {"X-API-Key": "test-secret"}
        admin_headers = {"X-Admin-API-Key": "test-admin-secret"}

        with TestClient(api.app) as client:
            health = client.get("/health")
            assert health.status_code == 200, health.text
            assert health.json()["version"] == "1.6.0"

            auth_ok = client.get("/api/v1/auth/check", headers=headers)
            auth_bad = client.get("/api/v1/auth/check", headers={"X-API-Key": "wrong"})
            assert auth_ok.status_code == 200
            assert auth_bad.status_code == 401

            tx = make_tx(1, 1787150000000, tx_id="tx-smoke-1", dedupe="smoke-dedupe")
            pushed = client.post("/api/v1/sync/push", headers=headers, json={"transactions": [tx]})
            assert pushed.status_code == 200 and pushed.json()["accepted"] == 1
            pulled = client.get("/api/v1/sync/pull?updated_after=0", headers=headers)
            assert pulled.status_code == 200 and pulled.json()["transactions"][0]["merchant_name"] == "اسنپ"
            assert pulled.json()["transactions"][0]["raw_sms"] == ""

            # Same SMS from another device: no duplicate row, newest data wins and the canonical id is returned.
            duplicate = {**tx, "id": "tx-other-device", "note": "نسخه جدید", "updated_at": tx["updated_at"] + 1}
            duplicate_push = client.post("/api/v1/sync/push", headers=headers, json={"transactions": [duplicate]})
            assert duplicate_push.status_code == 200, duplicate_push.text
            assert duplicate_push.json()["id_aliases"] == {"tx-other-device": "tx-smoke-1"}
            stats_after_dedupe = client.get("/api/v1/stats", headers=headers).json()
            assert stats_after_dedupe["transactions"] == 1

            # 1.5.0: tags and category splits round-trip.
            tagged = {**make_tx(2, 1787150000500, tx_id="tx-tagged", dedupe="tagged-dedupe"),
                      "tags": "سفر مشهد,کار", "splits": "خوراک|30000;خرید|20000"}
            assert client.post("/api/v1/sync/push", headers=headers, json={"transactions": [tagged]}).status_code == 200
            tagged_row = next(t for t in client.get("/api/v1/sync/pull?updated_after=0", headers=headers).json()["transactions"] if t["id"] == "tx-tagged")
            assert tagged_row["tags"] == "سفر مشهد,کار" and tagged_row["splits"] == "خوراک|30000;خرید|20000"

            # Legacy cleanup: two pre-dedupe rows may already exist with NULL dedupe_key.
            legacy_a = make_tx(20, tx["updated_at"] + 10, tx_id="legacy-a")
            legacy_b = make_tx(21, tx["updated_at"] + 10, tx_id="legacy-b")
            legacy_a["dedupe_key"] = None
            legacy_b["dedupe_key"] = None
            legacy_a["raw_sms"] = legacy_b["raw_sms"] = "legacy same sms"
            assert client.post("/api/v1/sync/push", headers=headers, json={"transactions": [legacy_a, legacy_b]}).status_code == 200
            legacy_key = "legacy-canonical-dedupe"
            legacy_a["dedupe_key"] = legacy_key
            legacy_b["dedupe_key"] = legacy_key
            legacy_a["updated_at"] += 1
            legacy_b["updated_at"] += 2
            assert client.post("/api/v1/sync/push", headers=headers, json={"transactions": [legacy_a]}).status_code == 200
            legacy_merge = client.post("/api/v1/sync/push", headers=headers, json={"transactions": [legacy_b]})
            assert legacy_merge.status_code == 200
            assert legacy_merge.json()["id_aliases"] == {"legacy-b": "legacy-a"}
            with api.db() as conn:
                legacy_rows = conn.execute(
                    "SELECT id FROM transactions WHERE id IN ('legacy-a','legacy-b') AND deleted_at IS NULL"
                ).fetchall()
                tombstone = conn.execute("SELECT deleted_at, dedupe_key FROM transactions WHERE id = 'legacy-b'").fetchone()
            assert [row["id"] for row in legacy_rows] == ["legacy-a"]
            # The merged duplicate stays as a tombstone so other devices can drop their copy.
            assert tombstone["deleted_at"] is not None and tombstone["dedupe_key"] == "tombstone:legacy-b"
            pulled_after_merge = client.get("/api/v1/sync/pull?updated_after=0", headers=headers).json()["transactions"]
            assert any(t["id"] == "legacy-b" and t["deleted_at"] for t in pulled_after_merge)

            rule = {
                "id": "rule-smoke-1", "match_type": "MERCHANT", "match_value": "اسنپ", "display_value": "اسنپ",
                "category": "حمل‌ونقل", "reason": "رفت‌وآمد با اسنپ", "confirmations": 3, "corrections": 1,
                "confidence": 0.90, "created_at": 1787150000100, "updated_at": 1787150000200, "deleted_at": None,
            }
            budget = {"category": "خوراک", "monthly_limit_toman": 5000000, "enabled": True, "created_at": 1787150000100, "updated_at": 1787150000200, "deleted_at": None}
            wealth = {"id": "wealth-smoke-1", "kind": "ASSET", "title": "کارگزاری مفید", "category": "سرمایه‌گذاری", "amount_toman": 25000000, "note": "ارزش تقریبی پرتفو", "include_in_net_worth": True, "created_at": 1787150000100, "updated_at": 1787150000200, "deleted_at": None}
            goal = {"id": "goal-smoke-1", "title": "صندوق اضطراری", "category": "صندوق اضطراری", "target_amount_toman": 50000000, "target_date_at": 1800000000000, "priority": "HIGH", "status": "ACTIVE", "created_at": 1787150000100, "updated_at": 1787150000200, "deleted_at": None}
            movement = {"id": "movement-smoke-1", "goal_id": "goal-smoke-1", "amount_toman": 12000000, "note": "شروع صندوق", "occurred_at": 1787150000200, "created_at": 1787150000200, "updated_at": 1787150000200, "deleted_at": None}
            profile_push = client.post("/api/v1/profile/push", headers=headers, json={"learning_rules": [rule], "budgets": [budget], "wealth_items": [wealth], "financial_goals": [goal], "goal_movements": [movement]})
            assert profile_push.status_code == 200, profile_push.text
            assert profile_push.json()["accepted_financial_goals"] == 1
            assert profile_push.json()["accepted_goal_movements"] == 1

            # Same natural learning rule with a different UUID must merge rather than throw HTTP 500.
            duplicate_rule = {**rule, "id": "rule-other-device", "confirmations": 4, "updated_at": rule["updated_at"] + 1}
            profile_push_2 = client.post("/api/v1/profile/push", headers=headers, json={"learning_rules": [duplicate_rule]})
            assert profile_push_2.status_code == 200, profile_push_2.text
            assert profile_push_2.json()["rule_id_aliases"] == {"rule-other-device": "rule-smoke-1"}

            profile = client.get("/api/v1/profile/pull", headers=headers).json()
            assert profile["wealth_items"][0]["amount_toman"] == 25000000
            assert profile["financial_goals"][0]["target_amount_toman"] == 50000000
            assert profile["goal_movements"][0]["amount_toman"] == 12000000
            assert len(profile["learning_rules"]) == 1
            assert profile["learning_rules"][0]["confirmations"] == 4

            # Stable pagination: 501 rows sharing the same timestamp must all be reachable.
            # Security hardening intentionally caps one batch at 500, so send two valid batches.
            same_timestamp = 1788000000000
            rows = [make_tx(1000 + i, same_timestamp) for i in range(501)]
            page_push_1 = client.post("/api/v1/sync/push", headers=headers, json={"transactions": rows[:500]})
            assert page_push_1.status_code == 200, page_push_1.text
            page_push_2 = client.post("/api/v1/sync/push", headers=headers, json={"transactions": rows[500:]})
            assert page_push_2.status_code == 200, page_push_2.text
            page1 = client.get("/api/v1/sync/pull", headers=headers, params={"updated_after": same_timestamp, "after_id": "", "limit": 500}).json()
            assert len(page1["transactions"]) == 500
            page2 = client.get("/api/v1/sync/pull", headers=headers, params={"updated_after": page1["next_cursor"], "after_id": page1["next_id"], "limit": 500}).json()
            # Only rows at the shared timestamp matter here; the earlier tombstone sorts after them.
            same_rows = [row for row in page1["transactions"] + page2["transactions"] if row["updated_at"] == same_timestamp]
            assert len(same_rows) == 501
            assert len({row["id"] for row in same_rows}) == 501

            stats = client.get("/api/v1/stats", headers=headers)
            assert stats.status_code == 200
            bad_backup = client.post("/api/v1/admin/backup", headers={"X-Admin-API-Key": "wrong"})
            assert bad_backup.status_code == 401
            backup = client.post("/api/v1/admin/backup", headers=admin_headers)
            assert backup.status_code == 200 and backup.json()["ok"] is True
            backup_path = root / "backups" / backup.json()["file"]
            assert backup_path.exists() and backup_path.stat().st_size > 0

        print("server smoke test: OK")


if __name__ == "__main__":
    main()
