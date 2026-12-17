
import express from "express";
import cors from "cors";
import helmet from "helmet";
import rateLimit from "express-rate-limit";
import dotenv from "dotenv";

dotenv.config();

const app = express();
const PORT = process.env.PORT || 10000;

// FRONTEND CONFIGURATION
const allowedOrigins = (process.env.FRONTEND_ORIGIN || "")
  .split(",")
  .map(x => x.trim())
  .filter(Boolean);

app.disable("x-powered-by");

app.use(
  helmet({
    crossOriginResourcePolicy: {
      policy: "cross-origin"
    }
  })
);

app.use(
  cors({
    origin(origin, cb) {
      if (!origin || allowedOrigins.includes(origin)) {
        return cb(null, true);
      }

      return cb(new Error("Origin not allowed by CORS"));
    }
  })
);

app.use(express.json({ limit: "1mb" }));

// API RATE LIMIT
app.use(
  "/api/",
  rateLimit({
    windowMs: 60000,
    limit: 20,
    standardHeaders: "draft-7",
    legacyHeaders: false,
    message: {
      error: "Too many requests. Try again in a minute."
    }
  })
);

// AI PROVIDERS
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

// PROVIDER CONFIG
function configFor(provider) {
  const config = PROVIDERS[provider];

  if (!config) {
    throw Error("Unsupported provider");
  }

  const key = config.key();

  if (!key) {
    throw Error(
      provider + " API key is not configured in Render Environment Variables"
    );
  }

  return {
    ...config,
    key
  };
}

// API RESPONSE HANDLER
async function result(response) {
  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    throw Error(
      data?.error?.message ||
      data?.message ||
      `Provider HTTP ${response.status}`
    );
  }

  return data;
}

// HEALTH CHECK
app.get("/api/health", (_req, res) => {
  res.json({
    status: "ok",
    app: "NEXUS AI API",
    providers: {
      groq: !!process.env.GROQ_API_KEY,
      openrouter: !!process.env.OPENROUTER_API_KEY,
      gemini: !!process.env.GEMINI_API_KEY
    }
  });
});

// FETCH AVAILABLE MODELS
app.get("/api/models/:provider", async (req, res) => {
  try {
    const provider = req.params.provider.toLowerCase();
    const config = configFor(provider);

    let url;
    const headers = {};

    if (provider === "gemini") {
      url =
        config.base +
        "/models?key=" +
        encodeURIComponent(config.key);
    } else {
      url = config.base + "/models";
      headers.Authorization = "Bearer " + config.key;
    }

    const data = await result(
      await fetch(url, { headers })
    );

    let models;

    if (provider === "gemini") {
      models = (data.models || [])
        .filter(model =>
          (model.supportedGenerationMethods || [])
            .includes("generateContent")
        )
        .map(model => ({
          id: (model.name || "").replace(/^models\//, ""),
          name: model.displayName || model.name
        }));
    } else {
      models = (data.data || [])
        .filter(model => model.id)
        .map(model => ({
          id: model.id,
          name: model.name || model.id
        }));
    }

    res.json({ models });

  } catch (error) {
    res.status(400).json({
      error: error.message
    });
  }
});

// AI CHAT API
app.post("/api/chat", async (req, res) => {
  try {
    const provider = String(
      req.body?.provider || ""
    ).toLowerCase();

    const model = String(
      req.body?.model || ""
    );

    const msgs = req.body?.messages;

    if (!model || model.length > 180) {
      return res.status(400).json({
        error: "Choose a valid model"
      });
    }

    if (
      !Array.isArray(msgs) ||
      !msgs.length ||
      msgs.length > 40
    ) {
      return res.status(400).json({
        error: "Conversation must contain 1–40 messages"
      });
    }

    const messages = msgs.map(message => ({
      role:
        message.role === "assistant"
          ? "assistant"
          : "user",

      content: String(
        message.content || ""
      ).slice(0, 12000)
    }));

    if (messages.some(message => !message.content.trim())) {
      return res.status(400).json({
        error: "Empty messages are not allowed"
      });
    }

    const config = configFor(provider);

    let reply = "";

    // GEMINI API
    if (provider === "gemini") {
      const contents = messages.map(message => ({
        role:
          message.role === "assistant"
            ? "model"
            : "user",

        parts: [
          {
            text: message.content
          }
        ]
      }));

      const url =
        `${config.base}/models/${encodeURIComponent(model)}` +
        `:generateContent?key=${encodeURIComponent(config.key)}`;

      const data = await result(
        await fetch(url, {
          method: "POST",

          headers: {
            "Content-Type": "application/json"
          },

          body: JSON.stringify({
            contents,

            generationConfig: {
              temperature: 0.7,
              maxOutputTokens: 4096
            }
          })
        })
      );

      reply = (
        data.candidates?.[0]?.content?.parts || []
      )
        .map(part => part.text || "")
        .join("");

    } else {
      // GROQ / OPENROUTER API

      const headers = {
        Authorization: "Bearer " + config.key,
        "Content-Type": "application/json"
      };

      if (provider === "openrouter") {
        headers["HTTP-Referer"] =
          process.env.SITE_URL || "https://example.com";

        headers["X-Title"] = "NEXUS AI";
      }

      const data = await result(
        await fetch(
          config.base + "/chat/completions",
          {
            method: "POST",
            headers,

            body: JSON.stringify({
              model,
              messages,
              temperature: 0.7,
              max_tokens: 4096
            })
          }
        )
      );

      const content =
        data.choices?.[0]?.message?.content || "";

      reply = Array.isArray(content)
        ? content.map(part => part.text || "").join("")
        : content;
    }

    if (!reply) {
      throw Error("Model returned an empty response");
    }

    res.json({ reply });

  } catch (error) {
    console.error("NEXUS AI ERROR:", error);

    res.status(400).json({
      error: error.message || "Request failed"
    });
  }
});

// ROOT STATUS
app.get("/", (_req, res) => {
  res.json({
    app: "NEXUS AI API",
    status: "running",

    endpoints: [
      "/api/health",
      "/api/models/:provider",
      "/api/chat"
    ]
  });
});

// GLOBAL ERROR HANDLER
app.use((err, _req, res, _next) => {
  res
    .status(err.message?.includes("CORS") ? 403 : 500)
    .json({
      error: err.message || "Internal server error"
    });
});

// START SERVER
app.listen(PORT, "0.0.0.0", () => {
  console.log(
    "NEXUS AI backend listening on " + PORT
  );
});
