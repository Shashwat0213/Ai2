package com.nexusai.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nexusai.app.data.AppPage
import com.nexusai.app.native.FileHelper
import com.nexusai.app.native.NexusVoiceService
import com.nexusai.app.ui.screens.AuthScreen
import com.nexusai.app.ui.screens.ChatScreen
import com.nexusai.app.ui.screens.ChipRow
import com.nexusai.app.ui.screens.ConnectionsScreen
import com.nexusai.app.ui.screens.MoreScreen
import com.nexusai.app.ui.screens.SplashLoadingScreen
import com.nexusai.app.ui.screens.VoiceScreen
import com.nexusai.app.ui.theme.Nexus
import com.nexusai.app.ui.theme.NexusTheme

class MainActivity : ComponentActivity() {
    private val vm: NexusViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            val state by vm.state.collectAsState()
            val lifecycleOwner = LocalLifecycleOwner.current
            var showSplash by remember { mutableStateOf(true) }

            DisposableEffect(lifecycleOwner) {
                val obs = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> vm.onAppVisibilityChanged(true)
                        Lifecycle.Event.ON_PAUSE -> vm.onAppVisibilityChanged(false)
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }

            NexusTheme(themeMode = state.prefs.themeMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    NexusRoot(state = state, vm = vm)
                    AnimatedVisibility(
                        visible = showSplash,
                        exit = fadeOut(animationSpec = tween(420))
                    ) {
                        SplashLoadingScreen(onFinished = { showSplash = false })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        // Handle Quick Settings Tile, Quick Voice Bar, Shortcuts & VOICE_COMMAND
        when (intent.action) {
            NexusVoiceService.ACTION_START_VOICE, Intent.ACTION_VOICE_COMMAND -> {
                vm.requestShortcutAction(NexusVoiceService.ACTION_START_VOICE)
                return
            }
            NexusVoiceService.ACTION_SCAN_PHOTO -> {
                vm.requestShortcutAction(NexusVoiceService.ACTION_SCAN_PHOTO)
                return
            }
            NexusVoiceService.ACTION_NEW_CHAT -> {
                vm.newChat()
                return
            }
            NexusVoiceService.ACTION_OPEN_PLUGINS -> {
                vm.setPage(AppPage.CONNECTIONS)
                return
            }
            Intent.ACTION_SEND -> {
                val type = intent.type.orEmpty()
                if (type.startsWith("text/")) {
                    intent.getStringExtra(Intent.EXTRA_TEXT)?.let { vm.handleSharedText(it) }
                    return
                } else if (type.startsWith("image/")) {
                    val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_STREAM)
                    }
                    if (uri != null) vm.handleSharedImage(uri)
                    return
                }
            }
        }

        if (intent.getBooleanExtra(NexusVoiceService.EXTRA_FROM_WAKE_SERVICE, false)) {
            val cmd = intent.getStringExtra(NexusVoiceService.EXTRA_VOICE_COMMAND)
            intent.removeExtra(NexusVoiceService.EXTRA_FROM_WAKE_SERVICE)
            intent.removeExtra(NexusVoiceService.EXTRA_VOICE_COMMAND)
            if (!cmd.isNullOrBlank()) {
                vm.handleVoiceCommandFromService(cmd)
            }
            return
        }
        val data = intent.data ?: return
        if (data.scheme == "nexusai" && data.host == "workspace") {
            vm.onDeepLinkWorkspace(data.getQueryParameter("workspace"))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NexusRoot(state: NexusUiState, vm: NexusViewModel) {
    val colors = Nexus.colors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearToast()
    }

    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.addAttachments(uris)
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingPhotoUri
        pendingPhotoUri = null
        if (ok && uri != null) vm.addAttachments(listOf(uri))
    }

