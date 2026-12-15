from fastapi.testclient import TestClient

from app import app


client = TestClient(app)


def test_health(monkeypatch):
    monkeypatch.setenv("UM_AI_PROVIDER", "none")
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["ai_ready"] is False


def test_chat_requires_provider(monkeypatch):
    monkeypatch.setenv("UM_AI_PROVIDER", "none")
    response = client.post(
        "/api/chat",
        json={"message": "Привет", "conversation_id": "chat-1", "history": []},
    )
    assert response.status_code == 503


def test_message_limit(monkeypatch):
    monkeypatch.setenv("UM_AI_PROVIDER", "none")
    response = client.post(
        "/api/chat",
        json={"message": "x" * 20001, "conversation_id": "chat-1", "history": []},
    )
    assert response.status_code == 422
