package com.nexusai.app.data

import androidx.compose.ui.graphics.Color

enum class PluginCategory(val label: String) {
    ALL("All"),
    CONNECTED("Connected"),
    GOOGLE("Google"),
    SOCIAL("Social & Media"),
    WORK("Productivity"),
    DEV("Developer")
}

enum class PluginConnectType {
    GOOGLE_OAUTH,
    DEVICE_BUILTIN,
    REMOTE_MCP
}

data class PluginDefinition(
    val id: String,
    val name: String,
    val shortBadge: String,
    val tagline: String,
    val category: PluginCategory,
    val connectType: PluginConnectType,
    val accentStart: Color,
    val accentEnd: Color,
    val badgeTag: String,
    val defaultUrl: String = "",
    val tokenLabel: String = "Bearer token / API key",
    val tokenHint: String = "Paste your token",
    val setupUrl: String = "",
    val setupSteps: String = "",
    val quickLaunchCommand: String? = null,
    val serviceKey: String? = null // "gmail" | "calendar" | "drive"
)

object PluginCatalog {
    val all: List<PluginDefinition> = listOf(
        // Built-in Google Workspace (1-tap OAuth via existing backend)
        PluginDefinition(
            id = "gmail",
            name = "Gmail",
            shortBadge = "M",
            tagline = "Search, read & summarize your inbox",
            category = PluginCategory.GOOGLE,
            connectType = PluginConnectType.GOOGLE_OAUTH,
            accentStart = Color(0xFFEA4335),
            accentEnd = Color(0xFFFF7A66),
            badgeTag = "1-Tap OAuth",
            serviceKey = "gmail"
        ),
        PluginDefinition(
            id = "calendar",
            name = "Google Calendar",
            shortBadge = "31",
            tagline = "View upcoming meetings & schedule",
            category = PluginCategory.GOOGLE,
            connectType = PluginConnectType.GOOGLE_OAUTH,
            accentStart = Color(0xFF2B7BFF),
            accentEnd = Color(0xFF60A5FA),
            badgeTag = "1-Tap OAuth",
            serviceKey = "calendar"
        ),
        PluginDefinition(
            id = "drive",
            name = "Google Drive",
            shortBadge = "▲",
            tagline = "Find files & preview Docs or notes",
            category = PluginCategory.GOOGLE,
            connectType = PluginConnectType.GOOGLE_OAUTH,
            accentStart = Color(0xFF10B981),
            accentEnd = Color(0xFF34D399),
            badgeTag = "1-Tap OAuth",
            serviceKey = "drive"
        ),
        // Built-in Android Device Controls
        PluginDefinition(
            id = "phone_control",
            name = "Phone Control",
            shortBadge = "⚡",
            tagline = "Torch, volume, timers, battery & open apps",
            category = PluginCategory.WORK,
            connectType = PluginConnectType.DEVICE_BUILTIN,
            accentStart = Color(0xFF0891B2),
            accentEnd = Color(0xFF38E1F2),
            badgeTag = "Built-in"
        ),
        // Universal bridge powering Instagram, YouTube, Slack, Spotify & 8,000+ apps
        PluginDefinition(
            id = "zapier",
            name = "Zapier MCP",
            shortBadge = "Z",
            tagline = "Connect 8,000+ apps with one MCP token",
            category = PluginCategory.WORK,
            connectType = PluginConnectType.REMOTE_MCP,
            accentStart = Color(0xFFFF4F00),
            accentEnd = Color(0xFFFF8547),
            badgeTag = "Popular",
            defaultUrl = "https://mcp.zapier.com/api/v1/connect",
            tokenLabel = "Zapier connection token",
            tokenHint = "Paste your Zapier MCP token",
            setupUrl = "https://mcp.zapier.com/",
            setupSteps = "Sign in to mcp.zapier.com, enable the apps you want (Instagram, YouTube, Slack, Sheets, etc.), then copy your Connection Token and paste it below."
        ),
        // Social & Media
        PluginDefinition(
            id = "youtube",
            name = "YouTube",
            shortBadge = "▶",
            tagline = "Search videos, manage channel via MCP",
            category = PluginCategory.SOCIAL,
            connectType = PluginConnectType.REMOTE_MCP,
            accentStart = Color(0xFFFF0033),
            accentEnd = Color(0xFFFF5E7E),
            badgeTag = "Zapier / MCP",
            defaultUrl = "https://mcp.zapier.com/api/v1/connect",
            tokenLabel = "Zapier / MCP bearer token",
            tokenHint = "Paste your MCP token",
            setupUrl = "https://mcp.zapier.com/",
            setupSteps = "Direct YouTube OAuth isn't hosted on this backend yet. Enable YouTube actions inside Zapier MCP (or any HTTPS YouTube MCP server) and paste its token here.",
            quickLaunchCommand = "open YouTube"
        ),
        PluginDefinition(
            id = "instagram",
            name = "Instagram",
            shortBadge = "IG",
            tagline = "Posts, insights & DMs via MCP bridge",
            category = PluginCategory.SOCIAL,
            connectType = PluginConnectType.REMOTE_MCP,
            accentStart = Color(0xFFE1306C),
            accentEnd = Color(0xFFF77737),
            badgeTag = "Zapier / MCP",
            defaultUrl = "https://mcp.zapier.com/api/v1/connect",
            tokenLabel = "Zapier / MCP bearer token",
            tokenHint = "Paste your MCP token",
            setupUrl = "https://mcp.zapier.com/",
            setupSteps = "Instagram requires a Meta Business app or MCP bridge. Enable Instagram inside Zapier MCP (or your own HTTPS MCP server) and paste the token here.",
            quickLaunchCommand = "open Instagram"
        ),
        PluginDefinition(
            id = "spotify",
            name = "Spotify",
            shortBadge = "♪",
            tagline = "Playlists & playback via MCP bridge",
            category = PluginCategory.SOCIAL,
            connectType = PluginConnectType.REMOTE_MCP,
            accentStart = Color(0xFF1DB954),
            accentEnd = Color(0xFF4CE080),
            badgeTag = "Zapier / MCP",
            defaultUrl = "https://mcp.zapier.com/api/v1/connect",
            tokenLabel = "Zapier / MCP bearer token",
            tokenHint = "Paste your MCP token",
            setupUrl = "https://mcp.zapier.com/",
            setupSteps = "Enable Spotify inside Zapier MCP (or a custom HTTPS Spotify MCP endpoint) and paste the bearer token below.",
            quickLaunchCommand = "open Spotify"
        ),
        // Productivity
        PluginDefinition(
            id = "notion",
            name = "Notion",
            shortBadge = "N",
            tagline = "Search pages, notes & databases",
            category = PluginCategory.WORK,
            connectType = PluginConnectType.REMOTE_MCP,
            accentStart = Color(0xFF374151),
            accentEnd = Color(0xFF6B7280),
            badgeTag = "Official MCP",
            defaultUrl = "https://mcp.notion.com/mcp",
            tokenLabel = "Notion bearer / MCP token",
            tokenHint = "Paste your token",
            setupUrl = "https://developers.notion.com/guides/mcp/get-started-with-mcp",
            setupSteps = "Uses Notion's official Streamable HTTP endpoint. If your workspace requires browser OAuth instead of a Bearer token, connect Notion through Zapier MCP."
        ),
        PluginDefinition(
            id = "slack",
            name = "Slack",
            shortBadge = "#",
            tagline = "Read channels & summaries via MCP",
            category = PluginCategory.WORK,
            connectType = PluginConnectType.REMOTE_MCP,
            accentStart = Color(0xFF611F69),
            accentEnd = Color(0xFF9C42A6),
            badgeTag = "Zapier / MCP",
            defaultUrl = "https://mcp.zapier.com/api/v1/connect",
            tokenLabel = "Zapier / MCP bearer token",
            tokenHint = "Paste your MCP token",
            setupUrl = "https://mcp.zapier.com/",
            setupSteps = "Connect Slack inside Zapier MCP (or enter your team's HTTPS Slack MCP server URL) and paste the bearer token below."
        ),
        // Developer
        PluginDefinition(
            id = "github",
            name = "GitHub",
            shortBadge = "GH",
            tagline = "Repos, issues, PRs & Actions (read-only)",
            category = PluginCategory.DEV,
            connectType = PluginConnectType.REMOTE_MCP,
            accentStart = Color(0xFF24292F),
            accentEnd = Color(0xFF57606A),
            badgeTag = "Official MCP",
            defaultUrl = "https://api.githubcopilot.com/mcp/readonly",
            tokenLabel = "GitHub Personal Access Token",
            tokenHint = "ghp_… or github_pat_…",
            setupUrl = "https://github.com/settings/tokens",
            setupSteps = "Create a read-only fine-grained GitHub Personal Access Token (PAT) and paste it below. Uses GitHub's official read-only remote MCP endpoint."
        ),
        PluginDefinition(
            id = "linear",
            name = "Linear",
            shortBadge = "L",
            tagline = "Issues, cycles & projects (read-only)",
            category = PluginCategory.DEV,
            connectType = PluginConnectType.REMOTE_MCP,
            accentStart = Color(0xFF5E6AD2),
            accentEnd = Color(0xFF8B95F6),
            badgeTag = "Official MCP",
            defaultUrl = "https://mcp.linear.app/mcp/readonly",
            tokenLabel = "Linear API key (Read permission)",
            tokenHint = "lin_api_…",
            setupUrl = "https://linear.app/settings/api",
            setupSteps = "Create a Linear API key with Read permission and paste it below. Connects directly to Linear's official read-only MCP endpoint."
        ),
        PluginDefinition(
            id = "context7",
            name = "Context7 Docs",
            shortBadge = "C7",
            tagline = "Live up-to-date library documentation",
            category = PluginCategory.DEV,
            connectType = PluginConnectType.REMOTE_MCP,
            accentStart = Color(0xFF059669),
            accentEnd = Color(0xFF34D399),
            badgeTag = "Official MCP",
            defaultUrl = "https://mcp.context7.com/mcp",
            tokenLabel = "Context7 API key (optional)",
            tokenHint = "Optional for higher limits",
            setupUrl = "https://context7.com/",
            setupSteps = "Connects straight to Context7's hosted Streamable HTTP MCP server for live docs lookup while coding. API key is optional."
        ),
        // Custom Server
        PluginDefinition(
            id = "custom_mcp",
            name = "Custom HTTPS MCP",
            shortBadge = "+",
            tagline = "Connect any Streamable HTTP MCP server",
            category = PluginCategory.DEV,
            connectType = PluginConnectType.REMOTE_MCP,
            accentStart = Color(0xFF4F46E5),
            accentEnd = Color(0xFF06B6D4),
            badgeTag = "Custom",
            defaultUrl = "",
            tokenLabel = "Bearer token (optional)",
            tokenHint = "Optional auth token",
            setupSteps = "Enter any public HTTPS Streamable HTTP MCP endpoint (e.g. https://your-server.com/mcp). Private/localhost IPs are blocked for security."
        )
    )
}
