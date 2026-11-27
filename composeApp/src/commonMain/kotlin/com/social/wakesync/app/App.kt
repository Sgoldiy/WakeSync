package com.social.wakesync.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import com.social.wakesync.feature.auth.AuthScreen
import com.social.wakesync.feature.home.MainHomeScreen
import com.social.wakesync.feature.onboarding.OnboardingScreen1
import com.social.wakesync.feature.onboarding.OnboardingScreen2
import com.social.wakesync.feature.onboarding.OnboardingScreen3
import com.social.wakesync.feature.permission.PermissionScreen
import com.social.wakesync.feature.profile.ProfileScreen
import com.social.wakesync.feature.splash.WakeSyncSplashScreen
import com.social.wakesync.feature.home.AlarmState
import com.social.wakesync.feature.home.AlarmPuzzleSolo
import com.social.wakesync.feature.home.AlarmPuzzleDuo
import com.social.wakesync.feature.home.AlarmPuzzleGroup
import com.social.wakesync.feature.home.StreakSaveScreen
import com.social.wakesync.feature.home.StreakBrokenScreen
import com.social.wakesync.feature.home.PunishmentAssignedScreen
import com.social.wakesync.feature.home.ProofUploadScreen
import com.social.wakesync.feature.home.ProofReviewScreen
import com.social.wakesync.feature.home.HomeViewModel
import com.social.wakesync.feature.home.AlarmLockScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.Font
import myapplication.composeapp.generated.resources.Res
import myapplication.composeapp.generated.resources.inter_variable
import myapplication.composeapp.generated.resources.space_grotesk_variable
import com.social.wakesync.ui.theme.AppColorPalette
import com.social.wakesync.ui.utils.BackHandler

