import express from "express";
import cors from "cors";
import helmet from "helmet";
import rateLimit from "express-rate-limit";
import dotenv from "dotenv";
import admin from "firebase-admin";
dotenv.config();

const app = express();
const PORT = process.env.PORT || 10000;
const allowedOrigins = (process.env.FRONTEND_ORIGIN || "https://shashwat0213.github.io").split(",").map(x => x.trim()).filter(Boolean);
app.disable("x-powered-by");
app.use(helmet({ crossOriginResourcePolicy: { policy: "cross-origin" } }));
app.use(cors({ origin(origin, callback) { if (!origin || allowedOrigins.includes(origin)) return callback(null, true); return callback(new Error("Origin not allowed by CORS")); } }));
app.use(express.json({ limit: "1mb" }));
app.use("/api/", rateLimit({ windowMs: 60000, limit: 30, standardHeaders: "draft-7", legacyHeaders: false }));

let firebaseReady = false;
try {
  const raw = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
  if (raw) {
    const serviceAccount = JSON.parse(raw);
    if (!admin.apps.length) admin.initializeApp({ credential: admin.credential.cert(serviceAccount), projectId: serviceAccount.project_id || process.env.FIREBASE_PROJECT_ID || "workflow-709b0" });
    firebaseReady = true;
  } else if (process.env.FIREBASE_SERVICE_ACCOUNT_BASE64) {
    const serviceAccount = JSON.parse(Buffer.from(process.env.FIREBASE_SERVICE_ACCOUNT_BASE64, "base64").toString("utf8"));
    if (!admin.apps.length) admin.initializeApp({ credential: admin.credential.cert(serviceAccount), projectId: serviceAccount.project_id || "workflow-709b0" });
    firebaseReady = true;
  }
} catch (error) { console.error("Firebase Admin initialization failed:", error.message); }

const PROVIDERS = {
  groq: { key: () => process.env.GROQ_API_KEY, base: "https://api.groq.com/openai/v1" },
  openrouter: { key: () => process.env.OPENROUTER_API_KEY, base: "https://openrouter.ai/api/v1" },
  gemini: { key: () => process.env.GEMINI_API_KEY, base: "https://generativelanguage.googleapis.com/v1beta" }
};
function providerConfig(name) { const config = PROVIDERS[name]; if (!config) throw new Error("Unsupported provider"); const key = config.key(); if (!key) throw new Error(`${name} API key is not configured in Render Environment Variables`); return { ...config, key }; }
async function parseProviderResponse(response) { const data = await response.json().catch(() => ({})); if (!response.ok) throw new Error(data?.error?.message || data?.message || `Provider HTTP ${response.status}`); return data; }
async function requireAuth(req, res, next) {
  try {
    if (!firebaseReady) return res.status(503).json({ error: "Firebase Admin is not configured. Add FIREBASE_SERVICE_ACCOUNT_JSON in Render." });
    const header = req.headers.authorization || "";
    if (!header.startsWith("Bearer ")) return res.status(401).json({ error: "Sign in required." });
    req.user = await admin.auth().verifyIdToken(header.slice(7));
    next();
  } catch (error) { return res.status(401).json({ error: error.code === "auth/id-token-expired" ? "Session expired. Please sign in again." : "Authentication token is invalid." }); }
}
app.get("/api/health", (_req, res) => res.json({ status: "ok", app: "NEXUS AI API", firebaseAdmin: firebaseReady, providers: { groq: !!process.env.GROQ_API_KEY, openrouter: !!process.env.OPENROUTER_API_KEY, gemini: !!process.env.GEMINI_API_KEY } }));
app.get("/api/models/:provider", requireAuth, async (req, res) => {
  try {
    const name = req.params.provider.toLowerCase(), config = providerConfig(name); let url, headers = {};
    if (name === "gemini") url = `${config.base}/models?key=${encodeURIComponent(config.key)}`;
    else { url = `${config.base}/models`; headers.Authorization = `Bearer ${config.key}`; }
    const data = await parseProviderResponse(await fetch(url, { headers }));
    const models = name === "gemini"
      ? (data.models || []).filter(x => (x.supportedGenerationMethods || []).includes("generateContent")).map(x => ({ id: (x.name || "").replace(/^models\//, ""), name: x.displayName || x.name }))
      : (data.data || []).filter(x => x.id && !x.id.includes("whisper") && !x.id.includes("guard")).map(x => ({ id: x.id, name: x.name || x.id }));
    res.json({ models });
  } catch (error) { res.status(400).json({ error: error.message }); }
});
app.post("/api/chat", requireAuth, async (req, res) => {
  try {
    const name = String(req.body?.provider || "").toLowerCase(), model = String(req.body?.model || ""), rawMessages = req.body?.messages;
    if (!model || model.length > 180) return res.status(400).json({ error: "Choose a valid model." });
    if (!Array.isArray(rawMessages) || !rawMessages.length || rawMessages.length > 40) return res.status(400).json({ error: "Conversation must contain 1–40 messages." });
    const messages = rawMessages.map(item => ({ role: item.role === "assistant" ? "assistant" : "user", content: String(item.content || "").slice(0, 12000) }));
    if (messages.some(item => !item.content.trim())) return res.status(400).json({ error: "Empty messages are not allowed." });
    const config = providerConfig(name); let reply = "";
    if (name === "gemini") {
      const contents = messages.map(item => ({ role: item.role === "assistant" ? "model" : "user", parts: [{ text: item.content }] }));
      const url = `${config.base}/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(config.key)}`;
      const data = await parseProviderResponse(await fetch(url, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ contents, generationConfig: { temperature: 0.7, maxOutputTokens: 4096 } }) }));
      reply = (data.candidates?.[0]?.content?.parts || []).map(part => part.text || "").join("");
    } else {
      const headers = { Authorization: `Bearer ${config.key}`, "Content-Type": "application/json" };
      if (name === "openrouter") { headers["HTTP-Referer"] = process.env.SITE_URL || "https://shashwat0213.github.io/Ai2/"; headers["X-Title"] = "NEXUS AI"; }
      const data = await parseProviderResponse(await fetch(`${config.base}/chat/completions`, { method: "POST", headers, body: JSON.stringify({ model, messages, temperature: 0.7, max_tokens: 4096 }) }));
      const content = data.choices?.[0]?.message?.content || "";
      reply = Array.isArray(content) ? content.map(part => part.text || "").join("") : content;
    }
    if (!reply) throw new Error("Model returned an empty response.");
    res.json({ reply });
  } catch (error) { res.status(400).json({ error: error.message || "Request failed." }); }
});
app.get("/", (_req, res) => res.json({ app: "NEXUS AI API", status: "running", firebaseAdmin: firebaseReady, endpoints: ["/api/health", "/api/models/:provider", "/api/chat"] }));
app.use((error, _req, res, _next) => res.status(error.message?.includes("CORS") ? 403 : 500).json({ error: error.message || "Internal server error" }));
app.listen(PORT, "0.0.0.0", () => console.log(`NEXUS AI backend listening on ${PORT}; Firebase Admin: ${firebaseReady}`));
