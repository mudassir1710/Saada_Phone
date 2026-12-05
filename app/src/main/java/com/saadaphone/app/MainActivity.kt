package com.saadaphone.app

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saadaphone.app.ui.MainUiScreen
import com.saadaphone.app.ui.MainViewModel
import com.saadaphone.app.ui.UiOneShotEvent
import com.saadaphone.app.ui.confirmation.ConfirmCallMeScreen
import com.saadaphone.app.ui.confirmation.ConfirmCallScreen
import com.saadaphone.app.ui.confirmation.ListeningVoiceScreen
import com.saadaphone.app.ui.confirmation.VoiceRetryScreen
import com.saadaphone.app.ui.confirmation.WarningOrErrorScreen
import com.saadaphone.app.ui.home.HomeScreen
import com.saadaphone.app.ui.settings.FamilySettingsScreen
import com.saadaphone.app.ui.theme.SaadaPhoneTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SaadaPhoneApp()
        }
    }
}

@Composable
fun SaadaPhoneApp(
    viewModel: MainViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var photoSlotToPick by remember { mutableIntStateOf(0) }

    SaadaPhoneTheme(fontSize = uiState.config.fontSize) {
        val micPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            viewModel.onRecordAudioPermissionResult(granted)
        }

        val callPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            viewModel.onCallPhonePermissionResult(granted)
        }

        val fallbackDocPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                viewModel.saveContactPhoto(photoSlotToPick, uri)
            }
        }

        val photoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                viewModel.saveContactPhoto(photoSlotToPick, uri)
            }
        }

        LaunchedEffect(Unit) {
            viewModel.events.collect { event ->
                when (event) {
                    UiOneShotEvent.RequestRecordAudioPermission -> {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    UiOneShotEvent.RequestCallPhonePermission -> {
                        callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                    }
                }
            }
        }

        // Restore photo home screen when returning from the system dialer or SMS app
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    viewModel.onReturnedFromExternalApp()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        // Safe back navigation: return to Home from overlays/settings instead of exiting abruptly
        BackHandler(enabled = uiState.screen !is MainUiScreen.Home) {
            when (uiState.screen) {
                is MainUiScreen.ListeningVoice -> viewModel.onCancelVoiceListening()
                is MainUiScreen.FamilySettings -> viewModel.closeFamilySettings()
                else -> viewModel.dismissToHome()
            }
        }

        when (val screen = uiState.screen) {
            is MainUiScreen.Home -> {
                HomeScreen(
                    contacts = uiState.config.contacts,
                    transientBanner = uiState.transientBanner,
                    holdDurationMs = (uiState.config.voiceSettings.settingsHoldSeconds * 1000L),
                    onFamilyTileClick = viewModel::onFamilyTileTapped,
                    onCallMeClick = viewModel::onCallMeTapped,
                    onMicClick = viewModel::onMicrophoneTapped,
                    onOpenSettingsUnlocked = viewModel::openFamilySettings,
                    onDismissBanner = viewModel::dismissBanner
                )
            }

            is MainUiScreen.ListeningVoice -> {
                ListeningVoiceScreen(
                    amplitude = uiState.audioAmplitude,
                    onCancel = viewModel::onCancelVoiceListening
                )
            }

            is MainUiScreen.ConfirmingCall -> {
                ConfirmCallScreen(
                    contact = screen.contact,
                    isPlayingAudio = uiState.isPlayingAudio,
                    fromVoiceMatch = screen.fromVoiceMatch,
                    onReplayAudio = viewModel::onReplayConfirmationAudio,
                    onConfirmCall = viewModel::onConfirmCallClicked,
                    onCancel = viewModel::dismissToHome
                )
            }

            is MainUiScreen.ConfirmingCallMe -> {
                ConfirmCallMeScreen(
                    recipientName = screen.recipientName,
                    recipientNumber = screen.recipientNumber,
                    recipientPhotoPath = screen.recipientPhotoPath,
                    messageText = screen.messageText,
                    isPlayingAudio = uiState.isPlayingAudio,
                    onReplayAudio = viewModel::onReplayConfirmationAudio,
                    onConfirmOpenSms = viewModel::onConfirmCallMeClicked,
                    onCancel = viewModel::dismissToHome
                )
            }

            is MainUiScreen.VoiceRetryPrompt -> {
                VoiceRetryScreen(
                    titleSaraiki = screen.titleSaraiki,
                    guidanceSaraiki = screen.guidanceSaraiki,
                    onRetryMic = viewModel::onMicrophoneTapped,
                    onCancel = viewModel::dismissToHome
                )
            }

            is MainUiScreen.WarningOrError -> {
                WarningOrErrorScreen(
                    titleSaraiki = screen.titleSaraiki,
                    messageSaraiki = screen.messageSaraiki,
                    detailEnglish = screen.detailEnglish,
                    fallbackDialNumber = screen.fallbackDialNumber,
                    onOpenDialerAnyway = viewModel::onProceedWithDialerFallback,
                    onDismiss = viewModel::dismissToHome
                )
            }

            is MainUiScreen.FamilySettings -> {
                FamilySettingsScreen(
                    uiState = uiState,
                    onBackToHome = viewModel::closeFamilySettings,
                    onPickPhoto = { slot ->
                        photoSlotToPick = slot
                        runCatching {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }.onFailure {
                            fallbackDocPickerLauncher.launch(arrayOf("image/*"))
                        }
                    },
                    onClearPhoto = viewModel::clearContactPhoto,
                    onUpdateContact = viewModel::updateContactInfo,
                    onEnrollSample = viewModel::startEnrollVoiceSample,
                    onPlaySample = viewModel::playEnrolledSample,
                    onClearSamples = viewModel::clearEnrolledSamples,
                    onRecordConfirmation = viewModel::startRecordConfirmationAudio,
                    onPlayConfirmation = viewModel::playConfirmationAudio,
                    onDeleteConfirmation = viewModel::deleteConfirmationAudio,
                    onUpdateCallMe = viewModel::updateCallMeConfig,
                    onUpdateVoiceSettings = viewModel::updateVoiceSettings,
                    onUpdateFontSize = viewModel::updateFontSize,
                    onTestVoiceMatching = viewModel::startTestVoiceInSettings,
                    onStopRecording = viewModel::stopAnySettingsRecording
                )
            }
        }
    }
}