    val launchCamera = {
        val (uri, _) = FileHelper.createCameraImageUri(context)
        pendingPhotoUri = uri
        takePicture.launch(uri)
    }

    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else vm.showToast("Camera permission is required to take a photo.")
    }

    var pendingVoiceAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pendingVoiceAction
        pendingVoiceAction = null
        if (granted) action?.invoke() else vm.showToast("Microphone permission is required for voice input.")
    }

    val systemVoiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            val text = matches?.firstOrNull()?.trim().orEmpty()
            if (text.isNotEmpty()) {
                vm.onVoiceResult(text, state.systemVoiceAutoSend)
            } else {
                vm.showToast("No speech detected. Try again.")
            }
        }
    }

    LaunchedEffect(state.systemVoiceNonce) {
        if (state.systemVoiceNonce == 0) return@LaunchedEffect
        val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, state.prefs.voiceLanguage)
            putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Speak to NEXUS AI…")
        }
        runCatching {
            systemVoiceLauncher.launch(intent)
        }.onFailure {
            vm.showToast("No speech recognizer installed on this device. Install 'Google' app for voice typing.")
        }
    }

    var pendingNotifyAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = pendingNotifyAction
        pendingNotifyAction = null
        if (action != null) {
            action()
            if (!granted) vm.showToast("Allow notifications so the Quick Voice Bar stays visible.")
        } else {
            vm.updateNotifyDone(granted)
            if (!granted) vm.showToast("Allow notifications in system settings for completion alerts.")
        }
    }

    val requestMicThen = { action: () -> Unit ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            action()
        } else {
            pendingVoiceAction = action
            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val requestBackgroundWakeStart = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            pendingNotifyAction = { vm.setWakeWordEnabled(true) }
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.setWakeWordEnabled(true)
        }
    }

    LaunchedEffect(state.pendingShortcutAction, state.session) {
        val action = state.pendingShortcutAction ?: return@LaunchedEffect
        if (state.session == null) return@LaunchedEffect
        vm.consumeShortcutAction()
        when (action) {
            NexusVoiceService.ACTION_START_VOICE -> {
                vm.setPage(AppPage.VOICE)
                requestMicThen { vm.toggleListening(autoSend = true) }
            }
            NexusVoiceService.ACTION_SCAN_PHOTO -> {
                vm.setPage(AppPage.CHAT)
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    launchCamera()
                } else {
                    cameraPermission.launch(Manifest.permission.CAMERA)
                }
            }
        }
    }

    state.availableUpdate?.let { update ->
        val sizeMb = if (update.sizeBytes > 0L) String.format(java.util.Locale.US, " (%.1f MB)", update.sizeBytes / (1024.0 * 1024.0)) else ""
        AlertDialog(
            onDismissRequest = { if (!state.downloadingUpdate) vm.dismissUpdateDialog() },
            containerColor = colors.surface,
            titleContentColor = colors.text,
            textContentColor = colors.text,
            icon = {
                Icon(
                    Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = colors.cyan,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    "Update available · ${update.tagName}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${update.title}$sizeMb",
                        color = colors.cyan,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp
                    )
                    Text(
                        text = update.notes.ifBlank { "Bug fixes and improvements." },
                        color = colors.muted,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp)
                            .verticalScroll(rememberScrollState())
                    )
                    if (state.downloadingUpdate) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                progress = { state.updateProgress.coerceIn(0f, 1f) },
                                color = colors.cyan,
                                trackColor = colors.surfaceAlt,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(99.dp))
                            )
                            Text(
                                "Downloading… ${(state.updateProgress * 100).toInt()}%",
                                color = colors.cyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { vm.downloadAndInstallUpdate(context) },
                    enabled = !state.downloadingUpdate
                ) {
                    Text(if (state.downloadingUpdate) "Downloading…" else "Update now")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = vm::dismissUpdateDialog,
                    enabled = !state.downloadingUpdate
                ) {
                    Text("Later", color = colors.muted)
                }
            }
        )
    }

    if (state.session == null) {
        Scaffold(
            containerColor = colors.bg,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { _ ->
            AuthScreen(
                state = state,
                onSignIn = vm::signIn,
                onSignUp = vm::signUp,
                onGoogleSignIn = vm::signInWithGoogle,
                onForgotPassword = vm::sendPasswordReset,
                onToggleMode = vm::toggleAuthMode
            )
        }
        return
    }

    if (state.showModelSheet) {
        ModalBottomSheet(
            onDismissRequest = { vm.setShowModelSheet(false) },
            containerColor = colors.surface,
            contentColor = colors.text
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Smart Model Switcher", color = colors.text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Text(
                    if (state.prefs.modelMode == "auto")
                        "Smart mode automatically selects the best free model across Groq, Gemini & OpenRouter (:free) for every task. Switch to Manual to pick your own model."
                    else
                        "Manual mode — choose any provider and model directly.",
                    color = colors.muted,
                    fontSize = 12.sp
                )
                ChipRow(
                    label = "Mode",
                    options = listOf("auto" to "⚡ Auto (Smart)", "manual" to "Manual"),
                    selected = state.prefs.modelMode,
                    onSelect = vm::updateModelMode
                )
                if (state.prefs.modelMode == "auto") {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.bg)
                            .border(1.dp, colors.cyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Text("Active Smart Routing (Free & Best)", color = colors.cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("• Photos / Vision → Gemini → OpenRouter :free → Groq", color = colors.text, fontSize = 11.5.sp)
                        Text("• PDFs / Docs → Gemini → Groq → OpenRouter :free", color = colors.text, fontSize = 11.5.sp)
                        Text("• Live Web / Fast → Groq → Gemini → OpenRouter :free", color = colors.text, fontSize = 11.5.sp)
                        Text("• Code → Groq → OpenRouter :free → Gemini", color = colors.text, fontSize = 11.5.sp)
                        Text("• Reasoning → OpenRouter :free → Gemini → Groq", color = colors.text, fontSize = 11.5.sp)
                        HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 4.dp))
                        val groqCount = state.providerModels["groq"]?.size ?: 0
                        val gemCount = state.providerModels["gemini"]?.size ?: 0
                        val orFreeCount = state.providerModels["openrouter"]?.count {
                            it.id.endsWith(":free", ignoreCase = true) || it.id.equals("openrouter/free", ignoreCase = true)
                        } ?: 0
                        Text(
                            "Loaded pools · Groq: $groqCount · Gemini: $gemCount · OpenRouter free: $orFreeCount",
                            color = colors.muted,
                            fontSize = 10.5.sp
                        )
                        Spacer(Modifier.height(2.dp))
                        Button(
                            onClick = { vm.updateModelMode("manual") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Switch to Manual to pick a model", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    ChipRow(
                        label = "Provider",
                        options = listOf("groq" to "Groq", "openrouter" to "OpenRouter", "gemini" to "Gemini"),
                        selected = state.prefs.provider,
                        onSelect = vm::updateProvider
                    )
                    HorizontalDivider(color = colors.border)
                    Text("Available models (${state.filteredModels.size})", color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(state.filteredModels, key = { it.id }) { m ->
                            val selected = m.id == state.selectedModelId
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.cyan.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable {
                                        vm.updateSelectedModel(m.id)
                                        vm.setShowModelSheet(false)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    m.label,
                                    color = if (selected) colors.cyan else colors.text,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    Scaffold(
        containerColor = colors.bg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppTopBar(
                state = state,
                onToggleTools = vm::toggleAllowToolsForReply,
                onNewChat = vm::newChat
            )
        },
        bottomBar = {
            AppBottomBar(
                currentPage = state.currentPage,
                googleConnected = state.workspaceStatus?.connected == true,
                onSelectPage = vm::setPage
            )
        },
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .imePadding()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.currentPage) {
                AppPage.CHAT -> ChatScreen(
                    state = state,
                    onPromptChange = vm::setPromptDraft,
                    onSend = vm::sendMessage,
                    onStop = vm::stopGenerating,
                    onRegenerate = vm::regenerateLastReply,
                    onEditUserMessage = vm::editUserMessage,
                    onSpeakMessage = vm::speakText,
                    onExportPdf = vm::exportMessageAsPdf,
                    onExportExcel = vm::exportMessageAsExcel,
                    onOpenExported = vm::openExportedFile,
                    onShareExported = vm::shareExportedFile,
                    onSaveImage = vm::saveGeneratedImage,
                    onShareImage = vm::shareGeneratedImage,
                    onRegenerateImage = vm::regenerateImage,
                    onPickFiles = {
                        filePicker.launch(arrayOf("image/*", "application/pdf", "text/plain", "text/markdown", "text/csv"))
                    },
                    onTakePhoto = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            launchCamera()
                        } else {
                            cameraPermission.launch(Manifest.permission.CAMERA)
                        }
                    },
                    onToggleMic = { requestMicThen { vm.toggleListening(autoSend = false) } },
                    onRemoveAttachment = vm::removeAttachment,
                    onOpenModelSheet = { vm.setShowModelSheet(true) },
                    onOpenPlugins = { vm.setPage(AppPage.CONNECTIONS) },
                    onToggleLiveWeb = vm::toggleLiveWeb,
                    onQuickPrompt = vm::setPromptDraft,
                    onCopied = vm::showToast
                )

                AppPage.CONNECTIONS -> ConnectionsScreen(
                    state = state,
                    onConnectGoogle = vm::connectGoogleWorkspace,
                    onDisconnectGoogle = vm::disconnectGoogleWorkspace,
                    onTogglePermission = vm::updateWorkspacePermission,
                    onRefreshAll = vm::refreshWorkspaceAndMcp,
                    onSearchGmail = vm::searchGmail,
                    onReadGmail = vm::readGmail,
                    onClearGmailPreview = vm::clearGmailPreview,
                    onCalendarDaysChange = vm::setCalendarDays,
                    onLoadCalendar = vm::loadCalendar,
                    onSearchDrive = vm::searchDrive,
                    onPreviewDrive = vm::previewDrive,
                    onClearDrivePreview = vm::clearDrivePreview,
                    onConnectMcp = vm::connectMcpServer,
                    onRefreshMcp = vm::refreshMcpServer,
                    onUpdateMcpTool = vm::updateMcpTool,
                    onCallMcpTool = vm::callMcpTool,
                    onDeleteMcp = vm::deleteMcpServer,
                    onQuickPhoneCommand = vm::runQuickPhoneCommand
                )

                AppPage.VOICE -> VoiceScreen(
                    state = state,
                    onToggleListening = { requestMicThen { vm.toggleListening(autoSend = true) } },
                    onLanguageChange = vm::updateVoiceLanguage,
                    onToggleVoiceOutput = vm::toggleVoiceOutput,
                    onReadLastReply = vm::readLastReply,
                    onStopSpeaking = vm::stopSpeaking,
                    onWakeWordChange = { enabled ->
                        if (enabled) requestBackgroundWakeStart()
                        else vm.setWakeWordEnabled(false)
                    },
                    onInAppWakeWordChange = { enabled ->
                        if (enabled) requestMicThen { vm.setInAppWakeWordEnabled(true) }
                        else vm.setInAppWakeWordEnabled(false)
                    },
                    onQuickPhoneCommand = vm::runQuickPhoneCommand
                )

                AppPage.MORE -> MoreScreen(
                    state = state,
                    onSignOut = vm::signOut,
                    onProviderChange = vm::updateProvider,
                    onModelChange = vm::updateSelectedModel,
                    onModelModeChange = vm::updateModelMode,
                    onThemeChange = vm::updateThemeMode,
                    onAutoLanguageChange = vm::updateAutoLanguage,
                    onNotifyDoneChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            vm.updateNotifyDone(enabled)
                        }
                    },
                    onWakeWordChange = { enabled ->
                        if (enabled) requestBackgroundWakeStart()
                        else vm.setWakeWordEnabled(false)
                    },
                    onInAppWakeWordChange = { enabled ->
                        if (enabled) requestMicThen { vm.setInAppWakeWordEnabled(true) }
                        else vm.setInAppWakeWordEnabled(false)
                    },
                    onCheckUpdate = { vm.checkForUpdates(manual = true) },
                    onHistorySearchChange = vm::setHistorySearch,
                    onOpenChat = vm::openChat,
                    onDeleteChat = vm::deleteChat,
                    onRefreshHistory = vm::loadHistory
                )
            }
        }
    }
}

