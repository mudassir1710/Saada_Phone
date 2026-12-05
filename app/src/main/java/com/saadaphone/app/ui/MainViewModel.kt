package com.saadaphone.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saadaphone.app.audio.AudioPlayerController
import com.saadaphone.app.audio.AudioRecorderController
import com.saadaphone.app.audio.RecordingResult
import com.saadaphone.app.audio.WavFileHelper
import com.saadaphone.app.data.model.AppConfig
import com.saadaphone.app.data.model.AppFontSize
import com.saadaphone.app.data.model.CallMeConfig
import com.saadaphone.app.data.model.FamilyContact
import com.saadaphone.app.data.model.VoiceSettings
import com.saadaphone.app.data.model.VoiceTargetIds
import com.saadaphone.app.data.model.VoiceTemplate
import com.saadaphone.app.data.storage.DataStoreSettingsRepository
import com.saadaphone.app.data.storage.MediaFileManager
import com.saadaphone.app.data.storage.SettingsRepository
import com.saadaphone.app.data.storage.VoiceTemplateStore
import com.saadaphone.app.dsp.MatchResult
import com.saadaphone.app.dsp.RecognitionConfig
import com.saadaphone.app.dsp.RejectionReason
import com.saadaphone.app.dsp.VadConfig
import com.saadaphone.app.dsp.VoiceActivityDetector
import com.saadaphone.app.dsp.VoiceCommandRecognizer
import com.saadaphone.app.telecom.CallActionPlan
import com.saadaphone.app.telecom.CallActionPolicy
import com.saadaphone.app.telecom.CallLaunchOutcome
import com.saadaphone.app.telecom.CallManager
import com.saadaphone.app.telecom.CallMeActionPlan
import com.saadaphone.app.telecom.SmsLaunchOutcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface MainUiScreen {
    data object Home : MainUiScreen

    data object ListeningVoice : MainUiScreen

    data class ConfirmingCall(
        val contact: FamilyContact,
        val fromVoiceMatch: Boolean,
        val matchConfidence: Float? = null
    ) : MainUiScreen

    data class ConfirmingCallMe(
        val recipientName: String,
        val recipientNumber: String,
        val recipientPhotoPath: String?,
        val messageText: String,
        val confirmationAudioPath: String?,
        val fromVoiceMatch: Boolean
    ) : MainUiScreen

    data class VoiceRetryPrompt(
        val reason: RejectionReason,
        val titleSaraiki: String,
        val guidanceSaraiki: String
    ) : MainUiScreen

    data class WarningOrError(
        val titleSaraiki: String,
        val messageSaraiki: String,
        val detailEnglish: String,
        val fallbackDialNumber: String? = null
    ) : MainUiScreen

    data object FamilySettings : MainUiScreen
}

sealed interface PendingMicOperation {
    data object HomeVoiceMatch : PendingMicOperation
    data class SettingsEnrollSample(
        val targetId: String,
        val sampleIndex: Int,
        val phrase: String
    ) : PendingMicOperation

    data class SettingsRecordConfirmation(
        val targetId: String
    ) : PendingMicOperation

    data object SettingsTestVoice : PendingMicOperation
}

sealed interface UiOneShotEvent {
    data object RequestRecordAudioPermission : UiOneShotEvent
    data object RequestCallPhonePermission : UiOneShotEvent
}

data class SettingsRecordingState(
    val activeTargetId: String? = null,
    val activeSampleIndex: Int? = null,
    val isRecordingConfirmation: Boolean = false,
    val isTestingVoice: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    val testResultSummary: String? = null
)

