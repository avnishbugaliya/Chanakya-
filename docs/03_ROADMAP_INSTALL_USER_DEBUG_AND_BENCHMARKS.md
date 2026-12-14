# CHANAKYA — Implementation Roadmap, User/Install/Debug Guides, Benchmarks & Limitations

## 1. Implementation Roadmap & Current Status

- **Completed in This Deliverable:**
  - Native Kotlin + Jetpack Compose M3 AMOLED app (`Chanakya`, `com.aistudio.chanakya.xtrayv`).
  - Custom adaptive launcher icon, bundled `Space Grotesk` / `Plus Jakarta Sans` / `JetBrains Mono` typography, and Krishna/XTRAY visual artwork.
  - Offline `SemanticIntentEngine` + `HinglishNormalizer` (Devanagari + Roman Hinglish + English, contextual follow-ups, multi-step plans).
  - `VadAndWakeWordEngine` (NS/AEC + post-wake short-command guard), `AudioFocusRecoveryController` (call/focus auto-recovery), and `SpeechAndTtsController` (Indian TTS pronunciation normalizer).
  - `DeviceOperator`, `TermuxBridge`, `OfflineOcrManager` (ML Kit Latin + Devanagari), `DistractionClassifier`, `ChanakyaAccessibilityService`, and `ChanakyaVoiceForegroundService`.
  - Room + FTS4 + Android Keystore AES-256-GCM vault + DataStore preferences + `HardwareProfiler`.
  - Automated JVM + Robolectric test suite including **520+ Hindi/English/Hinglish command test** and all **9 historical regression tests**.
- **Pending Physical-Device / External Stages (Honestly Disclosed):**
  - On-device benchmark profiling on physical Redmi Pad SE (`23073RPBFG`) for actual HyperOS 2.0 `lmkd` behavior and thermal curves.
  - Optional Sherpa-ONNX / Shruti / microWakeWord native `.aar` & model pack integration if downloadable offline model packs are added later.
  - Firebase AI Logic connection (currently using `OfflineFallbackCloudAiReasoner` because Firebase setup was declined).

---

## 2. Installation & Device Setup Instructions (Redmi Pad SE / Android 15)

1. **Install APK:** Build or install the debug/release APK onto your Android 15 device.
2. **Grant Runtime Permissions:** Allow `RECORD_AUDIO` and `POST_NOTIFICATIONS` when prompted on first launch.
3. **Enable Accessibility Operator (Optional for Screen Reading & Reels/Shorts Shield):**
   - Open **System** tab -> tap **Accessibility** -> enable **Chanakya** -> review the disclosure and allow.
4. **Enable Usage Access (Optional for App Time Insights):**
   - Open **System** tab -> tap **Usage Access** -> allow **Chanakya**.
5. **Configure Termux Integration (Optional for Developer Automation):**
   - Install Termux from F-Droid / official GitHub releases.
   - Inside Termux, run:
     ```bash
     mkdir -p ~/.termux
     echo "allow-external-apps=true" >> ~/.termux/termux.properties
     termux-reload-settings
     ```
   - In Android Settings -> Apps -> **Chanakya** -> Permissions -> Additional Permissions -> grant **Run commands in Termux environment**.
6. **HyperOS Battery Saver Note:** On Redmi Pad SE (HyperOS 2.0), set Chanakya battery mode to **No restrictions** if you want the persistent voice foreground listener to stay active with the screen off.

---

## 3. User Documentation (Hinglish Quick Guide)

