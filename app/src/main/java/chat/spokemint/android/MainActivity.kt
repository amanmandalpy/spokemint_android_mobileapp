package chat.spokemint.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import chat.spokemint.android.core.i18n.AppStrings
import chat.spokemint.android.ui.SpokemintViewModel
import chat.spokemint.android.ui.components.AgeGateDialog
import chat.spokemint.android.ui.components.PostChatFeedbackDialog
import chat.spokemint.android.ui.screens.ChatRoomScreen
import chat.spokemint.android.ui.screens.FriendsAndPremiumScreen
import chat.spokemint.android.ui.screens.HomeScreen
import chat.spokemint.android.ui.screens.RoomsScreen
import chat.spokemint.android.ui.screens.SettingsScreen
import chat.spokemint.android.ui.screens.SplashAndOnboardingScreen
import chat.spokemint.android.ui.theme.SpokemintTheme

class MainActivity : ComponentActivity() {
    private val viewModel: SpokemintViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpokemintRootApp(viewModel)
        }
    }
}

@Composable
fun SpokemintRootApp(viewModel: SpokemintViewModel) {
    val state by viewModel.ui.collectAsState()
    val copy = AppStrings.forLanguage(state.languageCode)
    val layoutDir = if (AppStrings.isRtl(state.languageCode)) LayoutDirection.Rtl else LayoutDirection.Ltr
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingPermissionStart by remember { mutableStateOf(false) }

    val homePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val needed = when (state.activeMode) {
            "video" -> listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            "voice" -> listOf(Manifest.permission.RECORD_AUDIO)
            else -> emptyList()
        }
        val missing = needed.filter { results[it] != true }
        if (missing.isEmpty() && pendingPermissionStart) {
            pendingPermissionStart = false
            selectedTab = 1
            viewModel.startMatchmaking()
        } else {
            pendingPermissionStart = false
            viewModel.showBanner(
                if (state.activeMode == "video") "Camera & Microphone permission needed for Video calls."
                else "Microphone permission needed for Voice calls."
            )
            selectedTab = 1
        }
    }

    fun startFromHomeWithPermissions() {
        val needed = when (state.activeMode) {
            "video" -> listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            "voice" -> listOf(Manifest.permission.RECORD_AUDIO)
            else -> emptyList()
        }
        val missing = needed.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            selectedTab = 1
            viewModel.startMatchmaking()
        } else {
            pendingPermissionStart = true
            homePermissionLauncher.launch(missing.toTypedArray())
        }
    }

    LaunchedEffect(state.bannerMessage) {
        val msg = state.bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        SpokemintTheme(darkTheme = state.darkMode) {
            if (!state.onboardingSeen) {
                Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
                    Box(modifier = Modifier.padding(padding)) {
                        SplashAndOnboardingScreen(
                            copy = copy,
                            state = state,
                            onContinue = { viewModel.completeOnboarding() },
                            onRetryConnect = { viewModel.bootstrapApp() },
                            onOpenSettings = {
                                viewModel.completeOnboarding()
                                selectedTab = 4
                            }
                        )
                    }
                }
            } else {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                                label = { Text("Home") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Chat") },
                                label = { Text("Chat") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Default.Forum, contentDescription = "Rooms") },
                                label = { Text("Rooms") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = { Icon(Icons.Default.Group, contentDescription = "Social") },
                                label = { Text("Social") }
                            )
                            NavigationBarItem(
                                selected = selectedTab == 4,
                                onClick = { selectedTab = 4 },
                                icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                                label = { Text("Settings") }
                            )
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.padding(padding)) {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                copy = copy,
                                state = state,
                                onSelectMode = { viewModel.setMode(it) },
                                onSelectDiscovery = { viewModel.setDiscoveryMode(it) },
                                onSelectLanguageFilter = { viewModel.setPreferredLanguage(it) },
                                onToggleInterest = { viewModel.toggleInterest(it) },
                                onSelectGenderFilter = { viewModel.setPreferredGender(it) },
                                onToggleTheme = { viewModel.setDarkMode(!state.darkMode) },
                                onOpenSettings = { selectedTab = 4 },
                                onStartChat = { startFromHomeWithPermissions() }
                            )
                            1 -> ChatRoomScreen(copy = copy, state = state, viewModel = viewModel)
                            2 -> RoomsScreen(state = state, viewModel = viewModel)
                            3 -> FriendsAndPremiumScreen(state = state, viewModel = viewModel)
                            4 -> SettingsScreen(copy = copy, state = state, viewModel = viewModel)
                        }
                    }
                }
            }

            if (state.showAgeGate) {
                AgeGateDialog(
                    title = copy.ageGateTitle,
                    confirmLabel = copy.ageGateConfirm,
                    submitting = state.ageGateSubmitting,
                    errorText = state.ageGateError,
                    onConfirm = { birthYear -> viewModel.submitAgeConsent(birthYear) },
                    onDismiss = { viewModel.dismissAgeGate() }
                )
            }

            if (!state.feedbackSessionId.isNullOrBlank()) {
                PostChatFeedbackDialog(
                    onSubmit = { conn, rel, safety, comment ->
                        viewModel.submitFeedback(conn, rel, safety, comment)
                    },
                    onDismiss = { viewModel.dismissFeedback() }
                )
            }
        }
    }
}