@Composable
private fun AppTopBar(
    state: NexusUiState,
    onToggleTools: () -> Unit,
    onNewChat: () -> Unit
) {
    val colors = Nexus.colors
    Column(modifier = Modifier.fillMaxWidth().background(colors.bg).statusBarsPadding()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.nexus_logo),
                contentDescription = "NEXUS AI",
                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
            )
            Spacer(Modifier.width(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("NEXUS", color = colors.text, fontWeight = FontWeight.Black, fontSize = 16.sp, letterSpacing = 0.6.sp)
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (state.backendOnline) colors.green else colors.warning)
                )
            }

            val toolsEnabled = state.toolsToggleAvailable
            val toolsActive = state.allowToolsForReply && toolsEnabled
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (toolsActive) colors.cyan.copy(alpha = 0.16f) else colors.surface)
                    .border(1.dp, if (toolsActive) colors.cyan else colors.border, RoundedCornerShape(99.dp))
                    .clickable(enabled = toolsEnabled) { onToggleTools() }
                    .padding(horizontal = 11.dp, vertical = 7.dp)
            ) {
                Icon(
                    Icons.Rounded.Hub,
                    contentDescription = "Toggle tools for reply",
                    tint = if (toolsEnabled) (if (toolsActive) colors.cyan else colors.text) else colors.muted.copy(alpha = 0.45f),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    if (toolsActive) "Tools ON" else "Tools",
                    color = if (toolsEnabled) (if (toolsActive) colors.cyan else colors.text) else colors.muted.copy(alpha = 0.45f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.width(8.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .border(1.dp, colors.border, CircleShape)
                    .clickable { onNewChat() }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New chat", tint = colors.cyan, modifier = Modifier.size(19.dp))
            }
        }
        HorizontalDivider(color = colors.border.copy(alpha = 0.45f))
    }
}

