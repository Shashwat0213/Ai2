import { initializeApp } from "https://www.gstatic.com/firebasejs/10.14.1/firebase-app.js";
import {
  getAuth, onAuthStateChanged, createUserWithEmailAndPassword, signInWithEmailAndPassword,
  GoogleAuthProvider, signInWithPopup, sendPasswordResetEmail, updateProfile, signOut
} from "https://www.gstatic.com/firebasejs/10.14.1/firebase-auth.js";
import {
  getFirestore, collection, doc, setDoc, getDocs, getDoc, deleteDoc,
  query, orderBy, limit, serverTimestamp
} from "https://www.gstatic.com/firebasejs/10.14.1/firebase-firestore.js";

const firebaseConfig = {
  apiKey: "AIzaSyC9L-G7qBfr6IXsfdT5L8IVCOvZMIA4x4w",
  authDomain: "workflow-709b0.firebaseapp.com",
  projectId: "workflow-709b0",
  storageBucket: "workflow-709b0.firebasestorage.app",
  messagingSenderId: "95805617611",
  appId: "1:95805617611:web:094d75cf6fff174a98f24e",
  measurementId: "G-SXCM6KQLWM"
};

const API_BASE = "https://nexus-ai-c4e2.onrender.com";
const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app);
const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: "select_account" });

const $ = id => document.getElementById(id);

// App state
let currentUser = null;
let messages = []; // [{role, content, meta?, generatedImageUrl?, imagePrompt?, exportedFiles?}]
let currentChatId = null;
let currentChatSaved = false;
let busy = false;
let activeAbort = null;
let authMode = "signin";
let currentPage = "chat";
let pendingFiles = [];
let providerModels = { groq: [], gemini: [], openrouter: [] };
let allModels = [];
let historyCache = [];
let lastGoogleStatus = null;
let lastMcpServers = [];
let activePluginCat = "all";

// Voice state
let recognition = null;
let wakeRecognition = null;
let activeDictationAutoSend = true;
let draftBeforeDictation = "";
let voiceOutputEnabled = false;
let wakeErrors = 0;

// Preferences
const PREF_KEY = "nexus.preferences.v1";
function getPrefs() {
  try { return JSON.parse(localStorage.getItem(PREF_KEY) || "{}"); }
  catch { return {}; }
}
function savePrefs(patch) {
  localStorage.setItem(PREF_KEY, JSON.stringify({ ...getPrefs(), ...patch }));
}

// ============================================================
// Plugin Marketplace Catalog (matches Android PluginCatalog.kt)
// ============================================================
const PLUGIN_CATALOG = [
  { id: "gmail", name: "Gmail", badge: "M", tagline: "Search, read & summarize your inbox", category: "google", type: "google", tag: "1-Tap OAuth", bg: "linear-gradient(135deg,#ea4335,#ff7a66)", serviceKey: "gmail" },
  { id: "calendar", name: "Google Calendar", badge: "31", tagline: "View upcoming meetings & schedule", category: "google", type: "google", tag: "1-Tap OAuth", bg: "linear-gradient(135deg,#2b7bff,#60a5fa)", serviceKey: "calendar" },
  { id: "drive", name: "Google Drive", badge: "▲", tagline: "Find files & preview Docs or notes", category: "google", type: "google", tag: "1-Tap OAuth", bg: "linear-gradient(135deg,#10b981,#34d399)", serviceKey: "drive" },
  { id: "web_actions", name: "Web Actions", badge: "⚡", tagline: "Open YouTube, play music, live date/time & search", category: "work", type: "builtin", tag: "Built-in", bg: "linear-gradient(135deg,#0891b2,#38e1f2)" },
  { id: "zapier", name: "Zapier MCP", badge: "Z", tagline: "Connect 8,000+ apps with one MCP token", category: "work", type: "mcp", tag: "Popular", bg: "linear-gradient(135deg,#ff4f00,#ff8547)", url: "https://mcp.zapier.com/api/v1/connect", tokenLabel: "Zapier connection token", tokenHint: "Paste your Zapier MCP token", docs: "https://mcp.zapier.com/", steps: "Sign in to mcp.zapier.com, enable the apps you want (Instagram, YouTube, Slack, Sheets, etc.), then copy your Connection Token and paste it below." },
  { id: "youtube", name: "YouTube", badge: "▶", tagline: "Search videos, manage channel via MCP", category: "social", type: "mcp", tag: "Zapier / MCP", bg: "linear-gradient(135deg,#ff0033,#ff5e7e)", url: "https://mcp.zapier.com/api/v1/connect", tokenLabel: "Zapier / MCP bearer token", tokenHint: "Paste your MCP token", docs: "https://mcp.zapier.com/", steps: "Enable YouTube actions inside Zapier MCP (or any HTTPS YouTube MCP server) and paste its token below." },
  { id: "instagram", name: "Instagram", badge: "IG", tagline: "Posts, insights & DMs via MCP bridge", category: "social", type: "mcp", tag: "Zapier / MCP", bg: "linear-gradient(135deg,#e1306c,#f77737)", url: "https://mcp.zapier.com/api/v1/connect", tokenLabel: "Zapier / MCP bearer token", tokenHint: "Paste your MCP token", docs: "https://mcp.zapier.com/", steps: "Enable Instagram inside Zapier MCP (or your own HTTPS MCP server) and paste the token below." },
  { id: "spotify", name: "Spotify", badge: "♪", tagline: "Playlists & playback via MCP bridge", category: "social", type: "mcp", tag: "Zapier / MCP", bg: "linear-gradient(135deg,#1db954,#4ce080)", url: "https://mcp.zapier.com/api/v1/connect", tokenLabel: "Zapier / MCP bearer token", tokenHint: "Paste your MCP token", docs: "https://mcp.zapier.com/", steps: "Enable Spotify inside Zapier MCP (or a custom HTTPS Spotify MCP endpoint) and paste the bearer token below." },
  { id: "notion", name: "Notion", badge: "N", tagline: "Search pages, notes & databases", category: "work", type: "mcp", tag: "Official MCP", bg: "linear-gradient(135deg,#374151,#6b7280)", url: "https://mcp.notion.com/mcp", tokenLabel: "Notion bearer / MCP token", tokenHint: "Paste your token", docs: "https://developers.notion.com/guides/mcp/get-started-with-mcp", steps: "Uses Notion's official Streamable HTTP endpoint. If your workspace requires browser OAuth instead of a Bearer token, connect Notion via Zapier MCP." },
  { id: "slack", name: "Slack", badge: "#", tagline: "Read channels & summaries via MCP", category: "work", type: "mcp", tag: "Zapier / MCP", bg: "linear-gradient(135deg,#611f69,#9c42a6)", url: "https://mcp.zapier.com/api/v1/connect", tokenLabel: "Zapier / MCP bearer token", tokenHint: "Paste your MCP token", docs: "https://mcp.zapier.com/", steps: "Connect Slack inside Zapier MCP (or enter your team's HTTPS Slack MCP server URL) and paste the bearer token below." },
  { id: "github", name: "GitHub", badge: "GH", tagline: "Repos, issues, PRs & Actions (read-only)", category: "dev", type: "mcp", tag: "Official MCP", bg: "linear-gradient(135deg,#24292f,#57606a)", url: "https://api.githubcopilot.com/mcp/readonly", tokenLabel: "GitHub Personal Access Token", tokenHint: "ghp_… or github_pat_…", docs: "https://github.com/settings/tokens", steps: "Create a read-only fine-grained GitHub Personal Access Token (PAT) and paste it below. Uses GitHub's official read-only remote MCP endpoint." },
  { id: "linear", name: "Linear", badge: "L", tagline: "Issues, cycles & projects (read-only)", category: "dev", type: "mcp", tag: "Official MCP", bg: "linear-gradient(135deg,#5e6ad2,#8b95f6)", url: "https://mcp.linear.app/mcp/readonly", tokenLabel: "Linear API key (Read permission)", tokenHint: "lin_api_…", docs: "https://linear.app/settings/api", steps: "Create a Linear API key with Read permission and paste it below. Connects directly to Linear's official read-only MCP endpoint." },
  { id: "context7", name: "Context7 Docs", badge: "C7", tagline: "Live up-to-date library documentation", category: "dev", type: "mcp", tag: "Official MCP", bg: "linear-gradient(135deg,#059669,#34d399)", url: "https://mcp.context7.com/mcp", tokenLabel: "Context7 API key (optional)", tokenHint: "Optional for higher limits", docs: "https://context7.com/", steps: "Connects straight to Context7's hosted Streamable HTTP MCP server for live docs lookup while coding. API key is optional." },
  { id: "custom_mcp", name: "Custom HTTPS MCP", badge: "＋", tagline: "Connect any Streamable HTTP MCP server", category: "dev", type: "mcp", tag: "Custom", bg: "linear-gradient(135deg,#4f46e5,#06b6d4)", url: "", tokenLabel: "Bearer token (optional)", tokenHint: "Optional secret", docs: "https://modelcontextprotocol.io/", steps: "Connect any public HTTPS Streamable HTTP MCP server. Private/local addresses are blocked for security." }
];

// ============================================================
// Smart Auto Cross-Provider Free-Only Routing (mirrors LanguageHelper.kt)
// ============================================================
const BLOCKED_MODEL_RE = /(gemini-2\.5-flash-lite|gemini-1\.5|gemini-1\.0|gemini-pro-vision|embed|tts|whisper|guard|imagen|veo|aqa|learnlm|robotics|computer-use|audio)/i;
const LIVE_WEB_CUE_RE = /(\b(latest|recent|newest|today|yesterday|tonight|tomorrow|currently|current|now|breaking|live|update|updates|news|trending|viral|aaj|kal|abhi|naya|nayi|naye|taza|taaza|score|match|ipl|cricket|football|price|rate|stock|bitcoin|btc|eth|ethereum|solana|crypto|weather|mausam|youtube|video|channel|release|released|launch|launched|trailer|episode|season|winner|result|election|ceo|president|prime\s+minister|2025|2026|2027|who\s+is|who\s+won|what\s+happened)\b|(लेटेस्ट|ताजा|ताज़ा|नया|नई|नए|आज|अभी|वीडियो|यूट्यूब|युटुब|खबर|खबरें|न्यूज़|न्यूज|अपडेट|मौसम|प्राइस|भाव|कीमत|स्कोर|मैच|रिलीज़|रिलीज|लॉन्च|ट्रेंडिंग|वायरल))/i;
const CODING_RE = /\b(code|coding|program|debug|bug|error|exception|stacktrace|crash|javascript|typescript|python|html|css|kotlin|java|swift|flutter|react|node|sql|database|api|json|regex|git|script|function|class|build|compile)\b/i;
const REASONING_RE = /\b(reason|reasoning|think|math|maths|ganit|hisab|calculate|equation|prove|proof|logic|logical|complex|compare|fark|difference|analyze|analyse|analysis|strategy|architecture|step by step|deep dive|algorithm)\b/i;
const WRITING_RE = /\b(email|mail|letter|draft|essay|story|poem|caption|resume|cv|cover letter|bio|speech|summary|summarize|summarise|translate|anuvad|rewrite|improve grammar|polish|post|tweet|linkedin)\b/i;
const FAST_RE = /^(hi|hii+|hello|hey|namaste|good morning|good night|good evening|kya haal|kaise ho|thanks|thank you|shukriya|ok|okay|bye|haan|yes|no|nahi)[!.? ]*$/i;

const TASK_PATTERNS = {
  VISION: [/gemini-3.*flash/i, /gemini-2\.5-flash$/i, /gemini-2\.5-flash/i, /gemini-2\.0-flash$/i, /llama-4.*scout|llama-4.*maverick|llama-4/i, /qwen.*vl.*:free|pixtral.*:free|gemma-3.*:free|vision.*:free/i, /qwen.*vl|pixtral|vision|molmo|internvl/i],
  SEARCH: [/llama-3\.3-70b-versatile/i, /llama-3\.1-8b-instant/i, /gemini-3\.5-flash-lite/i, /gemini-3.*flash/i, /gemini-2\.5-flash$/i, /gemini-2\.5-flash/i, /llama-3\.3.*:free|qwen.*:free|mistral.*:free|gemini.*:free|:free/i],
  CODING: [/qwen.*coder.*:free|deepseek.*coder.*:free|codestral.*:free/i, /llama-3\.3-70b-versatile|llama-3\.3-70b/i, /qwen.*coder|codestral|deepseek-coder/i, /gemini-3.*flash|gemini-2\.5-flash$/i, /deepseek.*:free|qwen.*3.*:free|gpt-oss|:free/i],
  REASONING: [/deepseek-r1.*:free|qwq.*:free|thinking.*:free/i, /deepseek-r1|qwq|thinking/i, /gemini-2\.5-pro|gemini-3.*pro|gemini-3.*flash|gemini-2\.5-flash$/i, /llama-3\.3-70b-versatile|qwen.*3|deepseek/i],
  DOCUMENT: [/gemini-3.*flash|gemini-2\.5-flash$/i, /gemini-2\.5-pro|gemini-2\.0-flash$/i, /llama-3\.3-70b-versatile|llama-3\.3-70b/i, /qwen.*:free|mistral.*:free|llama.*:free|:free/i],
  WRITING: [/llama-3\.3-70b-versatile|llama-3\.3-70b/i, /gemini-3\.5-flash-lite|gemini-3.*flash|gemini-2\.5-flash$/i, /llama-3\.1-8b-instant/i, /mistral.*:free|qwen.*:free|gemma.*:free|:free/i],
  FAST: [/llama-3\.1-8b-instant|8b.*instant/i, /gemini-3\.5-flash-lite|gemini-3.*flash-lite/i, /llama-3\.3-70b-versatile/i, /gemini-2\.5-flash$|gemini-2\.0-flash$/i, /gemma.*:free|llama.*:free|:free/i]
};
TASK_PATTERNS.GENERAL = TASK_PATTERNS.WRITING;

