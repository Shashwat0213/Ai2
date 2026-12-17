
"use strict";

/* ==========================================
   NEXUS AI — MULTI MODEL WORKSPACE
   Backend: Render
========================================== */

// ACTUAL RENDER BACKEND URL
const API_BASE = "https://nexus-ai-c4e2.onrender.com";

// DOM HELPER
const $ = id => document.getElementById(id);

// APPLICATION STATE
let messages = [];
let busy = false;
let requestController = null;

// ==========================================
// NOTIFICATIONS
// ==========================================

function toast(message) {
  const element = $("toast");

  if (!element) return;

  element.textContent = message;
  element.style.display = "block";

  clearTimeout(toast.timer);

  toast.timer = setTimeout(() => {
    element.style.display = "none";
  }, 4500);
}

// ==========================================
// HTML SECURITY
// ==========================================

function esc(value) {
  return String(value).replace(/[&<>"']/g, char => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;"
  })[char]);
}

// ==========================================
// MESSAGE FORMATTING
// ==========================================

function format(value) {
  let text = esc(value);

  text = text.replace(
    /```([\s\S]*?)```/g,
    (_, code) => `<pre><code>${code.trim()}</code></pre>`
  );

  text = text.replace(
    /`([^`]+)`/g,
    "<code>$1</code>"
  );

  text = text.replace(
    /\*\*(.*?)\*\*/g,
    "<strong>$1</strong>"
  );

  return text.replace(/\n/g, "<br>");
}

// ==========================================
// CHAT UI
// ==========================================

function add(role, text, meta = "") {
  $("welcome").hidden = true;

  const row = document.createElement("div");
  row.className = "message " + role;

  const avatar = document.createElement("div");
  avatar.className = "avatar";
  avatar.textContent = role === "user" ? "Y" : "✦";

  const bubble = document.createElement("div");
  bubble.className = "bubble";

  bubble.innerHTML = format(text);

  if (meta) {
    const info = document.createElement("div");
    info.className = "meta";
    info.textContent = meta;
    bubble.append(info);
  }

  row.append(avatar, bubble);
  $("chat").append(row);

  window.scrollTo({
    top: document.body.scrollHeight,
    behavior: "smooth"
  });

  return row;
}

// ==========================================
// BACKEND API
// ==========================================

async function api(path, options = {}) {
  const response = await fetch(API_BASE + path, {
    ...options,
    headers: {
      ...options.headers
    }
  });

  const data = await response.json().catch(() => ({}));

  if (!response.ok) {
    throw new Error(
      data.error || `Backend error: ${response.status}`
    );
  }

  return data;
}

// ==========================================
// BACKEND HEALTH
// ==========================================

async function checkBackend() {
  const status = $("status");

  status.textContent = "Connecting to NEXUS AI...";

  try {
    await api("/api/health");

    status.textContent = "● Backend online";
    status.dataset.state = "online";

    return true;

  } catch (error) {
    status.textContent = "● Backend offline";
    status.dataset.state = "offline";

    toast(error.message);

    return false;
  }
}

// ==========================================
// AI PROVIDER MODELS
// ==========================================

async function models() {
  const provider = $("provider").value;
  const select = $("model");

  select.innerHTML = '<option value="">Loading models...</option>';

  select.disabled = true;

  try {
    const data = await api(
      "/api/models/" + encodeURIComponent(provider)
    );

    const available = Array.isArray(data.models)
      ? data.models
      : [];

    if (!available.length) {
      throw new Error("No models available for " + provider);
    }

    select.innerHTML = "";

    available
      .sort((a, b) => a.id.localeCompare(b.id))
      .forEach(model => {
        const option = document.createElement("option");

        option.value = model.id;
        option.textContent = model.name || model.id;

        select.append(option);
      });

    select.disabled = false;

    $("status").textContent = "● " + provider + " connected";

  } catch (error) {
    select.innerHTML =
      '<option value="">Models unavailable</option>';

    select.disabled = true;

    $("status").textContent = "● Model connection failed";

    toast(error.message);
  }
}

// ==========================================
// SEND MESSAGE
// ==========================================

async function send(event) {
  event.preventDefault();

  if (busy) return;

  const input = $("prompt");
  const text = input.value.trim();

  if (!text) return;

  if (!$("model").value) {
    toast("Please select an available AI model.");
    return;
  }

  busy = true;

  $("send").disabled = true;

  input.value = "";

  add("user", text);

  messages.push({
    role: "user",
    content: text
  });

  const waiting = add(
    "assistant",
    "NEXUS AI is thinking..."
  );

  requestController = new AbortController();

  try {
    const data = await api("/api/chat", {
      method: "POST",

      headers: {
        "Content-Type": "application/json"
      },

      signal: requestController.signal,

      body: JSON.stringify({
        provider: $("provider").value,
        model: $("model").value,
        messages
      })
    });

    if (!data.reply) {
      throw new Error("Empty response received from AI.");
    }

    waiting.remove();

    add(
      "assistant",
      data.reply,
      $("provider").value + " · " + $("model").value
    );

    messages.push({
      role: "assistant",
      content: data.reply
    });

  } catch (error) {
    waiting.remove();

    if (error.name === "AbortError") {
      add("assistant", "Request cancelled.");
    } else {
      add(
        "assistant",
        "Request failed: " + error.message
      );

      messages.pop();

      toast(error.message);
    }

  } finally {
    busy = false;

    $("send").disabled = false;

    requestController = null;

    input.focus();
  }
}

// ==========================================
// NEW CHAT / CLEAR CHAT
// ==========================================

function clearChat() {
  if (busy && requestController) {
    requestController.abort();
  }

  messages = [];
  busy = false;

  $("chat").replaceChildren();

  $("welcome").hidden = false;

  $("send").disabled = false;

  $("prompt").value = "";
}

// ==========================================
// PROVIDER SWITCHING
// ==========================================

$("provider").addEventListener("change", async () => {
  await models();
});

// ==========================================
// CHAT FORM
// ==========================================

$("composer").addEventListener("submit", send);

// ENTER TO SEND
$("prompt").addEventListener("keydown", event => {
  if (event.key === "Enter" && !event.shiftKey) {
    event.preventDefault();
    $("composer").requestSubmit();
  }
});

// ==========================================
// BUTTON EVENTS
// ==========================================

$("clear").addEventListener("click", clearChat);

$("newChat").addEventListener("click", clearChat);

// ==========================================
// SUGGESTED PROMPTS
// ==========================================

document.querySelectorAll("[data-prompt]").forEach(button => {
  button.addEventListener("click", () => {
    $("prompt").value = button.dataset.prompt;
    $("prompt").focus();
  });
});

// ==========================================
// SERVICE WORKER / PWA
// ==========================================

if ("serviceWorker" in navigator) {
  window.addEventListener("load", async () => {
    try {
      await navigator.serviceWorker.register("./sw.js");

      console.log("NEXUS AI PWA service worker registered.");

    } catch (error) {
      console.error("PWA registration failed:", error);
    }
  });
}

// ==========================================
// APPLICATION INITIALIZATION
// ==========================================

async function initialize() {
  $("status").textContent = "Initializing NEXUS AI...";

  await checkBackend();

  await models();

  console.log("NEXUS AI initialized.");
}

// START APPLICATION
initialize();
