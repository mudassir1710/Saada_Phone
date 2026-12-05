# Saada Phone — Technical Architecture

## 1. Architectural Overview

Saada Phone uses a single-activity **Jetpack Compose + MVVM + Unidirectional Data Flow (UDF)** architecture structured into five decoupled layers:

```
┌──────────────────────────────────────────────────────────┐
│                 UI Layer (Jetpack Compose)               │
│  HomeScreen | ConfirmationOverlays | FamilySettingsScreen│
└───────────────────────────┬──────────────────────────────┘
                            │ StateFlow<SaadaUiState> + Events
┌───────────────────────────▼──────────────────────────────┐
│                Presentation (MainViewModel)              │
│   State Machine: Home -> Listening -> Confirm -> Action  │
└──────┬───────────────────┬──────────────────┬────────────┘
       │                   │                  │
┌──────▼──────┐     ┌──────▼──────┐    ┌──────▼───────────┐
│ DSP Module  │     │ Data Layer  │    │  Audio & Telecom │
│ VAD / FFT   │     │ DataStore   │    │  AudioRecord/WAV │
│ MFCC / CMVN │     │ File Stores │    │  CallActionPolicy│
│ DTW Matcher │     │ MediaFiles  │    │  CallManager     │
└─────────────┘     └─────────────┘    └──────────────────┘
```

## 2. Offline Voice Command DSP Pipeline (`com.saadaphone.app.dsp`)

The DSP module is pure Kotlin with zero Android framework dependencies, enabling fast deterministic JVM unit testing.

1. **Audio Capture**: 16,000 Hz, 16-bit mono PCM via `AudioRecord` (`VOICE_RECOGNITION` source with `MIC` fallback) with automatic trailing-silence end-of-speech stop.
2. **Voice Activity Detection (`VoiceActivityDetector`)**:
   - DC offset removal and normalization to `[-1.0, 1.0]`.
   - 25 ms frames (`400` samples) with 10 ms hop (`160` samples).
   - Adaptive noise floor at the 15th percentile of frame RMS energy.
   - Hangover bridging (`150 ms`) and start/end padding (`80 ms`).
   - Rejects silence (`NO_SPEECH`), clicks/taps `< 250 ms` (`TOO_SHORT`), and low-SNR background noise (`TOO_NOISY`).
3. **Feature Extraction (`MfccExtractor`)**:
   - Pre-emphasis filter (`alpha = 0.97`).
   - Hamming window + 512-point Radix-2 Cooley-Tukey FFT (`Fft`).
   - 26 triangular Mel filters spanning `80 Hz – 7600 Hz`.
   - Log Mel energies -> DCT-II -> `c1..c12` (12 static coefficients, dropping `c0`).
   - Per-utterance **Cepstral Mean and Variance Normalization (CMVN)** for volume/microphone invariance.
   - First-order temporal Delta (`Δ`) features across `[-2..+2]` frames (scaled `0.5x`), yielding **24-dimensional** feature vectors per 10 ms frame.
4. **Dynamic Time Warping (`DtwMatcher`)**:
   - Length-ratio guard (`max(M, N) / min(M, N) <= 2.6`).
   - Sakoe-Chiba band constraint (`radius = max(|M - N| + 4, max(M, N) / 4)`).
   - Dimension-normalized Euclidean frame distance with symmetric slope weighting `(2*diag, 1*up, 1*left)` normalized by `(M + N)`.
5. **Confidence & Ambiguity Rejection (`VoiceCommandRecognizer`)**:
   - Aggregates up to 3 enrolled samples per target (`0.6 * minDist + 0.4 * avgTop2Dist`).
   - Rejects if `bestDistance > maxAllowedDistance` (`LOW_CONFIDENCE`) or if the runner-up is too close (`AMBIGUOUS_MATCH`).
   - Never triggers a call or SMS directly; a successful match transitions only to `ConfirmingCall` or `ConfirmingCallMe`.

## 3. Local Data & Privacy Storage (`com.saadaphone.app.data`)

- **Configuration (`DataStoreSettingsRepository`)**: Stores the 4 `FamilyContact` slots, `CallMeConfig`, and `VoiceSettings` in private Jetpack DataStore Preferences (`saada_phone_settings`).
- **Voice Templates (`VoiceTemplateStore`)**: Stores enrolled MFCC sequences as private JSON files under `filesDir/voice_templates/`.
- **Photos & Audio (`MediaFileManager`)**:
  - Gallery images selected via `PickVisualMedia` / `OpenDocument` are downscaled (max 640 px), EXIF-rotated, and saved privately to `filesDir/photos/`.
  - Confirmation audio and sample playbacks are saved as 16 kHz mono PCM WAV files under `filesDir/audio/`.
- **Backup & Network Isolation**: `INTERNET` permission is omitted, `android:allowBackup="false"` is set, and `backup_rules.xml` / `data_extraction_rules.xml` exclude all app files and preferences.

## 4. Call & SMS Safety Flow (`com.saadaphone.app.telecom`)

- `CallActionPolicy` evaluates preconditions purely before launching external apps:
  - Missing phone number -> `Blocked` warning screen.
  - Airplane mode / absent SIM / missing telephony -> `WarningBeforeDial` (offers safe manual `Dialer Kholo` fallback or cancel).
  - `CALL_PHONE` granted -> `TelecomManager.placeCall` (with `EXTRA_START_CALL_WITH_SPEAKERPHONE` when requested) or `Intent.ACTION_CALL`.
  - `CALL_PHONE` denied -> automatic graceful fallback to `Intent.ACTION_DIAL`.
- **Call Me SMS**: Evaluates SMS app availability (`<queries>` for `smsto:` on API 30+) and launches `Intent.ACTION_SENDTO` with `sms_body` prefilled.
- **Lifecycle Return**: `MainActivity` observes `Lifecycle.Event.ON_RESUME` and invokes `MainViewModel.onReturnedFromExternalApp()` to cleanly restore the Home screen after a call or SMS.