const TASK_PROVIDER_ORDER = {
  VISION: ["gemini", "openrouter", "groq"],
  DOCUMENT: ["gemini", "groq", "openrouter"],
  CODING: ["groq", "openrouter", "gemini"],
  REASONING: ["openrouter", "gemini", "groq"],
  SEARCH: ["groq", "gemini", "openrouter"],
  FAST: ["groq", "gemini", "openrouter"],
  WRITING: ["groq", "gemini", "openrouter"],
  GENERAL: ["groq", "gemini", "openrouter"]
};

const TASK_BADGE = {
  VISION: "Vision", DOCUMENT: "Docs", CODING: "Code", REASONING: "Reasoning",
  SEARCH: "Web Search", WRITING: "Writing", FAST: "Fast", GENERAL: "Smart"
};

function isStrictOpenRouterFree(id) {
  const s = (id || "").toLowerCase();
  return s.endsWith(":free") || s === "openrouter/free";
}
function modelIsVision(id) {
  return /(vision|llama-4|pixtral|gemini|qwen.*vl|molmo|internvl)/i.test(id || "");
}
function featuredModel(id) {
  return /(llama|gemma|qwen|deepseek|nemotron|mistral|gemini|gpt-oss)/i.test(id || "");
}
function detectTaskCategory(text, hasImage, hasDoc, wantsSearch) {
  const t = (text || "").trim();
  if (hasImage) return "VISION";
  if (hasDoc) return "DOCUMENT";
  if (wantsSearch || LIVE_WEB_CUE_RE.test(t)) return "SEARCH";
  if (CODING_RE.test(t)) return "CODING";
  if (REASONING_RE.test(t)) return "REASONING";
  if (WRITING_RE.test(t)) return "WRITING";
  if (t && (FAST_RE.test(t) || t.split(/\s+/).length <= 4)) return "FAST";
  return "GENERAL";
}
function smartFreePool(provider, list, visionOnly) {
  return (list || []).filter(m => {
    if (!m?.id || BLOCKED_MODEL_RE.test(m.id)) return false;
    if (provider === "openrouter" && !isStrictOpenRouterFree(m.id)) return false;
    if (visionOnly) {
      const ok = modelIsVision(m.id) || (provider === "gemini" && /gemini-(2|3).*flash|gemini-2\.5-pro/i.test(m.id));
      if (!ok) return false;
    }
    return true;
  });
}
function pickBestPattern(models, patterns) {
  for (const p of patterns) {
    const found = models.find(m => p.test(m.id));
    if (found) return found.id;
  }
  return null;
}
function buildCandidateQueue(text, hasImage, hasDoc, wantsSearch) {
  const category = detectTaskCategory(text, hasImage, hasDoc, wantsSearch);
  const patterns = TASK_PATTERNS[category] || TASK_PATTERNS.GENERAL;
  const order = TASK_PROVIDER_ORDER[category] || ["groq", "gemini", "openrouter"];
  const queue = [];
  const seen = new Set();
  const add = (provider, modelId) => {
    if (!modelId || BLOCKED_MODEL_RE.test(modelId)) return;
    const key = `${provider}::${modelId}`;
    if (seen.has(key)) return;
    seen.add(key);
    queue.push({ provider, modelId, category });
  };
  for (const prov of order) {
    const pool = smartFreePool(prov, providerModels[prov], hasImage);
    const best = pickBestPattern(pool, patterns);
    if (best) add(prov, best);
  }
  for (const prov of order) {
    const pool = smartFreePool(prov, providerModels[prov], hasImage);
    if (prov === "groq") {
      pool.filter(m => /llama-3\.3-70b-versatile|llama-3\.1-8b-instant/i.test(m.id)).forEach(m => add(prov, m.id));
      if (pool[0]) add(prov, pool[0].id);
    } else if (prov === "gemini") {
      pool.filter(m => /gemini-3\.5-flash-lite/i.test(m.id) && !hasImage).forEach(m => add(prov, m.id));
      pool.filter(m => /^gemini-2\.5-flash$/i.test(m.id)).forEach(m => add(prov, m.id));
      pool.filter(m => /gemini-3.*flash/i.test(m.id)).forEach(m => add(prov, m.id));
      pool.filter(m => /^gemini-2\.0-flash$/i.test(m.id)).forEach(m => add(prov, m.id));
    } else if (prov === "openrouter") {
      pool.filter(m => featuredModel(m.id)).slice(0, 2).forEach(m => add(prov, m.id));
      if (pool[0]) add(prov, pool[0].id);
    }
  }
  return queue.slice(0, 8);
}

function currentDateString() {
  return new Date().toLocaleString("en-IN", {
    timeZone: "Asia/Kolkata", weekday: "long", day: "numeric", month: "long", year: "numeric", hour: "numeric", minute: "2-digit"
  }) + " IST";
}
function detectReplyLanguage(text) {
  if (!$("autoLanguage")?.checked) return "";
  if (/[\u0900-\u097F]/.test(text)) return "Reply in natural Hindi using Devanagari script.";
  if (/\b(haan|hai|hain|kya|kaise|ka|ki|ke|mera|meri|mujhe|aap|tum|kar|karo|chahiye|nahi|nahin|bhejo|dikhao|batao|wala|wali|samjhao|likho|banao)\b/i.test(text)) {
    return "Reply in natural Hinglish (Hindi mixed with English, written in Latin script).";
  }
  return "Reply in Indian English.";
}

// ============================================================
// PDF & Excel Export (matches Android DocumentExportHelper.kt)
// ============================================================
function detectExportRequest(prompt, hasPrevReply) {
  if (!hasPrevReply) return null;
  const t = (prompt || "").trim();
  if (!t || t.length > 140) return null;
  const wantPdf = /(\bpdf\b|पीडीएफ|पी\.?डी\.?एफ)/i.test(t);
  const wantExcel = /(\bexcel\b|\bcsv\b|\bxlsx?\b|spreadsheet|एक्सेल|एक्सल|शीट)/i.test(t);
  if (!wantPdf && !wantExcel) return null;
  const action = /(\b(make|create|convert|export|generate|save|download|banao|bana|banado|bna|do|chahiye|turn|nikal|nikalo)\b|बना|कर|पीडीएफ|एक्सेल|एक्सल)/i.test(t);
  const ref = /(\b(this|it|that|above|previous|last|list|slip|estimate|bill|table|isko|ise|isay|ye|yeh|iska|upar)\b|इसको|इसे|ये|यह|इसका|ऊपर)/i.test(t);
  if (!action && !ref) return null;
  return { wantPdf, wantExcel };
}

function fileStamp() {
  const d = new Date();
  const p = n => String(n).padStart(2, "0");
  return `${d.getFullYear()}${p(d.getMonth() + 1)}${p(d.getDate())}_${p(d.getHours())}${p(d.getMinutes())}${p(d.getSeconds())}`;
}

