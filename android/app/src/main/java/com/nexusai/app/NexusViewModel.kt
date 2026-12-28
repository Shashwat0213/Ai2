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
import com.nexusai.app.native.FileHelper
import com.nexusai.app.native.GoogleSignInHelper
import com.nexusai.app.native.LanguageHelper
import com.nexusai.app.native.NotificationHelper
import com.nexusai.app.native.VoiceAssistant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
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
    val loadingModels: Boolean = false,

    val currentChatId: String = UUID.randomUUID().toString(),
    val currentChatCreatedAt: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val pendingAttachments: List<AttachmentItem> = emptyList(),
    val promptDraft: String = "",
    val sending: Boolean = false,
    val allowToolsForReply: Boolean = false,
    val history: List<ChatSummary> = emptyList(),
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

    val isListening: Boolean = false,
    val voiceStatus: String = "Voice is off until you start it.",
    val wakeWordEnabled: Boolean = false,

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

    init {
        NotificationHelper.ensureChannel(app)
        voiceAssistant = VoiceAssistant(
            context = app,
            onListeningChanged = { listening -> _state.update { it.copy(isListening = listening) } },
            onStatus = { status -> _state.update { it.copy(voiceStatus = status) } },
            onFinalTranscript = { text ->
                _state.update { it.copy(promptDraft = text, currentPage = AppPage.CHAT) }
                sendMessage()
            },
            onWakeWordDetected = {
                _state.update { it.copy(wakeWordEnabled = false, currentPage = AppPage.CHAT) }
                viewModelScope.launch {
                    delay(150L)
                    voiceAssistant?.startListening(_state.value.prefs.voiceLanguage)
                }
            },
            onWakeWordFatalError = { msg ->
                _state.update { it.copy(wakeWordEnabled = false, toastMessage = msg) }
            }
        )

        val saved = store.loadSession()
        if (saved != null) {
            _state.update { it.copy(session = saved) }
            viewModelScope.launch { bootstrapAuthenticated() }
        }
    }

    fun onAppVisibilityChanged(visible: Boolean) {
        val returning = !appVisible && visible
        appVisible = visible
        voiceAssistant?.setAppVisible(visible, _state.value.wakeWordEnabled)
        if (returning && _state.value.session != null) {
            refreshWorkspaceAndMcp()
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
                        authMessage = err.message ?: "Google sign-in cancelled.",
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
        launchSafe { loadHistory() }
        refreshWorkspaceAndMcp()
    }

    private fun launchSafe(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }.onFailure { err ->
                val msg = err.message.orEmpty()
                if (msg.contains("Session expired", true)) signOut()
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
                                if (count > 0) "Connected · $count models" else "Backend online"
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
                        loadingModels = false,
                        prefs = newPrefs,
                        backendOnline = true,
                        backendStatus = "Connected · ${models.size} models"
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        loadingModels = false,
                        backendStatus = "Models unavailable",
                        toastMessage = err.message
                    )
                }
            }
        }
    }

    fun updateProvider(provider: String) {
        val next = _state.value.prefs.copy(provider = provider)
        store.savePreferences(next)
        _state.update { it.copy(prefs = next) }
        loadModels()
    }

    fun updateSelectedModel(modelId: String) {
        val p = _state.value.prefs
        val next = p.copy(selectedModels = p.selectedModels + (p.provider to modelId))
        store.savePreferences(next)
        _state.update { it.copy(prefs = next) }
    }

    fun updateModelMode(mode: String) {
        val next = _state.value.prefs.copy(modelMode = mode)
        store.savePreferences(next)
        _state.update { it.copy(prefs = next) }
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

    fun setWakeWordEnabled(enabled: Boolean) {
        _state.update { it.copy(wakeWordEnabled = enabled) }
        if (enabled) {
            voiceAssistant?.startWakeWord()
            showToast("Hey NEXUS listening while this app stays open.")
        } else {
            voiceAssistant?.stopWakeWord()
        }
    }

    fun toggleListening() {
        if (_state.value.isListening) {
            voiceAssistant?.stopListening()
        } else {
            if (_state.value.sending) {
                showToast("Wait for the current AI reply to finish.")
                return
            }
            voiceAssistant?.startListening(_state.value.prefs.voiceLanguage)
        }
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
            var currentList = _state.value.pendingAttachments.toMutableList()
            for (uri in uris) {
                if (currentList.size >= 5) {
                    showToast("Attach up to five files per message.")
                    break
                }
                val total = currentList.sumOf { it.sizeBytes }
                FileHelper.readAttachment(ctx, uri, total)
                    .onSuccess { currentList.add(it) }
                    .onFailure { showToast(it.message ?: "Could not read attachment.") }
            }
            _state.update { it.copy(pendingAttachments = currentList) }
        }
    }

    fun removeAttachment(id: String) {
        _state.update { it.copy(pendingAttachments = it.pendingAttachments.filterNot { a -> a.id == id }) }
    }

    fun newChat() {
        if (_state.value.sending) return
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

        val provider = st.prefs.provider
        var model = st.selectedModelId
        if (model.isBlank()) {
            showToast("Select an available model first.")
            return
        }

        val attachments = st.pendingAttachments
        val hasImage = attachments.any { it.isImage }
        if (st.prefs.modelMode == "auto") {
            val suggested = LanguageHelper.chooseTaskModel(st.allModels, displayText, hasImage)
            if (suggested != null) {
                model = suggested
                val nextPrefs = st.prefs.copy(
                    modelGroup = if (st.filteredModels.any { it.id == model }) st.prefs.modelGroup else "all",
                    selectedModels = st.prefs.selectedModels + (provider to model)
                )
                store.savePreferences(nextPrefs)
                _state.update { it.copy(prefs = nextPrefs) }
            } else if (hasImage && !ModelInfo(model, model).isVision) {
                showToast("No likely vision model found for $provider. Choose a vision model manually or switch provider.")
                return
            }
        }

        val langRule = LanguageHelper.detectReplyLanguage(displayText, st.prefs.autoLanguage)
        val apiText = if (langRule.isNotBlank()) "$displayText\n\n[Response language preference: $langRule]" else displayText
        val useTools = st.allowToolsForReply && st.toolsToggleAvailable

        val userMsg = ChatMessage(role = "user", content = displayText, attachments = attachments)
        val updatedMessages = st.messages + userMsg
        val pendingMsg = ChatMessage(role = "assistant", content = "Thinking…")

        _state.update {
            it.copy(
                sending = true,
                promptDraft = "",
                pendingAttachments = emptyList(),
                messages = updatedMessages + pendingMsg,
                allowToolsForReply = false
            )
        }

        viewModelScope.launch {
            var replyReceived = false
            try {
                val s = validSession()
                val res = api.sendChat(
                    token = s.idToken,
                    provider = provider,
                    model = model,
                    messages = updatedMessages,
                    lastMessageContent = apiText,
                    lastMessageAttachments = attachments,
                    workspaceToolsEnabled = useTools
                )
                replyReceived = true
                val toolMeta = if (res.toolsUsed.isNotEmpty()) {
                    " · Workspace: ${res.toolsUsed.distinct().joinToString(", ")}"
                } else ""
                val assistantMsg = ChatMessage(
                    role = "assistant",
                    content = res.reply,
                    meta = "$provider · $model$toolMeta"
                )
                val finalMessages = updatedMessages + assistantMsg
                _state.update { it.copy(messages = finalMessages, sending = false) }

                if (_state.value.prefs.voiceOutput) {
                    voiceAssistant?.speak(res.reply, _state.value.prefs.voiceLanguage)
                }
                if (_state.value.prefs.notifyDone && !appVisible) {
                    NotificationHelper.showTaskComplete(getApplication())
                }

                // Save to Firestore without rolling back a valid reply on save error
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
            } catch (err: Throwable) {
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

    fun clearGmailPreview() {
        _state.update { it.copy(gmailPreview = null) }
    }

    fun setCalendarDays(days: Int) {
        _state.update { it.copy(calendarDays = days) }
    }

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

    fun clearDrivePreview() {
        _state.update { it.copy(drivePreview = null) }
    }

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
        voiceAssistant?.release()
        super.onCleared()
    }
}