@Composable
fun App(
    viewModel: MainViewModel,
    initiallyAuthenticated: Boolean,
    isPermissionsGranted: Boolean,
    onGoogleSignInRequested: ((String?) -> Unit) -> Unit,
    onGuestSignInRequested: ((String?) -> Unit) -> Unit = { callback -> callback("Guest mode is not available on this platform.") },
    onDismissAlarm: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var authLoading by remember { mutableStateOf(false) }

    // Initialize Auth state
    LaunchedEffect(Unit) {
        viewModel.checkAuthState(initiallyAuthenticated, isPermissionsGranted)
    }

    val titleFamily = FontFamily(
        Font(Res.font.space_grotesk_variable, FontWeight.W700),
    )
    val interFamily = FontFamily(
        Font(Res.font.inter_variable, FontWeight.W600),
        Font(Res.font.inter_variable, FontWeight.W400),
    )

    MaterialTheme {
        val homeViewModel: HomeViewModel = viewModel { HomeViewModel() }
    val homeUiState by homeViewModel.uiState.collectAsState()

    var showLockScreen by remember(AlarmState.isRinging) {
        mutableStateOf(AlarmState.isRinging)
    }

    // Punishment screen navigation states
    var showPunishment by remember { mutableStateOf(false) }
    var showProofUpload by remember { mutableStateOf(false) }
    var showProofReview by remember { mutableStateOf(false) }

        if (AlarmState.isRinging) {
            val onAlarmSolved = {
                val activeId = AlarmState.activeAlarmId ?: ""
                homeViewModel.recordAlarmWin(activeId, AlarmState.activeAlarmMode)
                onDismissAlarm()
                AlarmState.showStreakSave = true
            }
            val onAlarmFailed = {
                AlarmState.previousStreak = homeUiState.streak
                val activeId = AlarmState.activeAlarmId ?: ""
                homeViewModel.recordAlarmLoss(activeId, AlarmState.activeAlarmMode)
                onDismissAlarm()
                // Wait a moment for punishment to be assigned, then show broken screen
                AlarmState.showStreakBroken = true
            }

            if (showLockScreen) {
                // Group avatars — shown only for Group/Duo mode
                val groupAvatars = when (AlarmState.activeAlarmMode) {
                    "Group" -> listOf("🐺", "🦊", "🐻", "🦁")
                    "Duo"   -> {
                        val partnerName = AlarmState.activeAlarmPartnerUsername ?: ""
                        val partnerAvatar = homeUiState.friends.find { it.name == partnerName }?.avatar ?: "👤"
                        listOf(homeUiState.avatarEmoji.ifEmpty { "🤯" }, partnerAvatar)
                    }
                    else    -> emptyList()
                }
                AlarmLockScreen(
                    alarmTime = homeUiState.nextAlarmTime,
                    alarmName = "${AlarmState.activeAlarmMode} Alarm",
                    mode = AlarmState.activeAlarmMode,
                    challengeName = AlarmState.activeAlarmChallenge,
                    groupAvatars = groupAvatars,
                    titleFamily = titleFamily,
                    interFamily = interFamily,
                    onWake = { showLockScreen = false }
                )
            } else {
                when (AlarmState.activeAlarmMode) {
                    "Duo" -> {
                        AlarmPuzzleDuo(
                            onDismiss = onAlarmSolved,
                            onFailure = onAlarmFailed,
                            titleFamily = titleFamily,
                            interFamily = interFamily,
                            userName = homeUiState.userName.ifEmpty { "You" },
                            userAvatar = homeUiState.avatarEmoji.ifEmpty { "🤯" },
                            rivalName = AlarmState.activeAlarmPartnerUsername ?: "Partner",
                            rivalAvatar = homeUiState.friends.find { it.name == AlarmState.activeAlarmPartnerUsername }?.avatar ?: "👤",
                            alarmId = AlarmState.activeAlarmId,
                            currentUserId = homeViewModel.getCurrentUserUid(),
                            onListenToDuoAlarm = { id -> homeViewModel.listenToDuoAlarm(id) },
                            onSetDuoAlarmWinner = { id, uid -> homeViewModel.setDuoAlarmWinner(id, uid) }
                        )
                    }
                    "Group" -> {
                        AlarmPuzzleGroup(
                            onDismiss = onAlarmSolved,
                            titleFamily = titleFamily,
                            interFamily = interFamily
                        )
                    }
                    else -> {
                        AlarmPuzzleSolo(
                            onDismiss = onAlarmSolved,
                            onFailure = onAlarmFailed,
                            titleFamily = titleFamily,
                            interFamily = interFamily,
                            challengeName = AlarmState.activeAlarmChallenge
                        )
                    }
                }
            }
        } else if (AlarmState.showStreakSave) {
            val partnerName = AlarmState.activeAlarmPartnerUsername ?: "alex"
            val partnerAvatar = homeUiState.friends.find { it.name == AlarmState.activeAlarmPartnerUsername }?.avatar ?: "🦁"
            StreakSaveScreen(
                streakDays = homeUiState.streak,
                finishPosition = 1,
                totalParticipants = if (AlarmState.activeAlarmMode == "Solo") 1 else 2,
                sleepingFriends = if (AlarmState.activeAlarmMode == "Solo") emptyList() else listOf(partnerAvatar),
                friendsLostCount = 0,
                rivalName = partnerName,
                rivalAvatar = partnerAvatar,
                userAvatar = homeUiState.avatarEmoji.ifEmpty { "🤯" },
                isDuoOrGroup = AlarmState.activeAlarmMode != "Solo",
                onShareClick = { /* TODO: share logic */ },
                onBackToHome = { AlarmState.showStreakSave = false },
                titleFamily = titleFamily,
                interFamily = interFamily
            )
        } else if (AlarmState.showStreakBroken) {
            val activePunishment = homeViewModel.activePunishment.collectAsState().value
            StreakBrokenScreen(
                previousStreak = AlarmState.previousStreak,
                currentStreak = 0,
                punishmentText = activePunishment?.let { "${it.punishmentEmoji} ${it.punishmentType}" } ?: "20 pushups 💪",
                punishmentDetail = activePunishment?.punishmentDetail ?: "Photo proof required · Due 8:30 AM",
                onCompletePunishment = {
                    AlarmState.showStreakBroken = false
                    showPunishment = true
                },
                onUseInsurance = { /* TODO: insurance/premium logic */ },
                onBroadcastShame = { caption -> homeViewModel.broadcastShameReceipt(caption) },
                onBackToHome = {
                    AlarmState.showStreakBroken = false
                    showPunishment = false
                },
                titleFamily = titleFamily,
                interFamily = interFamily
            )
        } else {
            val handleGuestMode = {
                viewModel.onGuestDirect()
                onGuestSignInRequested { /* Background anonymous sign-in attempt */ }
            }

            when (val state = uiState) {
                is MainUiState.Initial -> {
                    // Splash screen showing loading animation with option to enter guest mode directly
                    WakeSyncSplashScreen(
                        onFinished = { viewModel.setOnboarding() },
                        onGuestMode = handleGuestMode
                    )
                }
                is MainUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize().background(AppColorPalette.VoidBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(color = AppColorPalette.CyanCta)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Loading WakeSync...",
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 14.sp,
                                fontFamily = interFamily
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, AppColorPalette.CyanCta.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
                                    .clickable { handleGuestMode() }
                                    .padding(horizontal = 22.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text("⚡", fontSize = 13.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Continue as Guest",
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.W700,
                                        fontFamily = interFamily,
                                    )
                                }
                            }
                        }
                    }
                }
                is MainUiState.Onboarding1, is MainUiState.Onboarding2, is MainUiState.Onboarding3 -> {
                    val step = when(state) {
                        is MainUiState.Onboarding1 -> 1
                        is MainUiState.Onboarding2 -> 2
                        else -> 3
                    }
                    
                    SwipeableOnboardingContainer(
                        step = step,
                        onStepChange = { newStep ->
                            if (newStep > step) viewModel.nextOnboarding()
                            else viewModel.previousOnboarding()
                        }
                    ) {
                        when (step) {
                            1 -> {
                                BackHandler { viewModel.previousOnboarding() }
                                OnboardingScreen1(
                                    onNext = { viewModel.nextOnboarding() },
                                    onSkip = { viewModel.nextOnboarding() }
                                )
                            }
                            2 -> {
                                BackHandler { viewModel.previousOnboarding() }
                                OnboardingScreen2(
                                    onNext = { viewModel.nextOnboarding() },
                                    onSkip = { viewModel.nextOnboarding() }
                                )
                            }
                            else -> {
                                BackHandler { viewModel.previousOnboarding() }
                                OnboardingScreen3(onLetsGo = { viewModel.nextOnboarding() })
                            }
                        }
                    }
                }
                is MainUiState.Auth -> {
                    BackHandler { viewModel.previousOnboarding() }
                    AuthScreen(
                        isLoading = authLoading,
                        onGoogleSignIn = {
                            authLoading = true
                            onGoogleSignInRequested { message ->
                                authLoading = false
                                if (message == null) {
                                    viewModel.onAuthenticated(isPermissionsGranted)
                                }
                            }
                        },
                        onGuestMode = handleGuestMode
                    )
                }
                is MainUiState.ProfileSetup -> {
                    BackHandler { viewModel.logout() }
                    ProfileScreen(
                        onProfileCreated = {
                            viewModel.onProfileCreated()
                        }
                    )
                }
                is MainUiState.Permissions -> {
                    BackHandler { /* Optional: show profile again? */ }
                    PermissionScreen(
                        onAllPermissionsGranted = {
                            viewModel.onPermissionsGranted()
                        }
                    )
                }
                is MainUiState.Home -> {
                    if (showProofReview) {
                        ProofReviewScreen(
                            onLegit = {
                                // Record the punishment as completed with legit proof
                                val punishment = homeViewModel.activePunishment.value
                                if (punishment != null) {
                                    homeViewModel.completePunishment(punishment.id)
                                }
                                showProofReview = false
                            },
                            onSuspicious = {
                                // Still mark as completed but flag for review
                                val punishment = homeViewModel.activePunishment.value
                                if (punishment != null) {
                                    homeViewModel.completePunishment(punishment.id)
                                }
                                showProofReview = false
                            },
                            onBack = { showProofReview = false },
                            titleFamily = titleFamily,
                            interFamily = interFamily
                        )
                    } else if (showProofUpload) {
                        val activePunishment = homeViewModel.activePunishment.collectAsState().value
                        ProofUploadScreen(
                            taskName = activePunishment?.let { "${it.punishmentEmoji} ${it.punishmentType}" } ?: "Upload Proof",
                            onCapture = {
                                // Submit proof with a placeholder URL (camera capture would upload to storage)
                                val punishment = activePunishment
                                if (punishment != null) {
                                    homeViewModel.submitProof(punishment.id, "proof_captured_${punishment.id}")
                                }
                                showProofUpload = false
                                showProofReview = true
                            },
                            onGallery = { /* TODO: gallery picker */ },
                            onFlash = { /* TODO: toggle flash */ },
                            onBack = { showProofUpload = false },
                            titleFamily = titleFamily,
                            interFamily = interFamily
                        )
                    } else if (showPunishment) {
                        val activePunishment = homeViewModel.activePunishment.collectAsState().value
                        PunishmentAssignedScreen(
                            taskName = activePunishment?.let { "${it.punishmentEmoji} ${it.punishmentType}" } ?: "Complete your punishment",
                            taskDescription = activePunishment?.punishmentDetail ?: "Photo proof required",
                            onCompleteProof = {
                                showPunishment = false
                                showProofUpload = true
                            },
                            onUseInsurance = { /* TODO: premium logic */ },
                            onBackToHome = { showPunishment = false },
                            titleFamily = titleFamily,
                            interFamily = interFamily
                        )
                    } else {
                        MainHomeScreen(isGuest = viewModel.isGuest.collectAsState().value)
                    }
                }
            }
        }
    }
}

@Composable
private fun SwipeableOnboardingContainer(
    step: Int,
    onStepChange: (Int) -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(step) {
                var dragTotal = 0f
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        dragTotal += dragAmount
                        change.consume()
                    },
                    onDragEnd = {
                        val threshold = 70f
                        when {
                            dragTotal < -threshold && step < 3 -> onStepChange(step + 1)
                            dragTotal > threshold && step > 1 -> onStepChange(step - 1)
                        }
                        dragTotal = 0f
                    },
                    onDragCancel = {
                        dragTotal = 0f
                    },
                )
            },
    ) {
        content()
    }
}
