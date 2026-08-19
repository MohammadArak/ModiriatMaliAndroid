from __future__ import annotations

import os
import tempfile
from pathlib import Path


def main() -> None:
    with tempfile.TemporaryDirectory(prefix="modiriat-mali-") as temp:
        root = Path(temp)
        os.environ["FINANCE_DATA_DIR"] = str(root / "data")
        os.environ["FINANCE_BACKUP_DIR"] = str(root / "backups")
        os.environ["FINANCE_API_KEY"] = "test-secret"

        from fastapi.testclient import TestClient
        import main as api

        api.init_db()
        headers = {"X-API-Key": "test-secret"}

        with TestClient(api.app) as client:
            health = client.get("/health")
            assert health.status_code == 200, health.text
            assert health.json()["version"] == "1.2.0"

            tx = {"id":"tx-smoke-1","type":"EXPENSE","amount":770000,"amount_unit":"RIAL","balance_after":1509097,"balance_unit":"RIAL","bank_name":"بانک ملت","account_hint":"••8431","sender":"BankMellat","raw_sms":"حساب...برداشت770,000","transaction_at":1787150000000,"received_at":1787150000000,"category":"حمل‌ونقل","subcategory":None,"note":"اسنپ","status":"CONFIRMED","source":"SMS","confidence":0.99,"merchant_name":"اسنپ","counterparty_hint":None,"context_kind":"PURCHASE","context_amount":770000,"context_amount_unit":"RIAL","fee_amount":None,"suggested_category":"حمل‌ونقل","suggested_reason":"هزینه رفت‌وآمد با اسنپ","suggestion_confidence":0.96,"created_at":1787150000000,"updated_at":1787150000000,"deleted_at":None}
            pushed = client.post("/api/v1/sync/push", headers=headers, json={"transactions":[tx]})
            assert pushed.status_code == 200 and pushed.json()["accepted"] == 1
            pulled = client.get("/api/v1/sync/pull?updated_after=0", headers=headers)
            assert pulled.status_code == 200 and pulled.json()["transactions"][0]["merchant_name"] == "اسنپ"

            rule={"id":"rule-smoke-1","match_type":"MERCHANT","match_value":"اسنپ","display_value":"اسنپ","category":"حمل‌ونقل","reason":"رفت‌وآمد با اسنپ","confirmations":3,"corrections":1,"confidence":0.90,"created_at":1787150000100,"updated_at":1787150000200,"deleted_at":None}
            budget={"category":"خوراک","monthly_limit_toman":5000000,"enabled":True,"created_at":1787150000100,"updated_at":1787150000200,"deleted_at":None}
            wealth={"id":"wealth-smoke-1","kind":"ASSET","title":"کارگزاری مفید","category":"سرمایه‌گذاری","amount_toman":25000000,"note":"ارزش تقریبی پرتفو","include_in_net_worth":True,"created_at":1787150000100,"updated_at":1787150000200,"deleted_at":None}
            goal={"id":"goal-smoke-1","title":"صندوق اضطراری","category":"صندوق اضطراری","target_amount_toman":50000000,"target_date_at":1800000000000,"priority":"HIGH","status":"ACTIVE","created_at":1787150000100,"updated_at":1787150000200,"deleted_at":None}
            movement={"id":"movement-smoke-1","goal_id":"goal-smoke-1","amount_toman":12000000,"note":"شروع صندوق","occurred_at":1787150000200,"created_at":1787150000200,"updated_at":1787150000200,"deleted_at":None}
            profile_push=client.post("/api/v1/profile/push",headers=headers,json={"learning_rules":[rule],"budgets":[budget],"wealth_items":[wealth],"financial_goals":[goal],"goal_movements":[movement]})
            assert profile_push.status_code == 200
            assert profile_push.json()["accepted_financial_goals"] == 1
            assert profile_push.json()["accepted_goal_movements"] == 1
            profile=client.get("/api/v1/profile/pull",headers=headers).json()
            assert profile["wealth_items"][0]["amount_toman"] == 25000000
            assert profile["financial_goals"][0]["target_amount_toman"] == 50000000
            assert profile["goal_movements"][0]["amount_toman"] == 12000000
            stats=client.get("/api/v1/stats",headers=headers)
            assert stats.status_code == 200 and stats.json()["transactions"] == 1
            backup=client.post("/api/v1/admin/backup",headers=headers)
            assert backup.status_code == 200 and backup.json()["ok"] is True
            backup_path=root/"backups"/backup.json()["file"]
            assert backup_path.exists() and backup_path.stat().st_size > 0
        print("server smoke test: OK")

if __name__ == "__main__":
    main()
