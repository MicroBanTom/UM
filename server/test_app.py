import pytest
from fastapi.testclient import TestClient

from app import app


client = TestClient(app)


@pytest.fixture(autouse=True)
def reset_verified_state():
    app.state.ai_verified = False
    yield
    app.state.ai_verified = False


def test_health(monkeypatch):
    monkeypatch.setenv("UM_AI_PROVIDER", "gemini")
    monkeypatch.setenv("GEMINI_API_KEY", "test-key")
    monkeypatch.setenv("GEMINI_MODEL", "test-model")
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["ai_configured"] is True
    assert response.json()["ai_ready"] is False
    assert response.json()["model"] == "test-model"


def test_chat_requires_provider(monkeypatch):
    monkeypatch.setenv("UM_AI_PROVIDER", "none")
    response = client.post(
        "/api/chat",
        json={"message": "Привет", "conversation_id": "chat-1", "history": []},
    )
    assert response.status_code == 503


def test_gemini_request_is_not_reported_ready_without_real_success(monkeypatch):
    monkeypatch.setenv("UM_AI_PROVIDER", "gemini")
    monkeypatch.delenv("GEMINI_API_KEY", raising=False)
    monkeypatch.setenv("GEMINI_MODEL", "test-model")
    response = client.post(
        "/api/chat",
        json={"message": "Привет", "conversation_id": "chat-1", "history": []},
    )
    assert response.status_code == 503
    assert client.get("/health").json()["ai_ready"] is False


def test_gemini_provider_request_mapping(monkeypatch):
    monkeypatch.setenv("UM_AI_PROVIDER", "gemini")
    monkeypatch.setenv("GEMINI_API_KEY", "test-server-key")
    monkeypatch.setenv("GEMINI_MODEL", "test-model")

    class FakeResponse:
        status_code = 200

        @staticmethod
        def json():
            return {
                "candidates": [
                    {"content": {"parts": [{"text": "Test generated reply"}]}}
                ]
            }

    class FakeClient:
        async def __aenter__(self):
            return self

        async def __aexit__(self, *_args):
            return None

        async def post(self, url, headers, json):
            assert url.endswith("/models/test-model:generateContent")
            assert headers["x-goog-api-key"] == "test-server-key"
            assert json["contents"] == [
                {"role": "user", "parts": [{"text": "Earlier question"}]},
                {"role": "model", "parts": [{"text": "Earlier answer"}]},
                {"role": "user", "parts": [{"text": "Now explain this"}]},
            ]
            return FakeResponse()

    monkeypatch.setattr("app.httpx.AsyncClient", lambda **_kwargs: FakeClient())
    response = client.post(
        "/api/chat",
        json={
            "message": "Now explain this",
            "conversation_id": "chat-1",
            "history": [
                {"role": "user", "content": "Earlier question"},
                {"role": "assistant", "content": "Earlier answer"},
            ],
        },
    )
    assert response.status_code == 200
    assert response.json()["response"] == "Test generated reply"
    assert response.json()["model"] == "test-model"
    assert client.get("/health").json()["ai_ready"] is True


def test_message_limit(monkeypatch):
    monkeypatch.setenv("UM_AI_PROVIDER", "none")
    response = client.post(
        "/api/chat",
        json={"message": "x" * 20001, "conversation_id": "chat-1", "history": []},
    )
    assert response.status_code == 422