- **Orb Tap / Voice:** Tap the animated blue-purple Orb to speak, or type in the bottom Hinglish bar. After a command finishes, the **14-second Follow-Up Window** stays active—you can say `"thoda aur"`, `"band kar"`, or `"cancel"` without repeating `"Chanakya"`.
- **Natural Commands Supported:**
  - *Apps & Settings:* `"YouTube kholo"`, `"Yaar Chrome chala de"`, `"Wi-Fi settings kholo"`, `"Hotspot chala do"`, `"Volume thoda kam kar"`
  - *JEE Focus Shield:* `"Padhai shuru kar"`, `"45 minute physics study timer lagao"`, `"Reels aur shorts block karo"`, `"Aaj ki padhai ki report dikhao"`
  - *Memory & OCR:* `"Yaad rakhna kal Physics mock test hai"`, `"Maine kya notes save kiye the"`, or use **Memory -> Pick Image & Extract Text** to scan handwritten/printed notes offline.
  - *Termux:* `"Termux mein python server chalao"`, `"Check git status in Termux"` -> always shows a command preview card requiring **Approve & Run**.

---

## 4. Debugging & Recovery Instructions

- **Issue: Mic stops after phone call or Bluetooth disconnect**
  - *Built-in Recovery:* `AudioFocusRecoveryController` tracks `TelephonyCallback` (`CALL_STATE_IDLE`) and `AUDIOFOCUS_GAIN` to re-arm VAD automatically. If an OEM ROM still holds the audio HAL, toggle the Orb button once or re-enable **Persistent Voice Foreground Guard** in the System tab.
- **Issue: Termux command says permission denied**
  - Verify `allow-external-apps=true` in `~/.termux/termux.properties` and verify `com.termux.permission.RUN_COMMAND` is granted in Android App Info.
- **Issue: Reels/Shorts Shield not triggering**
  - Verify **Chanakya Accessibility Service** is enabled in Android Accessibility Settings and that **Reels & Shorts Surgical Blocker** is switched ON in the JEE Focus tab.

---

## 5. Verification & Benchmark Distinction

| Test Layer | Environment | What Is Verified |
| :--- | :--- | :--- |
| **JVM 520+ Command Suite** (`ChanakyaNlu500BenchmarkTest`) | Local JVM (`./gradlew :app:testDebugUnitTest`) | Real measured intent classification accuracy (>= 95%) across 520+ Hindi/English/Hinglish commands & paraphrases. |
| **Regression & Security Suite** (`ChanakyaRegressionAndSecurityTest`) | Local JVM | All 9 historical bug fixes, Termux injection rejection, AES-GCM encryption, Snapdragon 680 CPU flag parsing. |
| **Robolectric UI CUJ** (`ExampleRobolectricTest`) | Robolectric SDK 36 (`@Config(sdk = [36])`) | Compose screen navigation, Termux confirmation modal, call-interruption `AudioFocusRecoveryController` state transitions. |
| **Physical-Device Telemetry** | **Pending physical Redmi Pad SE run** | Live battery drain, HyperOS thermal throttling, `SpeechRecognizer` offline model latency, and `lmkd` RSS measurements. |

---

## 6. Known Limitations & Future Upgrade Plan

- **Current Limitations:**
  1. Cloud Gemini escalation uses `OfflineFallbackCloudAiReasoner` (transparent offline fallback) until Firebase AI Logic is enabled.
  2. Always-on screen-off `"Chanakya"` hotword spotting relies on Android `SpeechRecognizer` / foreground energy VAD rather than a bundled C++ KWS `.so` binary, keeping APK size minimal and avoiding unverified ARMv8.2+ `SIGILL` crashes until on-device silicon profiling completes.
  3. Adult-content filtering operates on Accessibility-visible browser/app text and known domains (not kernel-level VPN/DNS packet filtering).
- **Future Upgrades:**
  1. Add optional downloadable **Sherpa-ONNX + Shruti-ONNX** & **microWakeWord ("Chanakya")** model packs compiled strictly for `arm64-v8a` ARMv8.0-A baseline (`-march=armv8-a`).
  2. Add **Vani-TTS** Apache-2.0 neural Hindi voice option alongside Android offline TTS.
  3. Add local VPN/DNS family-safe filter option for browser-level adult blocking independent of Accessibility.
