# UM AI Backend

FastAPI backend for the UM Android application. It exposes `POST /api/chat` and `GET /health`.

The backend does not contain a model key or call a model unless provider variables are configured.

## Local run

```bash
cd server
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
# Set UM_AI_PROVIDER and provider variables in the environment
uvicorn app:app --host 0.0.0.0 --port 8000
```

Open `http://localhost:8000/health`.

## Docker

```bash
docker build -t um-backend ./server
docker run --rm -p 8000:8000 \
  -e UM_AI_PROVIDER=anthropic \
  -e ANTHROPIC_API_KEY="$ANTHROPIC_API_KEY" \
  -e ANTHROPIC_MODEL="$ANTHROPIC_MODEL" \
  um-backend
```

## Provider configuration

Fable 5.2 is not assumed to exist or to be available from Anthropic. Its official model ID must be confirmed through the provider account/API before use.

### Anthropic official API

Set:

```text
UM_AI_PROVIDER=anthropic
ANTHROPIC_API_KEY=<server secret>
ANTHROPIC_MODEL=<official model ID from Anthropic>
ANTHROPIC_API_VERSION=2023-06-01
```

`ANTHROPIC_API_KEY` is required only on the server. Do not put it in APK or source files.

### OpenAI-compatible API

Set:

```text
UM_AI_PROVIDER=openai_compatible
OPENAI_API_KEY=<server secret>
OPENAI_BASE_URL=https://provider.example/v1
OPENAI_MODEL=<provider model ID>
```

## API

`POST /api/chat`

```json
{
  "message": "Explain photosynthesis",
  "conversation_id": "chat-1",
  "history": [
    {"role": "user", "content": "I am learning biology"},
    {"role": "assistant", "content": "Sure"}
  ]
}
```

The response is:

```json
{
  "conversation_id": "chat-1",
  "response": "Real provider response",
  "model": "provider model ID",
  "provider": "anthropic"
}
```

Messages are limited to 20,000 characters and history to 50 messages. Provider calls have a 60-second timeout by default.

## Hosting

Deploy the `server` directory as a Docker Web Service on a low-cost or free platform that supports HTTPS. Set provider variables in the host's secret/environment settings. Then configure Android Gradle:

```bash
./gradlew assembleDebug -PUM_API_BASE_URL=https://your-server.example
```

Do not configure `http://` in the Android app. The Android app sends requests only to HTTPS URLs.

Until a server is deployed, the Android app reports that no HTTPS server is configured. No fake AI response is generated.
