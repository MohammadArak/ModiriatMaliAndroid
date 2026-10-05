"""HTTP integration, including the real auth and privacy middleware.

Requires server/requirements-dev.txt. Never points to a production database.
"""
import importlib.util
from pathlib import Path
import sys

import pytest
from fastapi.testclient import TestClient


@pytest.fixture
def api(tmp_path, monkeypatch):
    server = Path(__file__).resolve().parents[1]
    monkeypatch.syspath_prepend(str(server))
    monkeypatch.setenv("FINANCE_DATA_DIR", str(tmp_path / "data"))
    monkeypatch.setenv("FINANCE_DB_PATH", str(tmp_path / "data" / "finance.db"))
    monkeypatch.setenv("FINANCE_BACKUP_DIR", str(tmp_path / "backups"))
    monkeypatch.setenv("FINANCE_API_KEY", "integration-test-key")
    monkeypatch.setenv("ALLOW_RAW_SMS_SYNC", "false")
    monkeypatch.setenv("ALLOW_LEGACY_SYNC", "false")
    import security_hardening
    monkeypatch.setattr(security_hardening, "ALLOW_RAW_SMS_SYNC", False)
    spec = importlib.util.spec_from_file_location("revision_api_tests_main", server / "main.py")
    module = importlib.util.module_from_spec(spec)
    monkeypatch.setitem(sys.modules, spec.name, module)
    spec.loader.exec_module(module)
    with TestClient(module.app) as client:
        client.headers.update({"X-API-Key": "integration-test-key"})
        yield client


def budget(amount=100, stamp=1):
    return dict(category="food", monthly_limit_toman=amount, enabled=True,
                created_at=1, updated_at=stamp, deleted_at=None)


def push(api, dataset, payload, base=0, client="A", operation="op", kind="budgets"):
    return api.post("/api/v2/sync/push", json=dict(client_id=client, dataset_id=dataset, rows=[
        dict(kind=kind, base_revision=base, payload=payload, operation_id=operation, client_fingerprint="fingerprint")]))


def installment_rule(match_type, match_value, reason=None, total=0):
    return dict(id="id-" + match_value, match_type=match_type, match_value=match_value,
        display_value="قسط", category="اقساط و بدهی", reason=reason, confirmations=total,
        corrections=0, confidence=1.0, created_at=1, updated_at=1, deleted_at=None)


def test_installment_membership_and_total_survive_http_roundtrip(api):
    dataset = api.get("/api/v2/sync/state").json()["dataset_id"]
    binding = installment_rule("INSTALLMENT_PAYMENT", "sms-key", "PLAN:stable")
    total = installment_rule("INSTALLMENT_PLAN", "PLAN:stable", total=12)
    for operation, row in (("bind", binding), ("total", total)):
        response = push(api, dataset, row, operation=operation, kind="learning_rules")
        assert response.status_code == 200
        assert response.json()["outcomes"][0]["status"] == "applied"
    entries = api.get("/api/v2/sync/pull", params=dict(dataset_id=dataset, cursor=0)).json()["entries"]
    rows = {row["payload"]["match_value"]: row["payload"] for row in entries}
    assert rows["sms-key"]["reason"] == "PLAN:stable"
    assert rows["PLAN:stable"]["confirmations"] == 12


def test_two_devices_move_the_same_payment_preserve_both_plan_choices(api):
    dataset = api.get("/api/v2/sync/state").json()["dataset_id"]
    binding = installment_rule("INSTALLMENT_PAYMENT", "sms-key", "PLAN:initial")
    original = push(api, dataset, binding, kind="learning_rules").json()["outcomes"][0]
    first = push(api, dataset, {**binding, "reason": "PLAN:first"}, original["revision"], operation="first", kind="learning_rules")
    assert first.status_code == 200
    second = push(api, dataset, {**binding, "reason": "PLAN:second"}, original["revision"], "B", "second", "learning_rules").json()["outcomes"][0]
    assert second["status"] == "conflict"
    review = api.get(f"/api/v2/sync/conflicts/{second['conflict_id']}", params=dict(client_id="B")).json()
    assert review["server_snapshot"]["reason"] == "PLAN:first"
    assert review["local_payload"]["reason"] == "PLAN:second"


