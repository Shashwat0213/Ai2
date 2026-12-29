package com.nexusai.app

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexusai.app.data.AppPage
import com.nexusai.app.data.AppPreferences
import com.nexusai.app.data.AttachmentItem
import com.nexusai.app.data.CalendarEventItem
import com.nexusai.app.data.ChatMessage
import com.nexusai.app.data.ChatSummary
import com.nexusai.app.data.DriveFileItem
import com.nexusai.app.data.ExportedFile
import com.nexusai.app.data.FirebaseClient
import com.nexusai.app.data.GmailMessageItem
import com.nexusai.app.data.GoogleWorkspaceStatus
import com.nexusai.app.data.McpServerItem
import com.nexusai.app.data.ModelInfo
import com.nexusai.app.data.NexusApiClient
import com.nexusai.app.data.PreferencesStore
import com.nexusai.app.data.ToolPreview
import com.nexusai.app.data.UserSession
import com.nexusai.app.data.WorkspacePermissions
import com.nexusai.app.native.AppUpdateHelper
import com.nexusai.app.native.AppUpdateInfo
import com.nexusai.app.native.DocumentExportHelper
import com.nexusai.app.native.FileHelper
import com.nexusai.app.native.GoogleSignInHelper
import com.nexusai.app.native.ImageGenHelper
import com.nexusai.app.native.LanguageHelper
import com.nexusai.app.native.LiveWebHelper
import com.nexusai.app.native.ModelRoute
import com.nexusai.app.native.NexusVoiceService
import com.nexusai.app.native.NotificationHelper
import com.nexusai.app.native.PhoneActionHelper
import com.nexusai.app.native.TaskCategory
import com.nexusai.app.native.VoiceAssistant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

data class NexusUiState(
    val session: UserSession? = null,
    val authModeSignup: Boolean = false,
    val authBusy: Boolean = false,
    val authMessage: String = "",
    val authIsError: Boolean = true,

    val currentPage: AppPage = AppPage.CHAT,
    val backendStatus: String = "Connecting…",
    val backendOnline: Boolean = false,
    val prefs: AppPreferences = AppPreferences(),

    val allModels: List<ModelInfo> = emptyList(),
    val providerModels: Map<String, List<ModelInfo>> = emptyMap(),
    val loadingModels: Boolean = false,
    val showModelSheet: Boolean = false,

    val currentChatId: String = UUID.randomUUID().toString(),
    val currentChatCreatedAt: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val pendingAttachments: List<AttachmentItem> = emptyList(),
    val promptDraft: String = "",
    val sending: Boolean = false,
    val allowToolsForReply: Boolean = false,
    val history: List<ChatSummary> = emptyList(),
    val historySearch: String = "",
    val loadingHistory: Boolean = false,

    val workspaceStatus: GoogleWorkspaceStatus? = null,
    val workspacePerms: WorkspacePermissions = WorkspacePermissions(),
    val gmailResults: List<GmailMessageItem> = emptyList(),
    val gmailPreview: ToolPreview? = null,
    val calendarResults: List<CalendarEventItem> = emptyList(),
    val calendarDays: Int = 14,
    val driveResults: List<DriveFileItem> = emptyList(),
    val drivePreview: ToolPreview? = null,
    val toolBusy: Boolean = false,
    val workspaceToolMessage: String? = null,
    val permSaving: Boolean = false,

    val mcpServers: List<McpServerItem> = emptyList(),
    val loadingMcp: Boolean = false,
    val mcpConnecting: Boolean = false,
    val mcpCallOutputs: Map<String, String> = emptyMap(),
    val showAdvancedMcp: Boolean = false,

    val isListening: Boolean = false,
    val voiceStatus: String = "Voice is off until you start it.",
    val wakeWordEnabled: Boolean = false,

    val availableUpdate: AppUpdateInfo? = null,
    val checkingUpdate: Boolean = false,
    val downloadingUpdate: Boolean = false,
    val updateProgress: Float = 0f,

    val pendingShortcutAction: String? = null,
    val systemVoiceNonce: Int = 0,
    val systemVoiceAutoSend: Boolean = false,

    val toastMessage: String? = null
) {
    val filteredModels: List<ModelInfo>
        get() {
            val filtered = when (prefs.modelGroup) {
                "featured" -> allModels.filter { it.isFeatured }
                "free" -> allModels.filter { it.isFree }
                "vision" -> allModels.filter { it.isVision }
                else -> allModels
            }
            return filtered.ifEmpty { allModels }
        }

    val selectedModelId: String
        get() {
            val saved = prefs.selectedModels[prefs.provider].orEmpty()
            val list = filteredModels
            return if (list.any { it.id == saved }) saved else list.firstOrNull()?.id.orEmpty()
        }

    val filteredHistory: List<ChatSummary>
        get() {
            val q = historySearch.trim()
            if (q.isEmpty()) return history
            return history.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.provider.contains(q, ignoreCase = true) ||
                    it.model.contains(q, ignoreCase = true)
            }
        }

    val liveRoute: ModelRoute?
        get() {
            if (prefs.modelMode != "auto") return null
            val hasImg = pendingAttachments.any { it.isImage }
            val hasDoc = pendingAttachments.any { !it.isImage }
            if (promptDraft.isBlank() && !hasImg && !hasDoc) return null
            val map = if (allModels.isNotEmpty()) providerModels + (prefs.provider to allModels) else providerModels
            return LanguageHelper.chooseBestRoute(
                currentProvider = prefs.provider,
                providerModels = map,
                text = promptDraft,
                hasImage = hasImg,
                hasDocument = hasDoc,
                wantsSearch = prefs.liveWebEnabled && LiveWebHelper.shouldSearchWeb(promptDraft)
            )
        }

    val activeModelBadge: String
        get() {
            val route = liveRoute
            if (prefs.modelMode == "auto") {
                if (route != null) {
                    val shortModel = route.modelId.substringAfterLast("/").take(18)
                    return "Auto · ${route.category.badge} · $shortModel"
                }
                return "Auto · Smart"
            }
            val short = selectedModelId.substringAfterLast("/").take(18).ifBlank { "Select model" }
            return "${prefs.provider.replaceFirstChar { it.uppercase() }} · $short"
        }

    val anyGoogleServiceReady: Boolean
        get() {
            val s = workspaceStatus ?: return false
            if (!s.connected) return false
            return (workspacePerms.gmail && s.gmail.ok) ||
                (workspacePerms.calendar && s.calendar.ok) ||
                (workspacePerms.drive && s.drive.ok)
        }

    val anyMcpToolReady: Boolean
        get() = mcpServers.any { server -> server.connected && server.tools.any { it.readOnly && it.aiEnabled } }

    val toolsToggleAvailable: Boolean
        get() = anyGoogleServiceReady || anyMcpToolReady
}

class NexusViewModel(app: Application) : AndroidViewModel(app) {
    private val store = PreferencesStore(app)
    private val firebase = FirebaseClient()
    private val api = NexusApiClient()

    private val _state = MutableStateFlow(NexusUiState(prefs = store.loadPreferences()))
    val state: StateFlow<NexusUiState> = _state.asStateFlow()

    private var appVisible = true
    private var voiceAssistant: VoiceAssistant? = null
    private val sessionMutex = Mutex()
    private var activeChatJob: Job? = null
    private var activeChatCall: Call? = null
    private var draftBeforeDictation: String = ""

