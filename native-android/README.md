# UM — Universal Mind

Android chat application prototype using Kotlin, Jetpack Compose, and Room.

## Build

Open this directory in Android Studio or run `./gradlew assembleDebug` with Android SDK 35 installed. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

The Gradle Wrapper pins Gradle 8.9. GitHub Actions can build the debug APK manually: open **Actions → Build UM APK → Run workflow**, then download the `UM-APK` artifact from the completed run.

## Current scope

Chat creation, renaming, deletion, and message history are stored locally in Room. No AI service is configured, so the app clearly indicates that the server is not connected rather than pretending to return model-generated answers. Connecting a real model requires a supported provider/model and an HTTPS UM backend; credentials must remain on that backend and must not be embedded in the APK.