@Composable
private fun AppBottomBar(
    currentPage: AppPage,
    googleConnected: Boolean,
    onSelectPage: (AppPage) -> Unit
) {
    val colors = Nexus.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.bg)
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(99.dp))
                .background(colors.surface)
                .border(1.dp, colors.border, RoundedCornerShape(99.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            val items = listOf(
                Triple(AppPage.CHAT, Icons.Rounded.ChatBubbleOutline, false),
                Triple(AppPage.CONNECTIONS, Icons.Rounded.Extension, googleConnected),
                Triple(AppPage.VOICE, Icons.Rounded.Mic, false),
                Triple(AppPage.MORE, Icons.Rounded.GridView, false)
            )
            items.forEach { (page, icon, showDot) ->
                val active = currentPage == page
                val pillBg by animateColorAsState(if (active) colors.cyan.copy(alpha = 0.16f) else Color.Transparent, label = "pillBg")
                val tint by animateColorAsState(if (active) colors.cyan else colors.muted, label = "tint")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(99.dp))
                        .background(pillBg)
                        .clickable { onSelectPage(page) }
                        .padding(vertical = 10.dp, horizontal = 6.dp)
                ) {
                    Box {
                        Icon(icon, contentDescription = page.label, tint = tint, modifier = Modifier.size(19.dp))
                        if (showDot) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(colors.green)
                            )
                        }
                    }
                    if (active) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            page.label,
                            color = tint,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
