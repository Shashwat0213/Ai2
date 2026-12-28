# NEXUS AI — Native Android App (Kotlin + Jetpack Compose)

Native Android conversion of the NEXUS AI workspace, sharing the exact same Firebase project (`workflow-709b0`), Firestore chat schema (`users/{uid}/chats`), and Render backend (`https://nexus-ai-c4e2.onrender.com`).

## Features Included
- **Auth**: Firebase Email/Password sign-in, account creation with display name, password reset, persistent session with automatic ID token refresh, and native Google Sign-In via Android Credential Manager (when `GOOGLE_WEB_CLIENT_ID` is configured).
- **Multi-Provider AI Chat**: Groq, OpenRouter, and Gemini with model group filters (`all`, `featured`, `free`, `vision`), manual/auto task model switching, Hindi/Hinglish/Indian English auto-detection (sent only to the API, never polluting chat history), code-block cards with copy button, and one-tap reply copying.
- **Native Attachments & Camera**: Runtime-permission camera capture (`FileProvider`), multi-file picker (PNG/JPEG/WebP/GIF, PDF, TXT, MD, CSV), and on-device PDF text extraction (`pdfbox-android`).
- **Cloud Chat History**: Live sync with the existing Firestore collection & `firestore.rules` (create, load, switch, delete).
- **Connections**:
  - Google Workspace OAuth (opens in Chrome Custom Tabs, auto-refreshes when returning to app, also supports optional `nexusai://workspace` deep link).
  - Gmail search & read, Calendar events (7/14/30 days), Drive search & Doc/plain-text preview, per-service permission toggles.
  - External HTTPS Streamable HTTP MCP manager: connect, discover tools, read-only & AI approval toggles, manual JSON execution with confirmation dialog, refresh, disconnect.
- **Native Voice Assistant**: Android `SpeechRecognizer` (`hi-IN`, `en-IN`, `en-US`) with live interim transcript, animated voice orb, `TextToSpeech` spoken replies, and in-app "Hey NEXUS" wake-word mode.
- **Personalization**: Dark, Light, and System themes, Android 13+ completion notifications (`POST_NOTIFICATIONS`), and persistent settings.

## Build Locally
```bash
cd android
gradle assembleDebug
```
Output APK: `android/app/build/outputs/apk/debug/app-debug.apk`

## Native Google Sign-In
The Firebase Android config (`android/app/google-services.json`) and default Web OAuth Client ID (`95805617611-fl2f05jo53booki17tnma8v74hf09v22.apps.googleusercontent.com`) are already configured. To enable Google Sign-In on a device, register your signing keystore's **SHA-1** (and optionally **SHA-256**) fingerprint under **Firebase Console → Project settings → Your apps → `com.nexusai.app`**.

You can override the Web Client ID in `android/local.properties` or via the `GOOGLE_WEB_CLIENT_ID` environment variable / GitHub Actions secret. Email/password auth works immediately without any extra setup.
