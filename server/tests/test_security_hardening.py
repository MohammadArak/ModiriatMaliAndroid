
from fastapi import FastAPI
from fastapi.testclient import TestClient
from server.security_hardening import install_security_hardening


def make_client():
    app = FastAPI()
    install_security_hardening(app)
    @app.post("/echo")
    async def echo(payload: dict):
        return payload
    return TestClient(app)


def test_raw_sms_is_removed_and_headers_are_set():
    client = make_client()
    response = client.post("/echo", json={"raw_sms": "برداشت 123456789 ریال از کارت 6037991234567890", "title": "ok"})
    assert response.status_code == 200
    assert response.json()["raw_sms"] == ""
    assert response.headers["x-content-type-options"] == "nosniff"
    assert response.headers["cache-control"] == "no-store"


def test_oversized_batch_is_rejected():
    client = make_client()
    response = client.post("/echo", json={"items": [{"id": i} for i in range(501)]})
    assert response.status_code == 422


def test_oversized_text_is_rejected():
    client = make_client()
    response = client.post("/echo", json={"title": "x" * 241})
    assert response.status_code == 422
