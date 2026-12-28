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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import com.nexusai.app.ui.screens.AuthScreen
import com.nexusai.app.ui.screens.ChatScreen
import com.nexusai.app.ui.screens.ConnectionsScreen
import com.nexusai.app.ui.screens.MoreScreen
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
                NexusRoot(state = state, vm = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "nexusai" && data.host == "workspace") {
            vm.onDeepLinkWorkspace(data.getQueryParameter("workspace"))
        }
    }
}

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

    // Runtime permission & picker launchers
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

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.updateNotifyDone(granted)
        if (!granted) vm.showToast("Allow notifications in system settings for completion alerts.")
    }

    val requestMicThen = { action: () -> Unit ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            action()
        } else {
            pendingVoiceAction = action
            audioPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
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
                    onToggleMic = { requestMicThen { vm.toggleListening() } },
                    onRemoveAttachment = vm::removeAttachment,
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
                    onDeleteMcp = vm::deleteMcpServer
                )

                AppPage.VOICE -> VoiceScreen(
                    state = state,
                    onToggleListening = { requestMicThen { vm.toggleListening() } },
                    onLanguageChange = vm::updateVoiceLanguage,
                    onToggleVoiceOutput = vm::toggleVoiceOutput
                )

                AppPage.MORE -> MoreScreen(
                    state = state,
                    onSignOut = vm::signOut,
                    onProviderChange = vm::updateProvider,
                    onModelChange = vm::updateSelectedModel,
                    onModelModeChange = vm::updateModelMode,
                    onModelGroupChange = vm::updateModelGroup,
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
                        if (enabled) requestMicThen { vm.setWakeWordEnabled(true) }
                        else vm.setWakeWordEnabled(false)
                    },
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Image(
            painter = painterResource(R.drawable.nexus_logo),
            contentDescription = "NEXUS AI",
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("NEXUS AI", color = colors.text, fontWeight = FontWeight.Black, fontSize = 14.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (state.backendOnline) colors.green else colors.warning)
                )
                Text(
                    state.backendStatus,
                    color = colors.muted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Tools toggle chip
        val toolsEnabled = state.toolsToggleAvailable
        val toolsActive = state.allowToolsForReply && toolsEnabled
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (toolsActive) colors.cyan.copy(alpha = 0.2f) else colors.surfaceAlt)
                .border(1.dp, if (toolsActive) colors.cyan else colors.border, RoundedCornerShape(10.dp))
                .clickable(enabled = toolsEnabled) { onToggleTools() }
                .padding(horizontal = 9.dp, vertical = 7.dp)
        ) {
            Icon(
                Icons.Rounded.Hub,
                contentDescription = "Toggle tools for reply",
                tint = if (toolsEnabled) (if (toolsActive) colors.cyan else colors.text) else colors.muted.copy(alpha = 0.45f),
                modifier = Modifier.size(14.dp)
            )
            Text(
                "Tools",
                color = if (toolsEnabled) (if (toolsActive) colors.cyan else colors.text) else colors.muted.copy(alpha = 0.45f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.width(7.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceAlt)
                .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                .clickable { onNewChat() }
                .padding(horizontal = 9.dp, vertical = 7.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "New chat", tint = colors.cyan, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(2.dp))
            Text("New", color = colors.text, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AppBottomBar(
    currentPage: AppPage,
    googleConnected: Boolean,
    onSelectPage: (AppPage) -> Unit
) {
    val colors = Nexus.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .border(1.dp, colors.border.copy(alpha = 0.6f))
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        val items = listOf(
            Triple(AppPage.CHAT, Icons.Rounded.ChatBubbleOutline, false),
            Triple(AppPage.CONNECTIONS, Icons.Rounded.Hub, googleConnected),
            Triple(AppPage.VOICE, Icons.Rounded.Mic, false),
            Triple(AppPage.MORE, Icons.Rounded.GridView, false)
        )
        items.forEach { (page, icon, showDot) ->
            val active = currentPage == page
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectPage(page) }
                    .padding(vertical = 6.dp)
            ) {
                Box {
                    Icon(icon, contentDescription = page.label, tint = if (active) colors.cyan else colors.muted, modifier = Modifier.size(22.dp))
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
                Spacer(Modifier.height(2.dp))
                Text(
                    page.label,
                    color = if (active) colors.cyan else colors.muted,
                    fontSize = 10.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
