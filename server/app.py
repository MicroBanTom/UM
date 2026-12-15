import os
from typing import Literal

import httpx
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field


MAX_MESSAGE_CHARS = int(os.getenv("UM_MAX_MESSAGE_CHARS", "20000"))
MAX_HISTORY_MESSAGES = int(os.getenv("UM_MAX_HISTORY_MESSAGES", "50"))
AI_TIMEOUT_SECONDS = float(os.getenv("UM_AI_TIMEOUT_SECONDS", "60"))

app = FastAPI(title="UM Universal Mind Backend", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["POST", "GET"],
    allow_headers=["*"],
)


class HistoryMessage(BaseModel):
    role: Literal["user", "assistant"]
    content: str = Field(min_length=1, max_length=MAX_MESSAGE_CHARS)


class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=MAX_MESSAGE_CHARS)
    conversation_id: str = Field(min_length=1, max_length=128)
    history: list[HistoryMessage] = Field(default_factory=list, max_length=MAX_HISTORY_MESSAGES)


class ChatResponse(BaseModel):
    conversation_id: str
    response: str
    model: str
    provider: str


@app.get("/health")
async def health():
    provider = os.getenv("UM_AI_PROVIDER", "none").strip().lower()
    configured = provider_configured(provider)
    return {
        "status": "ok",
        "ai_ready": configured,
        "provider": provider,
        "model": os.getenv("ANTHROPIC_MODEL") or os.getenv("OPENAI_MODEL") or "",
    }


@app.post("/api/chat", response_model=ChatResponse)
async def chat(request: ChatRequest):
    provider = os.getenv("UM_AI_PROVIDER", "none").strip().lower()
    if provider == "anthropic":
        response, model = await call_anthropic(request)
    elif provider == "openai_compatible":
        response, model = await call_openai_compatible(request)
    else:
        raise HTTPException(
            status_code=503,
            detail="AI provider is not configured. Set UM_AI_PROVIDER and provider credentials on the server.",
        )

    if not response:
        raise HTTPException(status_code=502, detail="AI provider returned an empty response")

    return ChatResponse(
        conversation_id=request.conversation_id,
        response=response,
        model=model,
        provider=provider,
    )


def provider_configured(provider: str) -> bool:
    if provider == "anthropic":
        return bool(os.getenv("ANTHROPIC_API_KEY") and os.getenv("ANTHROPIC_MODEL"))
    if provider == "openai_compatible":
        return bool(
            os.getenv("OPENAI_API_KEY")
            and os.getenv("OPENAI_BASE_URL")
            and os.getenv("OPENAI_MODEL")
        )
    return False


def build_messages(request: ChatRequest) -> list[dict[str, str]]:
    messages = [{"role": item.role, "content": item.content} for item in request.history]
    messages.append({"role": "user", "content": request.message})
    return messages


async def call_anthropic(request: ChatRequest) -> tuple[str, str]:
    api_key = os.getenv("ANTHROPIC_API_KEY")
    model = os.getenv("ANTHROPIC_MODEL")
    if not api_key or not model:
        raise HTTPException(
            status_code=503,
            detail="Anthropic provider requires ANTHROPIC_API_KEY and ANTHROPIC_MODEL.",
        )

    messages = build_messages(request)
    system = next(
        (item["content"] for item in reversed(messages) if item["role"] == "system"),
        "You are UM (Universal Mind), a helpful AI assistant.",
    )
    conversation = [item for item in messages if item["role"] != "system"]

    headers = {
        "x-api-key": api_key,
        "anthropic-version": os.getenv("ANTHROPIC_API_VERSION", "2023-06-01"),
        "content-type": "application/json",
    }
    payload = {
        "model": model,
        "max_tokens": int(os.getenv("ANTHROPIC_MAX_TOKENS", "4096")),
        "system": system,
        "messages": conversation,
    }

    try:
        async with httpx.AsyncClient(timeout=AI_TIMEOUT_SECONDS) as client:
            result = await client.post(
                os.getenv("ANTHROPIC_BASE_URL", "https://api.anthropic.com").rstrip("/")
                + "/v1/messages",
                headers=headers,
                json=payload,
            )
    except httpx.TimeoutException as exc:
        raise HTTPException(status_code=504, detail="AI provider timed out") from exc
    except httpx.HTTPError as exc:
        raise HTTPException(status_code=502, detail="Could not reach AI provider") from exc

    if result.status_code >= 400:
        raise_provider_error(result.status_code, result.text)

    data = result.json()
    text = "".join(
        block.get("text", "")
        for block in data.get("content", [])
        if block.get("type") == "text"
    ).strip()
    return text, model


async def call_openai_compatible(request: ChatRequest) -> tuple[str, str]:
    api_key = os.getenv("OPENAI_API_KEY")
    base_url = os.getenv("OPENAI_BASE_URL")
    model = os.getenv("OPENAI_MODEL")
    if not api_key or not base_url or not model:
        raise HTTPException(
            status_code=503,
            detail="OpenAI-compatible provider requires OPENAI_API_KEY, OPENAI_BASE_URL and OPENAI_MODEL.",
        )

    headers = {
        "Authorization": f"Bearer {api_key}",
        "Content-Type": "application/json",
    }
    payload = {
        "model": model,
        "messages": [
            {"role": "system", "content": "You are UM (Universal Mind), a helpful AI assistant."},
            *build_messages(request),
        ],
        "max_tokens": int(os.getenv("OPENAI_MAX_TOKENS", "4096")),
    }

    try:
        async with httpx.AsyncClient(timeout=AI_TIMEOUT_SECONDS) as client:
            result = await client.post(
                base_url.rstrip("/") + "/chat/completions",
                headers=headers,
                json=payload,
            )
    except httpx.TimeoutException as exc:
        raise HTTPException(status_code=504, detail="AI provider timed out") from exc
    except httpx.HTTPError as exc:
        raise HTTPException(status_code=502, detail="Could not reach AI provider") from exc

    if result.status_code >= 400:
        raise_provider_error(result.status_code, result.text)

    data = result.json()
    try:
        text = data["choices"][0]["message"]["content"].strip()
    except (KeyError, IndexError, TypeError, AttributeError) as exc:
        raise HTTPException(status_code=502, detail="AI provider returned an invalid response") from exc
    return text, model


def raise_provider_error(status_code: int, response_text: str) -> None:
    if status_code == 401 or status_code == 403:
        detail = "AI provider rejected the server credentials"
    elif status_code == 429:
        detail = "AI provider rate limit exceeded"
    else:
        detail = "AI provider returned an error"
    raise HTTPException(status_code=502, detail=f"{detail} (upstream status {status_code})")