def test_new_endpoints_require_auth(api):
    response = api.get("/api/v2/sync/state", headers={"X-API-Key": "wrong"})
    assert response.status_code == 401
    assert api.get("/api/v2/sync/state").json()["protocol"] == 2


def test_legacy_sync_requires_client_upgrade_by_default(api):
    assert api.get("/api/v1/sync/pull").status_code == 426
    assert api.get("/api/v1/profile/pull").status_code == 426
    assert api.post("/api/v1/sync/push", json={"transactions": []}).status_code == 426
    assert api.post("/api/v1/profile/push", json={}).status_code == 426
    assert api.get("/api/v1/auth/check").status_code == 200


def test_backdated_pull_and_per_row_outcomes(api):
    dataset = api.get("/api/v2/sync/state").json()["dataset_id"]
    first = push(api, dataset, budget(100, 999999)).json()["outcomes"][0]
    updated = push(api, dataset, budget(200, -10), first["revision"], operation="backdated")
    assert updated.status_code == 200
    assert updated.json()["outcomes"][0]["status"] == "applied"
    page = api.get("/api/v2/sync/pull", params=dict(dataset_id=dataset, cursor=first["revision"]))
    assert page.json()["entries"][0]["payload"]["monthly_limit_toman"] == 200


def test_conflict_review_and_user_selection(api):
    dataset = api.get("/api/v2/sync/state").json()["dataset_id"]
    first = push(api, dataset, budget()).json()["outcomes"][0]
    push(api, dataset, budget(200), first["revision"], operation="win")
    lost = push(api, dataset, budget(300), first["revision"], "B", "lose").json()["outcomes"][0]
    id = lost["conflict_id"]
    conflict = api.get(f"/api/v2/sync/conflicts/{id}", params={"client_id": "B"}).json()
    assert conflict["local_payload"]["monthly_limit_toman"] == 300
    assert conflict["server_snapshot"]["monthly_limit_toman"] == 200
    chosen = api.post(f"/api/v2/sync/conflicts/{id}/resolve", json=dict(
        client_id="B", dataset_id=dataset, choice="local", expected_revision=conflict["server_revision"],
        operation_id="choose", client_fingerprint="latest-local", payload=budget(350)))
    assert chosen.status_code == 200
    assert chosen.json()["payload"]["monthly_limit_toman"] == 350
    archived = api.get(f"/api/v2/sync/conflicts/{id}", params={"client_id": "B"}).json()
    assert archived["server_snapshot"]["monthly_limit_toman"] == 200
    assert archived["resolution"]["payload"]["monthly_limit_toman"] == 350


def test_integer_overflow_returns_422(api):
    dataset = api.get("/api/v2/sync/state").json()["dataset_id"]
    assert push(api, dataset, budget(2**63)).status_code == 422
    assert api.get("/api/v2/sync/state").json()["head"] == 0


def test_invalid_nested_model_never_mutates_database(api):
    dataset = api.get("/api/v2/sync/state").json()["dataset_id"]
    assert push(api, dataset, {**budget(), "monthly_limit_toman": -1}).status_code == 422
    assert api.get("/api/v2/sync/state").json()["head"] == 0


def test_nested_raw_sms_is_stripped_before_conflict_storage(api):
    dataset = api.get("/api/v2/sync/state").json()["dataset_id"]
    tx = dict(id="tx", dedupe_key="sms", type="EXPENSE", amount=100, amount_unit="TOMAN",
              sender="bank", raw_sms="OTP 123456 card 6037991234567890", transaction_at=1,
              received_at=1, status="CONFIRMED", source="SMS", confidence=1, created_at=1, updated_at=1)
    first = push(api, dataset, tx, kind="transactions")
    assert first.status_code == 200
    assert first.json()["outcomes"][0]["payload"]["raw_sms"] == ""
    conflict = push(api, dataset, {**tx, "note": "edit"}, client="B", operation="conflict", kind="transactions")
    id = conflict.json()["outcomes"][0]["conflict_id"]
    snapshots = api.get(f"/api/v2/sync/conflicts/{id}", params={"client_id": "B"}).json()
    assert snapshots["local_payload"]["raw_sms"] == ""
    assert snapshots["server_snapshot"]["raw_sms"] == ""


