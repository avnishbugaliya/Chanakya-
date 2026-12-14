# CHANAKYA — Hardware Compatibility, SRS, System Architecture, ADRs & Security Model

## 1. Verified Hardware Compatibility Report (Redmi Pad SE — `23073RPBFG`)

| Hardware Parameter | Specification | Engineering Impact & Chanakya Strategy |
| :--- | :--- | :--- |
| **SoC / CPU** | Qualcomm Snapdragon 680 (`SM6225`, Kryo 265: 4x A73 @ 2.4 GHz + 4x A53 @ 1.9 GHz) | **ARMv8.0-A baseline**. `HardwareProfiler.kt` inspects `/proc/cpuinfo` at runtime; `asimddp` (`dotprod`) and `i8mm` are absent/unverified, so heavy ARMv8.2+ quantized kernels are bypassed to prevent `SIGILL`. |
| **Physical RAM** | 4 GB (plus 2 GB zRAM/virtual swap) | Android 15 + HyperOS 2.0 leaves ~1.4–1.8 GB headroom. Resident LLMs >400 MB risk `lmkd` kills. Chanakya stays in `LOW_MEM_ARMV8_BASELINE` tier (`maxActiveModelBudgetMb = 220 MB`), keeping NLU under ~20 MB and closing ML Kit OCR clients immediately after inference. |
| **Storage** | 128 GB (49.9 GB free) | Bundled APK + FTS database kept compact (`< 65 MB` core footprint without forced multi-GB weights). |
| **OS** | Android 15 (`API 35/36`), HyperOS `2.0.207.0.VMUINXM` | Enforces `foregroundServiceType="microphone"`, `<queries>` package visibility, and HyperOS background autostart/battery-saver awareness. |

---

## 2. Software Requirements Specification (SRS) Summary

- **FR-1 Voice & Wake-Word:** Support `"Chanakya"` wake detection, Hindi/English/Hinglish recognition, Indian TTS pronunciation normalization, continuous follow-up sessions (`14s` window), barge-in cancellation, and automatic audio-focus/call recovery.
- **FR-2 Semantic NLU & Multi-Step Planning:** Classify paraphrases into 21 intent categories via subword TF-IDF cosine similarity + Devanagari transliteration + working-memory anaphora resolution (`"thoda aur"`, `"cancel"`) + compound clause decomposition (`"aur"`, `"then"`, `"phir"`).
- **FR-3 Device Control & Verification:** Launch apps, adjust/verify `AudioManager` volume, dispatch media keys, open Settings panels (`WIFI`, `HOTSPOT`, `BLUETOOTH`, `DND`), set alarms/timers, search browser/YouTube, look up contacts (`ACTION_DIAL`), draft SMS (`ACTION_SENDTO`), browse files (`ACTION_OPEN_DOCUMENT`), open app uninstall info, and read/scroll/click via `ChanakyaAccessibilityService`.
- **FR-4 Termux `RUN_COMMAND`:** Parse natural-language developer tasks into `TermuxCommandPlan`, enforce executable allowlist + shell-injection checks, show preview card, and require explicit approval before dispatch.
- **FR-5 Contextual Memory & Offline OCR:** Store facts/OCR notes/routines in Room + SQLite FTS4, encrypt sensitive entries with Android Keystore AES-256-GCM, and scan images offline via Photo Picker + ML Kit Latin/Devanagari.
- **FR-6 JEE Mentor & Focus Shield:** Pomodoro timer, subject tracking, daily progress report, surgical Reels/Shorts blocker, adult-content guardrail with JEE/Biology allowlist, emergency dialer bypass, and optional Krishna overlay.

---

## 3. System Architecture Diagram