    init {
        NotificationHelper.ensureChannel(app)
        voiceAssistant = VoiceAssistant(
            context = app,
            onListeningChanged = { listening -> _state.update { it.copy(isListening = listening) } },
            onStatus = { status -> _state.update { it.copy(voiceStatus = status) } },
            onErrorToast = { msg ->
                draftBeforeDictation = ""
                _state.update { it.copy(toastMessage = msg) }
            },
            onPartialTranscript = { partial ->
                if (_state.value.currentPage == AppPage.CHAT) {
                    val merged = if (draftBeforeDictation.isBlank()) partial else "$draftBeforeDictation $partial"
                    _state.update { it.copy(promptDraft = merged) }
                }
            },
            onFinalTranscript = { text, autoSend -> onVoiceResult(text, autoSend) },
            onFallbackToSystemVoice = { autoSend ->
                _state.update {
                    it.copy(
                        systemVoiceNonce = it.systemVoiceNonce + 1,
                        systemVoiceAutoSend = autoSend
                    )
                }
            },
            onWakeWordDetected = { trailingCommand ->
                if (trailingCommand.isNotBlank()) {
                    handleVoiceCommandFromService(trailingCommand)
                } else if (!_state.value.isListening && !_state.value.sending) {
                    _state.update { it.copy(voiceStatus = "Hey Nexus! Listening…", toastMessage = "Hey Nexus! Speak your command.") }
                    voiceAssistant?.startListening(_state.value.prefs.voiceLanguage, autoSend = true)
                }
            },
            onWakeWordFatalError = { msg ->
                val next = _state.value.prefs.copy(inAppWakeWord = false)
                store.savePreferences(next)
                _state.update { it.copy(prefs = next, voiceStatus = msg, toastMessage = msg) }
            }
        )

        val saved = store.loadSession()
        if (saved != null) {
            _state.update { it.copy(session = saved, wakeWordEnabled = NexusVoiceService.isRunning) }
            viewModelScope.launch { bootstrapAuthenticated() }
        }
        checkForUpdates(manual = false)
    }

    fun onAppVisibilityChanged(visible: Boolean) {
        val returning = !appVisible && visible
        appVisible = visible
        val bgRunning = NexusVoiceService.isRunning
        val p = _state.value.prefs
        voiceAssistant?.setAppVisible(visible, p.inAppWakeWord, p.voiceLanguage)
        _state.update { it.copy(wakeWordEnabled = bgRunning) }
        if (returning && _state.value.session != null) {
            refreshWorkspaceAndMcp()
        }
    }

    fun handleVoiceCommandFromService(command: String) {
        if (command.isBlank()) return
        if (_state.value.session == null) {
            showToast("Sign in first to ask NEXUS: \"$command\"")
            return
        }
        _state.update { it.copy(currentPage = AppPage.CHAT, promptDraft = command) }
        sendMessage()
    }

    fun runQuickPhoneCommand(command: String) {
        val res = PhoneActionHelper.tryExecute(getApplication(), command)
        if (res != null) {
            _state.update {
                it.copy(
                    voiceStatus = res.message,
                    toastMessage = res.message
                )
            }
            if (_state.value.prefs.voiceOutput) {
                voiceAssistant?.speak(res.speakText, _state.value.prefs.voiceLanguage)
            }
        } else {
            _state.update { it.copy(promptDraft = command, currentPage = AppPage.CHAT) }
            sendMessage()
        }
    }

    fun checkForUpdates(manual: Boolean = false) {
        if (_state.value.checkingUpdate) return
        viewModelScope.launch {
            _state.update { it.copy(checkingUpdate = true) }
            runCatching { AppUpdateHelper.checkForUpdate() }
                .onSuccess { info ->
                    _state.update { it.copy(checkingUpdate = false, availableUpdate = info) }
                    if (manual && info == null) {
                        showToast("You're on the latest version (v${BuildConfig.VERSION_NAME}) ✓")
                    }
                }
                .onFailure {
                    _state.update { it.copy(checkingUpdate = false) }
                    if (manual) showToast("Could not check for updates right now.")
                }
        }
    }

    fun dismissUpdateDialog() {
        if (_state.value.downloadingUpdate) return
        _state.update { it.copy(availableUpdate = null, updateProgress = 0f) }
    }

    fun downloadAndInstallUpdate(context: Context) {
        val info = _state.value.availableUpdate ?: return
        if (_state.value.downloadingUpdate) return
        viewModelScope.launch {
            _state.update { it.copy(downloadingUpdate = true, updateProgress = 0f) }
            runCatching {
                AppUpdateHelper.downloadApk(context.applicationContext, info) { p ->
                    _state.update { it.copy(updateProgress = p) }
                }
            }.onSuccess { apkFile ->
                _state.update { it.copy(downloadingUpdate = false, updateProgress = 1f) }
                val started = AppUpdateHelper.installApk(context, apkFile)
                if (!started) {
                    showToast("Allow 'Install unknown apps' for NEXUS AI, then tap Update again.")
                } else {
                    _state.update { it.copy(availableUpdate = null, updateProgress = 0f) }
                }
            }.onFailure { err ->
                _state.update { it.copy(downloadingUpdate = false, updateProgress = 0f) }
                showToast("Update download failed: ${err.message}")
            }
        }
    }

    fun onDeepLinkWorkspace(status: String?) {
        when (status) {
            "connected" -> {
                showToast("Google Workspace connected with read-only access.")
                _state.update { it.copy(currentPage = AppPage.CONNECTIONS) }
                refreshWorkspaceAndMcp()
            }
            "error" -> showToast("Google connection was not completed. Check OAuth setup and try again.")
        }
    }

    fun showToast(msg: String) {
        _state.update { it.copy(toastMessage = msg) }
    }

    fun clearToast() {
        _state.update { it.copy(toastMessage = null) }
    }

    fun setPage(page: AppPage) {
        if (page != AppPage.VOICE && _state.value.isListening) {
            voiceAssistant?.stopListening(showStatus = false)
        }
        _state.update { it.copy(currentPage = page) }
    }

    fun setShowModelSheet(show: Boolean) {
        _state.update { it.copy(showModelSheet = show) }
    }

    fun toggleAdvancedMcp() {
        _state.update { it.copy(showAdvancedMcp = !it.showAdvancedMcp) }
    }

    fun setHistorySearch(query: String) {
        _state.update { it.copy(historySearch = query) }
    }

