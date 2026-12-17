import express from "express";
import cors from "cors";
import helmet from "helmet";
import rateLimit from "express-rate-limit";
import dotenv from "dotenv";

dotenv.config();

const app = express();
const PORT = process.env.PORT || 3000;
const allowedOrigins = (process.env.FRONTEND_ORIGIN || "")
  .split(",").map(v => v.trim()).filter(Boolean);

app.use(helmet({ crossOriginResourcePolicy: { policy: "cross-origin" } }));
app.use(cors({
  origin(origin, callback) {
    if (!origin || allowedOrigins.length === 0 || allowedOrigins.includes(origin)) {
      return callback(null, true);
    }
    return callback(new Error("Origin not allowed"));
  }
}));
app.use(express.json({ limit: "1mb" }));

const limiter = rateLimit({
  windowMs: 60 * 1000,
  limit: 20,
  standardHeaders: "draft-7",
  legacyHeaders: false,
  message: { error: "Too many requests. Please wait a minute and try again." }
});
app.use("/api/", limiter);

const PROVIDERS = {
  groq: {
    key: () => process.env.GROQ_API_KEY,
    base: "https://api.groq.com/openai/v1"
  },
  openrouter: {
    key: () => process.env.OPENROUTER_API_KEY,
    base: "https://openrouter.ai/api/v1"
  },
  gemini: {
    key: () => process.env.GEMINI_API_KEY,
    base: "https://generativelanguage.googleapis.com/v1beta"
  }
};

function providerConfig(provider) {
  const config = PROVIDERS[provider];
  if (!config) throw new Error("Unsupported provider.");
  const key = config.key();
  if (!key) throw new Error(`${provider} API key is not configured on the server.`);
  return { ...config, secret: key };
}

async function readJson(response) {
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(data?.error?.message || data?.message || `Provider returned HTTP ${response.status}`);
  }
  return data;
}

app.get("/api/health", (_req, res) => {
  res.json({
    status: "ok",
    app: "NEXUS AI",
    providers: {
      groq: Boolean(process.env.GROQ_API_KEY),
      openrouter: Boolean(process.env.OPENROUTER_API_KEY),
      gemini: Boolean(process.env.GEMINI_API_KEY)
    }
  });
});

app.get("/api/models/:provider", async (req, res) => {
  try {
    const provider = req.params.provider.toLowerCase();
    const cfg = providerConfig(provider);
    let url, headers = {};
    if (provider === "gemini") {
      url = `${cfg.base}/models?key=${encodeURIComponent(cfg.secret)}`;
    } else {
      url = `${cfg.base}/models`;
      headers.Authorization = `Bearer ${cfg.secret}`;
    }
    const data = await readJson(await fetch(url, { headers }));
    let models = (data.data || data.models || []).map(m => ({
      id: m.id || (m.name || "").replace(/^models\//, ""),
      name: m.name || m.id || ""
    })).filter(m => m.id);
    if (provider === "gemini") {
      models = models.filter(m => {
        const raw = (data.models || []).find(x => (x.name || "").endsWith(m.id));
        return raw?.supportedGenerationMethods?.includes("generateContent");
      });
    }
    res.json({ models });
  } catch (error) {
    res.status(400).json({ error: error.message });
  }
});

app.post("/api/chat", async (req, res) => {
  try {
    const provider = String(req.body.provider || "").toLowerCase();
    const model = String(req.body.model || "");
    const messages = req.body.messages;

    if (!model || model.length > 180) {
      return res.status(400).json({ error: "Choose a valid model." });
    }
    if (!Array.isArray(messages) || messages.length === 0 || messages.length > 40) {
      return res.status(400).json({ error: "Conversation must contain 1–40 messages." });
    }
    const cleanMessages = messages.map(m => ({
      role: m.role === "assistant" ? "assistant" : "user",
      content: String(m.content || "").slice(0, 12000)
    }));
    if (cleanMessages.some(m => !m.content.trim())) {
      return res.status(400).json({ error: "Empty messages are not allowed." });
    }

    const cfg = providerConfig(provider);
    let reply = "";

    if (provider === "gemini") {
      const contents = cleanMessages.map(m => ({
        role: m.role === "assistant" ? "model" : "user",
        parts: [{ text: m.content }]
      }));
      const url = `${cfg.base}/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(cfg.secret)}`;
      const data = await readJson(await fetch(url, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents,
          generationConfig: { temperature: 0.7, maxOutputTokens: 4096 }
        })
      }));
      reply = (data.candidates?.[0]?.content?.parts || [])
        .map(p => p.text || "").join("");
    } else {
      const url = `${cfg.base}/chat/completions`;
      const headers = {
        Authorization: `Bearer ${cfg.secret}`,
        "Content-Type": "application/json"
      };
      if (provider === "openrouter") {
        headers["HTTP-Referer"] = process.env.SITE_URL || "https://example.com";
        headers["X-Title"] = "NEXUS AI";
      }
      const data = await readJson(await fetch(url, {
        method: "POST",
        headers,
        body: JSON.stringify({
          model,
          messages: cleanMessages,
          temperature: 0.7,
          max_tokens: 4096
        })
      }));
      reply = data.choices?.[0]?.message?.content || "";
      if (Array.isArray(reply)) {
        reply = reply.map(part => part.text || "").join("");
      }
    }

    if (!reply) throw new Error("The model returned an empty response.");
    res.json({ reply });
  } catch (error) {
    res.status(400).json({ error: error.message || "Request failed." });
  }
});

app.use(express.static("public"));
app.get("*", (_req, res) => res.sendFile(process.cwd() + "/public/index.html"));

app.listen(PORT, () => {
  console.log(`NEXUS AI backend listening on ${PORT}`);
});
