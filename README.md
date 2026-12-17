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