# NEXUS AI — Native Android App (Kotlin + Jetpack Compose)

Native Android conversion of the NEXUS AI workspace, sharing the exact same Firebase project (`workflow-709b0`), Firestore chat schema (`users/{uid}/chats`), and Render backend (`https://nexus-ai-c4e2.onrender.com`).

## Features Included (v3.10.0)
- **PDF & Excel (CSV) Export (`DocumentExportHelper`)**: One-tap **PDF** & **Excel** buttons under every AI reply — plus Hindi/Hinglish/English chat commands (e.g. `"isko pdf ya excel bana do"`). Supports Devanagari/Hindi Unicode PDFs, itemized estimate slip tables, and saves to `Downloads/NEXUS_AI/` with Open & Share!
- **Free AI Image Generation (`ImageGenHelper`)**: Generate images/photos directly in chat with zero API key via Pollinations.ai (called from device IP). Includes **Save to Gallery**, **Share**, and **Retry/New** buttons!
- **Opt-In In-App `"Hey Nexus"` Wake Word**: Toggleable hands-free listener that works while the app is open (supports trailing commands like `"Hey Nexus torch on"` and auto-pauses when minimized — never drains battery in background!).
- **Fix `"Provider returned error"` Fallback**: Enriched backend error metadata in `server.js`, and made **Smart Auto** mode automatically roll over on *any* non-auth provider error across up to 8 free models!
- **Strict Free-Only Cross-Provider Smart Auto (`LanguageHelper`)**: Auto mode selects the single best **free** model across **all 3 providers** (`Groq`, `Gemini`, and `OpenRouter :free` only — never biased to default provider, never uses paid models, and never sends photos to text-only models), with an **8-model automatic fallback queue** across providers on any recoverable API error (`400/402/403/404/429/5xx/timeout/empty/deprecated`). Manual provider/model pickers are **locked in Smart Auto** — switch to **Manual** to pick a specific model!
- **Zero-Duplicate Dictation & Hindi/Devanagari Phone Actions**: Fixed doubled partial+final speech text in Chat dictation, added Devanagari live web cues (`LiveWebHelper` + `server.js`), and added **Play X on YouTube** + Devanagari command support (`PhoneActionHelper`) opening directly in the YouTube app!
- **Fast/Free Auto-Fallback Smart Routing (`LanguageHelper`)**: Blocks deprecated models (`gemini-2.5-flash-lite`, `1.5`), prioritizes fast/free search-capable models (`Groq → Gemini 3.5 → OpenRouter :free`), and automatically retries backup models if a provider returns 404/429/rate-limit/unavailable errors.
- **Bulletproof Voice & Mic (`VoiceAssistant`)**: Chat mic dictates directly into the message box with a live listening banner, Voice tab auto-sends, and all mic buttons automatically fall back to Android's native `RecognizerIntent` dialog when inline `SpeechRecognizer` fails.
- **Live Web Real-Time Updates (`LiveWebHelper`)**: Toggleable **Live Web** pill in chat (ON by default) automatically fetches current date/time, **Google News RSS (`en-IN`)**, **DuckDuckGo Instant Answer**, **Wikipedia**, and **CoinGecko** live crypto prices for latest news, trending topics, YouTube/video queries, prices, matches, and 2025/2026+ facts — zero extra API key needed! Backend (`server.js`) also adds native Gemini `google_search` grounding and server-side live web search for the web app.
- **Brand-New Glass Crystal App Icon & Animated Loading Screen**: Sculpted cyan-to-violet adaptive icon (`mipmap-anydpi-v26`) plus smooth branded animated launch/splash screen (`SplashLoadingScreen`).
- **Zero-Mic Instant Voice Triggers (No Always-On Mic Dot!)**:
  - **Quick Settings Tile (`NexusTileService`)**: Add **NEXUS Voice** tile in Android Quick Settings to start voice from any app strictly on demand.
  - **Silent Quick Voice Bar (`NexusVoiceService`)**: Optional notification shortcut with **Speak** & **Scan** buttons — **0% microphone usage while idle** (no `FOREGROUND_SERVICE_MICROPHONE` permission needed!).
  - **App Shortcuts (`shortcuts.xml`)**: Long-press the app icon for **Speak**, **Scan Photo**, **New Chat**, and **Plugins**.
  - **Share-to-NEXUS (`ACTION_SEND`)**: Share any text/link or photo from WhatsApp/Chrome/Gallery straight into NEXUS AI (auto-selects Vision for images).
  - Direct on-device English & Hinglish commands (`PhoneActionHelper`): torch on/off, volume/mute, battery %, time/date, Wi-Fi/Bluetooth/Settings, alarms, timers, dialer (`ACTION_DIAL`), YouTube/Google/Maps search, camera, and opening installed apps.