data class SaadaUiState(
    val config: AppConfig = AppConfig(),
    val templates: List<VoiceTemplate> = emptyList(),
    val screen: MainUiScreen = MainUiScreen.Home,
    val audioAmplitude: Float = 0f,
    val isPlayingAudio: Boolean = false,
    val settingsRecording: SettingsRecordingState = SettingsRecordingState(),
    val transientBanner: String? = null
) {
    fun enrolledCountForTarget(targetId: String): Int {
        return templates.count { it.targetId == targetId }
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository: SettingsRepository = DataStoreSettingsRepository(application)
    private val templateStore = VoiceTemplateStore(File(application.filesDir, "voice_templates"))
    private val mediaFileManager = MediaFileManager(application)
    private val recorderController = AudioRecorderController(application)
    private val playerController = AudioPlayerController(viewModelScope)
    private val callManager = CallManager(application)

    private val _uiState = MutableStateFlow(SaadaUiState())
    val uiState: StateFlow<SaadaUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiOneShotEvent>()
    val events: SharedFlow<UiOneShotEvent> = _events.asSharedFlow()

    private var activeRecordingJob: Job? = null
    private var pendingMicOperation: PendingMicOperation? = null
    private var pendingConfirmedContact: FamilyContact? = null
    private var awaitingExternalReturn: Boolean = false
    private var askedCallPermissionThisSession: Boolean = false

    init {
        viewModelScope.launch {
            combine(
                settingsRepository.configFlow,
                templateStore.templatesFlow,
                recorderController.amplitudeLevel,
                playerController.isPlaying
            ) { config, templates, amplitude, isPlaying ->
                Triple(config, templates, amplitude to isPlaying)
            }.collect { (config, templates, audioTuple) ->
                _uiState.update { current ->
                    current.copy(
                        config = config,
                        templates = templates,
                        audioAmplitude = audioTuple.first,
                        isPlayingAudio = audioTuple.second
                    )
                }
            }
        }
    }

    // --- Home Screen Interactions ---

    fun onFamilyTileTapped(contact: FamilyContact) {
        playerController.stop()
        if (!contact.hasPhoneNumber) {
            if (_uiState.value.config.voiceSettings.audioGuidanceEnabled) {
                playerController.playRetryTone()
            }
            _uiState.update {
                it.copy(
                    screen = MainUiScreen.WarningOrError(
                        titleSaraiki = "${contact.displayName} کا نمبر محفوظ نہیں ہے",
                        messageSaraiki = "برائے مہربانی خاندانی ترتیبات میں ${contact.displayName} کا فون نمبر درج کریں۔",
                        detailEnglish = "No phone number saved for ${contact.displayName}."
                    )
                )
            }
            return
        }

        openCallConfirmation(contact = contact, fromVoiceMatch = false, confidence = null)
    }

    private fun openCallConfirmation(
        contact: FamilyContact,
        fromVoiceMatch: Boolean,
        confidence: Float?
    ) {
        _uiState.update {
            it.copy(
                screen = MainUiScreen.ConfirmingCall(
                    contact = contact,
                    fromVoiceMatch = fromVoiceMatch,
                    matchConfidence = confidence
                ),
                transientBanner = null
            )
        }
        val audioGuidance = _uiState.value.config.voiceSettings.audioGuidanceEnabled
        if (audioGuidance || !contact.confirmationAudioPath.isNullOrBlank()) {
            playerController.playLocalAudio(
                filePath = contact.confirmationAudioPath,
                fallbackToneOnMissing = audioGuidance
            )
        }
    }

    fun onReplayConfirmationAudio() {
        when (val screen = _uiState.value.screen) {
            is MainUiScreen.ConfirmingCall -> {
                playerController.playLocalAudio(
                    filePath = screen.contact.confirmationAudioPath,
                    fallbackToneOnMissing = true
                )
            }
            is MainUiScreen.ConfirmingCallMe -> {
                playerController.playLocalAudio(
                    filePath = screen.confirmationAudioPath,
                    fallbackToneOnMissing = true
                )
            }
            else -> Unit
        }
    }

    fun onConfirmCallClicked() {
        val current = _uiState.value.screen as? MainUiScreen.ConfirmingCall ?: return
        playerController.stop()
        val contact = current.contact
        val voiceSettings = _uiState.value.config.voiceSettings
        val env = callManager.inspectEnvironment()

        when (val plan = CallActionPolicy.evaluateCallAction(
            rawPhoneNumber = contact.phoneNumber,
            preferSpeakerphone = voiceSettings.preferSpeakerphoneAttempt,
            env = env
        )) {
            is CallActionPlan.PlaceDirectCall -> {
                executeDirectCall(plan.sanitizedNumber, plan.attemptSpeakerphone)
            }
            is CallActionPlan.OpenDialerFallback -> {
                if (!askedCallPermissionThisSession) {
                    askedCallPermissionThisSession = true
                    pendingConfirmedContact = contact
                    viewModelScope.launch {
                        _events.emit(UiOneShotEvent.RequestCallPhonePermission)
                    }
                } else {
                    executeDialerFallback(plan.sanitizedNumber, plan.reasonNote)
                }
            }
            is CallActionPlan.WarningBeforeDial -> {
                _uiState.update {
                    it.copy(
                        screen = MainUiScreen.WarningOrError(
                            titleSaraiki = plan.titleSaraiki,
                            messageSaraiki = plan.messageSaraiki,
                            detailEnglish = plan.detailEnglish,
                            fallbackDialNumber = plan.sanitizedNumber
                        )
                    )
                }
            }
            is CallActionPlan.Blocked -> {
                _uiState.update {
                    it.copy(
                        screen = MainUiScreen.WarningOrError(
                            titleSaraiki = plan.titleSaraiki,
                            messageSaraiki = plan.messageSaraiki,
                            detailEnglish = plan.detailEnglish
                        )
                    )
                }
            }
        }
    }

    fun onCallPhonePermissionResult(granted: Boolean) {
        val contact = pendingConfirmedContact ?: return
        pendingConfirmedContact = null
        val sanitized = CallActionPolicy.sanitizePhoneNumber(contact.phoneNumber)
        if (!sanitized.any { it.isDigit() }) {
            dismissToHome()
            return
        }

        if (granted) {
            val speaker = _uiState.value.config.voiceSettings.preferSpeakerphoneAttempt
            executeDirectCall(sanitized, speaker)
        } else {
            executeDialerFallback(
                sanitized,
                "Direct call ijazat nahi mili — dialer khol ditta gaya hai."
            )
        }
    }

    fun onProceedWithDialerFallback(number: String) {
        executeDialerFallback(number, null)
    }

    private fun executeDirectCall(sanitizedNumber: String, attemptSpeakerphone: Boolean) {
        awaitingExternalReturn = true
        when (val outcome = callManager.placeDirectCall(sanitizedNumber, attemptSpeakerphone)) {
            is CallLaunchOutcome.LaunchedDirectCall -> {
                _uiState.update { it.copy(screen = MainUiScreen.Home, transientBanner = null) }
            }
            is CallLaunchOutcome.LaunchedDialerFallback -> {
                _uiState.update { it.copy(screen = MainUiScreen.Home, transientBanner = outcome.note) }
            }
            is CallLaunchOutcome.Failed -> {
                awaitingExternalReturn = false
                _uiState.update {
                    it.copy(
                        screen = MainUiScreen.WarningOrError(
                            titleSaraiki = outcome.titleSaraiki,
                            messageSaraiki = outcome.messageSaraiki,
                            detailEnglish = outcome.detailEnglish
                        )
                    )
                }
            }
        }
    }

    private fun executeDialerFallback(sanitizedNumber: String, note: String?) {
        awaitingExternalReturn = true
        when (val outcome = callManager.openDialer(sanitizedNumber, note)) {
            is CallLaunchOutcome.LaunchedDialerFallback,
            is CallLaunchOutcome.LaunchedDirectCall -> {
                _uiState.update { it.copy(screen = MainUiScreen.Home, transientBanner = note) }
            }
            is CallLaunchOutcome.Failed -> {
                awaitingExternalReturn = false
                _uiState.update {
                    it.copy(
                        screen = MainUiScreen.WarningOrError(
                            titleSaraiki = outcome.titleSaraiki,
                            messageSaraiki = outcome.messageSaraiki,
                            detailEnglish = outcome.detailEnglish
                        )
                    )
                }
            }
        }
    }

    // --- Call Me Feature ---

    fun onCallMeTapped() {
        playerController.stop()
        openCallMeConfirmation(fromVoiceMatch = false)
    }

    private fun openCallMeConfirmation(fromVoiceMatch: Boolean) {
        val config = _uiState.value.config
        val recipientNumber = config.callMeConfig.resolveRecipientNumber(config.contacts)
        val recipientName = config.callMeConfig.resolveRecipientName(config.contacts)
        val recipientPhoto = config.callMeConfig.resolveRecipientPhoto(config.contacts)
        val env = callManager.inspectEnvironment()

        when (val plan = CallActionPolicy.evaluateCallMeAction(
            rawPhoneNumber = recipientNumber,
            messageText = config.callMeConfig.messageText,
            hasSmsApp = env.hasSmsApp
        )) {
            is CallMeActionPlan.Blocked -> {
                if (config.voiceSettings.audioGuidanceEnabled) {
                    playerController.playRetryTone()
                }
                _uiState.update {
                    it.copy(
                        screen = MainUiScreen.WarningOrError(
                            titleSaraiki = plan.titleSaraiki,
                            messageSaraiki = plan.messageSaraiki,
                            detailEnglish = plan.detailEnglish
                        )
                    )
                }
            }
            is CallMeActionPlan.LaunchSmsComposer -> {
                _uiState.update {
                    it.copy(
                        screen = MainUiScreen.ConfirmingCallMe(
                            recipientName = recipientName,
                            recipientNumber = plan.sanitizedNumber,
                            recipientPhotoPath = recipientPhoto,
                            messageText = plan.messageBody,
                            confirmationAudioPath = config.callMeConfig.confirmationAudioPath,
                            fromVoiceMatch = fromVoiceMatch
                        ),
                        transientBanner = null
                    )
                }
                if (config.voiceSettings.audioGuidanceEnabled || !config.callMeConfig.confirmationAudioPath.isNullOrBlank()) {
                    playerController.playLocalAudio(
                        filePath = config.callMeConfig.confirmationAudioPath,
                        fallbackToneOnMissing = config.voiceSettings.audioGuidanceEnabled
                    )
                }
            }
        }
    }

    fun onConfirmCallMeClicked() {
        val current = _uiState.value.screen as? MainUiScreen.ConfirmingCallMe ?: return
        playerController.stop()
        awaitingExternalReturn = true
        when (val outcome = callManager.launchSmsComposer(current.recipientNumber, current.messageText)) {
            is SmsLaunchOutcome.LaunchedSmsComposer -> {
                _uiState.update { it.copy(screen = MainUiScreen.Home, transientBanner = null) }
            }
            is SmsLaunchOutcome.Failed -> {
                awaitingExternalReturn = false
                _uiState.update {
                    it.copy(
                        screen = MainUiScreen.WarningOrError(
                            titleSaraiki = outcome.titleSaraiki,
                            messageSaraiki = outcome.messageSaraiki,
                            detailEnglish = outcome.detailEnglish
                        )
                    )
                }
            }
        }
    }

    // --- Offline Saraiki Voice Matching ---

    fun onMicrophoneTapped() {
        playerController.stop()
        startMicOperation(PendingMicOperation.HomeVoiceMatch)
    }

    private fun startMicOperation(operation: PendingMicOperation) {
        if (!recorderController.hasRecordPermission()) {
            pendingMicOperation = operation
            viewModelScope.launch {
                _events.emit(UiOneShotEvent.RequestRecordAudioPermission)
            }
            return
        }

        when (operation) {
            is PendingMicOperation.HomeVoiceMatch -> runHomeVoiceMatching()
            is PendingMicOperation.SettingsEnrollSample -> runEnrollSample(operation)
            is PendingMicOperation.SettingsRecordConfirmation -> runRecordConfirmation(operation)
            is PendingMicOperation.SettingsTestVoice -> runTestVoiceInSettings()
        }
    }

    fun onRecordAudioPermissionResult(granted: Boolean) {
        val pending = pendingMicOperation
        pendingMicOperation = null
        if (granted && pending != null) {
            startMicOperation(pending)
        } else {
            val inSettings = _uiState.value.screen is MainUiScreen.FamilySettings
            if (inSettings) {
                _uiState.update {
                    it.copy(
                        settingsRecording = it.settingsRecording.copy(
                            statusMessage = "Microphone permission is required to record voice commands and confirmations.",
                            isError = true
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        screen = MainUiScreen.WarningOrError(
                            titleSaraiki = "مائیکروفون کی اجازت نہیں ملی",
                            messageSaraiki = "آواز سننے کے لیے مائیکروفون کی اجازت ضروری ہے۔ آپ تصویر پر ٹیپ کر کے کال کر سکتے ہیں۔",
                            detailEnglish = "Microphone permission denied. Photo calling still works without microphone."
                        )
                    )
                }
            }
        }
    }

    private fun runHomeVoiceMatching() {
        val templates = _uiState.value.templates
        if (templates.isEmpty()) {
            if (_uiState.value.config.voiceSettings.audioGuidanceEnabled) {
                playerController.playRetryTone()
            }
            _uiState.update {
                it.copy(
                    screen = MainUiScreen.VoiceRetryPrompt(
                        reason = RejectionReason.NO_TEMPLATES_ENROLLED,
                        titleSaraiki = "آواز ریکارڈ نہیں ہوئی",
                        guidanceSaraiki = "پہلے خاندانی ترتیبات میں آواز کے نمونے ریکارڈ کریں۔"
                    )
                )
            }
            return
        }

        activeRecordingJob?.cancel()
        _uiState.update { it.copy(screen = MainUiScreen.ListeningVoice, transientBanner = null) }

        activeRecordingJob = viewModelScope.launch {
            when (val result = recorderController.recordCommand(maxDurationMs = 3_800, autoStopOnSilence = true)) {
                is RecordingResult.PermissionDenied -> {
                    _uiState.update {
                        it.copy(
                            screen = MainUiScreen.WarningOrError(
                                titleSaraiki = "مائیکروفون کی اجازت نہیں ملی",
                                messageSaraiki = "مائیکروفون کی اجازت دیں یا تصویر پر ٹیپ کر کے کال کریں۔",
                                detailEnglish = "Microphone permission denied."
                            )
                        )
                    }
                }
                is RecordingResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            screen = MainUiScreen.WarningOrError(
                                titleSaraiki = "ریکارڈنگ میں خرابی",
                                messageSaraiki = "مائیکروفون شروع نہیں ہو سکا۔ دوبارہ کوشش کریں۔",
                                detailEnglish = result.message
                            )
                        )
                    }
                }
                is RecordingResult.Success -> {
                    if (_uiState.value.screen !is MainUiScreen.ListeningVoice) return@launch
                    evaluateHomeVoiceRecording(result.pcm16)
                }
            }
        }
    }

    private suspend fun evaluateHomeVoiceRecording(pcm16: ShortArray) {
        val config = _uiState.value.config
        val templates = _uiState.value.templates
        val match = withContext(Dispatchers.Default) {
            val recognizer = VoiceCommandRecognizer(
                vad = VoiceActivityDetector(VadConfig(minSpeechRms = config.voiceSettings.vadMinRms))
            )
            val recConfig = RecognitionConfig(maxAllowedDistance = config.voiceSettings.dtwThreshold)
            recognizer.recognize(pcm16, templates, recConfig)
        }

        when (match) {
            is MatchResult.Matched -> {
                if (match.targetId == VoiceTargetIds.CALL_ME) {
                    openCallMeConfirmation(fromVoiceMatch = true)
                    return
                }
                val slot = VoiceTargetIds.parseSlotIndex(match.targetId)
                val contact = slot?.let { config.contacts.getOrNull(it) }
                if (contact == null) {
                    showVoiceRetryPrompt(RejectionReason.LOW_CONFIDENCE)
                } else if (!contact.hasPhoneNumber) {
                    _uiState.update {
                        it.copy(
                            screen = MainUiScreen.WarningOrError(
                                titleSaraiki = "${contact.displayName} کا نمبر محفوظ نہیں ہے",
                                messageSaraiki = "آواز پہچان لی گئی (${contact.displayName})، لیکن فون نمبر محفوظ نہیں ہے۔",
                                detailEnglish = "Voice matched ${contact.displayName}, but no phone number is saved."
                            )
                        )
                    }
                } else {
                    openCallConfirmation(
                        contact = contact,
                        fromVoiceMatch = true,
                        confidence = match.confidenceScore
                    )
                }
            }
            is MatchResult.Rejected -> {
                showVoiceRetryPrompt(match.reason)
            }
        }
    }

    private fun showVoiceRetryPrompt(reason: RejectionReason) {
        if (_uiState.value.config.voiceSettings.audioGuidanceEnabled) {
            playerController.playRetryTone()
        }
        val (title, guidance) = when (reason) {
            RejectionReason.NO_SPEECH ->
                "آواز نہیں آئی" to "مائیک کے قریب صاف آواز میں دوبارہ بولیں۔"
            RejectionReason.TOO_SHORT ->
                "آواز بہت مختصر تھی" to "پورا جملہ آرام سے دوبارہ بولیں۔"
            RejectionReason.TOO_NOISY ->
                "شور زیادہ ہے" to "خاموش جگہ پر جا کر دوبارہ بولیں۔"
            RejectionReason.NO_TEMPLATES_ENROLLED ->
                "آواز ریکارڈ نہیں ہوئی" to "خاندانی ترتیبات میں پہلے آواز کے نمونے ریکارڈ کریں۔"
            RejectionReason.AMBIGUOUS_MATCH,
            RejectionReason.LOW_CONFIDENCE ->
                "آواز کی پہچان نہیں ہو سکی" to "برائے مہربانی دوبارہ صاف بولیں یا تصویر پر ٹیپ کریں۔"
        }
        _uiState.update {
            it.copy(
                screen = MainUiScreen.VoiceRetryPrompt(
                    reason = reason,
                    titleSaraiki = title,
                    guidanceSaraiki = guidance
                )
            )
        }
    }

    fun onCancelVoiceListening() {
        recorderController.requestStop()
        activeRecordingJob?.cancel()
        activeRecordingJob = null
        dismissToHome()
    }

    fun dismissToHome() {
        playerController.stop()
        _uiState.update { it.copy(screen = MainUiScreen.Home, transientBanner = null) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(transientBanner = null) }
    }

    fun onReturnedFromExternalApp() {
        if (awaitingExternalReturn) {
            awaitingExternalReturn = false
            playerController.stop()
            _uiState.update {
                if (it.screen !is MainUiScreen.FamilySettings) {
                    it.copy(screen = MainUiScreen.Home)
                } else {
                    it
                }
            }
        }
    }

    // --- Protected Family Settings ---

    fun openFamilySettings() {
        playerController.stop()
        activeRecordingJob?.cancel()
        _uiState.update {
            it.copy(
                screen = MainUiScreen.FamilySettings,
                settingsRecording = SettingsRecordingState(),
                transientBanner = null
            )
        }
    }

    fun closeFamilySettings() {
        stopAnySettingsRecording()
        playerController.stop()
        _uiState.update {
            it.copy(
                screen = MainUiScreen.Home,
                settingsRecording = SettingsRecordingState()
            )
        }
    }

    fun updateContactInfo(slotIndex: Int, name: String, phone: String, voicePhrase: String) {
        viewModelScope.launch {
            settingsRepository.updateContactTextFields(slotIndex, name, phone, voicePhrase)
        }
    }

    fun saveContactPhoto(slotIndex: Int, uri: Uri) {
        viewModelScope.launch {
            val savedPath = mediaFileManager.saveContactPhotoFromUri(slotIndex, uri)
            val current = _uiState.value.config.contacts.getOrNull(slotIndex) ?: return@launch
            if (savedPath != null) {
                settingsRepository.updateContact(current.copy(photoPath = savedPath))
                _uiState.update {
                    it.copy(
                        settingsRecording = it.settingsRecording.copy(
                            statusMessage = "Photo saved locally for ${current.displayName}.",
                            isError = false
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        settingsRecording = it.settingsRecording.copy(
                            statusMessage = "Could not load selected image.",
                            isError = true
                        )
                    )
                }
            }
        }
    }

    fun clearContactPhoto(slotIndex: Int) {
        val current = _uiState.value.config.contacts.getOrNull(slotIndex) ?: return
        mediaFileManager.deleteContactPhoto(current.photoPath)
        viewModelScope.launch {
            settingsRepository.updateContact(current.copy(photoPath = null))
        }
    }

    fun updateCallMeConfig(updated: CallMeConfig) {
        viewModelScope.launch {
            settingsRepository.updateCallMeConfig(updated)
        }
    }

    fun updateVoiceSettings(updated: VoiceSettings) {
        viewModelScope.launch {
            settingsRepository.updateVoiceSettings(updated)
        }
    }

    fun updateFontSize(fontSize: AppFontSize) {
        viewModelScope.launch {
            settingsRepository.updateFontSize(fontSize)
        }
    }

    fun startEnrollVoiceSample(targetId: String, sampleIndex: Int, phrase: String) {
        startMicOperation(PendingMicOperation.SettingsEnrollSample(targetId, sampleIndex, phrase))
    }

    private fun runEnrollSample(op: PendingMicOperation.SettingsEnrollSample) {
        stopAnySettingsRecording()
        playerController.stop()

        _uiState.update {
            it.copy(
                settingsRecording = SettingsRecordingState(
                    activeTargetId = op.targetId,
                    activeSampleIndex = op.sampleIndex,
                    statusMessage = "Listening for sample ${op.sampleIndex + 1}/3: \"${op.phrase}\"",
                    isError = false
                )
            )
        }

        activeRecordingJob = viewModelScope.launch {
            when (val res = recorderController.recordCommand(maxDurationMs = 3_800, autoStopOnSilence = true)) {
                is RecordingResult.PermissionDenied -> {
                    _uiState.update {
                        it.copy(
                            settingsRecording = SettingsRecordingState(
                                statusMessage = "Microphone permission denied.",
                                isError = true
                            )
                        )
                    }
                }
                is RecordingResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            settingsRecording = SettingsRecordingState(
                                statusMessage = res.message,
                                isError = true
                            )
                        )
                    }
                }
                is RecordingResult.Success -> {
                    val vadMin = _uiState.value.config.voiceSettings.vadMinRms
                    val (vadResult, features) = withContext(Dispatchers.Default) {
                        val recognizer = VoiceCommandRecognizer(
                            vad = VoiceActivityDetector(VadConfig(minSpeechRms = vadMin))
                        )
                        recognizer.extractTemplateFeatures(res.pcm16)
                    }
                    if (!vadResult.isSpeechDetected || features.isEmpty()) {
                        val errorText = when (vadResult.failureReason) {
                            com.saadaphone.app.dsp.VadFailureReason.TOO_NOISY ->
                                "Too much background noise (SNR ${vadResult.snrDb.toInt()} dB). Please record in a quieter spot."
                            com.saadaphone.app.dsp.VadFailureReason.TOO_SHORT ->
                                "Speech was too short. Please speak the full phrase clearly."
                            else ->
                                "No clear speech detected. Hold phone closer and try again."
                        }
                        _uiState.update {
                            it.copy(
                                settingsRecording = SettingsRecordingState(
                                    statusMessage = errorText,
                                    isError = true
                                )
                            )
                        }
                    } else {
                        val template = VoiceTemplate.fromFloatArrays(
                            targetId = op.targetId,
                            sampleIndex = op.sampleIndex,
                            phrase = op.phrase,
                            features = features
                        )
                        templateStore.saveTemplate(template)
                        withContext(Dispatchers.IO) {
                            val wavFile = mediaFileManager.getSampleAudioFile(op.targetId, op.sampleIndex)
                            WavFileHelper.writePcm16MonoWav(wavFile, res.pcm16)
                        }

                        _uiState.update {
                            it.copy(
                                settingsRecording = SettingsRecordingState(
                                    statusMessage = "Saved sample ${op.sampleIndex + 1}/3 (${features.size} MFCC frames).",
                                    isError = false
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun playEnrolledSample(targetId: String, sampleIndex: Int) {
        val wavFile = mediaFileManager.getSampleAudioFile(targetId, sampleIndex)
        if (!wavFile.exists()) {
            _uiState.update {
                it.copy(
                    settingsRecording = it.settingsRecording.copy(
                        statusMessage = "No playback file stored for sample ${sampleIndex + 1} yet.",
                        isError = true
                    )
                )
            }
            return
        }
        playerController.playLocalAudio(wavFile.absolutePath, fallbackToneOnMissing = false)
    }

    fun clearEnrolledSamples(targetId: String) {
        viewModelScope.launch {
            templateStore.clearTemplatesForTarget(targetId)
            mediaFileManager.deleteSampleAudios(targetId)
            _uiState.update {
                it.copy(
                    settingsRecording = SettingsRecordingState(
                        statusMessage = "Cleared enrolled voice samples.",
                        isError = false
                    )
                )
            }
        }
    }

    fun startRecordConfirmationAudio(targetId: String) {
        if (_uiState.value.settingsRecording.isRecordingConfirmation) {
            recorderController.requestStop()
            return
        }
        startMicOperation(PendingMicOperation.SettingsRecordConfirmation(targetId))
    }

    private fun runRecordConfirmation(op: PendingMicOperation.SettingsRecordConfirmation) {
        stopAnySettingsRecording()
        playerController.stop()

        _uiState.update {
            it.copy(
                settingsRecording = SettingsRecordingState(
                    activeTargetId = op.targetId,
                    isRecordingConfirmation = true,
                    statusMessage = "Recording confirmation audio (up to 6s). Tap again to finish.",
                    isError = false
                )
            )
        }

        activeRecordingJob = viewModelScope.launch {
            when (val res = recorderController.recordCommand(maxDurationMs = 6_000, autoStopOnSilence = false)) {
                is RecordingResult.PermissionDenied -> {
                    _uiState.update {
                        it.copy(
                            settingsRecording = SettingsRecordingState(
                                statusMessage = "Microphone permission denied.",
                                isError = true
                            )
                        )
                    }
                }
                is RecordingResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            settingsRecording = SettingsRecordingState(
                                statusMessage = res.message,
                                isError = true
                            )
                        )
                    }
                }
                is RecordingResult.Success -> {
                    if (res.durationMs < 250) {
                        _uiState.update {
                            it.copy(
                                settingsRecording = SettingsRecordingState(
                                    statusMessage = "Confirmation recording too short.",
                                    isError = true
                                )
                            )
                        }
                        return@launch
                    }
                    val targetFile = withContext(Dispatchers.IO) {
                        val file = mediaFileManager.getConfirmationAudioFile(op.targetId)
                        WavFileHelper.writePcm16MonoWav(file, res.pcm16)
                        file
                    }

                    if (op.targetId == VoiceTargetIds.CALL_ME) {
                        val currentCallMe = _uiState.value.config.callMeConfig
                        settingsRepository.updateCallMeConfig(
                            currentCallMe.copy(confirmationAudioPath = targetFile.absolutePath)
                        )
                    } else {
                        val slot = VoiceTargetIds.parseSlotIndex(op.targetId)
                        val contact = slot?.let { _uiState.value.config.contacts.getOrNull(it) }
                        if (contact != null) {
                            settingsRepository.updateContact(
                                contact.copy(confirmationAudioPath = targetFile.absolutePath)
                            )
                        }
                    }

                    _uiState.update {
                        it.copy(
                            settingsRecording = SettingsRecordingState(
                                statusMessage = "Confirmation audio saved (${res.durationMs / 1000f}s).",
                                isError = false
                            )
                        )
                    }
                }
            }
        }
    }

    fun playConfirmationAudio(path: String?) {
        if (path.isNullOrBlank() || !File(path).exists()) {
            _uiState.update {
                it.copy(
                    settingsRecording = it.settingsRecording.copy(
                        statusMessage = "No confirmation audio recorded yet.",
                        isError = true
                    )
                )
            }
            return
        }
        playerController.playLocalAudio(path, fallbackToneOnMissing = false)
    }

    fun deleteConfirmationAudio(targetId: String) {
        playerController.stop()
        mediaFileManager.deleteConfirmationAudio(targetId)
        viewModelScope.launch {
            if (targetId == VoiceTargetIds.CALL_ME) {
                settingsRepository.updateCallMeConfig(
                    _uiState.value.config.callMeConfig.copy(confirmationAudioPath = null)
                )
            } else {
                val slot = VoiceTargetIds.parseSlotIndex(targetId)
                val contact = slot?.let { _uiState.value.config.contacts.getOrNull(it) }
                if (contact != null) {
                    settingsRepository.updateContact(contact.copy(confirmationAudioPath = null))
                }
            }
            _uiState.update {
                it.copy(
                    settingsRecording = SettingsRecordingState(
                        statusMessage = "Confirmation recording deleted.",
                        isError = false
                    )
                )
            }
        }
    }

    fun startTestVoiceInSettings() {
        startMicOperation(PendingMicOperation.SettingsTestVoice)
    }

    private fun runTestVoiceInSettings() {
        stopAnySettingsRecording()
        playerController.stop()

        val templates = _uiState.value.templates
        if (templates.isEmpty()) {
            _uiState.update {
                it.copy(
                    settingsRecording = SettingsRecordingState(
                        testResultSummary = "No voice samples enrolled yet. Record 3 samples for at least one command first.",
                        isError = true
                    )
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                settingsRecording = SettingsRecordingState(
                    isTestingVoice = true,
                    statusMessage = "Speak a Saraiki command now to test offline DTW matching..."
                )
            )
        }

        activeRecordingJob = viewModelScope.launch {
            when (val res = recorderController.recordCommand(maxDurationMs = 3_800, autoStopOnSilence = true)) {
                is RecordingResult.PermissionDenied -> {
                    _uiState.update {
                        it.copy(
                            settingsRecording = SettingsRecordingState(
                                testResultSummary = "Microphone permission denied.",
                                isError = true
                            )
                        )
                    }
                }
                is RecordingResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            settingsRecording = SettingsRecordingState(
                                testResultSummary = res.message,
                                isError = true
                            )
                        )
                    }
                }
                is RecordingResult.Success -> {
                    val config = _uiState.value.config
                    val recConfig = RecognitionConfig(maxAllowedDistance = config.voiceSettings.dtwThreshold)
                    val result = withContext(Dispatchers.Default) {
                        val recognizer = VoiceCommandRecognizer(
                            vad = VoiceActivityDetector(VadConfig(minSpeechRms = config.voiceSettings.vadMinRms))
                        )
                        recognizer.recognize(res.pcm16, templates, recConfig)
                    }

                    val summary = when (result) {
                        is MatchResult.Matched -> {
                            val label = describeTarget(result.targetId, config)
                            val second = result.secondBestDistance?.let { String.format("%.3f", it) } ?: "N/A"
                            "MATCHED: $label | DTW distance = ${String.format("%.3f", result.distance)} " +
                                "(threshold ${String.format("%.2f", recConfig.maxAllowedDistance)}, 2nd best = $second)"
                        }
                        is MatchResult.Rejected -> {
                            val cand = result.bestTargetCandidate?.let { describeTarget(it, config) } ?: "None"
                            val dist = result.bestDistance?.let { String.format("%.3f", it) } ?: "N/A"
                            "REJECTED (${result.reason.name}) | Best candidate: $cand, distance = $dist"
                        }
                    }
                    _uiState.update {
                        it.copy(
                            settingsRecording = SettingsRecordingState(
                                testResultSummary = summary,
                                isError = result is MatchResult.Rejected
                            )
                        )
                    }
                }
            }
        }
    }

    fun stopAnySettingsRecording() {
        recorderController.requestStop()
        activeRecordingJob?.cancel()
        activeRecordingJob = null
        _uiState.update {
            it.copy(
                settingsRecording = it.settingsRecording.copy(
                    activeTargetId = null,
                    activeSampleIndex = null,
                    isRecordingConfirmation = false,
                    isTestingVoice = false
                )
            )
        }
    }

    private fun describeTarget(targetId: String, config: AppConfig): String {
        if (targetId == VoiceTargetIds.CALL_ME) return "Call Me (${config.callMeConfig.voicePhrase})"
        val slot = VoiceTargetIds.parseSlotIndex(targetId)
        val contact = slot?.let { config.contacts.getOrNull(it) }
        return contact?.let { "${it.displayName} (${it.voicePhrase})" } ?: targetId
    }

    override fun onCleared() {
        super.onCleared()
        recorderController.requestStop()
        playerController.stop()
    }
}
