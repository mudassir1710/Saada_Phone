# Saada Phone

**Saada Phone** is an offline-first, photograph-based Android communication app built for elderly Saraiki-speaking users in Pakistan who cannot comfortably read English or navigate conventional smartphone menus.

## Core Features

- **Full-Screen Photo Home Screen (Zero Scrolling)**
  - Four large, high-contrast family photograph tiles (`Dhee(Daughter)`, `Puttar(Son)`, `Bhen(Sister)`, `Bhira(Brother)` placeholders until configured).
  - One large **Call Me** button (`Mainu Phone Karo`).
  - One large **Microphone** button (`Bolo (Awaz)`).
  - Discreet **Family Settings** access protected by a continuous **5-second long press** on the subtle top-right settings icon.

- **Safe Photo Calling with Voice Confirmation**
  - Tapping a family photograph opens a large confirmation screen showing the person's photograph, playing a locally recorded family voice message (e.g., *"Dhee nu phone karaan?"*), and presenting large **Green (Call)** and **Red (Cancel)** buttons.
  - Calls are **never** placed without explicit confirmation.
  - Requests `CALL_PHONE` for direct calling (`TelecomManager.placeCall` / `Intent.ACTION_CALL`) and safely falls back to `Intent.ACTION_DIAL` if permission is denied.
  - Restores the photo home screen when returning from the system dialer or after process recreation.

- **Offline Personalized Saraiki Voice Matching (VAD + MFCC + DTW)**
  - Uses `AudioRecord` at 16 kHz mono PCM with adaptive energy-based Voice Activity Detection (VAD).
  - Extracts 24-dimensional MFCC + Delta features with per-utterance Cepstral Mean and Variance Normalization (CMVN).
  - Enrolls **3 voice samples per command** during setup and compares incoming utterances using Sakoe-Chiba constrained **Dynamic Time Warping (DTW)**.
  - Uses configurable distance and ambiguity thresholds to **reject uncertain or noisy matches** and display a friendly retry prompt instead of guessing.
  - *Honest scope note:* This is personalized acoustic command matching for enrolled phrases (such as *"Dhee nu phone laa"*, *"Puttar nu phone laa"*, *"Mainu phone karwa"*), not universal open-vocabulary Saraiki speech-to-text.

- **Call Me Preset SMS**
  - Prepares the preset message (`"Main theek haan, menu phone kar lo."` by default) for the configured family recipient.
  - Opens the Android SMS application (`Intent.ACTION_SENDTO` `smsto:`) with the message prefilled so the user explicitly confirms sending. No silent background SMS sending.

- **100% Offline & Private**
  - No `INTERNET` permission in `AndroidManifest.xml`.
  - No cloud APIs, Firebase, external analytics, user registration, or call recording.
  - `android:allowBackup="false"` and backup/transfer exclusion rules keep photos, contacts, and voice recordings strictly on-device.

## Honest Android Platform Limitations

- **Speakerphone Control:** Third-party apps cannot universally force cellular dialer speakerphone across all Android devices and OEM dialers. When enabled in Family Settings, Saada Phone passes `TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE`, which is honored only by OEM/system dialers that support that extra; users can always toggle Speaker on the system call screen.

## Project Structure

- `app/src/main/java/com/saadaphone/app/dsp/` — Pure Kotlin offline DSP pipeline (`Fft`, `VoiceActivityDetector`, `MfccExtractor`, `DtwMatcher`, `VoiceCommandRecognizer`).
- `app/src/main/java/com/saadaphone/app/data/` — Models, Jetpack DataStore settings repository, local MFCC template store, and private photo/audio file manager.
- `app/src/main/java/com/saadaphone/app/audio/` — `AudioRecord` capture, WAV file helper, and `MediaPlayer` / `AudioTrack` local audio playback.
- `app/src/main/java/com/saadaphone/app/telecom/` — Call/SMS precondition policy (`CallActionPolicy`) and `CallManager`.
- `app/src/main/java/com/saadaphone/app/ui/` — Material 3 theme, Home screen, Confirmation/Retry/Error screens, Family Settings screen, and `MainViewModel`.
- `docs/ARCHITECTURE.md` — Detailed technical architecture and DSP specifications.

## Installation & Setup Guide (For Family Members)

1. Install and open **Saada Phone** on the elderly user's Android phone (Android 8.0 / API 26 or higher).
2. Press and **hold the small settings icon in the top-right corner for 5 full seconds** until the progress ring completes and **Family Settings** opens.
3. For each of the 4 family slots:
   - Choose a clear, recognizable photograph from the gallery.
   - Enter their name and phone number.
   - Enter the Saraiki command phrase and record **3 voice samples** spoken by the elderly user.
   - Record a warm **confirmation voice message** in a familiar family voice (e.g., *"Puttar nu phone karaan?"*).
4. Configure **Call Me** recipient and preset SMS message (`"Main theek haan, menu phone kar lo."`), plus optional voice samples for `"Mainu phone karwa"`.
5. Use **Test Voice Command Now** in Family Settings to verify matching accuracy and adjust the DTW strictness slider if needed.
6. Tap **Done** to return to the photo home screen.

## Building APKs & Running Tests

### Run Unit Tests
```bash
./gradlew :app:testDebugUnitTest
```

### Build Debug APK
```bash
./gradlew :app:assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`

### Install Debug APK via ADB
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Build Release APK (Unsigned or Signed)
To build an R8-minified release APK:
```bash
./gradlew :app:assembleRelease
```

To generate a **signed release APK**, create a `keystore.properties` file in the project root (do not commit it to version control):
```properties
storeFile=path/to/your-release-keystore.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=YOUR_KEY_ALIAS
keyPassword=YOUR_KEY_PASSWORD
```
Then run:
```bash
./gradlew :app:assembleRelease
```
Output APK: `app/build/outputs/apk/release/app-release.apk`