def test_legacy_compatibility_mode_also_rejects_overflow(api, monkeypatch):
    monkeypatch.setattr(sys.modules["revision_api_tests_main"], "ALLOW_LEGACY_SYNC", True)
    response = api.post("/api/v1/profile/push", json={"budgets": [budget(2**63)]})
    assert response.status_code == 422
    assert api.get("/api/v2/sync/state").json()["head"] == 0


def test_zero_goal_movement_is_invalid_but_withdrawal_is_valid(api):
    dataset = api.get("/api/v2/sync/state").json()["dataset_id"]
    goal = dict(id="goal", title="Goal", category="saving", target_amount_toman=1000,
                target_date_at=None, priority="HIGH", status="ACTIVE", created_at=1, updated_at=1, deleted_at=None)
    assert push(api, dataset, goal, operation="goal-create", kind="financial_goals").status_code == 200
    movement = dict(id="move", goal_id="goal", amount_toman=0, note=None, occurred_at=1,
                    created_at=1, updated_at=1, deleted_at=None)
    assert push(api, dataset, movement, operation="move-zero", kind="goal_movements").status_code == 422
    assert push(api, dataset, {**movement, "amount_toman": -100}, operation="withdraw", kind="goal_movements").status_code == 200


def test_batch_reports_applied_and_conflict_independently(api):
    dataset = api.get("/api/v2/sync/state").json()["dataset_id"]
    push(api, dataset, budget())
    body = dict(client_id="B", dataset_id=dataset, rows=[
        dict(kind="budgets", base_revision=0, payload={**budget(), "category": "travel"}, operation_id="new", client_fingerprint="new"),
        dict(kind="budgets", base_revision=0, payload=budget(200), operation_id="stale", client_fingerprint="edit"),
    ])
    response = api.post("/api/v2/sync/push", json=body)
    assert response.status_code == 200
    assert [row["status"] for row in response.json()["outcomes"]] == ["applied", "conflict"]


def test_http_resolution_rejects_newer_server_revision(api):
    dataset = api.get("/api/v2/sync/state").json()["dataset_id"]
    first = push(api, dataset, budget()).json()["outcomes"][0]
    second = push(api, dataset, budget(200), first["revision"], operation="second").json()["outcomes"][0]
    stale = push(api, dataset, budget(300), first["revision"], "B", "stale").json()["outcomes"][0]
    id = stale["conflict_id"]
    preview = api.get(f"/api/v2/sync/conflicts/{id}", params={"client_id": "B"}).json()
    push(api, dataset, budget(400), second["revision"], "C", "third")
    response = api.post(f"/api/v2/sync/conflicts/{id}/resolve", json=dict(client_id="B", dataset_id=dataset,
        choice="local", expected_revision=preview["server_revision"], operation_id="choose", client_fingerprint="device", payload=budget(300)))
    assert response.status_code == 409
    assert response.json()["detail"] == "CONFLICT_CHANGED"


def test_missing_goal_returns_deferred_without_acknowledging_the_move(api):
    dataset = api.get("/api/v2/sync/state").json()["dataset_id"]
    move = dict(id="move", goal_id="missing", amount_toman=100, note=None, occurred_at=1,
                created_at=1, updated_at=1, deleted_at=None)
    response = push(api, dataset, move, kind="goal_movements")
    assert response.status_code == 200
    assert response.json()["outcomes"][0]["status"] == "deferred"
    assert api.get("/api/v2/sync/state").json()["head"] == 0
