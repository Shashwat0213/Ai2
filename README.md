NEXUS AI — Secure multi-provider chat
A responsive AI chat interface for Groq, OpenRouter and Gemini. API keys stay on the Node.js server.
Important security step
The API keys pasted into the original chat/code should be revoked and replaced. Do not put fresh keys in public/index.html, GitHub, or any browser JavaScript.
Deploy on Render
Create a new Web Service from this project repository.
Runtime: Node. Build command: npm install. Start command: npm start.
Add environment variables in Render:
GROQ_API_KEY = fresh Groq key
OPENROUTER_API_KEY = fresh OpenRouter key
GEMINI_API_KEY = fresh Gemini key
FRONTEND_ORIGIN = your exact GitHub Pages origin, e.g. https://YOUR_USERNAME.github.io
Deploy. Open the Render service URL to use the website.
Separate GitHub Pages frontend
If you publish public/index.html on GitHub Pages, edit: const API_BASE = ""; to: const API_BASE = "https://YOUR-RENDER-SERVICE.onrender.com"; Then set FRONTEND_ORIGIN to the GitHub Pages origin (scheme + host only, no repository path) in Render and redeploy.
Notes
Model lists are loaded from provider model-list endpoints at runtime.
API usage may incur charges or be subject to free-tier limits.
Basic IP rate limiting is included. For a public production app, add real user authentication, quotas, abuse monitoring and stronger server-side controls.
Voice Assistant (v2.1)
Tap Start listening and speak; the recognized text is sent through the existing /api/chat flow and saved in the same Firestore conversation.
Choose Hindi, English (India), or English (US) for speech recognition and spoken replies.
Voice replies are off by default. Turn them on explicitly; NEXUS will then speak each successful AI reply.
Tap Stop listening to stop microphone capture. Signing out stops listening and cancels speech playback.
Voice uses the browser's Web Speech APIs. Speech recognition availability and Hinglish accuracy depend on the browser/device. Use an HTTPS origin and grant microphone permission when prompted. Browser speech recognition may use the browser/device provider's speech service; microphone audio is not sent to the NEXUS Render API by this feature.
No new backend environment variables or npm dependencies are required.
For GitHub Pages deployment from the repository root, publish the updated root index.html, app.js, style.css, manifest.webmanifest, sw.js, and 1797474570099.png. The public/ folder now contains matching frontend copies if you prefer publishing that folder's contents.
Google Workspace OAuth foundation (v2.1)
This release adds the Google account connection flow for Gmail, Calendar and Drive with read-only scopes only. OAuth tokens are encrypted with AES-256-GCM before being stored in the signed-in user's private Firestore integration document. The browser never receives provider tokens. Disconnect removes the stored credentials and attempts to revoke them with Google.
Render environment variables
Set these in the NEXUS-AI Render service (never commit real values):
FRONTEND_URL=https://shashwat0213.github.io/Ai2/
GOOGLE_CLIENT_ID = OAuth 2.0 Web application client ID
GOOGLE_CLIENT_SECRET = OAuth client secret
GOOGLE_REDIRECT_URI=https://nexus-ai-c4e2.onrender.com/api/google/oauth/callback
GOOGLE_OAUTH_STATE_SECRET = long random secret (at least 32 characters)
GOOGLE_TOKEN_ENCRYPTION_KEY = 32 random bytes encoded as 64 hexadecimal characters
Google Cloud setup
In Google Cloud Console, select/create a project and configure the OAuth consent screen.
For the OAuth audience, add the Google account used for testing as a test user if the app is in Testing mode.
Create an OAuth Client ID of type Web application.
Add this exact Authorized redirect URI: https://nexus-ai-c4e2.onrender.com/api/google/oauth/callback.
Add the OAuth client ID, secret, redirect URI and generated secrets to Render Environment Variables, then redeploy.
In NEXUS AI, sign in and choose Connect Google account. Review Google's permission screen before approving.
Requested scopes: openid, email, gmail.readonly, calendar.events.readonly, and drive.readonly. No send-mail, calendar-write, or Drive-write/delete scopes are requested.
Google Workspace tools + permission gateway (v2.2)
This update adds an in-app read-only tool registry and UI for Gmail, Calendar and Drive:
gmail.search searches Gmail and returns sender, subject, date and a short preview.
gmail.get reads one message's plain-text body; attachments are not downloaded.
calendar.list lists upcoming events in a selected 7/14/30-day window.
drive.search searches Drive file/folder names and returns metadata.
drive.preview previews Google Docs and text/plain files only; other file types are not downloaded.
GET /api/workspace/tools discovers available tools; POST /api/workspace/execute executes the allowlisted read-only tools.
POST /api/mcp exposes a limited JSON-RPC tools/list and tools/call surface for the app's MCP-style gateway. It is not a standalone MCP Streamable HTTP server.
The chat composer has a per-message, opt-in checkbox that allows the selected AI provider to call the registered read-only Workspace tools. It is off by default and resets after each message. The selected provider/model must support function calling.
Permission and safety model
Gmail, Calendar and Drive can each be disabled in the NEXUS permissions panel. This controls NEXUS's app-level access; it does not change the OAuth grant at Google. Disconnect Google to revoke/remove the stored connection.
The tool registry currently contains read-only tools only. No email-send, event-write, file-edit or file-delete tool is registered.
The execution gateway rejects unknown tools. A future write tool must be separately allowlisted and require explicit per-action confirmation; write actions remain disabled in this release.
All workspace routes require a valid Firebase ID token. Google credentials remain server-side and encrypted in Firestore with AES-256-GCM. The browser never receives OAuth access/refresh tokens.
Gmail message bodies are capped in the response; Drive preview is limited to Google Docs and plain text, and response text is capped. Attachments and binary files are not downloaded.
Deployment notes
Replace the project files with the contents of this release and deploy the backend on Render.
Keep the existing Google OAuth environment variables and Firebase Admin credentials configured in Render.
In Google Cloud Console, ensure the OAuth consent screen includes the testing account (if the app is in Testing mode) and that the three read-only scopes are approved.
Connect Google in NEXUS. Use the Workspace tools panel to search Gmail, list upcoming Calendar events and search/preview supported Drive files.
If changing frontend files on GitHub Pages, publish the root index.html, app.js, style.css, manifest.webmanifest, sw.js, and icon. Root files are the canonical deploy files; matching frontend copies are also included under public/.
Known limitations / not yet live-verified
The code is prepared, but Google Cloud consent configuration, Render secrets, account authorization and live API calls must be completed by the project owner before these services work.
Google OAuth app verification may be required for broader public use. Testing-mode accounts must be added as test users.
AI tool use is opt-in per message. When enabled, only the registered read-only tools are exposed, tool execution is limited per response, and selected Google content is sent to the chosen AI provider to generate the answer.
This is an in-app MCP-style JSON-RPC tool gateway, not a separately hosted, fully transport-compliant MCP server.