function exportExcelCsv(rawContent) {
  const lines = String(rawContent || "").replace(/\r\n/g, "\n").split("\n")
    .map(l => l.replace(/\*\*([^*]+)\*\*/g, "$1").replace(/`([^`]+)`/g, "$1").trim())
    .filter(l => l && !/^\|?[-: ]+(\|[-: ]+)*\|?$/.test(l));

  const rows = [];
  const hasMdTable = lines.filter(l => l.startsWith("|") && l.endsWith("|")).length >= 2;
  const hasKvPipe = lines.some(l => l.includes("|") && l.includes(":") && !l.startsWith("|"));

  if (hasMdTable) {
    for (const line of lines) {
      rows.push(line.startsWith("|") ? line.replace(/^\||\|$/g, "").split("|").map(c => c.trim()) : [line]);
    }
  } else if (hasKvPipe) {
    const headers = ["S.No", "Item"];
    const addH = h => { if (!headers.includes(h)) headers.push(h); };
    const items = [];
    const trailing = [];
    for (const line of lines) {
      if (line.includes("|")) {
        const parts = line.split("|").map(p => p.trim());
        const row = {};
        let rest = parts[0];
        const nm = rest.match(/^(\d+)[.)]\s*(.*)$/);
        if (nm) { row["S.No"] = nm[1]; rest = nm[2].trim(); }
        const ci = rest.indexOf(":");
        if (ci > 0) {
          row["Item"] = rest.slice(0, ci).trim();
          const kv = rest.slice(ci + 1).trim();
          const si = kv.indexOf(":");
          if (si > 0) { const k = kv.slice(0, si).trim(); addH(k); row[k] = kv.slice(si + 1).trim(); }
          else if (kv) { addH("Detail"); row["Detail"] = kv; }
        } else row["Item"] = rest;
        for (const p of parts.slice(1)) {
          const idx = p.indexOf(":");
          if (idx > 0) { const k = p.slice(0, idx).trim(); addH(k); row[k] = p.slice(idx + 1).trim(); }
          else if (p) { const k = `Col ${Object.keys(row).length + 1}`; addH(k); row[k] = p; }
        }
        items.push(row);
      } else if (line.includes(":")) {
        const ci = line.indexOf(":");
        trailing.push([line.slice(0, ci).trim(), line.slice(ci + 1).trim()]);
      }
    }
    if (items.length) {
      rows.push(headers);
      items.forEach(item => rows.push(headers.map(h => item[h] || "")));
      if (trailing.length) { rows.push([]); trailing.forEach(r => rows.push(r)); }
    } else lines.forEach(l => rows.push([l]));
  } else {
    for (const line of lines) {
      const clean = line.replace(/^#{1,6}\s*/, "");
      const ci = clean.indexOf(":");
      if (ci >= 2 && ci <= 40 && clean.slice(ci + 1).trim()) rows.push([clean.slice(0, ci).trim(), clean.slice(ci + 1).trim()]);
      else rows.push([clean]);
    }
  }

  const esc = v => { const s = String(v ?? "").replace(/"/g, '""'); return /[",\n]/.test(s) ? `"${s}"` : s; };
  const csv = "\uFEFF" + rows.map(r => r.map(esc).join(",")).join("\r\n");
  const filename = `NEXUS_${fileStamp()}.csv`;
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url; a.download = filename; a.click();
  setTimeout(() => URL.revokeObjectURL(url), 10000);
  toast(`Excel (CSV) downloaded: ${filename}`);
  return { name: filename, label: "Excel" };
}

function exportPdf(rawContent, title = "NEXUS AI Document") {
  const filename = `NEXUS_${fileStamp()}.pdf`;
  const bodyHtml = renderMarkdown(rawContent);
  const dateStr = currentDateString();
  const docHtml = `<!doctype html><html><head><meta charset="utf-8"><title>${escapeHtml(title)}</title>
  <style>
    body{font-family:system-ui,-apple-system,"Noto Sans Devanagari",sans-serif;color:#141c2a;margin:0;padding:0;background:#fff;line-height:1.6}
    .hdr{background:#0a162e;color:#fff;padding:20px 28px;border-bottom:3px solid #06b6d4}
    .hdr h1{margin:0;font-size:19px} .hdr small{color:#bae6fd;font-size:11px}
    .wrap{padding:24px 28px;font-size:13px}
    table{width:100%;border-collapse:collapse;margin:12px 0}
    th,td{border:1px solid #cbd5e1;padding:7px 10px;text-align:left}
    th{background:#f1f5f9}
    pre{background:#f8fafc;border:1px solid #e2e8f0;padding:10px;border-radius:8px;overflow:auto;font-size:11.5px}
    .ftr{margin-top:28px;padding-top:10px;border-top:1px solid #e2e8f0;color:#64748b;font-size:10px}
    @media print { .no-print{display:none} }
  </style></head><body>
  <div class="hdr"><h1>${escapeHtml(title)}</h1><small>Generated by NEXUS AI · ${escapeHtml(dateStr)}</small></div>
  <div class="wrap">${bodyHtml}<div class="ftr">NEXUS AI Export · ${escapeHtml(filename)}</div></div>
  <script>window.onload=()=>setTimeout(()=>window.print(),300);<\/script>
  </body></html>`;

  const w = window.open("", "_blank");
  if (w) {
    w.document.open(); w.document.write(docHtml); w.document.close();
    toast("Print dialog opened — choose 'Save as PDF'!");
  } else {
    const blob = new Blob([docHtml], { type: "text/html;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url; a.download = filename.replace(/\.pdf$/, ".html"); a.click();
    setTimeout(() => URL.revokeObjectURL(url), 10000);
    toast("Popup blocked — downloaded printable file. Open & Print to PDF.");
  }
  return { name: filename, label: "PDF" };
}

// ============================================================
// Free AI Image Generation (Pollinations.ai — Zero API Key!)
// ============================================================
function isVideoGenRequest(text) {
  return /(\b(generate|create|make)\s+(?:me\s+)?(?:an?\s+)?video\b|\bvideo\s+banao\b|वीडियो\s*बनाओ|वीडियो\s*जनरेट)/i.test(text || "");
}
function extractImagePrompt(text) {
  const t = (text || "").trim();
  if (t.length < 6) return null;
  if (/\b(read|scan|analy[sz]e|explain|describe|edit this|kya hai|batao)\b/i.test(t)) return null;
  let m = t.match(/^(?:इमेज|फोटो|फ़ोटो|तस्वीर|चित्र)\s*(?:बनाओ|बना दो|जनरेट करो)[:\s-]*(.+)/i);
  if (m?.[1]?.trim().length >= 3) return m[1].trim();
  m = t.match(/\b(generate|create|make|draw|paint|design|render|sketch)\s+(?:me\s+)?(?:an?\s+|the\s+)?(?:ai\s+)?(image|photo|picture|pic|illustration|artwork|art|logo|poster|wallpaper|avatar|portrait|drawing)\b(?:\s+(?:of|for|showing|with))?\s*(.*)/i);
  if (m && m[3]?.trim()) {
    const kind = m[2].toLowerCase();
    return ["logo", "poster", "wallpaper", "sketch", "painting", "portrait", "avatar"].includes(kind) ? `${kind} of ${m[3].trim()}` : m[3].trim();
  }
  m = t.match(/(?:ek\s+)?(image|photo|pic|tasveer|picture|logo|poster|wallpaper|chitra|art)\s+(?:banao|bana do|bana|generate karo|create karo|draw karo)\s*(.*)/i);
  if (m) {
    const before = t.slice(0, m.index).replace(/\b(ek|ka|ki|ke|mujhe|mere liye|please|plz)\b/gi, "").trim();
    const subject = [before, m[2].trim()].filter(Boolean).join(" ").trim();
    if (subject) return `${m[1]}: ${subject}`;
  }
  m = t.match(/(.*?)\s*(?:की|का|के)?\s*(इमेज|फोटो|फ़ोटो|तस्वीर|चित्र|लोगो|पोस्टर|वॉलपेपर)\s*(?:बनाओ|बना दो|बनाइए|जनरेट करो|क्रिएट करो)/i);
  if (m?.[1]?.trim()) return `${m[2]}: ${m[1].trim()}`;
  return null;
}

async function generateFreeImage(prompt) {
  const seed = Math.floor(Math.random() * 999999) + 1;
  const url = `https://image.pollinations.ai/prompt/${encodeURIComponent(prompt.slice(0, 500))}?width=768&height=768&nologo=true&seed=${seed}`;
  const resp = await fetch(url);
  if (!resp.ok) {
    const data = await resp.json().catch(() => ({}));
    const msg = data?.error?.message || "";
    if (resp.status === 402 || resp.status === 429) {
      throw Error(msg || "Free image limit reached (1 every ~45s). Please wait a moment and retry.");
    }
    throw Error(msg || `Image generator returned HTTP ${resp.status}.`);
  }
  const ct = (resp.headers.get("content-type") || "").toLowerCase();
  if (!ct.startsWith("image/")) throw Error("Image service returned an invalid response. Please retry.");
  const blob = await resp.blob();
  return { blob, objectUrl: URL.createObjectURL(blob), ext: ct.includes("png") ? "png" : "jpg" };
}

// ============================================================
// Instant Browser Quick Commands
// ============================================================
function tryWebQuickCommand(text) {
  const t = (text || "").trim();
  const playMatch = t.match(/^(?:play|chalao|bajao)\s+(.+?)\s+(?:on|in|par|pe)\s+youtube$/i) ||
    t.match(/^(?:प्ले|चलाओ|बजाओ)\s+(.+?)\s+(?:ऑन\s+)?(?:यूट्यूब|युटुब)/i);
  if (playMatch) {
    const q = playMatch[1].trim();
    window.open(`https://www.youtube.com/results?search_query=${encodeURIComponent(q)}`, "_blank", "noopener");
    return `YouTube par **${q}** search khol diya hai!`;
  }
  if (/^(open|launch|kholo)\s+youtube$/i.test(t) || /यूट्यूब\s*खोलो/i.test(t)) {
    window.open("https://www.youtube.com/", "_blank", "noopener");
    return "YouTube open kar diya hai!";
  }
  if (/^(open|launch|kholo)\s+instagram$/i.test(t)) {
    window.open("https://www.instagram.com/", "_blank", "noopener");
    return "Instagram open kar diya hai!";
  }
  if (/^(open|launch|kholo)\s+spotify$/i.test(t)) {
    window.open("https://open.spotify.com/", "_blank", "noopener");
    return "Spotify open kar diya hai!";
  }
  if (/^(what(?:'s| is) the )?(current )?(time|date|time and date|date and time)\??$/i.test(t) || /^(aaj ki date|abhi kya time|समय क्या)/i.test(t)) {
    return `Abhi ka real-time date & time hai: **${currentDateString()}**`;
  }
  return null;
}

// ============================================================
// UI Helpers, Markdown & Toast
// ============================================================
function toast(message, duration = 4000) {
  const el = $("toast");
  el.textContent = message;
  el.classList.add("show");
  clearTimeout(el._timer);
  el._timer = setTimeout(() => el.classList.remove("show"), duration);
}
function escapeHtml(v) {
  return String(v).replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}
function inlineFormat(s) {
  return s
    .replace(/`([^`]+)`/g, "<code>$1</code>")
    .replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>")
    .replace(/(^|\s)\*([^*\n]+)\*(?=\s|[.,!?]|$)/g, "$1<em>$2</em>");
}
function renderMarkdown(raw) {
  const blocks = [];
  const stash = html => `\u0000B${blocks.push(html) - 1}\u0000`;
  let s = escapeHtml(raw || "").replace(/\r\n/g, "\n");
  s = s.replace(/```([a-zA-Z0-9_+-]*)\n?([\s\S]*?)```/g, (_, lang, code) => {
    const clean = code.replace(/\n$/, "");
    const label = lang || "code";
    return stash(`<div class="code-block"><div class="code-head"><span>${label}</span><button type="button" class="copy-code-btn">Copy</button></div><pre><code>${clean}</code></pre></div>`);
  });

  const lines = s.split("\n");
  const out = [];
  let inList = null;
  let tableBuf = [];
  const flushList = () => { if (inList) { out.push(`</${inList}>`); inList = null; } };
  const flushTable = () => {
    if (!tableBuf.length) return;
    const rows = tableBuf.filter(r => !/^\|?[-: ]+(\|[-: ]+)*\|?$/.test(r.trim()));
    if (rows.length) {
      const cells = r => r.trim().replace(/^\||\|$/g, "").split("|").map(c => inlineFormat(c.trim()));
      const head = cells(rows[0]).map(c => `<th>${c}</th>`).join("");
      const body = rows.slice(1).map(r => `<tr>${cells(r).map(c => `<td>${c}</td>`).join("")}</tr>`).join("");
      out.push(`<table><thead><tr>${head}</tr></thead><tbody>${body}</tbody></table>`);
    }
    tableBuf = [];
  };

  for (const line of lines) {
    const t = line.trim();
    if (/^\u0000B\d+\u0000$/.test(t)) { flushList(); flushTable(); out.push(t); continue; }
    if (t.startsWith("|") && t.endsWith("|")) { flushList(); tableBuf.push(t); continue; }
    flushTable();
    if (!t) { flushList(); continue; }
    const hm = t.match(/^(#{1,3})\s+(.*)$/);
    if (hm) { flushList(); out.push(`<h${hm[1].length}>${inlineFormat(hm[2])}</h${hm[1].length}>`); continue; }
    if (t.startsWith("&gt; ")) { flushList(); out.push(`<blockquote>${inlineFormat(t.slice(5))}</blockquote>`); continue; }
    const ul = t.match(/^[-*•]\s+(.*)$/);
    if (ul) { if (inList !== "ul") { flushList(); out.push("<ul>"); inList = "ul"; } out.push(`<li>${inlineFormat(ul[1])}</li>`); continue; }
    const ol = t.match(/^\d+[.)]\s+(.*)$/);
    if (ol) { if (inList !== "ol") { flushList(); out.push("<ol>"); inList = "ol"; } out.push(`<li>${inlineFormat(ol[1])}</li>`); continue; }
    flushList();
    out.push(`<p>${inlineFormat(t)}</p>`);
  }
  flushList(); flushTable();
  return out.join("").replace(/\u0000B(\d+)\u0000/g, (_, i) => blocks[Number(i)]);
}

function makeId() { return crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random().toString(36).slice(2)}`; }
function applyTheme(mode) {
  const chosen = mode === "system" ? (matchMedia("(prefers-color-scheme: light)").matches ? "light" : "dark") : mode;
  document.documentElement.dataset.theme = chosen;
  const meta = document.querySelector('meta[name="theme-color"]');
  if (meta) meta.content = chosen === "light" ? "#f3f6fb" : "#060a15";
}
function hideSplash() {
  const s = $("splashScreen");
  if (!s || s.classList.contains("fade-out")) return;
  s.classList.add("fade-out");
  setTimeout(() => s.remove(), 500);
}

// ============================================================
// Auth
// ============================================================
function setAuthMessage(msg, isErr = true) {
  $("authMessage").textContent = msg;
  $("authMessage").classList.toggle("success", !isErr);
}
function setAuthMode(mode) {
  authMode = mode;
  const s = mode === "signup";
  $("authTitle").textContent = s ? "Create your account" : "Welcome back";
  $("authSubtitle").textContent = s ? "Create your private NEXUS AI workspace." : "Sign in to sync chats across web & Android.";
  $("nameLabel").hidden = !s;
  $("displayName").hidden = !s;
  $("displayName").required = s;
  $("password").autocomplete = s ? "new-password" : "current-password";
  $("authSubmit").textContent = s ? "Create account" : "Sign in";
  $("forgotPassword").hidden = s;
  $("switchText").textContent = s ? "Already have an account?" : "New to NEXUS AI?";
  $("switchAuth").textContent = s ? "Sign in" : "Create account";
  setAuthMessage("");
}
function authError(err) {
  const map = {
    "auth/email-already-in-use": "This email is already registered.",
    "auth/invalid-email": "Enter a valid email address.",
    "auth/weak-password": "Use a password with at least 6 characters.",
    "auth/invalid-credential": "Email or password is incorrect.",
    "auth/popup-closed-by-user": "Google sign-in was cancelled.",
    "auth/unauthorized-domain": "Add shashwat0213.github.io to Firebase Authorized domains."
  };
  return map[err?.code] || err?.message || "Authentication failed.";
}
$("switchAuth").addEventListener("click", () => setAuthMode(authMode === "signin" ? "signup" : "signin"));
$("authForm").addEventListener("submit", async e => {
  e.preventDefault();
  const email = $("email").value.trim(), password = $("password").value;
  $("authSubmit").disabled = true;
  setAuthMessage("Please wait…", false);
  try {
    if (authMode === "signup") {
      const name = $("displayName").value.trim();
      if (!name) throw Error("Enter your name.");
      const cred = await createUserWithEmailAndPassword(auth, email, password);
      await updateProfile(cred.user, { displayName: name });
    } else {
      await signInWithEmailAndPassword(auth, email, password);
    }
  } catch (err) { setAuthMessage(authError(err)); }
  finally { $("authSubmit").disabled = false; }
});
$("googleSignIn").addEventListener("click", async () => {
  try { setAuthMessage("Opening Google sign-in…", false); await signInWithPopup(auth, googleProvider); }
  catch (err) { setAuthMessage(authError(err)); }
});
$("forgotPassword").addEventListener("click", async () => {
  const email = $("email").value.trim();
  if (!email) { setAuthMessage("Enter your email address first."); return; }
  try { await sendPasswordResetEmail(auth, email); setAuthMessage("Password reset email sent. Check inbox.", false); }
  catch (err) { setAuthMessage(authError(err)); }
});
$("signOut").addEventListener("click", async () => {
  if (!confirm("Sign out of NEXUS AI?")) return;
  disableWakeWord(); stopListening(false);
  if ("speechSynthesis" in window) speechSynthesis.cancel();
  await signOut(auth);
});

// ============================================================
// Navigation & Preferences
// ============================================================
function setPage(page) {
  if (!["chat", "connections", "voice", "more"].includes(page)) page = "chat";
  currentPage = page;
  document.querySelectorAll("[data-page]").forEach(b => b.classList.toggle("active", b.dataset.page === page));
  document.querySelectorAll("[data-page-view]").forEach(s => {
    const active = s.dataset.pageView === page;
    s.hidden = !active;
    s.classList.toggle("active", active);
  });
  $("composerWrap").hidden = page !== "chat" || !currentUser;
  if (page !== "voice" && activeDictationAutoSend && recognition) stopListening(false);
  if (page === "chat") setTimeout(() => $("prompt")?.focus({ preventScroll: true }), 80);
}
document.querySelectorAll("[data-page]").forEach(b => b.addEventListener("click", () => setPage(b.dataset.page)));
$("capPlugins").addEventListener("click", () => setPage("connections"));
$("capVision").addEventListener("click", () => $("cameraInput").click());
$("pluginsPill").addEventListener("click", () => setPage("connections"));

function getLiveWebEnabled() { return $("liveWebPref")?.checked !== false; }
function syncLiveWebUI() {
  const on = getLiveWebEnabled();
  $("liveWebPill").classList.toggle("on", on);
  $("liveWebPill").innerHTML = `<i></i> ${on ? "Live Web" : "Web Off"}`;
}
function toggleLiveWeb() {
  const next = !getLiveWebEnabled();
  $("liveWebPref").checked = next;
  savePrefs({ liveWebEnabled: next });
  syncLiveWebUI();
  toast(next ? "Live Web ON — real-time news, prices & dates enabled." : "Live Web OFF — using offline model knowledge.");
}
$("liveWebPill").addEventListener("click", toggleLiveWeb);
$("liveWebPref").addEventListener("change", () => { savePrefs({ liveWebEnabled: $("liveWebPref").checked }); syncLiveWebUI(); });

function updatePoolCounts() {
  const groqN = (providerModels.groq || []).filter(m => !BLOCKED_MODEL_RE.test(m.id)).length;
  const gemN = (providerModels.gemini || []).filter(m => !BLOCKED_MODEL_RE.test(m.id)).length;
  const orFreeN = (providerModels.openrouter || []).filter(m => isStrictOpenRouterFree(m.id)).length;
  const txt = `Loaded pools · Groq: ${groqN} · Gemini: ${gemN} · OpenRouter free: ${orFreeN}`;
  $("morePoolCounts").textContent = txt;
  $("sheetPoolCounts").textContent = txt;
}

function syncModelModeUI() {
  const mode = $("modelMode").value || "auto";
  const isAuto = mode === "auto";
  document.querySelectorAll("#moreModeChips .seg-btn, #sheetModeChips .seg-btn").forEach(b => b.classList.toggle("active", b.dataset.mode === mode));
  $("moreAutoBanner").hidden = !isAuto;
  $("moreManualBox").hidden = isAuto;
  $("sheetAutoPanel").hidden = !isAuto;
  $("sheetManualPanel").hidden = isAuto;
  $("sheetSubtitle").textContent = isAuto
    ? "Smart mode picks the best free model across Groq, Gemini & OpenRouter (:free). Switch to Manual to pick your own."
    : "Manual mode — choose any provider and model directly.";
  $("welcomeSub").textContent = isAuto
    ? "Smart Auto picks the best free model across Groq, Gemini & OpenRouter."
    : `Manual mode · ${$("provider").value}`;
  updateModelPill();
  updatePoolCounts();
  if (!isAuto) renderSheetModelList();
}

function updateModelPill() {
  const isAuto = ($("modelMode").value || "auto") === "auto";
  const promptText = $("prompt")?.value || "";
  const hasImg = pendingFiles.some(f => f.type === "image");
  const hasDoc = pendingFiles.some(f => f.type === "text");
  if (isAuto) {
    if (promptText.trim() || hasImg || hasDoc) {
      const q = buildCandidateQueue(promptText, hasImg, hasDoc, getLiveWebEnabled() && LIVE_WEB_CUE_RE.test(promptText));
      const top = q[0];
      if (top) {
        const shortM = top.modelId.split("/").pop().slice(0, 18);
        $("modelPillText").textContent = `Auto · ${TASK_BADGE[top.category]} · ${shortM}`;
        return;
      }
    }
    $("modelPillText").textContent = "Auto · Smart";
  } else {
    const prov = $("provider").value;
    const shortM = ($("model").value || "Select").split("/").pop().slice(0, 18);
    $("modelPillText").textContent = `${prov[0].toUpperCase() + prov.slice(1)} · ${shortM}`;
  }
}

function setModelMode(mode) {
  $("modelMode").value = mode;
  savePrefs({ modelMode: mode });
  syncModelModeUI();
  toast(mode === "auto" ? "Smart Auto enabled — free & best model per task." : "Manual mode — pick your provider & model.");
}
document.querySelectorAll("#moreModeChips .seg-btn, #sheetModeChips .seg-btn").forEach(b => b.addEventListener("click", () => setModelMode(b.dataset.mode)));
$("switchToManualBtn").addEventListener("click", () => setModelMode("manual"));

function initPreferences() {
  const p = getPrefs();
  if (p.provider && [...$("provider").options].some(o => o.value === p.provider)) $("provider").value = p.provider;
  $("themeMode").value = p.theme || "dark";
  applyTheme($("themeMode").value);
  $("modelMode").value = p.modelMode || "auto";
  $("modelGroup").value = p.modelGroup || "all";
  $("autoLanguage").checked = p.autoLanguage !== false;
  $("liveWebPref").checked = p.liveWebEnabled !== false;
  $("notifyDone").checked = p.notifyDone === true;
  $("wakeWord").checked = false;
  $("wakeWordVoice").checked = false;
  const vl = p.voiceLanguage && [...$("voiceLanguage").options].some(o => o.value === p.voiceLanguage) ? p.voiceLanguage : "en-IN";
  $("voiceLanguage").value = vl;
  document.querySelectorAll("#voiceLangPills .pill-btn").forEach(b => b.classList.toggle("active", b.dataset.vlang === vl));
  voiceOutputEnabled = p.voiceOutput === true;
  $("voiceOutput").textContent = voiceOutputEnabled ? "🔊 Voice replies on" : "🔇 Voice replies off";
  $("voiceOutput").setAttribute("aria-pressed", String(voiceOutputEnabled));
  const hr = new Date().getHours();
  $("greetingText").textContent = hr < 12 ? "Good morning" : hr < 17 ? "Good afternoon" : "Good evening";
  syncLiveWebUI();
  syncModelModeUI();
}

// ============================================================
// API & Multi-Provider Model Loading
// ============================================================
async function authHeaders() {
  if (!currentUser) throw Error("Please sign in again.");
  return { "Content-Type": "application/json", Authorization: "Bearer " + await currentUser.getIdToken() };
}
async function api(path, options = {}) {
  const headers = { ...(options.headers || {}), ...(await authHeaders()) };
  const resp = await fetch(API_BASE + path, { ...options, headers });
  const data = await resp.json().catch(() => ({}));
  if (!resp.ok) throw Error(data.error || `Backend request failed (${resp.status})`);
  return data;
}
async function checkBackend() {
  try {
    const h = await api("/api/health", { headers: {} });
    $("statusDot").classList.toggle("offline", h.status !== "ok");
    $("status").textContent = h.status === "ok" ? "Online · Cloud synced" : "Backend unavailable";
  } catch {
    $("statusDot").classList.add("offline");
    $("status").textContent = "Connection issue";
  }
}
async function fetchProviderModels(provider) {
  const d = await api("/api/models/" + provider);
  const list = (d.models || []).filter(x => x.id);
  if (list.length) providerModels[provider] = list;
  return list;
}
async function preloadAllProviders() {
  await Promise.allSettled(["groq", "gemini", "openrouter"].map(async prov => {
    try { await fetchProviderModels(prov); } catch {}
  }));
  const cur = $("provider").value;
  if (providerModels[cur]?.length) {
    allModels = providerModels[cur];
    renderModelOptions(getPrefs().models?.[cur] || "");
  }
  updatePoolCounts();
  updateModelPill();
}
async function loadModels() {
  const prov = $("provider").value;
  const prev = getPrefs().models?.[prov] || "";
  try {
    const list = await fetchProviderModels(prov);
    allModels = list;
    renderModelOptions(prev);
    $("status").textContent = `Online · ${list.length} models`;
    updatePoolCounts();
    updateModelPill();
  } catch (e) {
    if ($("modelMode").value !== "auto") toast(e.message);
  }
}
function renderModelOptions(preferred = "") {
  const select = $("model");
  const group = $("modelGroup").value || "all";
  let list = (allModels || []).slice();
  if (group === "featured") list = list.filter(x => featuredModel(x.id));
  if (group === "vision") list = list.filter(x => modelIsVision(x.id));
  if (group === "free") list = list.filter(x => /(:free|free)/i.test(x.id));
  if (!list.length) list = (allModels || []).slice();
  select.replaceChildren();
  list.sort((a, b) => a.id.localeCompare(b.id)).forEach(item => {
    const o = document.createElement("option");
    o.value = item.id;
    o.textContent = (featuredModel(item.id) ? "★ " : "") + (modelIsVision(item.id) ? "◉ Vision · " : "") + (item.name || item.id);
    select.append(o);
  });
  const chosen = list.some(x => x.id === preferred) ? preferred : (list[0]?.id || "");
  if (chosen) select.value = chosen;
  savePrefs({ models: { ...(getPrefs().models || {}), [$("provider").value]: chosen } });
}

// Smart Model Switcher Modal
function openModelSheet() {
  syncModelModeUI();
  document.querySelectorAll("#sheetProviderChips .seg-btn").forEach(b => b.classList.toggle("active", b.dataset.prov === $("provider").value));
  renderSheetModelList();
  $("modelSheetBackdrop").hidden = false;
}
function closeModelSheet() { $("modelSheetBackdrop").hidden = true; }
function renderSheetModelList() {
  const host = $("sheetModelList");
  host.replaceChildren();
  const q = ($("sheetModelSearch").value || "").trim().toLowerCase();
  const prov = $("provider").value;
  const curModel = $("model").value;
  const list = (providerModels[prov] || allModels || []).filter(m => !q || m.id.toLowerCase().includes(q) || (m.name || "").toLowerCase().includes(q));
  if (!list.length) { host.innerHTML = "<p class='empty-history'>No models match your search.</p>"; return; }
  list.slice(0, 80).forEach(m => {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "sheet-model-item" + (m.id === curModel ? " selected" : "");
    btn.innerHTML = `<b>${escapeHtml((featuredModel(m.id) ? "★ " : "") + (modelIsVision(m.id) ? "◉ Vision · " : "") + (m.name || m.id))}</b><small>${escapeHtml(m.id)}</small>`;
    btn.addEventListener("click", () => {
      if ($("modelMode").value === "auto") { toast("Switch to Manual mode first."); return; }
      $("model").value = m.id;
      savePrefs({ models: { ...(getPrefs().models || {}), [prov]: m.id } });
      updateModelPill();
      renderSheetModelList();
      closeModelSheet();
    });
    host.append(btn);
  });
}
$("modelPill").addEventListener("click", openModelSheet);
$("closeModelSheet").addEventListener("click", closeModelSheet);
$("modelSheetBackdrop").addEventListener("click", e => { if (e.target === $("modelSheetBackdrop")) closeModelSheet(); });
$("sheetModelSearch").addEventListener("input", renderSheetModelList);
document.querySelectorAll("#sheetProviderChips .seg-btn").forEach(b => b.addEventListener("click", async () => {
  if ($("modelMode").value === "auto") { toast("Switch to Manual mode first."); return; }
  $("provider").value = b.dataset.prov;
  savePrefs({ provider: b.dataset.prov });
  document.querySelectorAll("#sheetProviderChips .seg-btn").forEach(x => x.classList.toggle("active", x === b));
  await loadModels();
  renderSheetModelList();
}));

$("provider").addEventListener("change", async () => {
  if ($("modelMode").value === "auto") { toast("Switch to Manual mode to pick a provider."); return; }
  savePrefs({ provider: $("provider").value });
  await loadModels();
});
$("model").addEventListener("change", () => {
  if ($("modelMode").value === "auto") { toast("Switch to Manual mode to pick a model."); return; }
  savePrefs({ models: { ...(getPrefs().models || {}), [$("provider").value]: $("model").value } });
  updateModelPill();
});
$("modelGroup").addEventListener("change", () => { savePrefs({ modelGroup: $("modelGroup").value }); renderModelOptions(getPrefs().models?.[$("provider").value] || ""); });
$("themeMode").addEventListener("change", () => { savePrefs({ theme: $("themeMode").value }); applyTheme($("themeMode").value); });
window.matchMedia("(prefers-color-scheme: light)").addEventListener?.("change", () => { if ($("themeMode").value === "system") applyTheme("system"); });
$("autoLanguage").addEventListener("change", () => savePrefs({ autoLanguage: $("autoLanguage").checked }));
$("notifyDone").addEventListener("change", async () => {
  if ($("notifyDone").checked && "Notification" in window) {
    const perm = await Notification.requestPermission();
    if (perm !== "granted") { $("notifyDone").checked = false; toast("Allow notifications in browser settings."); return; }
  }
  savePrefs({ notifyDone: $("notifyDone").checked });
});

// ============================================================
// Voice Assistant + Zero-Duplicate Dictation + Opt-in Hey Nexus
// ============================================================
function speechRecognitionAPI() { return window.SpeechRecognition || window.webkitSpeechRecognition || null; }
function updateVoiceUI(listening) {
  $("voiceListen").setAttribute("aria-pressed", String(listening));
  $("voiceOrbIcon").textContent = listening ? "■" : "🎙";
  $("voiceOrbWrap").classList.toggle("listening", listening);
  $("voicePromptLabel").textContent = listening ? "Listening…" : "Tap the orb to speak";
  $("chatMic").classList.toggle("recording", listening && !activeDictationAutoSend);
  $("listeningBanner").hidden = !(listening && !activeDictationAutoSend);
}
function stopListening(showStatus = true) {
  if (recognition) {
    const r = recognition;
    recognition = null;
    try { r.stop(); } catch {}
  }
  updateVoiceUI(false);
  if (showStatus) $("voiceStatus").textContent = "Listening stopped.";
  if ($("wakeWord").checked && !document.hidden) setTimeout(startWakeWord, 900);
}
function startListening(autoSend = true) {
  const SR = speechRecognitionAPI();
  if (!SR) { toast("Voice input is not supported in this browser. Try Chrome."); return; }
  if (!window.isSecureContext) { toast("Microphone requires HTTPS."); return; }
  if (recognition) { stopListening(); return; }
  if (busy && autoSend) { toast("Wait for the current reply to finish."); return; }
  stopWakeWord(true);
  if ("speechSynthesis" in window) speechSynthesis.cancel();

  activeDictationAutoSend = autoSend;
  draftBeforeDictation = autoSend ? "" : ($("prompt").value || "").trim();
  const active = new SR();
  recognition = active;
  active.lang = $("voiceLanguage").value || "en-IN";
  active.continuous = false;
  active.interimResults = true;
  active.maxAlternatives = 1;
  let submitted = false;

  active.onstart = () => {
    updateVoiceUI(true);
    $("voiceStatus").textContent = autoSend ? "Listening… speak now." : "Dictating into message box…";
    $("listeningBannerText").textContent = "Listening… speak your message";
  };
  active.onresult = event => {
    let interim = "", finalTxt = "";
    for (let i = 0; i < event.results.length; i++) {
      const t = event.results[i][0]?.transcript || "";
      if (event.results[i].isFinal) finalTxt += t + " ";
      else interim += t;
    }
    const cleanFinal = finalTxt.trim();
    const preview = (cleanFinal || interim).trim();
    if (!autoSend && preview) {
      $("prompt").value = draftBeforeDictation ? `${draftBeforeDictation} ${preview}` : preview;
      $("listeningBannerText").textContent = `Hearing: ${preview}`;
      updateModelPill();
    } else if (preview) {
      $("voiceStatus").textContent = `Hearing: ${preview}`;
    }
    if (cleanFinal && !submitted) {
      submitted = true;
      draftBeforeDictation = "";
      if (autoSend) {
        $("prompt").value = cleanFinal;
        $("voiceStatus").textContent = "Sending voice message…";
        setTimeout(() => { setPage("chat"); if (!busy) $("composer").requestSubmit(); }, 80);
      } else {
        $("voiceStatus").textContent = "Added to message box.";
      }
    }
  };
  active.onerror = e => {
    if (e.error !== "no-speech" && e.error !== "aborted") {
      toast(e.error === "not-allowed" ? "Allow microphone permission in browser settings." : `Voice error: ${e.error}`);
    }
    $("voiceStatus").textContent = e.error === "no-speech" ? "Didn't catch that. Try again." : `Voice error: ${e.error}`;
  };
  active.onend = () => {
    if (recognition === active) recognition = null;
    updateVoiceUI(false);
    draftBeforeDictation = "";
    if ($("wakeWord").checked && !document.hidden) setTimeout(startWakeWord, 1200);
  };
  try { active.start(); } catch (err) { recognition = null; updateVoiceUI(false); toast("Could not start mic: " + err.message); }
}

function speakText(text, force = false) {
  if ((!force && !voiceOutputEnabled) || !("speechSynthesis" in window) || !text) return;
  speechSynthesis.cancel();
  const clean = String(text).replace(/```[\s\S]*?```/g, " Code block omitted. ").replace(/[*`#]+/g, "").slice(0, 3500);
  const u = new SpeechSynthesisUtterance(clean);
  u.lang = $("voiceLanguage").value || "en-IN";
  const voices = speechSynthesis.getVoices();
  const pref = u.lang.split("-")[0].toLowerCase();
  const match = voices.find(v => v.lang.toLowerCase() === u.lang.toLowerCase()) || voices.find(v => v.lang.toLowerCase().startsWith(pref));
  if (match) u.voice = match;
  speechSynthesis.speak(u);
}

// Opt-in In-App "Hey Nexus" Wake Word
const WAKE_RE = /(?:\b(?:hey|hi|hello|ok|okay|yo|wake up)\s+)?\b(?:nexus|nexas|nexis|naxus|next us)\b|(?:हे|हाय|हेलो|ओके)?\s*(?:नेक्सस|नैक्सस)/i;
function startWakeWord() {
  if (wakeRecognition || recognition || document.hidden || !$("wakeWord").checked) return;
  const SR = speechRecognitionAPI();
  if (!SR || !window.isSecureContext) { syncWakeCheckboxes(false); toast("Wake word requires HTTPS & Chrome/Edge."); return; }
  const r = new SR();
  wakeRecognition = r;
  r.lang = $("voiceLanguage").value || "en-IN";
  r.continuous = true;
  r.interimResults = true;
  let triggered = false;

  r.onresult = e => {
    if (triggered) return;
    let heard = "";
    for (let i = e.resultIndex; i < e.results.length; i++) heard += (e.results[i][0]?.transcript || "") + " ";
    const m = heard.match(WAKE_RE);
    if (!m) return;
    const trailing = heard.slice(m.index + m[0].length).replace(/^[\s,.!?:;-]+/, "").trim();
    const isFinal = e.results[e.results.length - 1]?.isFinal;
    if (!isFinal && trailing && trailing.split(/\s+/).length < 3) return;
    triggered = true;
    wakeErrors = 0;
    stopWakeWord(true);
    if (trailing) {
      $("prompt").value = trailing;
      setPage("chat");
      if (!busy) $("composer").requestSubmit();
    } else {
      toast("Hey Nexus! Speak your command.");
      setTimeout(() => startListening(true), 180);
    }
  };
  r.onerror = e => {
    wakeRecognition = null;
    if (["not-allowed", "service-not-allowed", "audio-capture"].includes(e?.error)) {
      syncWakeCheckboxes(false);
      toast("Hey Nexus paused: microphone permission blocked or unavailable.");
      return;
    }
    wakeErrors++;
    if (wakeErrors < 8 && $("wakeWord").checked && !document.hidden) setTimeout(startWakeWord, 1600);
  };
  r.onend = () => {
    wakeRecognition = null;
    if (!triggered && $("wakeWord").checked && !document.hidden && !recognition) setTimeout(startWakeWord, 700);
  };
  try { r.start(); } catch { wakeRecognition = null; syncWakeCheckboxes(false); }
}
function stopWakeWord(keepChecked = false) {
  if (!keepChecked) syncWakeCheckboxes(false);
  if (wakeRecognition) {
    const r = wakeRecognition;
    wakeRecognition = null;
    try { r.stop(); } catch {}
  }
}
function syncWakeCheckboxes(val) {
  $("wakeWord").checked = val;
  $("wakeWordVoice").checked = val;
  $("wakeCard").classList.toggle("active", val);
  $("wakeCardSub").textContent = val ? "Active while tab is visible · auto-pauses when hidden" : "OFF by default · opt-in hands-free while tab is open";
}
function disableWakeWord() { stopWakeWord(false); }
function handleWakeToggle(checked) {
  syncWakeCheckboxes(checked);
  if (checked) {
    if (document.hidden) { syncWakeCheckboxes(false); return; }
    startWakeWord();
    toast("Say \"Hey Nexus\" while this page stays open!");
  } else {
    stopWakeWord(false);
    toast("In-app \"Hey Nexus\" wake word OFF.");
  }
}
$("wakeWord").addEventListener("change", () => handleWakeToggle($("wakeWord").checked));
$("wakeWordVoice").addEventListener("change", () => handleWakeToggle($("wakeWordVoice").checked));
document.addEventListener("visibilitychange", () => {
  if (document.hidden) stopWakeWord(true);
  else if ($("wakeWord")?.checked) startWakeWord();
});

$("chatMic").addEventListener("click", () => startListening(false));
$("stopDictationBtn").addEventListener("click", () => stopListening());
$("voiceListen").addEventListener("click", () => startListening(true));
$("voiceOutput").addEventListener("click", () => {
  voiceOutputEnabled = !voiceOutputEnabled;
  savePrefs({ voiceOutput: voiceOutputEnabled });
  $("voiceOutput").textContent = voiceOutputEnabled ? "🔊 Voice replies on" : "🔇 Voice replies off";
  $("voiceOutput").setAttribute("aria-pressed", String(voiceOutputEnabled));
  if (!voiceOutputEnabled && "speechSynthesis" in window) speechSynthesis.cancel();
});
$("readLastReply").addEventListener("click", () => {
  const last = [...messages].reverse().find(m => m.role === "assistant" && m.content);
  if (last) speakText(last.content, true);
  else toast("No reply yet to read aloud.");
});
$("stopSpeaking").addEventListener("click", () => { if ("speechSynthesis" in window) speechSynthesis.cancel(); });
document.querySelectorAll("#voiceLangPills .pill-btn").forEach(b => b.addEventListener("click", () => {
  const lang = b.dataset.vlang;
  $("voiceLanguage").value = lang;
  savePrefs({ voiceLanguage: lang });
  document.querySelectorAll("#voiceLangPills .pill-btn").forEach(x => x.classList.toggle("active", x === b));
  if (recognition) stopListening(false);
  toast(`Voice language: ${b.textContent}`);
}));
document.querySelectorAll("[data-qcmd]").forEach(b => b.addEventListener("click", () => {
  $("prompt").value = b.dataset.qcmd;
  setPage("chat");
  $("composer").requestSubmit();
}));

// ============================================================
// Plugins Marketplace + Google Workspace + MCP Manager
// ============================================================
function updatePluginsPill() {
  const count = (lastGoogleStatus?.connected ? 1 : 0) + (lastMcpServers || []).filter(s => s.connected).length;
  $("pluginsPill").classList.toggle("on", count > 0);
  $("pluginsPillText").textContent = count > 0 ? `${count} plugin${count > 1 ? "s" : ""}` : "Plugins";
  $("capPluginsSub").textContent = count > 0 ? `${count} active` : "Gmail, GitHub, Zapier";
}
function isPluginConnected(p) {
  if (p.type === "builtin") return true;
  if (p.type === "google") return !!lastGoogleStatus?.services?.[p.serviceKey]?.ok;
  return (lastMcpServers || []).some(s => s.connected && (s.name.toLowerCase().includes(p.id) || (p.url && s.url === p.url)));
}
function renderPluginMarketplace() {
  const host = $("pluginGrid");
  host.replaceChildren();
  const q = ($("pluginSearch").value || "").trim().toLowerCase();
  const list = PLUGIN_CATALOG.filter(p => {
    const matchCat = activePluginCat === "all" || (activePluginCat === "connected" ? isPluginConnected(p) : p.category === activePluginCat);
    const matchQ = !q || p.name.toLowerCase().includes(q) || p.tagline.toLowerCase().includes(q);
    return matchCat && matchQ;
  });
  $("pluginCount").textContent = `${list.length} PLUGIN${list.length === 1 ? "" : "S"}`;
  if (!list.length) { host.innerHTML = "<p class='empty-history'>No plugins match this filter.</p>"; return; }

  list.forEach(p => {
    const connected = isPluginConnected(p);
    const card = document.createElement("article");
    card.className = "plugin-card" + (connected ? " connected" : "");
    card.innerHTML = `
      <div class="plugin-top">
        <span class="plugin-avatar" style="background:${p.bg}">${escapeHtml(p.badge)}</span>
        <div class="plugin-info"><b>${escapeHtml(p.name)}</b><small>${escapeHtml(p.tag)}</small></div>
        <span class="plugin-tag ${connected ? "ok" : ""}">${connected ? "Active" : "Connect"}</span>
      </div>
      <p>${escapeHtml(p.tagline)}</p>
      <button type="button" class="plugin-btn ${connected ? "ok" : ""}">${
        p.type === "builtin" ? "Try Quick Action"
          : p.type === "google" ? (connected ? "Manage in tools ↓" : "Connect Google")
          : (connected ? "Add / Manage MCP" : "Connect MCP")
      }</button>`;
    card.querySelector(".plugin-btn").addEventListener("click", () => {
      if (p.type === "builtin") setPage("voice");
      else if (p.type === "google") {
        if (!lastGoogleStatus?.connected) $("googleConnect").click();
        else document.querySelector(`[data-tool-tab="${p.serviceKey}"]`)?.click();
      } else openPluginModal(p);
    });
    host.append(card);
  });
}
function openPluginModal(p) {
  $("pModalBadge").textContent = p.badge;
  $("pModalBadge").style.background = p.bg;
  $("pModalTitle").textContent = p.name;
  $("pModalTag").textContent = p.tag;
  $("pModalSteps").textContent = p.steps || "";
  $("pModalDocs").href = p.docs || "#";
  $("pModalName").value = p.id === "custom_mcp" ? "" : p.name;
  $("pModalUrl").value = p.url || "";
  $("pModalTokenLabel").textContent = p.tokenLabel || "Bearer token (optional)";
  $("pModalToken").placeholder = p.tokenHint || "Paste token";
  $("pModalToken").value = "";
  $("pluginSheetBackdrop").hidden = false;
}
function closePluginModal() { $("pluginSheetBackdrop").hidden = true; }
$("closePluginSheet").addEventListener("click", closePluginModal);
$("pluginSheetBackdrop").addEventListener("click", e => { if (e.target === $("pluginSheetBackdrop")) closePluginModal(); });
$("pModalForm").addEventListener("submit", async e => {
  e.preventDefault();
  const btn = $("pModalSubmit");
  btn.disabled = true; btn.textContent = "Connecting…";
  try {
    const data = await api("/api/mcp/servers", {
      method: "POST",
      body: JSON.stringify({ name: $("pModalName").value.trim(), url: $("pModalUrl").value.trim(), token: $("pModalToken").value })
    });
    toast(`Connected! Discovered ${(data.tools || []).length} tools (disabled by default for safety).`);
    closePluginModal();
    await loadMcpServers();
  } catch (err) { toast(err.message); }
  finally { btn.disabled = false; btn.textContent = "Connect & discover tools"; }
});
$("pluginSearch").addEventListener("input", renderPluginMarketplace);
document.querySelectorAll("#pluginCategories .filter-chip").forEach(b => b.addEventListener("click", () => {
  activePluginCat = b.dataset.pcat;
  document.querySelectorAll("#pluginCategories .filter-chip").forEach(x => x.classList.toggle("active", x === b));
  renderPluginMarketplace();
}));
$("refreshAllConnections").addEventListener("click", async () => {
  const [st, sv] = await Promise.all([loadGoogleWorkspaceStatus(), loadMcpServers({ skipRefresh: true })]);
  await refreshWorkspaceTools({ status: st, servers: sv });
  toast("Plugins refreshed.");
});

// Google Workspace status & tools
async function loadGoogleWorkspaceStatus() {
  const statusIds = { gmail: "gmailStatus", calendar: "calendarStatus", drive: "driveStatus" };
  try {
    const status = await api("/api/google/status");
    lastGoogleStatus = status;
    const connected = !!status.connected;
    const services = status.services || {};
    const okCount = Object.values(services).filter(x => x?.ok).length;
    $("workspaceBadge").textContent = !connected ? "Not connected" : okCount === 3 ? "Connected · Ready" : `${okCount}/3 ready`;
    $("workspaceBadge").classList.toggle("connected", connected && okCount === 3);
    $("navConnectionDot").hidden = !connected && !(lastMcpServers || []).some(s => s.connected);
    $("workspaceStatus").textContent = !connected ? "Your Google account is not connected." : okCount === 3 ? "Gmail, Calendar & Drive APIs ready." : `${3 - okCount} service(s) need attention.`;
    $("googleConnect").hidden = connected;
    $("googleDisconnect").hidden = !connected;
    for (const [k, id] of Object.entries(statusIds)) {
      const n = $(id), item = services[k];
      n.className = "service-health " + (!connected ? "" : item?.ok ? "ok" : "error");
      n.textContent = !connected ? "Not connected" : item?.ok ? "API ready" : (item?.message || "Check failed");
    }
    updatePluginsPill();
    renderPluginMarketplace();
    return status;
  } catch (err) {
    lastGoogleStatus = null;
    $("workspaceStatus").textContent = "Could not check Google status: " + err.message;
    updatePluginsPill();
    renderPluginMarketplace();
    return null;
  }
}
function handleWorkspaceRedirect() {
  const params = new URLSearchParams(location.search);
  const res = params.get("workspace");
  if (!res) return;
  toast(res === "connected" ? "Google Workspace connected (read-only)." : "Google connection was not completed.");
  params.delete("workspace");
  history.replaceState({}, "", location.pathname + (params.toString() ? "?" + params : "") + location.hash);
}
$("googleConnect").addEventListener("click", async () => {
  const b = $("googleConnect"); b.disabled = true; b.textContent = "Connecting…";
  try {
    const r = await api("/api/google/oauth/start", { method: "POST", body: "{}" });
    if (!r.url?.startsWith("https://accounts.google.com/")) throw Error("Invalid authorization URL.");
    location.assign(r.url);
  } catch (err) { toast(err.message); b.disabled = false; b.textContent = "Connect Google"; }
});
$("googleDisconnect").addEventListener("click", async () => {
  if (!confirm("Disconnect Google Workspace?")) return;
  try {
    await api("/api/google/disconnect", { method: "DELETE" });
    toast("Google Workspace disconnected.");
    const s = await loadGoogleWorkspaceStatus();
    await refreshWorkspaceTools({ status: s, servers: lastMcpServers });
  } catch (err) { toast(err.message); }
});

function renderToolCards(container, items, kind) {
  container.replaceChildren();
  if (!items?.length) { container.textContent = "No results found."; return; }
  for (const item of items) {
    const card = document.createElement("article"); card.className = "tool-result-card";
    const b = document.createElement("b"); b.textContent = item.subject || item.summary || item.name || "Item"; card.append(b);
    const lines = kind === "gmail" ? [`From: ${item.from || ""}`, item.date || "", item.snippet || ""] :
      kind === "calendar" ? [`${item.start || ""} → ${item.end || ""}`, item.location || "", item.description || ""] :
      [item.mimeType || "", item.modifiedTime || ""];
    lines.filter(Boolean).forEach(l => { const p = document.createElement("p"); p.textContent = l; card.append(p); });
    if (kind === "gmail" && item.id) {
      const btn = document.createElement("button"); btn.type = "button"; btn.className = "tool-inline-button"; btn.textContent = "Read";
      btn.addEventListener("click", () => runWorkspaceTool("gmail.get", { messageId: item.id }, $("gmailResults"), "message"));
      card.append(btn);
    }
    if (kind === "drive" && item.id && ["application/vnd.google-apps.document", "text/plain"].includes(item.mimeType)) {
      const btn = document.createElement("button"); btn.type = "button"; btn.className = "tool-inline-button"; btn.textContent = "Preview";
      btn.addEventListener("click", () => runWorkspaceTool("drive.preview", { fileId: item.id }, $("driveResults"), "message"));
      card.append(btn);
    }
    container.append(card);
  }
}
async function runWorkspaceTool(tool, args, target, kind) {
  target.textContent = "Working…";
  try {
    const r = (await api("/api/workspace/execute", { method: "POST", body: JSON.stringify({ tool, arguments: args }) })).result || {};
    if (kind === "message") {
      target.replaceChildren();
      const b = document.createElement("b"); b.textContent = r.subject || r.file?.name || "Preview";
      const p = document.createElement("p"); p.textContent = [r.from, r.date].filter(Boolean).join(" · ");
      const pre = document.createElement("pre"); pre.textContent = r.text || r.snippet || "No plain text.";
      target.append(b, p, pre);
    } else renderToolCards(target, r.messages || r.events || r.files || [], kind);
  } catch (err) { target.textContent = "Error: " + err.message; toast(err.message); }
}
async function refreshWorkspaceTools(opts = {}) {
  let anyReady = false;
  try {
    const [disc, perms] = await Promise.all([api("/api/workspace/tools"), api("/api/google/permissions")]);
    const srv = perms.services || {};
    $("permGmail").checked = srv.gmail !== false;
    $("permCalendar").checked = srv.calendar !== false;
    $("permDrive").checked = srv.drive !== false;
    const h = opts.status !== undefined ? opts.status : await loadGoogleWorkspaceStatus();
    ["gmail", "calendar", "drive"].forEach(k => {
      const ok = !!h?.services?.[k]?.ok;
      const box = $(k === "gmail" ? "permGmail" : k === "calendar" ? "permCalendar" : "permDrive");
      box.disabled = !disc.connected || !ok;
      document.querySelectorAll(`[data-tool-tab="${k}"]`).forEach(b => b.disabled = !(disc.connected && srv[k] !== false && ok));
    });
    anyReady = disc.connected && ["gmail", "calendar", "drive"].some(k => srv[k] !== false && h?.services?.[k]?.ok);
  } catch {}
  const servers = opts.servers ?? lastMcpServers ?? [];
  const mcpOk = servers.some(s => (s.tools || []).some(t => t.aiEnabled && t.readOnly));
  $("allowWorkspaceForReply").disabled = !anyReady && !mcpOk;
  if ($("allowWorkspaceForReply").disabled) $("allowWorkspaceForReply").checked = false;
}
document.querySelectorAll("[data-tool-tab]").forEach(b => b.addEventListener("click", () => {
  document.querySelectorAll("[data-tool-tab]").forEach(x => x.classList.toggle("active", x === b));
  document.querySelectorAll("[data-tool-pane]").forEach(x => x.hidden = x.dataset.toolPane !== b.dataset.toolTab);
}));
$("gmailSearchForm").addEventListener("submit", e => { e.preventDefault(); runWorkspaceTool("gmail.search", { query: $("gmailQuery").value.trim(), maxResults: 8 }, $("gmailResults"), "gmail"); });
$("loadCalendar").addEventListener("click", () => runWorkspaceTool("calendar.list", { days: Number($("calendarDays").value), maxResults: 20 }, $("calendarResults"), "calendar"));
$("driveSearchForm").addEventListener("submit", e => { e.preventDefault(); runWorkspaceTool("drive.search", { query: $("driveQuery").value.trim(), maxResults: 12 }, $("driveResults"), "drive"); });
$("refreshWorkspaceTools").addEventListener("click", () => refreshWorkspaceTools());
["permGmail", "permCalendar", "permDrive"].forEach(id => $(id).addEventListener("change", async () => {
  try {
    await api("/api/google/permissions", { method: "PUT", body: JSON.stringify({ services: { gmail: $("permGmail").checked, calendar: $("permCalendar").checked, drive: $("permDrive").checked } }) });
    toast("Permission updated.");
    await refreshWorkspaceTools({ status: lastGoogleStatus, servers: lastMcpServers });
  } catch (err) { toast(err.message); }
}));

// MCP servers list
function renderMcpServers(servers = []) {
  const host = $("mcpServerList"); host.replaceChildren();
  if (!servers.length) { host.innerHTML = "<p class='empty-history'>No external MCP servers connected yet.</p>"; return; }
  for (const s of servers) {
    const card = document.createElement("article"); card.className = "mcp-server-card";
    card.innerHTML = `<div class="mcp-server-head"><b>${escapeHtml(s.name)}</b><span class="mcp-state ${s.connected ? "ok" : ""}">${s.connected ? "Connected" : "Offline"}</span></div><p class="mcp-url">${escapeHtml(s.url)}</p>`;
    const toolsDiv = document.createElement("div");
    for (const t of s.tools || []) {
      const row = document.createElement("div"); row.className = "mcp-tool-row";
      row.innerHTML = `<div class="mcp-tool-info"><b>${escapeHtml(t.name)}</b><small>${escapeHtml(t.description || "No description")}</small></div>`;
      const ctl = document.createElement("div"); ctl.className = "mcp-tool-controls";
      const ro = document.createElement("input"); ro.type = "checkbox"; ro.checked = !!t.readOnly;
      const ai = document.createElement("input"); ai.type = "checkbox"; ai.checked = !!t.aiEnabled; ai.disabled = !ro.checked;
      ro.addEventListener("change", () => { ai.disabled = !ro.checked; if (!ro.checked) ai.checked = false; });
      const rl = document.createElement("label"); rl.append(ro, " Read-only");
      const al = document.createElement("label"); al.append(ai, " Allow AI");
      const sv = document.createElement("button"); sv.type = "button"; sv.className = "small-action"; sv.textContent = "Save";
      sv.addEventListener("click", async () => {
        try { await api(`/api/mcp/servers/${encodeURIComponent(s.id)}/tools`, { method: "PATCH", body: JSON.stringify({ name: t.name, readOnly: ro.checked, aiEnabled: ai.checked }) }); toast("Saved."); await loadMcpServers(); }
        catch (e) { toast(e.message); }
      });
      ctl.append(rl, al, sv); row.append(ctl);
      const det = document.createElement("details"); det.className = "mcp-call-box";
      det.innerHTML = `<summary>Run manually</summary><textarea rows="2">{}</textarea><button type="button" class="small-action">Review &amp; run</button><pre hidden></pre>`;
      det.querySelector("button").addEventListener("click", async () => {
        let parsed; try { parsed = JSON.parse(det.querySelector("textarea").value || "{}"); } catch { toast("Invalid JSON."); return; }
        if (!confirm(`Run external MCP tool ${t.name}?`)) return;
        const pre = det.querySelector("pre"); pre.hidden = false; pre.textContent = "Executing…";
        try { const r = await api(`/api/mcp/servers/${encodeURIComponent(s.id)}/call`, { method: "POST", body: JSON.stringify({ name: t.name, arguments: parsed, confirm: true }) }); pre.textContent = JSON.stringify(r.result, null, 2); }
        catch (e) { pre.textContent = "Error: " + e.message; }
      });
      row.append(det); toolsDiv.append(row);
    }
    const acts = document.createElement("div"); acts.className = "mcp-server-actions";
    const rf = document.createElement("button"); rf.type = "button"; rf.className = "small-action"; rf.textContent = "Refresh";
    rf.addEventListener("click", async () => { try { await api(`/api/mcp/servers/${encodeURIComponent(s.id)}/refresh`, { method: "POST", body: "{}" }); toast("Refreshed."); await loadMcpServers(); } catch (e) { toast(e.message); } });
    const rm = document.createElement("button"); rm.type = "button"; rm.className = "small-action danger"; rm.textContent = "Disconnect";
    rm.addEventListener("click", async () => { if (!confirm(`Remove ${s.name}?`)) return; try { await api(`/api/mcp/servers/${encodeURIComponent(s.id)}`, { method: "DELETE" }); toast("Removed."); await loadMcpServers(); } catch (e) { toast(e.message); } });
    acts.append(rf, rm); card.append(toolsDiv, acts); host.append(card);
  }
}
async function loadMcpServers(opts = {}) {
  try {
    const servers = (await api("/api/mcp/servers")).servers || [];
    lastMcpServers = servers;
    renderMcpServers(servers);
    updatePluginsPill();
    renderPluginMarketplace();
    if (!opts.skipRefresh) await refreshWorkspaceTools({ status: lastGoogleStatus, servers });
    return servers;
  } catch (e) { $("mcpServerList").textContent = "MCP unavailable: " + e.message; return []; }
}
$("mcpConnectForm").addEventListener("submit", async e => {
  e.preventDefault();
  const b = $("mcpConnectButton"); b.disabled = true; b.textContent = "Connecting…";
  try {
    const d = await api("/api/mcp/servers", { method: "POST", body: JSON.stringify({ name: $("mcpName").value.trim(), url: $("mcpUrl").value.trim(), token: $("mcpToken").value }) });
    $("mcpConnectForm").reset();
    toast(`Connected! ${(d.tools || []).length} tools discovered.`);
    await loadMcpServers();
  } catch (err) { toast(err.message); }
  finally { b.disabled = false; b.textContent = "Connect & discover tools"; }
});
$("refreshMcpServers").addEventListener("click", () => loadMcpServers());

// ============================================================
// File Attachments (Images & PDF text extraction)
// ============================================================
async function extractPdfText(file) {
  const lib = await import("https://cdnjs.cloudflare.com/ajax/libs/pdf.js/4.4.168/pdf.min.mjs");
  lib.GlobalWorkerOptions.workerSrc = "https://cdnjs.cloudflare.com/ajax/libs/pdf.js/4.4.168/pdf.worker.min.mjs";
  const pdf = await lib.getDocument({ data: await file.arrayBuffer() }).promise;
  let out = "";
  for (let n = 1; n <= Math.min(pdf.numPages, 20); n++) {
    const page = await pdf.getPage(n);
    const content = await page.getTextContent();
    out += content.items.map(x => x.str).join(" ") + "\n";
  }
  return out.slice(0, 24000);
}
function renderAttachments() {
  const host = $("attachmentPreview"); host.replaceChildren();
  pendingFiles.forEach((item, idx) => {
    const chip = document.createElement("span"); chip.className = "attachment-chip";
    chip.textContent = item.file.name;
    const x = document.createElement("button"); x.type = "button"; x.textContent = "×";
    x.addEventListener("click", () => { pendingFiles.splice(idx, 1); renderAttachments(); updateModelPill(); });
    chip.append(x); host.append(chip);
  });
}
async function addFiles(fileList) {
  const allowed = new Set(["image/png", "image/jpeg", "image/webp", "image/gif"]);
  let addedImg = false;
  for (const file of Array.from(fileList || [])) {
    if (pendingFiles.length >= 5) { toast("Attach up to 5 files per message."); break; }
    if (file.size > 3 * 1024 * 1024) { toast(`${file.name} exceeds 3 MB limit.`); continue; }
    try {
      const isPdf = file.type === "application/pdf" || /\.pdf$/i.test(file.name);
      if (file.type.startsWith("image/")) {
        if (!allowed.has(file.type)) { toast("Use PNG, JPEG, WebP, or GIF."); continue; }
        const data = await new Promise((res, rej) => { const r = new FileReader(); r.onload = () => res(r.result); r.onerror = rej; r.readAsDataURL(file); });
        pendingFiles.push({ file, type: "image", data }); addedImg = true;
      } else if (isPdf || /\.(txt|md|csv)$/i.test(file.name)) {
        const content = isPdf ? await extractPdfText(file) : await file.text();
        pendingFiles.push({ file, type: "text", content: content.slice(0, 24000) });
      } else toast("Unsupported file: " + file.name);
    } catch (e) { toast(`Could not read ${file.name}: ${e.message}`); }
  }
  renderAttachments();
  updateModelPill();
  if (addedImg && $("modelMode").value === "auto") {
    const q = buildCandidateQueue($("prompt").value, true, false, false);
    if (q[0]) toast(`Auto-switched to Vision: ${q[0].provider} · ${q[0].modelId.split("/").pop()}`);
  }
}
$("attachFile").addEventListener("click", () => $("fileInput").click());
$("cameraButton").addEventListener("click", () => $("cameraInput").click());
$("fileInput").addEventListener("change", e => { addFiles(e.target.files); e.target.value = ""; });
$("cameraInput").addEventListener("change", e => { addFiles(e.target.files); e.target.value = ""; });

// ============================================================
// Chat Rendering, Actions & Stop/Regenerate/Edit
// ============================================================
function renderMessage(msg, opts = {}) {
  $("welcome").hidden = true;
  const row = document.createElement("div");
  row.className = "message " + msg.role;

  if (msg.role === "user") {
    const wrap = document.createElement("div"); wrap.className = "user-bubble-wrap";
    const editBtn = document.createElement("button"); editBtn.type = "button"; editBtn.className = "msg-edit-btn"; editBtn.title = "Edit message"; editBtn.textContent = "✎";
    editBtn.addEventListener("click", () => { if (!busy) { $("prompt").value = msg.content; $("prompt").focus(); toast("Loaded into composer."); } });
    const bubble = document.createElement("div"); bubble.className = "user-bubble"; bubble.textContent = msg.content;
    for (const att of msg.attachments || []) {
      if (att.type === "image" && att.data) {
        const img = document.createElement("img"); img.className = "message-attachment"; img.src = att.data; img.alt = att.file?.name || "Photo"; bubble.append(img);
      } else if (att.type === "text") {
        const l = document.createElement("div"); l.style.cssText = "font-size:10px;opacity:.85;margin-top:5px"; l.textContent = "▤ " + (att.file?.name || "document"); bubble.append(l);
      }
    }
    wrap.append(editBtn, bubble); row.append(wrap);
  } else {
    const head = document.createElement("div"); head.className = "assistant-head";
    head.innerHTML = `<img src="./nexus-logo.png" alt="NEXUS"><b>NEXUS</b>${msg.meta ? `<span class="meta">${escapeHtml(msg.meta)}</span>` : ""}`;
    row.append(head);

    if (opts.thinkingLabel) {
      const pill = document.createElement("div"); pill.className = "thinking-pill";
      pill.innerHTML = `<i></i><i></i><i></i><span>${escapeHtml(opts.thinkingLabel)}</span>`;
      row.append(pill);
    } else {
      const body = document.createElement("div"); body.className = "assistant-body";
      body.innerHTML = renderMarkdown(msg.content);
      body.querySelectorAll(".copy-code-btn").forEach(btn => btn.addEventListener("click", () => {
        const code = btn.closest(".code-block")?.querySelector("code")?.textContent || "";
        navigator.clipboard?.writeText(code).then(() => toast("Code copied!")).catch(() => toast("Copy failed."));
      }));
      row.append(body);

      // Generated Image Card
      if (msg.generatedImageUrl) {
        const card = document.createElement("div"); card.className = "gen-image-card";
        card.innerHTML = `<img src="${msg.generatedImageUrl}" alt="${escapeHtml(msg.imagePrompt || "Generated image")}">
          <div class="gen-image-actions">
            <button type="button" class="msg-act-btn retry" data-act="dl">↓ Download</button>
            <button type="button" class="msg-act-btn" data-act="share">↗ Share</button>
            ${msg.imagePrompt ? `<button type="button" class="msg-act-btn" data-act="regen">↻ New image</button>` : ""}
          </div>`;
        card.querySelector("[data-act='dl']").addEventListener("click", () => {
          const a = document.createElement("a"); a.href = msg.generatedImageUrl; a.download = `NEXUS_IMG_${fileStamp()}.${msg.imageExt || "jpg"}`; a.click();
        });
        card.querySelector("[data-act='share']").addEventListener("click", async () => {
          try {
            if (navigator.canShare && msg.imageBlob) {
              const f = new File([msg.imageBlob], `NEXUS_IMG.${msg.imageExt || "jpg"}`, { type: msg.imageBlob.type });
              if (navigator.canShare({ files: [f] })) { await navigator.share({ files: [f], title: "NEXUS AI Image" }); return; }
            }
            toast("Use Download button to save & share this image.");
          } catch {}
        });
        card.querySelector("[data-act='regen']")?.addEventListener("click", () => {
          if (!busy) runImageGeneration(msg.imagePrompt, `Generate image: ${msg.imagePrompt}`);
        });
        row.append(card);
      }

      // Exported file chips
      if (msg.exportedFiles?.length) {
        const chips = document.createElement("div"); chips.className = "export-chips";
        msg.exportedFiles.forEach(ef => {
          const b = document.createElement("button"); b.type = "button";
          b.className = "export-chip " + (ef.label === "PDF" ? "pdf" : "excel");
          b.textContent = `${ef.label === "PDF" ? "▤" : "▦"} Export ${ef.label} again`;
          b.addEventListener("click", () => ef.label === "PDF" ? exportPdf(ef.sourceContent) : exportExcelCsv(ef.sourceContent));
          chips.append(b);
        });
        row.append(chips);
      }

      // Message action bar
      const canExport = !msg.generatedImageUrl && !msg.exportedFiles?.length && !String(msg.content).startsWith("Request failed:") && (msg.content || "").length >= 12;
      const acts = document.createElement("div"); acts.className = "msg-actions";
      const addAct = (label, cls, fn) => {
        const b = document.createElement("button"); b.type = "button"; b.className = `msg-act-btn ${cls}`; b.textContent = label;
        b.addEventListener("click", fn); acts.append(b);
      };
      addAct("🔊 Listen", "", () => speakText(msg.content, true));
      addAct("⧉ Copy", "", () => navigator.clipboard?.writeText(msg.content).then(() => toast("Reply copied!")));
      addAct("↗ Share", "", async () => {
        if (navigator.share) { try { await navigator.share({ text: msg.content }); return; } catch {} }
        navigator.clipboard?.writeText(msg.content).then(() => toast("Copied to share!"));
      });
      if (canExport) {
        addAct("▤ PDF", "pdf", () => exportPdf(msg.content));
        addAct("▦ Excel", "excel", () => exportExcelCsv(msg.content));
      }
      if (opts.showRetry) {
        addAct("↻ Retry", "retry", regenerateLastReply);
      }
      row.append(acts);
    }
  }
  $("chat").append(row);
  window.scrollTo({ top: document.documentElement.scrollHeight, behavior: "smooth" });
  return row;
}

function setSendingUI(sending) {
  busy = sending;
  $("send").hidden = sending;
  $("stopGenBtn").hidden = !sending;
}
$("stopGenBtn").addEventListener("click", () => {
  if (activeAbort) { activeAbort.abort(); activeAbort = null; }
  setSendingUI(false);
  document.querySelectorAll(".thinking-pill").forEach(el => el.closest(".message")?.remove());
  toast("Stopped generating.");
});

function regenerateLastReply() {
  if (busy || !messages.length) return;
  const idx = messages.map(m => m.role).lastIndexOf("user");
  if (idx < 0) return;
  const lastUser = messages[idx];
  messages = messages.slice(0, idx);
  $("chat").replaceChildren();
  messages.forEach(m => renderMessage(m));
  $("prompt").value = lastUser.content;
  $("composer").requestSubmit();
}

async function runImageGeneration(imagePrompt, userPromptText) {
  const userMsg = { role: "user", content: userPromptText };
  messages.push(userMsg);
  renderMessage(userMsg);
  $("prompt").value = "";
  const pending = renderMessage({ role: "assistant", content: "", meta: "Pollinations · Free Image Gen" }, { thinkingLabel: "Generating image…" });
  setSendingUI(true);
  try {
    const img = await generateFreeImage(imagePrompt);
    pending.remove();
    const reply = {
      role: "assistant",
      content: `Here is your generated image for: "${imagePrompt}"`,
      meta: "Image Gen · Free",
      generatedImageUrl: img.objectUrl,
      imageBlob: img.blob,
      imageExt: img.ext,
      imagePrompt
    };
    messages.push(reply);
    renderMessage(reply);
  } catch (err) {
    pending.remove();
    const fail = { role: "assistant", content: `Image generation failed: ${err.message}`, meta: "Image Gen · Free" };
    messages.push(fail);
    renderMessage(fail);
    toast(err.message);
  } finally {
    setSendingUI(false);
  }
}

async function sendMessage(e) {
  e.preventDefault();
  if (busy) return;
  const displayText = ($("prompt").value || "").trim() || (pendingFiles.length ? "Please analyse the attached file(s)." : "");
  if (!displayText) return;
  const attachments = pendingFiles.slice();
  const hasImage = attachments.some(x => x.type === "image");
  const hasDoc = attachments.some(x => x.type === "text");

  // Direct Web Quick Actions, PDF/Excel Export, Video Info, Free Image Gen
  if (!attachments.length) {
    const quick = tryWebQuickCommand(displayText);
    if (quick) {
      $("prompt").value = "";
      const u = { role: "user", content: displayText }, a = { role: "assistant", content: quick, meta: "Web Action · Instant" };
      messages.push(u, a); renderMessage(u); renderMessage(a);
      speakText(quick); return;
    }

    const prevAssistant = [...messages].reverse().find(m => m.role === "assistant" && m.content && !String(m.content).startsWith("Request failed:"));
    const expReq = detectExportRequest(displayText, !!prevAssistant);
    if (expReq && prevAssistant) {
      $("prompt").value = "";
      const files = [];
      const notes = [];
      if (expReq.wantPdf) { const f = exportPdf(prevAssistant.content); files.push({ ...f, sourceContent: prevAssistant.content }); notes.push(`**PDF** opened for saving (\`${f.name}\`)`); }
      if (expReq.wantExcel) { const f = exportExcelCsv(prevAssistant.content); files.push({ ...f, sourceContent: prevAssistant.content }); notes.push(`**Excel (CSV)** downloaded (\`${f.name}\`)`); }
      const u = { role: "user", content: displayText };
      const a = { role: "assistant", content: "Ban gaya!\n\n" + notes.join("\n"), meta: "Export · On-Device · Free", exportedFiles: files };
      messages.push(u, a); renderMessage(u); renderMessage(a); return;
    }

    if (isVideoGenRequest(displayText)) {
      $("prompt").value = "";
      const u = { role: "user", content: displayText };
      const a = {
        role: "assistant",
        content: "Video generation (Veo / Sora / Kling / Runway) ke liye paid API key lagti hai — Groq, Gemini Free aur OpenRouter `:free` mein free video generation available nahi hai.\n\n**Free alternatives abhi working:**\n- **Image / Photo generate karo** (e.g. \"ek futuristic car ki image banao\")\n- **PDF & Excel export karo** (kisi bhi reply ke neeche PDF/Excel tap karo)\n- Video script, shot list ya editing prompts banwa lo!",
        meta: "Capabilities · Info"
      };
      messages.push(u, a); renderMessage(u); renderMessage(a); return;
    }

    const imgPrompt = extractImagePrompt(displayText);
    if (imgPrompt) { await runImageGeneration(imgPrompt, displayText); return; }
  }

  const isAuto = ($("modelMode").value || "auto") === "auto";
  const wantsLiveWeb = getLiveWebEnabled() && LIVE_WEB_CUE_RE.test(displayText);
  if (!isAuto && !$("model").value) { toast("Select an available model first."); return; }

  const userMsg = { role: "user", content: displayText, attachments };
  messages.push(userMsg);
  $("prompt").value = ""; pendingFiles = []; renderAttachments(); updateModelPill();
  renderMessage(userMsg);

  const pending = renderMessage(
    { role: "assistant", content: "", meta: isAuto ? "Auto · Selecting best free model…" : `${$("provider").value} · ${$("model").value}` },
    { thinkingLabel: wantsLiveWeb ? "Searching the live web…" : "Thinking…" }
  );

  setSendingUI(true);
  activeAbort = new AbortController();
  const useTools = $("allowWorkspaceForReply").checked;
  const langRule = detectReplyLanguage(displayText);
  const apiText = `${displayText}\n\n[Current date & time: ${currentDateString()}]${langRule ? `\n\n[Response language preference: ${langRule}]` : ""}`;

  try {
    // Ensure all 3 providers loaded in Auto mode
    if (isAuto) {
      const missing = ["groq", "gemini", "openrouter"].filter(p => !providerModels[p]?.length);
      if (missing.length) {
        await Promise.allSettled(missing.map(p => fetchProviderModels(p)));
        updatePoolCounts();
      }
    }

    const candidates = isAuto
      ? buildCandidateQueue(displayText, hasImage, hasDoc, wantsLiveWeb)
      : [{ provider: $("provider").value, modelId: $("model").value, category: "MANUAL" }];

    if (!candidates.length) {
      throw Error(hasImage ? "No free vision model available right now." : "No free AI model available right now.");
    }

    const requestMessages = messages.slice(-40).map(m => ({ role: m.role, content: m.content }));
    requestMessages[requestMessages.length - 1].content = apiText;
    if (attachments.length) {
      requestMessages[requestMessages.length - 1].attachments = attachments.map(x =>
        x.type === "image" ? { type: "image_url", image_url: { url: x.data } } : { type: "text", text: `\n\n[Extracted file: ${x.file.name}]\n${x.content}` }
      );
    }

    let finalData = null, used = candidates[0], lastErr = null;
    for (let i = 0; i < candidates.length; i++) {
      const cand = candidates[i];
      used = cand;
      const metaEl = pending.querySelector(".meta");
      const label = `${cand.provider} · ${cand.modelId.split("/").pop()}${isAuto ? ` · Auto: ${TASK_BADGE[cand.category]}` : ""}${i > 0 ? " · fallback" : ""}`;
      if (metaEl) metaEl.textContent = label;
      else pending.querySelector(".assistant-head")?.insertAdjacentHTML("beforeend", `<span class="meta">${escapeHtml(label)}</span>`);
      try {
        const d = await api("/api/chat", {
          method: "POST",
          signal: activeAbort.signal,
          body: JSON.stringify({
            provider: cand.provider,
            model: cand.modelId,
            messages: requestMessages,
            workspaceToolsEnabled: useTools,
            clientWebGrounded: !getLiveWebEnabled()
          })
        });
        if (d.reply && d.reply.trim()) { finalData = d; break; }
        lastErr = Error(`Empty reply from ${cand.provider} · ${cand.modelId}`);
      } catch (err) {
        if (err.name === "AbortError") throw err;
        lastErr = err;
        const msg = (err.message || "").toLowerCase();
        if (msg.includes("session expired") || msg.includes("not signed in")) throw err;
        if (!isAuto || i === candidates.length - 1) throw err;
      }
    }

    if (!finalData) throw (lastErr || Error("No available AI model responded."));
    pending.remove();
    const toolsUsed = [...new Set(finalData.toolsUsed || [])];
    const meta = `${used.provider} · ${used.modelId.split("/").pop()}${isAuto ? ` · Auto: ${TASK_BADGE[used.category]}` : ""}${toolsUsed.length ? " · Tools: " + toolsUsed.join(", ") : ""}`;
    const reply = { role: "assistant", content: finalData.reply, meta };
    messages.push(reply);
    renderMessage(reply, { showRetry: true });
    speakText(finalData.reply);
    try { await saveCurrentChat(used.provider, used.modelId); } catch (e) { toast("Cloud save failed: " + e.message); }
    notifyTaskComplete();
  } catch (err) {
    pending.remove();
    if (err.name !== "AbortError") {
      const fail = { role: "assistant", content: "Request failed: " + err.message };
      messages.push(fail);
      renderMessage(fail, { showRetry: true });
      toast(err.message);
    }
  } finally {
    activeAbort = null;
    setSendingUI(false);
    $("allowWorkspaceForReply").checked = false;
    if (currentPage === "chat") $("prompt").focus();
  }
}

$("composer").addEventListener("submit", sendMessage);
$("prompt").addEventListener("keydown", e => { if (e.key === "Enter" && !e.shiftKey) { e.preventDefault(); $("composer").requestSubmit(); } });
$("prompt").addEventListener("input", () => {
  $("prompt").style.height = "auto";
  $("prompt").style.height = Math.min($("prompt").scrollHeight, 110) + "px";
  updateModelPill();
});
document.querySelectorAll("[data-prompt]").forEach(b => b.addEventListener("click", () => {
  $("prompt").value = b.dataset.prompt;
  $("prompt").focus();
  updateModelPill();
}));

function notifyTaskComplete() {
  if (!$("notifyDone")?.checked || !document.hidden || !("Notification" in window) || Notification.permission !== "granted") return;
  const opts = { body: "Your NEXUS AI reply is ready.", icon: "./icon-192.png", tag: "nexus-done" };
  if (navigator.serviceWorker?.controller) navigator.serviceWorker.ready.then(r => r.showNotification("NEXUS AI · Task complete", opts)).catch(() => new Notification("NEXUS AI · Task complete", opts));
  else new Notification("NEXUS AI · Task complete", opts);
}

// ============================================================
// Cloud Chat History (same Firestore schema as Android!)
// ============================================================
function newChat() {
  if (busy) return;
  messages = []; pendingFiles = []; renderAttachments();
  currentChatId = makeId(); currentChatSaved = false;
  $("chat").replaceChildren();
  $("welcome").hidden = false;
  $("prompt").value = "";
  updateModelPill();
  document.querySelectorAll(".history-item").forEach(x => x.classList.remove("active"));
}
$("newChat").addEventListener("click", () => { newChat(); setPage("chat"); });
$("clear").addEventListener("click", newChat);

async function saveCurrentChat(usedProv, usedModel) {
  if (!currentUser || !currentChatId || !messages.length) return;
  const cleanMsgs = messages.slice(-80).map(m => ({ role: m.role, content: m.content || "" }));
  const title = (cleanMsgs.find(m => m.role === "user")?.content || "New conversation").replace(/\s+/g, " ").slice(0, 58);
  const payload = {
    title, messages: cleanMsgs,
    provider: usedProv || $("provider").value,
    model: usedModel || $("model").value,
    updatedAt: serverTimestamp()
  };
  if (!currentChatSaved) payload.createdAt = serverTimestamp();
  await setDoc(doc(db, "users", currentUser.uid, "chats", currentChatId), payload, { merge: true });
  currentChatSaved = true;
  await loadHistory(currentChatId);
}

function renderHistoryList(activeId = null) {
  const list = $("historyList"); list.replaceChildren();
  const q = ($("historySearch").value || "").trim().toLowerCase();
  const items = historyCache.filter(x => !q || (x.title || "").toLowerCase().includes(q) || (x.provider || "").toLowerCase().includes(q));
  if (!items.length) { list.innerHTML = "<p class='empty-history'>No matching conversations.</p>"; return; }
  items.forEach(item => {
    const wrap = document.createElement("div"); wrap.className = "history-row";
    const open = document.createElement("button"); open.type = "button";
    open.className = "history-item" + (item.id === activeId ? " active" : "");
    open.textContent = item.title || "New conversation";
    open.addEventListener("click", () => openChat(item.id));
    const del = document.createElement("button"); del.type = "button"; del.className = "delete-chat"; del.textContent = "×";
    del.addEventListener("click", async () => {
      if (!confirm("Delete this cloud conversation?")) return;
      try { await deleteDoc(doc(db, "users", currentUser.uid, "chats", item.id)); if (currentChatId === item.id) newChat(); await loadHistory(currentChatId); }
      catch (e) { toast(e.message); }
    });
    wrap.append(open, del); list.append(wrap);
  });
}
async function loadHistory(activeId = null) {
  if (!currentUser) return;
  try {
    const snap = await getDocs(query(collection(db, "users", currentUser.uid, "chats"), orderBy("updatedAt", "desc"), limit(50)));
    historyCache = snap.docs.map(d => ({ id: d.id, ...d.data() }));
    renderHistoryList(activeId);
  } catch (e) { $("historyList").innerHTML = "<p class='empty-history'>Could not load history.</p>"; }
}
async function openChat(id) {
  if (busy) return;
  try {
    const snap = await getDoc(doc(db, "users", currentUser.uid, "chats", id));
    if (!snap.exists()) throw Error("Conversation not found.");
    const data = snap.data();
    currentChatId = id; currentChatSaved = true;
    messages = Array.isArray(data.messages) ? data.messages : [];
    $("chat").replaceChildren();
    $("welcome").hidden = messages.length > 0;
    messages.forEach(m => renderMessage({ ...m, meta: m.role === "assistant" ? `${data.provider || ""} · ${data.model || ""}` : "" }));
    setPage("chat");
    renderHistoryList(id);
  } catch (e) { toast(e.message); }
}
$("historySearch").addEventListener("input", () => renderHistoryList(currentChatId));
$("refreshHistory").addEventListener("click", () => loadHistory(currentChatId));

// ============================================================
// Auth State Listener & Bootstrap
// ============================================================
function showProfile(user) {
  const name = user.displayName || user.email?.split("@")[0] || "NEXUS User";
  $("welcomeName").textContent = name.split(/\s+/)[0];
  $("profileName").textContent = name;
  $("profileEmail").textContent = user.email || "";
  $("profileFallback").textContent = (name.trim()[0] || "N").toUpperCase();
  if (user.photoURL) {
    $("profilePhoto").src = user.photoURL;
    $("profilePhoto").hidden = false;
    $("profileFallback").hidden = true;
    $("profilePhoto").onerror = () => { $("profilePhoto").hidden = true; $("profileFallback").hidden = false; };
  } else {
    $("profilePhoto").hidden = true;
    $("profileFallback").hidden = false;
  }
}

onAuthStateChanged(auth, async user => {
  currentUser = user || null;
  hideSplash();
  if (!user) {
    disableWakeWord(); stopListening(false);
    if ("speechSynthesis" in window) speechSynthesis.cancel();
    $("authScreen").hidden = false;
    $("appScreen").hidden = true;
    $("composerWrap").hidden = true;
    messages = []; pendingFiles = []; historyCache = [];
    currentChatId = null; currentChatSaved = false;
    $("chat").replaceChildren();
    renderAttachments();
    return;
  }
  $("authScreen").hidden = true;
  $("appScreen").hidden = false;
  $("composerWrap").hidden = false;
  showProfile(user);
  renderPluginMarketplace();
  setPage("chat");
  newChat();
  handleWorkspaceRedirect();
  await Promise.all([loadHistory(currentChatId), checkBackend(), preloadAllProviders()]);
  if (currentUser !== user) return;
  const [st, sv] = await Promise.all([loadGoogleWorkspaceStatus(), loadMcpServers({ skipRefresh: true })]);
  if (currentUser !== user) return;
  await refreshWorkspaceTools({ status: st, servers: sv });
});

// PWA Install Button
let nexusInstallPrompt = null;
const installBtn = $("installAppButton");
function isInstalled() { return matchMedia("(display-mode: standalone)").matches || navigator.standalone === true; }
function refreshInstall() { if (installBtn) installBtn.hidden = isInstalled() || !nexusInstallPrompt; }
window.addEventListener("beforeinstallprompt", e => { e.preventDefault(); nexusInstallPrompt = e; refreshInstall(); });
window.addEventListener("appinstalled", () => { nexusInstallPrompt = null; refreshInstall(); });
installBtn?.addEventListener("click", async () => {
  if (!nexusInstallPrompt) return;
  const p = nexusInstallPrompt; nexusInstallPrompt = null; refreshInstall();
  try { await p.prompt(); await p.userChoice; } catch {}
});

if ("serviceWorker" in navigator) window.addEventListener("load", () => navigator.serviceWorker.register("./sw.js").catch(() => {}));
setAuthMode("signin");
initPreferences();
renderPluginMarketplace();
setTimeout(hideSplash, 2600);
