# UM
Universal Mind Android AI.

The native Kotlin/Jetpack Compose implementation is in `native-android/`.
The FastAPI AI backend is in `server/`.
To build its debug APK, run the **Build UM Native APK** workflow from
**Actions → Build UM Native APK → Run workflow** and download the `UM-APK`
artifact after the run completes.

Android is built with an empty server URL by default. Configure it with:
`./gradlew assembleDebug -PUM_API_BASE_URL=https://your-server.example`.
The app accepts only HTTPS base URLs.

The FastAPI backend is in `server/`. Deployment instructions and the
configurable Gemini/Anthropic/OpenAI-compatible providers are documented in
`server/README.md`. Provider API credentials are server-side secrets only.
