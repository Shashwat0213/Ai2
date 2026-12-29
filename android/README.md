# NEXUS AI — Native Android App (Kotlin + Jetpack Compose)

Native Android conversion of the NEXUS AI workspace, sharing the exact same Firebase project (`workflow-709b0`), Firestore chat schema (`users/{uid}/chats`), and Render backend (`https://nexus-ai-c4e2.onrender.com`).

## Features Included (v3.5.0)
- **Obsidian / Porcelain Studio UI Redesign**: Editorial full-width AI responses, animated thinking indicator, ambient-glow Auth screen with password visibility toggle, floating composer capsule, floating pill bottom navigation bar, and redesigned Voice & More screens.
- **Plugins & MCP Marketplace**: Searchable, categorized Hub featuring 1-tap built-in **Google Workspace** (Gmail, Calendar, Drive) and **Phone Control**, plus pre-configured Streamable HTTP MCP templates for **Zapier MCP** (8,000+ apps), **GitHub**, **Linear**, **Context7 Docs**, **Instagram**, **YouTube**, **Spotify**, **Notion**, **Slack**, and **Custom HTTPS MCP** with modal setup bottom sheet and live token/tool management.
- **Permanent Release Signing**: GitHub Actions signs releases using a fixed keystore stored in repository Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) so SHA-1/SHA-256 stay constant across releases and in-app updates install directly without uninstalling.
- **Auth**: Firebase Email/Password sign-in, account creation with display name, password reset, persistent session with automatic ID token refresh, and native Google Sign-In via Android Credential Manager (when `GOOGLE_WEB_CLIENT_ID` is configured).
- **Smart Auto AI Routing**: Automatically chooses the best model and provider (Gemini / OpenRouter / Groq) for each task — Vision for photos, Document for PDFs/files, Coding for code/debugging, Reasoning for math/logic, Writing for emails/essays, and Fast for quick replies — with a live color-coded Smart Model pill and manual override bottom sheet.
- **Chat UX**: Live Stop (`■`) cancellation, Edit & Resend on user messages, Read Aloud / Copy / Share / Regenerate on AI messages, image thumbnail attachment chips, code-block cards with copy button, and practical quick-action cards.
- **Native Attachments & Camera**: Runtime-permission camera capture (`FileProvider`) with auto-compression (`<= 1600px`, target `<= 2 MB`), multi-file picker (PNG/JPEG/WebP/GIF, PDF, TXT, MD, CSV), and on-device PDF text extraction (`pdfbox-android`).
- **Cloud Chat History**: Live sync with the existing Firestore collection & `firestore.rules` (create, load, search, switch, delete).
- **Background "Hey NEXUS" Wake-Word & Phone Control**:
  - Android foreground microphone service (`NexusVoiceService`) with persistent notification and Stop button so you can say `"Hey NEXUS"` from the background.
  - Direct on-device English & Hinglish commands (`PhoneActionHelper`): torch on/off, volume/mute, battery %, time/date, Wi-Fi/Bluetooth/Settings, alarms, timers, dialer (`ACTION_DIAL`), YouTube/Google/Maps search, camera, and opening installed apps.
  - Quick phone command chips and Android `SpeechRecognizer` + `TextToSpeech` (`hi-IN`, `en-IN`, `en-US`).
- **In-App Updates**: Automatically checks GitHub Releases (`Shashwat0213/Ai2`) on startup (and manually from **More → App updates**), shows release notes in an update dialog, downloads the APK with a live progress bar, and launches the Android package installer.
- **Personalization**: Adaptive launcher icon, Dark / Light / System themes, Android 13+ completion notifications (`POST_NOTIFICATIONS`), and persistent settings.

## Build Locally
```bash
cd android
gradle assembleDebug
```
Output APK: `android/app/build/outputs/apk/debug/app-debug.apk`

## Native Google Sign-In
The Firebase Android config (`android/app/google-services.json`) and default Web OAuth Client ID (`95805617611-fl2f05jo53booki17tnma8v74hf09v22.apps.googleusercontent.com`) are already configured. To enable Google Sign-In on a device, register your signing keystore's **SHA-1** (and optionally **SHA-256**) fingerprint under **Firebase Console → Project settings → Your apps → `com.nexusai.app`**.

You can override the Web Client ID in `android/local.properties` or via the `GOOGLE_WEB_CLIENT_ID` environment variable / GitHub Actions secret. Email/password auth works immediately without any extra setup.