    fun toggleAuthMode() {
        _state.update { it.copy(authModeSignup = !it.authModeSignup, authMessage = "") }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.length < 6) {
            _state.update { it.copy(authMessage = "Enter a valid email and 6+ character password.", authIsError = true) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(authBusy = true, authMessage = "Please wait…", authIsError = false) }
            runCatching { firebase.signInWithEmail(email, password) }
                .onSuccess { session ->
                    store.saveSession(session)
                    _state.update { it.copy(session = session, authBusy = false, authMessage = "", currentPage = AppPage.CHAT) }
                    bootstrapAuthenticated()
                }
                .onFailure { err ->
                    _state.update { it.copy(authBusy = false, authMessage = err.message ?: "Sign in failed.", authIsError = true) }
                }
        }
    }

    fun signUp(name: String, email: String, password: String) {
        if (name.isBlank()) {
            _state.update { it.copy(authMessage = "Enter your full name.", authIsError = true) }
            return
        }
        if (email.isBlank() || password.length < 6) {
            _state.update { it.copy(authMessage = "Enter a valid email and 6+ character password.", authIsError = true) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(authBusy = true, authMessage = "Creating account…", authIsError = false) }
            runCatching { firebase.signUpWithEmail(name, email, password) }
                .onSuccess { session ->
                    store.saveSession(session)
                    _state.update { it.copy(session = session, authBusy = false, authMessage = "", currentPage = AppPage.CHAT) }
                    bootstrapAuthenticated()
                }
                .onFailure { err ->
                    _state.update { it.copy(authBusy = false, authMessage = err.message ?: "Sign up failed.", authIsError = true) }
                }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            _state.update { it.copy(authBusy = true, authMessage = "Opening Google sign-in…", authIsError = false) }
            runCatching {
                val googleIdToken = GoogleSignInHelper.getGoogleIdToken(activityContext)
                firebase.signInWithGoogleIdToken(googleIdToken)
            }.onSuccess { session ->
                store.saveSession(session)
                _state.update { it.copy(session = session, authBusy = false, authMessage = "", currentPage = AppPage.CHAT) }
                bootstrapAuthenticated()
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        authBusy = false,
                        authMessage = err.message ?: "Google sign-in failed.",
                        authIsError = true
                    )
                }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        if (email.isBlank()) {
            _state.update { it.copy(authMessage = "Enter your email address first.", authIsError = true) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(authBusy = true, authMessage = "Sending reset email…", authIsError = false) }
            runCatching { firebase.sendPasswordReset(email) }
                .onSuccess {
                    _state.update { it.copy(authBusy = false, authMessage = "Password reset email sent. Check your inbox.", authIsError = false) }
                }
                .onFailure { err ->
                    _state.update { it.copy(authBusy = false, authMessage = err.message ?: "Could not send reset email.", authIsError = true) }
                }
        }
    }

    fun signOut() {
        stopGenerating()
        NexusVoiceService.stop(getApplication())
        voiceAssistant?.stopWakeWord()
        voiceAssistant?.stopListening(showStatus = false)
        voiceAssistant?.stopSpeaking()
        store.clearSession()
        _state.update {
            NexusUiState(prefs = it.prefs)
        }
    }

    private suspend fun validSession(): UserSession = sessionMutex.withLock {
        val current = _state.value.session ?: throw IllegalStateException("Please sign in again.")
        if (!current.isExpired) return@withLock current
        val refreshed = firebase.refreshSession(current)
        store.saveSession(refreshed)
        _state.update { it.copy(session = refreshed) }
        refreshed
    }

    private suspend fun bootstrapAuthenticated() {
        newChat()
        launchSafe { checkBackend() }
        launchSafe { loadModels() }
        launchSafe { preloadAllProviderModels() }
        launchSafe { loadHistory() }
        refreshWorkspaceAndMcp()
    }

    private fun launchSafe(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }.onFailure { err ->
                if (err.message.orEmpty().contains("Session expired", true)) signOut()
            }
        }
    }

    private suspend fun preloadAllProviderModels() {
        val s = validSession()
        val others = listOf("groq", "openrouter", "gemini").filter { it != _state.value.prefs.provider }
        others.forEach { prov ->
            launchSafe {
                val models = runCatching { api.fetchModels(s.idToken, prov) }.getOrDefault(emptyList())
                if (models.isNotEmpty()) {
                    _state.update { it.copy(providerModels = it.providerModels + (prov to models)) }
                }
            }
        }
    }

    fun checkBackend() {
        viewModelScope.launch {
            runCatching { api.health() }
                .onSuccess { ok ->
                    _state.update {
                        it.copy(
                            backendOnline = ok,
                            backendStatus = if (ok) {
                                val count = it.allModels.size
                                if (count > 0) "Online · $count models" else "Backend online"
                            } else "Backend unavailable"
                        )
                    }
                }
                .onFailure {
                    _state.update { it.copy(backendOnline = false, backendStatus = "Backend issue") }
                }
        }
    }

    fun loadModels() {
        val provider = _state.value.prefs.provider
        viewModelScope.launch {
            _state.update { it.copy(loadingModels = true) }
            runCatching {
                val s = validSession()
                api.fetchModels(s.idToken, provider)
            }.onSuccess { models ->
                val prefs = _state.value.prefs
                val saved = prefs.selectedModels[provider].orEmpty()
                val chosen = if (models.any { it.id == saved }) saved else models.firstOrNull()?.id.orEmpty()
                val newPrefs = prefs.copy(selectedModels = prefs.selectedModels + (provider to chosen))
                store.savePreferences(newPrefs)
                _state.update {
                    it.copy(
                        allModels = models,
                        providerModels = it.providerModels + (provider to models),
                        loadingModels = false,
                        prefs = newPrefs,
                        backendOnline = true,
                        backendStatus = "Online · ${models.size} models"
                    )
                }
            }.onFailure { err ->
                _state.update {
                    val suppressToast = it.prefs.modelMode == "auto" && it.providerModels.isNotEmpty()
                    it.copy(
                        loadingModels = false,
                        backendStatus = if (suppressToast) it.backendStatus else "Models unavailable",
                        toastMessage = if (suppressToast) it.toastMessage else err.message
                    )
                }
            }
        }
    }

    fun updateProvider(provider: String) {
        if (_state.value.prefs.modelMode == "auto") {
            showToast("Switch to Manual mode to choose a specific provider/model.")
            return
        }
        val cached = _state.value.providerModels[provider]
        val next = _state.value.prefs.copy(provider = provider)
        store.savePreferences(next)
        _state.update {
            it.copy(
                prefs = next,
                allModels = cached ?: it.allModels
            )
        }
        loadModels()
    }

    fun updateSelectedModel(modelId: String) {
        val p = _state.value.prefs
        if (p.modelMode == "auto") {
            showToast("Switch to Manual mode to choose a specific provider/model.")
            return
        }
        val next = p.copy(selectedModels = p.selectedModels + (p.provider to modelId))
        store.savePreferences(next)
        _state.update { it.copy(prefs = next) }
    }

    fun updateModelMode(mode: String) {
        val next = _state.value.prefs.copy(modelMode = mode)
        store.savePreferences(next)
        _state.update { it.copy(prefs = next) }
        showToast(if (mode == "auto") "Smart Auto enabled — model switches per task & photo." else "Manual mode — using your selected model.")
    }

    fun updateModelGroup(group: String) {
        val next = _state.value.prefs.copy(modelGroup = group)
        store.savePreferences(next)
        _state.update { it.copy(prefs = next) }
    }

    fun updateThemeMode(mode: String) {
        val next = _state.value.prefs.copy(themeMode = mode)
        store.savePreferences(next)
        _state.update { it.copy(prefs = next) }
    }

    fun updateAutoLanguage(enabled: Boolean) {
        val next = _state.value.prefs.copy(autoLanguage = enabled)
        store.savePreferences(next)
        _state.update { it.copy(prefs = next) }
    }

    fun updateNotifyDone(enabled: Boolean) {
        val next = _state.value.prefs.copy(notifyDone = enabled)
        store.savePreferences(next)
        _state.update { it.copy(prefs = next) }
    }

    fun updateVoiceLanguage(lang: String) {
        voiceAssistant?.stopListening(showStatus = false)
        voiceAssistant?.stopSpeaking()
        val next = _state.value.prefs.copy(voiceLanguage = lang)
        store.savePreferences(next)
        _state.update { it.copy(prefs = next, voiceStatus = "Voice language: $lang") }
    }

    fun toggleVoiceOutput() {
        val enabled = !_state.value.prefs.voiceOutput
        if (!enabled) voiceAssistant?.stopSpeaking()
        val next = _state.value.prefs.copy(voiceOutput = enabled)
        store.savePreferences(next)
        _state.update {
            it.copy(
                prefs = next,
                voiceStatus = if (enabled) "Spoken AI replies enabled." else "Spoken AI replies disabled."
            )
        }
    }

    fun speakText(text: String) {
        voiceAssistant?.speak(text, _state.value.prefs.voiceLanguage)
        showToast("Reading reply aloud…")
    }

    fun stopSpeaking() {
        voiceAssistant?.stopSpeaking()
    }

    fun readLastReply() {
        val last = _state.value.messages.lastOrNull { it.role == "assistant" && it.content != "Thinking…" }?.content
        if (last.isNullOrBlank()) {
            showToast("No AI reply to read yet.")
            return
        }
        speakText(last)
    }

    fun requestShortcutAction(action: String) {
        _state.update { it.copy(pendingShortcutAction = action) }
    }

    fun consumeShortcutAction() {
        _state.update { it.copy(pendingShortcutAction = null) }
    }

    fun handleSharedText(sharedText: String) {
        val clean = sharedText.trim()
        if (clean.isEmpty()) return
        _state.update {
            it.copy(
                currentPage = AppPage.CHAT,
                promptDraft = "Explain or summarize this clearly:\n\n$clean"
            )
        }
    }

    fun handleSharedImage(uri: Uri) {
        _state.update { it.copy(currentPage = AppPage.CHAT) }
        addAttachments(listOf(uri))
        showToast("Photo attached — Vision model auto-selected!")
    }

    fun setInAppWakeWordEnabled(enabled: Boolean) {
        val next = _state.value.prefs.copy(inAppWakeWord = enabled)
        store.savePreferences(next)
        _state.update { it.copy(prefs = next) }
        if (enabled) {
            voiceAssistant?.startWakeWord(next.voiceLanguage)
            showToast("Say \"Hey Nexus\" while the app is open! Pauses automatically when minimized.")
        } else {
            voiceAssistant?.stopWakeWord(keepWanted = false)
            _state.update { it.copy(voiceStatus = "Tap the orb or mic to speak.") }
            showToast("In-app \"Hey Nexus\" wake word OFF.")
        }
    }

    fun exportMessageAsPdf(msg: ChatMessage) {
        val ctx = getApplication<Application>()
        DocumentExportHelper.exportPdf(ctx, msg.content, title = "NEXUS AI Document")
            .onSuccess { file ->
                val savedMsg = DocumentExportHelper.saveToDownloads(ctx, file).getOrNull()
                _state.update { st ->
                    val updated = st.messages.map {
                        if (it === msg || (it.role == msg.role && it.content == msg.content && it.meta == msg.meta)) {
                            it.copy(exportedFiles = (it.exportedFiles.filterNot { f -> f.label == "PDF" } + file))
                        } else it
                    }
                    st.copy(messages = updated)
                }
                showToast(savedMsg ?: "PDF created: ${file.name}")
            }
            .onFailure { showToast("PDF error: ${it.message}") }
    }

    fun exportMessageAsExcel(msg: ChatMessage) {
        val ctx = getApplication<Application>()
        DocumentExportHelper.exportExcelCsv(ctx, msg.content)
            .onSuccess { file ->
                val savedMsg = DocumentExportHelper.saveToDownloads(ctx, file).getOrNull()
                _state.update { st ->
                    val updated = st.messages.map {
                        if (it === msg || (it.role == msg.role && it.content == msg.content && it.meta == msg.meta)) {
                            it.copy(exportedFiles = (it.exportedFiles.filterNot { f -> f.label == "Excel" } + file))
                        } else it
                    }
                    st.copy(messages = updated)
                }
                showToast(savedMsg ?: "Excel CSV created: ${file.name}")
            }
            .onFailure { showToast("Excel error: ${it.message}") }
    }

    fun openExportedFile(file: ExportedFile) {
        DocumentExportHelper.openFile(getApplication(), file)
            .onFailure { showToast(it.message ?: "No app found to open ${file.label}.") }
    }

    fun shareExportedFile(file: ExportedFile) {
        DocumentExportHelper.shareFile(getApplication(), file)
            .onFailure { showToast(it.message ?: "Could not share ${file.label}.") }
    }

    fun saveExportedFile(file: ExportedFile) {
        DocumentExportHelper.saveToDownloads(getApplication(), file)
            .onSuccess { showToast(it) }
            .onFailure { showToast(it.message ?: "Could not save file.") }
    }

    fun shareGeneratedImage(path: String) {
        ImageGenHelper.shareImage(getApplication(), path)
            .onFailure { showToast(it.message ?: "Could not share image.") }
    }

    fun saveGeneratedImage(path: String) {
        ImageGenHelper.saveToGallery(getApplication(), path)
            .onSuccess { showToast(it) }
            .onFailure { showToast(it.message ?: "Could not save image.") }
    }

    fun regenerateImage(prompt: String) {
        if (_state.value.sending || prompt.isBlank()) return
        runImageGeneration(prompt, userPromptText = "Generate image: $prompt")
    }

    private fun runImageGeneration(imagePrompt: String, userPromptText: String) {
        val st = _state.value
        val userMsg = ChatMessage(role = "user", content = userPromptText)
        val pending = ChatMessage(
            role = "assistant",
            content = "Generating image…",
            meta = "Pollinations · Free Image Gen"
        )
        val base = st.messages + userMsg
        _state.update {
            it.copy(
                sending = true,
                promptDraft = "",
                pendingAttachments = emptyList(),
                messages = base + pending,
                allowToolsForReply = false
            )
        }
        activeChatJob = viewModelScope.launch {
            ImageGenHelper.generateImage(getApplication(), imagePrompt)
                .onSuccess { file ->
                    val reply = ChatMessage(
                        role = "assistant",
                        content = "Here is your generated image for: \"$imagePrompt\"",
                        meta = "Image Gen · Free",
                        generatedImagePath = file.absolutePath,
                        imagePrompt = imagePrompt
                    )
                    _state.update { it.copy(messages = base + reply, sending = false) }
                }
                .onFailure { err ->
                    val reply = ChatMessage(
                        role = "assistant",
                        content = "Image generation failed: ${err.message}",
                        meta = "Image Gen · Free"
                    )
                    _state.update { it.copy(messages = base + reply, sending = false, toastMessage = err.message) }
                }
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>()
        _state.update { it.copy(wakeWordEnabled = enabled) }
        if (enabled) {
            runCatching {
                NexusVoiceService.start(ctx, _state.value.prefs.voiceLanguage)
                showToast("Quick Voice Bar ON — mic stays OFF until you tap Speak.")
            }.onFailure { err ->
                _state.update { it.copy(wakeWordEnabled = false) }
                showToast("Could not show Quick Voice Bar: ${err.message}")
            }
        } else {
            NexusVoiceService.stop(ctx)
            showToast("Quick Voice Bar hidden.")
        }
    }

    fun onVoiceResult(text: String, autoSend: Boolean) {
        val clean = text.trim()
        val base = draftBeforeDictation
        draftBeforeDictation = ""
        if (clean.isEmpty()) return
        if (autoSend) {
            _state.update { it.copy(promptDraft = clean, currentPage = AppPage.CHAT) }
            sendMessage()
        } else {
            val merged = if (base.isBlank()) clean else "$base $clean"
            _state.update { it.copy(promptDraft = merged) }
        }
    }

    fun toggleListening(autoSend: Boolean = true) {
        if (_state.value.isListening) {
            voiceAssistant?.stopListening()
        } else {
            if (_state.value.sending && autoSend) {
                showToast("Wait for the current AI reply to finish.")
                return
            }
            draftBeforeDictation = if (autoSend) "" else _state.value.promptDraft.trim()
            voiceAssistant?.startListening(_state.value.prefs.voiceLanguage, autoSend = autoSend)
        }
    }

    fun toggleLiveWeb() {
        val next = !_state.value.prefs.liveWebEnabled
        val updated = _state.value.prefs.copy(liveWebEnabled = next)
        store.savePreferences(updated)
        _state.update { it.copy(prefs = updated) }
        showToast(if (next) "Live Web updates ON (news, latest info & dates)." else "Live Web updates OFF.")
    }

    fun setPromptDraft(text: String) {
        _state.update { it.copy(promptDraft = text) }
    }

    fun toggleAllowToolsForReply() {
        if (!_state.value.toolsToggleAvailable) return
        _state.update { it.copy(allowToolsForReply = !it.allowToolsForReply) }
    }

    fun addAttachments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val currentList = _state.value.pendingAttachments.toMutableList()
            var addedImage = false
            for (uri in uris) {
                if (currentList.size >= 5) {
                    showToast("Attach up to five files per message.")
                    break
                }
                val total = currentList.sumOf { it.sizeBytes }
                FileHelper.readAttachment(ctx, uri, total)
                    .onSuccess {
                        currentList.add(it)
                        if (it.isImage) addedImage = true
                    }
                    .onFailure { showToast(it.message ?: "Could not read attachment.") }
            }
            _state.update { it.copy(pendingAttachments = currentList) }
            if (addedImage && _state.value.prefs.modelMode == "auto") {
                val route = _state.value.liveRoute
                if (route != null && route.category == TaskCategory.VISION) {
                    val shortModel = route.modelId.substringAfterLast("/")
                    showToast("Auto-switched to Vision: ${route.provider} · $shortModel")
                }
            }
        }
    }

    fun removeAttachment(id: String) {
        _state.update { it.copy(pendingAttachments = it.pendingAttachments.filterNot { a -> a.id == id }) }
    }

    fun editUserMessage(message: ChatMessage) {
        if (_state.value.sending) return
        _state.update { it.copy(promptDraft = message.content) }
        showToast("Loaded message into composer.")
    }

    fun stopGenerating() {
        activeChatCall?.cancel()
        activeChatCall = null
        activeChatJob?.cancel()
        activeChatJob = null
        if (_state.value.sending) {
            _state.update { st ->
                val cleaned = st.messages.dropLastWhile {
                    it.role == "assistant" && (
                        it.content == "Thinking…" ||
                            it.content.startsWith("Searching the live web") ||
                            it.content == "Generating image…"
                        )
                }
                st.copy(messages = cleaned, sending = false, toastMessage = "Stopped generating.")
            }
        }
    }

    fun regenerateLastReply() {
        val st = _state.value
        if (st.sending || st.messages.isEmpty()) return
        val lastUserIdx = st.messages.indexOfLast { it.role == "user" }
        if (lastUserIdx < 0) return
        val lastUser = st.messages[lastUserIdx]
        val prior = st.messages.subList(0, lastUserIdx)
        _state.update {
            it.copy(
                messages = prior,
                promptDraft = lastUser.content,
                pendingAttachments = lastUser.attachments
            )
        }
        sendMessage()
    }

    fun newChat() {
        if (_state.value.sending) stopGenerating()
        _state.update {
            it.copy(
                currentChatId = UUID.randomUUID().toString(),
                currentChatCreatedAt = null,
                messages = emptyList(),
                pendingAttachments = emptyList(),
                promptDraft = "",
                allowToolsForReply = false
            )
        }
    }

    fun loadHistory() {
        viewModelScope.launch {
            _state.update { it.copy(loadingHistory = true) }
            runCatching {
                val s = validSession()
                firebase.listChats(s)
            }.onSuccess { list ->
                _state.update { it.copy(history = list, loadingHistory = false) }
            }.onFailure { err ->
                _state.update { it.copy(loadingHistory = false, toastMessage = err.message) }
            }
        }
    }

    fun openChat(chatId: String) {
        if (_state.value.sending) return
        viewModelScope.launch {
            runCatching {
                val s = validSession()
                firebase.getChat(s, chatId)
            }.onSuccess { doc ->
                val validProvider = if (doc.provider in listOf("groq", "openrouter", "gemini")) doc.provider else "groq"
                val nextPrefs = _state.value.prefs.copy(
                    provider = validProvider,
                    selectedModels = if (doc.model.isNotBlank()) {
                        _state.value.prefs.selectedModels + (validProvider to doc.model)
                    } else _state.value.prefs.selectedModels
                )
                store.savePreferences(nextPrefs)
                val decorated = doc.messages.map { m ->
                    if (m.role == "assistant") m.copy(meta = "$validProvider · ${doc.model}") else m
                }
                _state.update {
                    it.copy(
                        prefs = nextPrefs,
                        currentChatId = doc.id,
                        currentChatCreatedAt = doc.createdAt,
                        messages = decorated,
                        pendingAttachments = emptyList(),
                        currentPage = AppPage.CHAT
                    )
                }
                loadModels()
            }.onFailure { err -> showToast(err.message ?: "Could not open chat.") }
        }
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            runCatching {
                val s = validSession()
                firebase.deleteChat(s, chatId)
            }.onSuccess {
                if (_state.value.currentChatId == chatId) newChat()
                loadHistory()
            }.onFailure { err -> showToast(err.message ?: "Could not delete chat.") }
        }
    }

    fun sendMessage() {
        val st = _state.value
        if (st.sending) return
        val displayText = st.promptDraft.trim().ifBlank {
            if (st.pendingAttachments.isNotEmpty()) "Please analyse the attached file(s)." else ""
        }
        if (displayText.isEmpty()) return

        var provider = st.prefs.provider
        var model = st.selectedModelId
        var routeBadge = ""
        val attachments = st.pendingAttachments
        val hasImage = attachments.any { it.isImage }
        val hasDoc = attachments.any { !it.isImage }

        // Execute direct on-device phone commands, PDF/Excel exports, and free Image Gen immediately
        if (attachments.isEmpty()) {
            val action = PhoneActionHelper.tryExecute(getApplication(), displayText)
            if (action != null) {
                val userMsg = ChatMessage(role = "user", content = displayText)
                val replyMsg = ChatMessage(role = "assistant", content = action.message, meta = "Phone Action · Instant")
                _state.update {
                    it.copy(
                        promptDraft = "",
                        messages = it.messages + userMsg + replyMsg,
                        allowToolsForReply = false
                    )
                }
                if (_state.value.prefs.voiceOutput) {
                    voiceAssistant?.speak(action.speakText, _state.value.prefs.voiceLanguage)
                }
                return
            }

            val prevAssistant = st.messages.lastOrNull {
                it.role == "assistant" &&
                    it.content.isNotBlank() &&
                    !it.content.startsWith("Request failed:") &&
                    it.content != "Thinking…"
            }
            val exportReq = DocumentExportHelper.detectExportRequest(displayText, prevAssistant != null)
            if (exportReq != null && prevAssistant != null) {
                val ctx = getApplication<Application>()
                val files = mutableListOf<ExportedFile>()
                val notes = mutableListOf<String>()
                if (exportReq.wantPdf) {
                    DocumentExportHelper.exportPdf(ctx, prevAssistant.content, title = "NEXUS AI Document")
                        .onSuccess { f ->
                            files.add(f)
                            val saved = DocumentExportHelper.saveToDownloads(ctx, f).getOrNull()
                            notes.add("**PDF** ready: `${f.name}`" + (saved?.let { " ($it)" } ?: ""))
                        }
                        .onFailure { notes.add("PDF failed: ${it.message}") }
                }
                if (exportReq.wantExcel) {
                    DocumentExportHelper.exportExcelCsv(ctx, prevAssistant.content)
                        .onSuccess { f ->
                            files.add(f)
                            val saved = DocumentExportHelper.saveToDownloads(ctx, f).getOrNull()
                            notes.add("**Excel (CSV)** ready: `${f.name}`" + (saved?.let { " ($it)" } ?: ""))
                        }
                        .onFailure { notes.add("Excel failed: ${it.message}") }
                }
                val userMsg = ChatMessage(role = "user", content = displayText)
                val replyMsg = ChatMessage(
                    role = "assistant",
                    content = if (files.isNotEmpty()) {
                        "Ban gaya! Neeche buttons se open, share, ya download kar sakte ho:\n\n" + notes.joinToString("\n")
                    } else {
                        "Export error:\n" + notes.joinToString("\n")
                    },
                    meta = "Export · On-Device · Free",
                    exportedFiles = files
                )
                _state.update {
                    it.copy(
                        promptDraft = "",
                        messages = it.messages + userMsg + replyMsg,
                        allowToolsForReply = false
                    )
                }
                return
            }

            if (ImageGenHelper.isVideoGenerationRequest(displayText)) {
                val userMsg = ChatMessage(role = "user", content = displayText)
                val replyMsg = ChatMessage(
                    role = "assistant",
                    content = "Video generation (Veo / Sora / Kling / Runway) ke liye paid API key lagti hai — Groq, Gemini Free aur OpenRouter `:free` mein free video generation available nahi hai.\n\n**Free alternatives abhi working:**\n• **Image / Photo generate karo** (e.g. \"ek futuristic car ki image banao\")\n• **PDF & Excel export karo** (kisi bhi reply ke neeche PDF/Excel tap karo)\n• Video script, shot list ya editing prompts banwa lo!",
                    meta = "Capabilities · Info"
                )
                _state.update {
                    it.copy(
                        promptDraft = "",
                        messages = it.messages + userMsg + replyMsg,
                        allowToolsForReply = false
                    )
                }
                return
            }

            val imgPrompt = ImageGenHelper.extractImagePrompt(displayText)
            if (imgPrompt != null) {
                runImageGeneration(imgPrompt, userPromptText = displayText)
                return
            }
        }

        val wantsLiveWeb = st.prefs.liveWebEnabled && LiveWebHelper.shouldSearchWeb(displayText)
        val isAutoMode = st.prefs.modelMode == "auto"

        if (!isAutoMode && model.isBlank()) {
            showToast("Select an available model first.")
            return
        }

        val langRule = LanguageHelper.detectReplyLanguage(displayText, st.prefs.autoLanguage)
        val useTools = st.allowToolsForReply && st.toolsToggleAvailable

        val userMsg = ChatMessage(role = "user", content = displayText, attachments = attachments)
        val updatedMessages = st.messages + userMsg
        val pendingMeta = if (isAutoMode) {
            "Auto · Selecting best free model…"
        } else {
            "$provider · ${model.substringAfterLast("/")}"
        }
        val pendingMsg = ChatMessage(
            role = "assistant",
            content = if (wantsLiveWeb) "Searching the live web…" else "Thinking…",
            meta = pendingMeta
        )

        _state.update {
            it.copy(
                sending = true,
                promptDraft = "",
                pendingAttachments = emptyList(),
                messages = updatedMessages + pendingMsg,
                allowToolsForReply = false
            )
        }

        activeChatJob = viewModelScope.launch {
            var replyReceived = false
            try {
                val s = validSession()
                var mergedMap = if (st.allModels.isNotEmpty()) {
                    st.providerModels + (st.prefs.provider to st.allModels)
                } else {
                    st.providerModels
                }

                val liveResult = coroutineScope {
                    val webDeferred = if (wantsLiveWeb) {
                        async { runCatching { LiveWebHelper.fetchLiveContext(displayText) }.getOrNull() }
                    } else null

                    val missingDeferred = if (isAutoMode) {
                        listOf("groq", "gemini", "openrouter")
                            .filter { mergedMap[it].isNullOrEmpty() }
                            .map { prov ->
                                async {
                                    prov to runCatching { api.fetchModels(s.idToken, prov) }.getOrDefault(emptyList())
                                }
                            }
                    } else emptyList()

                    if (missingDeferred.isNotEmpty()) {
                        val fetched = missingDeferred.awaitAll().filter { it.second.isNotEmpty() }.toMap()
                        if (fetched.isNotEmpty()) {
                            mergedMap = mergedMap + fetched
                            _state.update { cur ->
                                cur.copy(providerModels = cur.providerModels + fetched)
                            }
                        }
                    }
                    webDeferred?.await()
                }

                val candidates = if (isAutoMode) {
                    LanguageHelper.buildCandidateQueue(
                        providerModels = mergedMap,
                        text = displayText,
                        hasImage = hasImage,
                        hasDocument = hasDoc,
                        wantsSearch = wantsLiveWeb
                    )
                } else {
                    listOf(com.nexusai.app.native.ModelCandidate(provider, model))
                }

                if (isAutoMode) {
                    val route = LanguageHelper.chooseBestRoute(
                        currentProvider = provider,
                        providerModels = mergedMap,
                        text = displayText,
                        hasImage = hasImage,
                        hasDocument = hasDoc,
                        wantsSearch = wantsLiveWeb
                    )
                    if (route != null) {
                        provider = route.provider
                        model = route.modelId
                        routeBadge = " · Auto: ${route.category.badge}"
                    } else if (hasImage) {
                        val noVision = "No free vision model available right now. Check connection and retry."
                        _state.update {
                            it.copy(
                                messages = updatedMessages + ChatMessage(role = "assistant", content = noVision),
                                sending = false,
                                toastMessage = noVision
                            )
                        }
                        return@launch
                    } else {
                        throw IllegalStateException("No free AI model is available right now. Check connection and retry.")
                    }
                }

                if (candidates.isEmpty() || model.isBlank()) {
                    throw IllegalStateException("No free AI model is available right now. Check connection and retry.")
                }

                _state.update {
                    it.copy(
                        messages = updatedMessages + ChatMessage(
                            role = "assistant",
                            content = "Thinking…",
                            meta = "$provider · ${model.substringAfterLast("/")}$routeBadge"
                        )
                    )
                }

                val apiText = buildString {
                    append(displayText)
                    if (liveResult != null && liveResult.sourceCount > 0) {
                        append("\n\n")
                        append(liveResult.contextBlock)
                    } else {
                        append("\n\n[Current date & time: ${LiveWebHelper.currentDateString()}]")
                    }
                    if (langRule.isNotBlank()) {
                        append("\n\n[Response language preference: $langRule]")
                    }
                }.take(11_800)

                var usedProvider = provider
                var usedModel = model
                var lastError: Throwable? = null
                var res: com.nexusai.app.data.ChatReply? = null

                for ((attemptIdx, cand) in candidates.withIndex()) {
                    try {
                        usedProvider = cand.provider
                        usedModel = cand.modelId
                        if (attemptIdx > 0) {
                            _state.update {
                                it.copy(
                                    messages = updatedMessages + ChatMessage(
                                        role = "assistant",
                                        content = "Thinking…",
                                        meta = "${cand.provider} · ${cand.modelId.substringAfterLast("/")}$routeBadge · fallback"
                                    )
                                )
                            }
                        }
                        val attemptRes = api.sendChat(
                            token = s.idToken,
                            provider = cand.provider,
                            model = cand.modelId,
                            messages = updatedMessages,
                            lastMessageContent = apiText,
                            lastMessageAttachments = attachments,
                            workspaceToolsEnabled = useTools,
                            clientWebGrounded = liveResult != null && liveResult.sourceCount > 0,
                            onCallCreated = { call -> activeChatCall = call }
                        )
                        if (attemptRes.reply.isNotBlank()) {
                            res = attemptRes
                            break
                        } else {
                            val emptyErr = IllegalStateException("Empty reply from ${cand.provider} · ${cand.modelId}")
                            lastError = emptyErr
                            res = null
                            if (attemptIdx == candidates.lastIndex) {
                                throw emptyErr
                            }
                        }
                    } catch (err: Throwable) {
                        if (err is CancellationException) throw err
                        lastError = err
                        val msg = err.message.orEmpty().lowercase()
                        if (msg.contains("session expired") || msg.contains("not signed in")) throw err
                        val retryable = isAutoMode ||
                            msg.contains("provider returned error") ||
                            msg.contains("no longer") ||
                            msg.contains("deprecated") ||
                            msg.contains("decommissioned") ||
                            msg.contains("not found") ||
                            msg.contains("not supported") ||
                            msg.contains("400") ||
                            msg.contains("401") ||
                            msg.contains("402") ||
                            msg.contains("403") ||
                            msg.contains("404") ||
                            msg.contains("429") ||
                            msg.contains("500") ||
                            msg.contains("502") ||
                            msg.contains("503") ||
                            msg.contains("504") ||
                            msg.contains("credit") ||
                            msg.contains("payment") ||
                            msg.contains("billing") ||
                            msg.contains("invalid") ||
                            msg.contains("model") ||
                            msg.contains("image") ||
                            msg.contains("vision") ||
                            msg.contains("multimodal") ||
                            msg.contains("tool") ||
                            msg.contains("rate") ||
                            msg.contains("quota") ||
                            msg.contains("overload") ||
                            msg.contains("unavailable") ||
                            msg.contains("busy") ||
                            msg.contains("capacity") ||
                            msg.contains("timeout") ||
                            msg.contains("socket") ||
                            msg.contains("eof") ||
                            msg.contains("reset") ||
                            msg.contains("empty") ||
                            msg.contains("failed")
                        if (!retryable || attemptIdx == candidates.lastIndex) {
                            throw err
                        }
                    }
                }

                val finalReply = res ?: throw (lastError ?: IllegalStateException("No available AI model responded."))
                activeChatCall = null
                replyReceived = true
                provider = usedProvider
                model = usedModel
                val webBadge = if (liveResult != null && liveResult.sourceCount > 0) {
                    " · Live Web (${liveResult.summaryLabel})"
                } else ""
                val toolMeta = if (finalReply.toolsUsed.isNotEmpty()) {
                    " · Tools: ${finalReply.toolsUsed.distinct().joinToString(", ")}"
                } else ""
                val assistantMsg = ChatMessage(
                    role = "assistant",
                    content = finalReply.reply,
                    meta = "$usedProvider · ${usedModel.substringAfterLast("/")}$routeBadge$webBadge$toolMeta"
                )
                val finalMessages = updatedMessages + assistantMsg
                _state.update { it.copy(messages = finalMessages, sending = false) }

                if (_state.value.prefs.voiceOutput) {
                    voiceAssistant?.speak(finalReply.reply, _state.value.prefs.voiceLanguage)
                }
                if (_state.value.prefs.notifyDone && !appVisible) {
                    NotificationHelper.showTaskComplete(getApplication())
                }

                runCatching {
                    val createdAt = firebase.saveChat(
                        session = s,
                        chatId = _state.value.currentChatId,
                        title = finalMessages.firstOrNull { it.role == "user" }?.content ?: "New conversation",
                        provider = provider,
                        model = model,
                        messages = finalMessages,
                        existingCreatedAt = _state.value.currentChatCreatedAt
                    )
                    _state.update { it.copy(currentChatCreatedAt = createdAt) }
                    loadHistory()
                }.onFailure { saveErr ->
                    showToast("Cloud save failed: ${saveErr.message}")
                }
            } catch (_: CancellationException) {
                activeChatCall = null
                // Already handled by stopGenerating()
            } catch (err: IOException) {
                if (activeChatCall?.isCanceled() == true) {
                    activeChatCall = null
                    return@launch
                }
                activeChatCall = null
                val errMsg = ChatMessage(role = "assistant", content = "Network error: ${err.message}")
                _state.update { it.copy(messages = updatedMessages + errMsg, sending = false) }
                showToast(err.message ?: "Network error.")
            } catch (err: Throwable) {
                activeChatCall = null
                if (!replyReceived) {
                    val errMsg = ChatMessage(role = "assistant", content = "Request failed: ${err.message}")
                    _state.update { it.copy(messages = updatedMessages + errMsg, sending = false) }
                } else {
                    _state.update { it.copy(sending = false) }
                }
                showToast(err.message ?: "Chat request failed.")
            }
        }
    }

    // Connections: Google Workspace + External MCP
    fun refreshWorkspaceAndMcp() {
        viewModelScope.launch {
            _state.update { it.copy(loadingMcp = true) }
            runCatching {
                val s = validSession()
                val status = runCatching { api.googleStatus(s.idToken) }.getOrNull()
                val perms = runCatching { api.getWorkspacePermissions(s.idToken) }.getOrDefault(WorkspacePermissions())
                val servers = runCatching { api.listMcpServers(s.idToken) }.getOrDefault(emptyList())
                Triple(status, perms, servers)
            }.onSuccess { (status, perms, servers) ->
                _state.update {
                    val next = it.copy(
                        workspaceStatus = status,
                        workspacePerms = perms,
                        mcpServers = servers,
                        loadingMcp = false
                    )
                    if (!next.toolsToggleAvailable) next.copy(allowToolsForReply = false) else next
                }
            }.onFailure { err ->
                _state.update { it.copy(loadingMcp = false, toastMessage = err.message) }
            }
        }
    }

    fun connectGoogleWorkspace(activityContext: Context) {
        viewModelScope.launch {
            runCatching {
                val s = validSession()
                api.startGoogleOAuth(s.idToken)
            }.onSuccess { url ->
                val uri = Uri.parse(url)
                runCatching {
                    CustomTabsIntent.Builder().build().launchUrl(activityContext, uri)
                }.onFailure {
                    runCatching {
                        activityContext.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri))
                    }.onFailure {
                        showToast("No browser found to complete Google sign-in.")
                    }
                }
            }.onFailure { err -> showToast(err.message ?: "Could not start Google connection.") }
        }
    }

    fun disconnectGoogleWorkspace() {
        viewModelScope.launch {
            runCatching {
                val s = validSession()
                api.disconnectGoogle(s.idToken)
            }.onSuccess {
                showToast("Google Workspace disconnected.")
                _state.update {
                    it.copy(
                        gmailResults = emptyList(),
                        gmailPreview = null,
                        calendarResults = emptyList(),
                        driveResults = emptyList(),
                        drivePreview = null
                    )
                }
                refreshWorkspaceAndMcp()
            }.onFailure { err -> showToast(err.message ?: "Could not disconnect.") }
        }
    }

    fun updateWorkspacePermission(service: String, enabled: Boolean) {
        val current = _state.value.workspacePerms
        val updated = when (service) {
            "gmail" -> current.copy(gmail = enabled)
            "calendar" -> current.copy(calendar = enabled)
            "drive" -> current.copy(drive = enabled)
            else -> return
        }
        viewModelScope.launch {
            _state.update { it.copy(permSaving = true) }
            runCatching {
                val s = validSession()
                api.saveWorkspacePermissions(s.idToken, updated)
            }.onSuccess { saved ->
                _state.update {
                    val next = it.copy(workspacePerms = saved, permSaving = false)
                    if (!next.toolsToggleAvailable) next.copy(allowToolsForReply = false) else next
                }
                showToast("Permission updated.")
            }.onFailure { err ->
                _state.update { it.copy(permSaving = false, toastMessage = err.message) }
            }
        }
    }

    fun searchGmail(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(toolBusy = true, gmailPreview = null, workspaceToolMessage = null) }
            runCatching {
                api.searchGmail(validSession().idToken, query.trim())
            }.onSuccess { items ->
                _state.update {
                    it.copy(
                        toolBusy = false,
                        gmailResults = items,
                        workspaceToolMessage = if (items.isEmpty()) "No Gmail messages found." else null
                    )
                }
            }.onFailure { err ->
                _state.update { it.copy(toolBusy = false, workspaceToolMessage = "Error: ${err.message}") }
            }
        }
    }

    fun readGmail(messageId: String) {
        viewModelScope.launch {
            _state.update { it.copy(toolBusy = true) }
            runCatching { api.readGmail(validSession().idToken, messageId) }
                .onSuccess { p -> _state.update { it.copy(toolBusy = false, gmailPreview = p) } }
                .onFailure { err -> _state.update { it.copy(toolBusy = false, toastMessage = err.message) } }
        }
    }

    fun clearGmailPreview() { _state.update { it.copy(gmailPreview = null) } }
    fun setCalendarDays(days: Int) { _state.update { it.copy(calendarDays = days) } }

    fun loadCalendar() {
        viewModelScope.launch {
            _state.update { it.copy(toolBusy = true, workspaceToolMessage = null) }
            runCatching {
                api.listCalendar(validSession().idToken, _state.value.calendarDays)
            }.onSuccess { items ->
                _state.update {
                    it.copy(
                        toolBusy = false,
                        calendarResults = items,
                        workspaceToolMessage = if (items.isEmpty()) "No upcoming events found." else null
                    )
                }
            }.onFailure { err ->
                _state.update { it.copy(toolBusy = false, workspaceToolMessage = "Error: ${err.message}") }
            }
        }
    }

    fun searchDrive(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch {
            _state.update { it.copy(toolBusy = true, drivePreview = null, workspaceToolMessage = null) }
            runCatching {
                api.searchDrive(validSession().idToken, query.trim())
            }.onSuccess { items ->
                _state.update {
                    it.copy(
                        toolBusy = false,
                        driveResults = items,
                        workspaceToolMessage = if (items.isEmpty()) "No Drive files found." else null
                    )
                }
            }.onFailure { err ->
                _state.update { it.copy(toolBusy = false, workspaceToolMessage = "Error: ${err.message}") }
            }
        }
    }

    fun previewDrive(fileId: String) {
        viewModelScope.launch {
            _state.update { it.copy(toolBusy = true) }
            runCatching { api.previewDrive(validSession().idToken, fileId) }
                .onSuccess { p -> _state.update { it.copy(toolBusy = false, drivePreview = p) } }
                .onFailure { err -> _state.update { it.copy(toolBusy = false, toastMessage = err.message) } }
        }
    }

    fun clearDrivePreview() { _state.update { it.copy(drivePreview = null) } }

    fun connectMcpServer(name: String, url: String, token: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(mcpConnecting = true) }
            runCatching {
                api.connectMcpServer(validSession().idToken, name, url, token)
            }.onSuccess { count ->
                _state.update { it.copy(mcpConnecting = false) }
                showToast("Connected. Discovered $count tools; all are disabled by default.")
                onSuccess()
                refreshWorkspaceAndMcp()
            }.onFailure { err ->
                _state.update { it.copy(mcpConnecting = false, toastMessage = err.message) }
            }
        }
    }

    fun refreshMcpServer(serverId: String) {
        viewModelScope.launch {
            runCatching { api.refreshMcpServer(validSession().idToken, serverId) }
                .onSuccess {
                    showToast("MCP tools refreshed.")
                    refreshWorkspaceAndMcp()
                }
                .onFailure { err -> showToast(err.message ?: "Could not refresh tools.") }
        }
    }

    fun updateMcpTool(serverId: String, toolName: String, readOnly: Boolean, aiEnabled: Boolean) {
        viewModelScope.launch {
            runCatching { api.updateMcpTool(validSession().idToken, serverId, toolName, readOnly, aiEnabled) }
                .onSuccess {
                    showToast("Tool permission saved.")
                    refreshWorkspaceAndMcp()
                }
                .onFailure { err -> showToast(err.message ?: "Could not update permission.") }
        }
    }

    fun callMcpTool(serverId: String, toolName: String, argsText: String) {
        val parsed = runCatching { JSONObject(argsText.ifBlank { "{}" }) }.getOrElse {
            showToast("Arguments must be valid JSON.")
            return
        }
        val key = "$serverId::$toolName"
        _state.update { it.copy(mcpCallOutputs = it.mcpCallOutputs + (key to "Executing…")) }
        viewModelScope.launch {
            runCatching { api.callMcpTool(validSession().idToken, serverId, toolName, parsed) }
                .onSuccess { out ->
                    _state.update { it.copy(mcpCallOutputs = it.mcpCallOutputs + (key to out)) }
                }
                .onFailure { err ->
                    _state.update { it.copy(mcpCallOutputs = it.mcpCallOutputs + (key to "Error: ${err.message}")) }
                }
        }
    }

    fun deleteMcpServer(serverId: String) {
        viewModelScope.launch {
            runCatching { api.deleteMcpServer(validSession().idToken, serverId) }
                .onSuccess {
                    showToast("MCP server removed.")
                    refreshWorkspaceAndMcp()
                }
                .onFailure { err -> showToast(err.message ?: "Could not remove server.") }
        }
    }

    override fun onCleared() {
        activeChatCall?.cancel()
        voiceAssistant?.release()
        super.onCleared()
    }
}