- **Obsidian / Porcelain Studio UI Redesign**: Editorial full-width AI responses, animated thinking indicator, ambient-glow Auth screen with password visibility toggle, floating composer capsule, floating pill bottom navigation bar, and redesigned Voice & More screens.
- **Plugins & MCP Marketplace**: Searchable, categorized Hub featuring 1-tap built-in **Google Workspace** (Gmail, Calendar, Drive) and **Phone Control**, plus pre-configured Streamable HTTP MCP templates for **Zapier MCP** (8,000+ apps), **GitHub**, **Linear**, **Context7 Docs**, **Instagram**, **YouTube**, **Spotify**, **Notion**, **Slack**, and **Custom HTTPS MCP** with modal setup bottom sheet and live token/tool management.
- **Permanent Release Signing**: GitHub Actions signs releases using a fixed keystore stored in repository Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) so SHA-1/SHA-256 stay constant across releases and in-app updates install directly without uninstalling.
- **Auth**: Firebase Email/Password sign-in, account creation with display name, password reset, persistent session with automatic ID token refresh, and native Google Sign-In via Android Credential Manager (when `GOOGLE_WEB_CLIENT_ID` is configured).
- **Smart Auto AI Routing**: Automatically chooses the best model and provider (Gemini / OpenRouter / Groq) for each task — Vision for photos, Document for PDFs/files, Coding for code/debugging, Reasoning for math/logic, Writing for emails/essays, and Fast for quick replies — with a live color-coded Smart Model pill and manual override bottom sheet.
- **Chat UX**: Live Stop (`■`) cancellation, Edit & Resend on user messages, Read Aloud / Copy / Share / Regenerate on AI messages, image thumbnail attachment chips, code-block cards with copy button, and practical quick-action cards.
- **Native Attachments & Camera**: Runtime-permission camera capture (`FileProvider`) with auto-compression (`<= 1600px`, target `<= 2 MB`), multi-file picker (PNG/JPEG/WebP/GIF, PDF, TXT, MD, CSV), and on-device PDF text extraction (`pdfbox-android`).
- **Cloud Chat History**: Live sync with the existing Firestore collection & `firestore.rules` (create, load, search, switch, delete).
- **In-App Updates**: Automatically checks GitHub Releases (`Shashwat0213/Ai2`) on startup (and manually from **More → App updates**), shows release notes in an update dialog, downloads the APK with a live progress bar, and launches the Android package installer.
- **Personalization**: Dark / Light / System themes, Android 13+ completion notifications (`POST_NOTIFICATIONS`), and persistent settings.

## Build Locally
```bash
cd android
gradle assembleDebug
```
Output APK: `android/app/build/outputs/apk/debug/app-debug.apk`

## Native Google Sign-In
The Firebase Android config (`android/app/google-services.json`) and default Web OAuth Client ID (`95805617611-fl2f05jo53booki17tnma8v74hf09v22.apps.googleusercontent.com`) are already configured. To enable Google Sign-In on a device, register your signing keystore's **SHA-1** (and optionally **SHA-256**) fingerprint under **Firebase Console → Project settings → Your apps → `com.nexusai.app`**.

You can override the Web Client ID in `android/local.properties` or via the `GOOGLE_WEB_CLIENT_ID` environment variable / GitHub Actions secret. Email/password auth works immediately without any extra setup.
