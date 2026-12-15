# UM AI Backend

FastAPI backend for the UM Android application. It exposes `POST /api/chat` and `GET /health`.

The backend does not contain a model key or call a model unless provider variables are configured.

## Recommended provider: Google Gemini Developer API

The backend supports Google's Gemini Developer API using its `generateContent` REST endpoint. The API key is required by Google but is stored only as the server's `GEMINI_API_KEY` environment secret; app users do not enter keys and no provider secret is compiled into Android.

Google's current official [Gen AI Python SDK README](https://github.com/googleapis/python-genai) demonstrates model ID `gemini-4-hydrogen` and recommends its newer Interactions API for new integrations. UM's REST adapter uses `generateContent` for multi-turn text chat and keeps the model ID configurable as `GEMINI_MODEL`. The SDK example alone does not establish that this specific model is enabled for every account, supported by this REST method, or included in a free quota.

**Free-tier warning:** Google's live pricing/quota pages and API endpoint could not be reached from the development environment, and no server key was available for a real request. Therefore the best model currently included in the free tier, quotas, regional eligibility, REST-method support for `gemini-4-hydrogen`, and live connectivity are **not verified**. `gemini-4-hydrogen` is a current official SDK example, not a verified free-tier selection; check [Gemini API pricing](https://ai.google.dev/gemini-api/docs/pricing), [rate limits](https://ai.google.dev/gemini-api/docs/rate-limits), and the models enabled for your AI Studio project before choosing `GEMINI_MODEL`. Google may change free quotas and eligibility. Do not treat `/health` as ready until it reports `ai_ready: true`; that flag becomes true only after a real upstream request succeeds since the process started.

Create a Gemini API key in [Google AI Studio](https://aistudio.google.com/app/apikey), then enter it only in the hosting provider's secret/environment settings. A Google account is required to create/manage that server key; UM end users do not need an account or API key. A free-tier key is still a credential and must never be embedded in the APK or committed to Git.

### Free Render deployment

This repository includes a Render Blueprint in `render.yaml`. In Render, create a new Blueprint from this repository. Choose a Gemini model shown for your AI Studio project, add `GEMINI_API_KEY` as a secret and `GEMINI_MODEL` as the model ID. The free instance can sleep and has host/provider-specific limits; free hosting does not mean unlimited inference, and model API limits remain separate. Render creates a public HTTPS URL after deployment.

Set GitHub repository variable `UM_API_BASE_URL` to that HTTPS URL (`https://<your-service>.onrender.com`) and run **Actions → Build UM Native APK → Run workflow** to compile the URL into the APK. Without that variable the APK intentionally reports that the backend URL is not configured.

## Local run

```bash
cd server
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements-dev.txt
cp .env.example .env
# Set UM_AI_PROVIDER=gemini, GEMINI_API_KEY and GEMINI_MODEL in the environment
uvicorn app:app --host 0.0.0.0 --port 8000
```

Open `http://localhost:8000/health`.
Run tests with `pytest`.

## Docker

```bash
docker build -t um-backend ./server
docker run --rm -p 8000:8000 \
  -e UM_AI_PROVIDER=gemini \
  -e GEMINI_API_KEY="$GEMINI_API_KEY" \
  -e GEMINI_MODEL="$GEMINI_MODEL" \
  um-backend
```

## Provider configuration

Select one provider using `UM_AI_PROVIDER=gemini`, `anthropic`, or `openai_compatible`. Configure a corresponding model ID and server-side credentials. Provider/model changes require a service restart.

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
  "provider": "gemini"
}
```

Messages are limited to 20,000 characters and history to 50 messages. Provider calls have a 60-second timeout by default. A process-local limit of 30 chat requests per source IP per minute is applied by default; configure it with `UM_RATE_LIMIT_REQUESTS` and `UM_RATE_LIMIT_WINDOW_SECONDS`.

## Hosting

Deploy the `server` directory as a Docker Web Service on a low-cost or free platform that supports HTTPS. Set provider variables in the host's secret/environment settings. Then configure Android Gradle:

```bash
./gradlew assembleDebug -PUM_API_BASE_URL=https://your-server.example
```

Do not configure `http://` in the Android app. The Android app sends requests only to HTTPS URLs.

Until a server is deployed, the Android app reports that no HTTPS server is configured. No fake AI response is generated.
