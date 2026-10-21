import importlib.util
from pathlib import Path

import pytest
from fastapi import HTTPException


@pytest.fixture
def api(tmp_path, monkeypatch):
    server = Path(__file__).resolve().parents[1]
    monkeypatch.syspath_prepend(str(server))
    monkeypatch.setenv("FINANCE_DATA_DIR", str(tmp_path / "data"))
    monkeypatch.setenv("FINANCE_BACKUP_DIR", str(tmp_path / "backups"))
    monkeypatch.setenv("FINANCE_API_KEY", "test-api-key")
    monkeypatch.setenv("FINANCE_ADMIN_API_KEY", "test-admin-key")
    spec = importlib.util.spec_from_file_location("finance_auth_test", server / "main.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


@pytest.mark.parametrize("guard", ["require_key", "require_admin_key"])
def test_non_ascii_credentials_are_rejected_without_server_error(api, guard):
    with pytest.raises(HTTPException) as error:
        getattr(api, guard)("é")
    assert error.value.status_code == 401


def test_valid_keys_and_rejected_wrong_keys(api):
    api.require_key("test-api-key")
    api.require_admin_key("test-admin-key")
    with pytest.raises(HTTPException) as error:
        api.require_key("wrong-key")
    assert error.value.status_code == 401