```
┌──────────────────────────────────────────────────────────────────────┐
│                      Jetpack Compose M3 AMOLED UI                    │
│  OrbConsoleScreen │ JeeFocusScreen │ MemoryAndOcrScreen │ SystemHub  │
└──────────────────────────────────┬───────────────────────────────────┘
                                   │ StateFlow / Intents
┌──────────────────────────────────▼───────────────────────────────────┐
│                         ChanakyaViewModel                            │
│  ┌─────────────────────┐  ┌──────────────────────┐  ┌─────────────┐  │
│  │ Voice & Recovery    │  │ SemanticIntentEngine │  │ JEE Mentor  │  │
│  │ • VadAndWakeWord    │  │ • HinglishNormalizer │  │ • Pomodoro  │  │
│  │ • AudioFocusRecov.  │  │ • WorkingMemoryCtx   │  │ • DailyRpt  │  │
│  │ • SpeechAndTtsCtrl  │  │ • CloudAiReasoner*   │  └─────────────┘  │
│  └─────────────────────┘  └──────────┬───────────┘                   │
└──────────────────────────────────────┼───────────────────────────────┘
                                       │ Validated ActionSteps
┌──────────────────────────────────────▼───────────────────────────────┐
│                   Operators & Android Services                       │
│  • DeviceOperator (Intents + AudioManager + Verification)            │
│  • TermuxBridge (RUN_COMMAND + Allowlist + Confirmation Gate)        │
│  • OfflineOcrManager (ML Kit Latin + Devanagari, Lazy Close)         │
│  • ChanakyaAccessibilityService (DistractionClassifier + UI Tree)    │
│  • ChanakyaVoiceForegroundService (foregroundServiceType=microphone) │
└──────────────────────────────────────┬───────────────────────────────┘
                                       │
┌──────────────────────────────────────▼───────────────────────────────┐
│                Local Data, Security & Hardware Layer                 │
│  • Room DB + FTS4 (memories, turns, routines, study, distractions)   │
│  • KeystoreCryptoManager (AES-256-GCM)                               │
│  • PreferencesRepository (DataStore) & HardwareProfiler              │
└──────────────────────────────────────────────────────────────────────┘
*CloudAiReasoner defaults to OfflineFallbackCloudAiReasoner (Firebase declined).
```

---

## 4. Architecture Decision Records (ADRs)

- **ADR-001 — Offline Semantic Vector Engine over Mandatory Resident LLM:** Chosen for `< 20 MB` RAM footprint and `< 5 ms` intent classification on 4 GB RAM Snapdragon 680 while supporting natural Hinglish/Hindi paraphrases.
- **ADR-002 — Apache-2.0 / MIT Clean Licensing:** Avoids GPL-3.0 dependencies (`Dicio`, `Piper1-GPL`, `HayaiTTS`) in linked code.
- **ADR-003 — Surgical Accessibility Node Inspection for Reels/Shorts:** Inspects shallow BFS (<= 36 nodes) with `2.5s` debounce so YouTube lectures and Instagram DMs stay usable while Reels/Shorts are intercepted.
- **ADR-004 — Explicit Confirmation Gate for Termux & Destructive Intents:** `TermuxBridge.validatePlan` blocks unapproved paths and shell chaining (`;`, `&&`, `` ` ``) and mandates UI confirmation before `startForegroundService`.
- **ADR-005 — Offline Fallback Cloud Abstraction (`CloudAiReasoner`):** Because Firebase provisioning was declined, cloud escalation routes through `OfflineFallbackCloudAiReasoner` with transparent user notice and zero hardcoded API keys.

---

## 5. Security & Privacy Model

1. **Zero Audio Persistence:** `VadAndWakeWordEngine` reads `AudioRecord` PCM frames into a transient `ShortArray` for RMS amplitude only—raw audio is never written to disk.
2. **At-Rest Vault Encryption:** Sensitive memories use `KeystoreCryptoManager` (`AES/GCM/NoPadding`, 256-bit key in `AndroidKeyStore`), and plaintext sensitive payloads are excluded from the FTS index (`memories_fts` indexes non-sensitive `title`, `category`, and `searchTags` only).
3. **Least-Privilege Manifest:** Uses Android Photo Picker (`PickVisualMedia`) instead of `READ_MEDIA_IMAGES`, `<queries>` instead of `QUERY_ALL_PACKAGES`, `ACTION_DIAL` instead of silent auto-calling, and `allowBackup="false"`.
4. **Root-Cause Fixes for 9 Historical Bugs:** Documented and regression-tested in `ChanakyaRegressionAndSecurityTest.kt` and `ExampleRobolectricTest.kt`.
