# NEXUS AI — Secure multi-provider chat

A responsive AI chat interface for Groq, OpenRouter and Gemini. API keys stay on the Node.js server.

## Important security step
The API keys pasted into the original chat/code should be revoked and replaced. Do not put fresh keys in `public/index.html`, GitHub, or any browser JavaScript.

## Deploy on Render
1. Create a new Web Service from this project repository.
2. Runtime: Node. Build command: `npm install`. Start command: `npm start`.
3. Add environment variables in Render:
   - `GROQ_API_KEY` = fresh Groq key
   - `OPENROUTER_API_KEY` = fresh OpenRouter key
   - `GEMINI_API_KEY` = fresh Gemini key
   - `FRONTEND_ORIGIN` = your exact GitHub Pages origin, e.g. `https://YOUR_USERNAME.github.io`
4. Deploy. Open the Render service URL to use the website.

## Separate GitHub Pages frontend
If you publish `public/index.html` on GitHub Pages, edit:
`const API_BASE = "";`
to:
`const API_BASE = "https://YOUR-RENDER-SERVICE.onrender.com";`
Then set `FRONTEND_ORIGIN` to the GitHub Pages origin (scheme + host only, no repository path) in Render and redeploy.

## Notes
- Model lists are loaded from provider model-list endpoints at runtime.
- API usage may incur charges or be subject to free-tier limits.
- Basic IP rate limiting is included. For a public production app, add real user authentication, quotas, abuse monitoring and stronger server-side controls.
