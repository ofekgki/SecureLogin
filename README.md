# Secret Vault – Multi-Condition Authentication System

An academic Android project for a Mobile Security course. Secret Vault demonstrates **sequential, multi-condition authentication**: to unlock the vault the user must pass seven challenges based on device state, physical sensors and on-device computer vision, then enter a **dynamic password** derived from current device conditions.

> ⚠️ This is an educational demonstration, **not** a production authentication system. See [Security Limitations](#security-limitations).

---

## Table of Contents

- [Authentication Flow](#authentication-flow)
- [Security Challenges](#security-challenges)
- [Detailed Challenge Descriptions](#detailed-challenge-descriptions)
- [Dynamic Password](#dynamic-password)
- [Technology Stack](#technology-stack)
- [System Architecture](#system-architecture)
- [Project Structure](#project-structure)
- [Installation and Build Instructions](#installation-and-build-instructions)
- [Permissions](#permissions)
- [Privacy](#privacy)
- [Security Limitations](#security-limitations)
- [Testing Instructions](#testing-instructions)
- [Screenshots](#screenshots)

---

## Authentication Flow

The user completes seven challenges in a fixed order, from easiest to hardest. Only the next challenge is ever available: locked challenges show only a generic label ("Challenge 04 · Locked") and reveal no name, icon or requirement. Each challenge completes automatically once its condition has been verified. There is no button to mark a challenge as done. After all seven, the dynamic password section unlocks.

```mermaid
flowchart TD
    Start([App launch: new session]) --> C1
    C1[1 · Silent Mode<br/>vibration mode] --> C2
    C2[2 · Light Check<br/>brightness &gt; 80%] --> C3
    C3[3 · Proximity Lock<br/>cover sensor 3 s] --> C4
    C4[4 · Step Challenge<br/>walk 10 steps] --> C5
    C5[5 · Rotation<br/>right → left → center] --> C6
    C6[6 · Finger Recognition<br/>show N fingers 2 s] --> C7
    C7[7 · Color Sequence<br/>3 colors in order] --> PW
    PW[Password section unlocks] --> Enter[User enters password]
    Enter --> Press[Press Unlock Vault]
    Press --> Gen[Generate expected password<br/>battery % + HHmm, at press time]
    Gen --> Check{Match?}
    Check -- No --> Err[Error message + shake + haptic<br/>challenges stay completed] --> Enter
    Check -- Yes --> OK([Access Granted screen])
    OK --> Logout[Logout] --> Start
```

Each challenge row moves through these states:

```mermaid
stateDiagram-v2
    [*] --> LOCKED
    LOCKED --> AVAILABLE: previous challenge completed
    AVAILABLE --> IN_PROGRESS: user opens challenge
    IN_PROGRESS --> IN_PROGRESS: cancel / reopen (progress kept)
    IN_PROGRESS --> COMPLETED: condition verified
    COMPLETED --> [*]
```

---

## Security Challenges

| # | Challenge | Difficulty | Requirement | Technology |
|---|---|---|---|---|
| 1 | Silent Mode | Easy | Enable vibration mode | AudioManager |
| 2 | Light Check | Easy | Screen brightness above 80% | Settings.System |
| 3 | Proximity Lock | Easy | Cover proximity sensor for 3 seconds | Proximity Sensor |
| 4 | Step Challenge | Medium | Walk 10 steps | Step Detector |
| 5 | Rotation Challenge | Medium | Tilt right, left, and center | Gyroscope / Rotation Vector |
| 6 | Finger Recognition | Hard | Show a randomly selected number of fingers | CameraX + MediaPipe |
| 7 | Color Sequence | Hard | Present three randomly selected colors in order | CameraX + HSV Image Analysis |
| 8 | Dynamic Password | Final | Concatenate battery percentage and current time | BatteryManager + Local Time |

---

## Detailed Challenge Descriptions

### 1. Silent Mode (Easy)

| | |
|---|---|
| **Objective** | Prove control of the device's sound settings. |
| **User instruction** | "Switch your device to vibration mode." |
| **API** | `AudioManager.getRingerMode()` and the `AudioManager.RINGER_MODE_CHANGED_ACTION` broadcast |
| **Permissions** | None |
| **Verification** | The current mode is read when the screen opens. A receiver, registered only while the challenge screen is visible, reports every change. |
| **Completion** | Ringer mode equals `RINGER_MODE_VIBRATE`. |
| **Hardware** | Any phone |
| **Known limitations** | If the device is already in vibration mode, the challenge passes immediately. Some OEM "Do Not Disturb" modes report `SILENT` rather than `VIBRATE`. |

### 2. Light Check (Easy)

| | |
|---|---|
| **Objective** | Raise the screen brightness above 80%. |
| **User instruction** | "Increase your device's screen brightness above 80%." |
| **API** | `Settings.System.SCREEN_BRIGHTNESS` (0–255), `SCREEN_BRIGHTNESS_MODE`, observed with a `ContentObserver` |
| **Permissions** | None (read-only, the app never writes settings) |
| **Verification** | The raw value is normalized as `round(value × 100 / 255)` and the current percentage is shown live. When adaptive brightness is on, the app shows a notice explaining that the stored value may not match what the user sees. |
| **Completion** | Percentage > 80. |
| **Hardware** | Any phone |
| **Known limitations** | On many Android 9+ devices the brightness slider is non-linear (gamma curve), so the slider usually has to be pushed close to its maximum. Some OEMs use a maximum other than 255. |

### 3. Proximity Lock (Easy)

| | |
|---|---|
| **Objective** | Keep the proximity sensor covered without interruption. |
| **User instruction** | "Cover your device's proximity sensor for 3 seconds." |
| **API** | `Sensor.TYPE_PROXIMITY` |
| **Permissions** | None |
| **Verification** | "Covered" means distance < min(maximum range, 5 cm), which handles both binary and ranged sensors. A 50 ms ticker drives a `HoldTimer` because the sensor only reports changes. A circular indicator shows the countdown. |
| **Completion** | Covered for 3 uninterrupted seconds. Uncovering the sensor resets the timer. |
| **Hardware** | Proximity sensor (missing sensor → clear in-app message, challenge cannot be bypassed) |
| **Known limitations** | Sensor position differs between devices (usually next to the earpiece). |

### 4. Step Challenge (Medium)

| | |
|---|---|
| **Objective** | Walk 10 steps while the challenge is open. |
| **User instruction** | "Walk 10 steps while holding your device." |
| **API** | `Sensor.TYPE_STEP_DETECTOR` (one event per step) |
| **Permissions** | `ACTIVITY_RECOGNITION` (Android 10+), requested when the challenge is opened |
| **Verification** | Only events received while the screen is open are counted, so steps taken earlier are never included. Shows "N / 10 steps". If the user leaves and comes back, the count resumes. |
| **Completion** | 10 detected steps. The listener is unregistered immediately afterwards. |
| **Hardware** | Step detector sensor |
| **Known limitations** | Step detectors are batched on some devices, so counts can arrive a few seconds late. Steps walked while the app is in the background are not counted. |

### 5. Rotation Challenge (Medium)

| | |
|---|---|
| **Objective** | Perform a right → left → center tilt sequence. |
| **User instruction** | "Tilt your device right, then left, and return it to the center." |
| **API** | `TYPE_GAME_ROTATION_VECTOR` (gyroscope fusion) → `TYPE_ROTATION_VECTOR` → `TYPE_GRAVITY` → `TYPE_ACCELEROMETER` fallback chain |
| **Permissions** | None |
| **Verification** | Tilt is the elevation angle of the device's x-axis: `asin(−up·x)` from the rotation matrix. It is positive when the right edge goes down (clockwise as the user sees it) and works whether the phone is held upright or flat. `RotationSequenceDetector` is a state machine: TILT_RIGHT (≥ 30°) → TILT_LEFT (≤ −30°) → RETURN_CENTER (\|tilt\| ≤ 10°). Each pose must hold for 400 ms to filter jitter. Poses that belong to other stages are ignored, so the sequence cannot be completed out of order. |
| **UI** | Three step indicators, the current instruction, an animated phone demonstrating the required movement, and the live tilt angle |
| **Completion** | All three movements, in order |
| **Hardware** | Gyroscope / rotation vector (accelerometer fallback) |
| **Known limitations** | The thresholds are fixed constants in `RotationSequenceDetector`. |

### 6. Finger Recognition (Hard)

| | |
|---|---|
| **Objective** | Show a random number of fingers (1–5) to the front camera. |
| **User instruction** | e.g. "Show 4 fingers to the camera." |
| **API** | CameraX (`Preview` + `ImageAnalysis`, RGBA 640×480, keep-only-latest), MediaPipe Hand Landmarker (`LIVE_STREAM`, up to 2 hands) |
| **Permissions** | `CAMERA`, requested when the challenge is opened |
| **Verification** | The target is generated once per session and stays the same until the challenge is completed. `FingerCounter` uses only **3D world-landmark distances**: a finger is extended if its tip is ≥ 10% farther from the wrist than its PIP joint. The thumb counts as extended if its tip is farther from the pinky knuckle than its IP joint and away from the index knuckle. Because only distances are used, the count is the same for left and right hands, for the mirrored front-camera preview and for any in-plane rotation. Exactly one hand must be visible. |
| **UI** | Live preview, required count, detected count, guidance ("Only one hand, please"), 2-second progress bar, Cancel |
| **Completion** | The correct count held for 2 continuous seconds. Any change resets the timer. |
| **Hardware** | Front camera |
| **Known limitations** | Accuracy drops in poor light, with partially visible hands or with unusual gestures (e.g. a thumb pressed flat against the index finger). |

### 7. Color Sequence (Hard)

| | |
|---|---|
| **Objective** | Present three distinct colors, in a random order, to the rear camera. |
| **User instruction** | e.g. "Show the following colors to the camera in order: Purple → Black → Orange." |
| **API** | CameraX `ImageAnalysis` (RGBA frames) |
| **Permissions** | `CAMERA` |
| **Verification** | The sequence is three distinct colors drawn from the full 12-color palette (Red, Orange, Yellow, Green, Cyan, Blue, Purple, Pink, Brown, White, Gray, Black), generated once per session. Every 4th pixel of the central square (35% of the short side) is converted to **HSV** and classified in two tiers. **1. Naming (display):** every pixel gets one of 12 palette colors. V < 0.20 is Black. S < 0.25 is White (V ≥ 0.8), Black (V < 0.3) or Gray. Otherwise the hue decides: red 0–15° / 345–360°, orange 15–40° (brown when V < 0.55), yellow 40–70°, green 70–165°, cyan 165–195°, blue 195–260°, purple 260–290°, pink 290–345°. **2. Matching (verification):** a colored pixel (red … brown) counts towards its color only if S ≥ 0.45 and V ≥ 0.30, so pale or dim shades are named but cannot verify. White, gray and black are defined by low saturation and brightness, so their name is already strict and they verify as named. A name or match is reported only when it covers ≥ 45% of the samples. `ColorSequenceVerifier` accepts only the current target. Any color other than the current target, or no clear color, resets the 2-second timer and never advances the sequence. |
| **UI** | Live preview, target square, sequence chips (✓ when verified), current target, the detected color's name (any of the 12, e.g. "Purple"), a legend of all detectable colors with the current one highlighted, progress, Cancel |
| **Completion** | All three colors verified in order, each held ≥ 2 s |
| **Hardware** | Rear camera |
| **Known limitations** | Strong colored lighting, white balance and glossy reflections affect hue. Pale or dim shades are named but too weak to verify. Black can be produced by covering the lens, and Gray by most dull scenes, so these targets are much easier to satisfy than saturated colors. Neighbouring hues (orange/brown, cyan/blue, purple/pink) depend on lighting. |

### Challenge lifecycle rules

- Sensors and receivers are registered only while the challenge screen is **resumed**, and are unregistered on pause, on cancel or on completion.
- Continuous-hold timers (proximity, rotation pose, fingers, color) reset when the screen pauses, so progress never advances in the background.
- Cumulative progress (steps counted, rotation stage, colors already verified) is kept when the user cancels and reopens the challenge.
- Leaving the app (e.g. to open Settings) does not reset completed challenges, and the session survives configuration changes in the ViewModel.
- Killing the process, pressing **Restart**, or logging out starts a brand-new session with new random camera targets.

---

## Dynamic Password

The eighth and final condition. The section is locked until all seven challenges are completed. Once it unlocks, it shows:

> "Combine your current battery percentage with the current time in 24-hour format, without spaces or separators."

```text
Password = BatteryPercentage + CurrentTime(HHmm)
```

`+` is **string concatenation**, not addition. The battery percentage has no leading zeros, the time always has four digits, and the password length varies.

```text
Battery: 85%
Time: 20:34
Password: 852034
```

| Battery | Current time | Expected password | Length |
|---|---|---|---|
| 0% | 12:00 | `01200` | 5 |
| 7% | 09:05 | `70905` | 5 |
| 9% | 23:59 | `92359` | 5 |
| 53% | 00:08 | `530008` | 6 |
| 85% | 20:34 | `852034` | 6 |
| 100% | 14:22 | `1001422` | 7 |

Implementation details (`DynamicPasswordValidator`):

- The expected value is generated **when Unlock Vault is pressed**, using the battery level and `LocalTime.now()` at that moment. If the minute changes while the user is typing, the old value is rejected.
- Battery is read from the sticky `ACTION_BATTERY_CHANGED` broadcast (level × 100 / scale), with `BatteryManager.BATTERY_PROPERTY_CAPACITY` as a fallback.
- Digits are built manually, without locale formatting, so non-ASCII numerals are never produced.
- The comparison uses `MessageDigest.isEqual`, which runs in constant time.
- The expected password is never shown, logged or stored. Input is limited to digits on a numeric keyboard, with a show/hide toggle.
- A wrong password shows an error, shakes the card, triggers a haptic, and clears the field. All seven challenges stay completed for the next attempt.

---

## Technology Stack

| Area | Technology |
|---|---|
| Language | Kotlin 2.4.20 (AGP built-in Kotlin) |
| UI | Jetpack Compose (UI 1.12.1), Material 3 1.4.0, Material Icons Extended |
| Architecture | MVVM: `AndroidViewModel` + `StateFlow`, `lifecycle-viewmodel-compose` / `lifecycle-runtime-compose` 2.10.0 |
| Camera | CameraX 1.7.0 (`camera-camera2`, `camera-lifecycle`, `camera-view`) |
| Computer vision | MediaPipe Tasks Vision 1.3.0 – Hand Landmarker (`hand_landmarker.task`, float16) |
| Sensors | `SensorManager`: proximity, step detector, game rotation vector / rotation vector / gravity / accelerometer |
| Device APIs | `AudioManager`, `Settings.System`, `ContentObserver`, `BatteryManager`, `java.time.LocalTime` |
| Testing | JUnit 4 |
| Build | Gradle 9.6, Android Gradle Plugin 9.5.3, compileSdk / targetSdk 37, minSdk 28 |

There is no Firebase, no backend and no cloud AI service. Everything runs on the device.

---

## System Architecture

The app uses MVVM with a pure-Kotlin domain layer, so the security logic is unit-testable without a device.

```mermaid
flowchart LR
    subgraph UI["UI (Jetpack Compose)"]
        Main[MainActivity<br/>screen switcher]
        Login[LoginScreen]
        Chal[ChallengeScreen<br/>+ CameraPreview]
        Succ[SuccessScreen]
    end

    subgraph VM["ViewModel"]
        AVM[AuthenticationViewModel<br/>StateFlow&lt;AuthenticationUiState&gt;]
    end

    subgraph Domain["Domain (pure Kotlin)"]
        CM[ChallengeManager<br/>sequential rules]
        Ver[Verifiers<br/>HoldTimer, StepGoal,<br/>RotationSequenceDetector,<br/>FingerVerifier, ColorSequenceVerifier]
        FC[FingerCounter]
        CC[ColorClassifier]
    end

    subgraph Data["Data (Android APIs)"]
        SC[SensorController]
        DSM[DeviceStateMonitor<br/>ringer · brightness · battery]
        HRA[HandRecognitionAnalyzer<br/>MediaPipe]
        CRA[ColorRecognitionAnalyzer]
        DPV[DynamicPasswordValidator]
    end

    Main --> Login & Chal & Succ
    Login & Chal & Succ -- events --> AVM
    AVM -- state --> Main
    AVM --> CM & Ver & DPV
    AVM --> SC & DSM
    Chal -- binds camera --> HRA & CRA
    HRA -- HandFrame --> AVM
    CRA -- detected color --> AVM
    HRA --> FC
    CRA --> CC
```

| Component | Responsibility |
|---|---|
| `AuthenticationViewModel` | Owns the session. Exposes one `StateFlow<AuthenticationUiState>`, starts and stops sensor collection when a challenge screen resumes or pauses, feeds camera results to verifiers, and verifies the password. |
| `AuthenticationUiState` | Immutable UI state: challenge list, random targets, live progress, issues, password and error, and the derived `screen`. |
| `ChallengeManager` | Pure transition rules (`start`, `complete`) that return `null` for illegal moves (locked, skipped, already completed), plus session creation and random targets. |
| `Verifiers.kt` | One small, time-injected verifier per challenge, so every rule is deterministic in tests. |
| `FingerCounter` / `ColorClassifier` | Pure geometry and HSV math. |
| `SensorController` | Wraps each sensor in a cold `callbackFlow`: register on collect, unregister on cancel. Returns `null` when the hardware is missing. |
| `DeviceStateMonitor` | Ringer-mode receiver, brightness observer, and battery read. Read-only. |
| `HandRecognitionAnalyzer` / `ColorRecognitionAnalyzer` | CameraX analyzers. They close every `ImageProxy` and never persist frames. |
| `CameraPreview` | Binds Preview + ImageAnalysis to the lifecycle. On dispose it unbinds, closes the analyzer and shuts down its thread. |
| `DynamicPasswordValidator` | Builds the expected password on demand and compares it in constant time. |

---

## Project Structure

```text
Ex1/
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/libs.versions.toml
└── app/
    ├── build.gradle.kts                 # deps + downloadHandModel task
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml
        │   ├── assets/hand_landmarker.task   # fetched at build time (git-ignored)
        │   └── java/com/example/securelogin/
        │       ├── MainActivity.kt
        │       ├── data/
        │       │   ├── authentication/DynamicPasswordValidator.kt
        │       │   ├── camera/HandRecognitionAnalyzer.kt
        │       │   ├── camera/ColorRecognitionAnalyzer.kt
        │       │   ├── device/DeviceStateMonitor.kt
        │       │   └── sensors/SensorController.kt
        │       ├── domain/
        │       │   ├── challenge/ChallengeManager.kt
        │       │   ├── challenge/ColorClassifier.kt
        │       │   ├── challenge/HandGeometry.kt      # FingerCounter
        │       │   ├── challenge/PermissionPolicy.kt  # request → rationale → settings
        │       │   ├── challenge/Verifiers.kt
        │       │   ├── model/AuthenticationUiState.kt
        │       │   └── model/Challenge.kt             # SecurityChallenge, ChallengeStatus, ChallengeDifficulty, ...
        │       ├── ui/
        │       │   ├── components/Components.kt       # VaultHeader, SecurityProgress, UnlockButton, SecurityFooter
        │       │   ├── components/ChallengeComponents.kt  # SecurityChallengeRow, DynamicPasswordField
        │       │   ├── components/PermissionGate.kt       # escalating permission dialogs
        │       │   ├── screens/login/LoginScreen.kt
        │       │   ├── screens/challenge/ChallengeScreen.kt
        │       │   ├── screens/challenge/CameraChallenges.kt
        │       │   ├── screens/success/SuccessScreen.kt
        │       │   └── theme/Theme.kt
        │       └── viewmodel/AuthenticationViewModel.kt
        └── test/java/com/example/securelogin/
            ├── ChallengeManagerTest.kt
            ├── ColorClassifierTest.kt
            ├── DynamicPasswordValidatorTest.kt
            ├── FingerCounterTest.kt
            ├── PermissionPolicyTest.kt
            └── VerifiersTest.kt
```

---

## Installation and Build Instructions

### Requirements

- Android Studio (a version that supports AGP 9.5) with Android SDK **37** installed
- JDK 25 for the Gradle daemon (Gradle provisions it automatically via the foojay toolchain resolver)
- Internet access on the first build (dependencies + MediaPipe model)
- A **physical** Android device running Android 9 (API 28) or newer. Most challenges need real sensors and cameras.

### Steps

```bash
git clone <repository-url>
cd Ex1
```

1. Open the `Ex1` folder in Android Studio and let Gradle sync.
2. Build and install on a connected device:

```bash
./gradlew :app:installDebug
```

3. Run the unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

### MediaPipe model

The Hand Landmarker model is **not** committed. The `downloadHandModel` Gradle task runs automatically before every build and, if the file is missing, downloads it from Google's official model bucket into `app/src/main/assets/hand_landmarker.task` (~7.8 MB):

```text
https://storage.googleapis.com/mediapipe-models/hand_landmarker/hand_landmarker/float16/1/hand_landmarker.task
```

For offline builds, download that file manually and place it at the path above. If the model is missing at runtime, the Finger Recognition screen shows an error instead of crashing.

### Required device capabilities

| Challenge | Needs |
|---|---|
| 1, 2 | Nothing special |
| 3 | Proximity sensor |
| 4 | Step detector sensor |
| 5 | Gyroscope / rotation vector, or at least an accelerometer |
| 6 | Front camera |
| 7 | Rear camera |

Missing hardware is reported on the challenge screen. Challenges are **never** skipped automatically, so a device without the required hardware cannot complete the flow.

---

## Permissions

| Permission | Used by | Why | When requested |
|---|---|---|---|
| `android.permission.CAMERA` | Challenges 6 and 7 | Live preview and on-device frame analysis | When a camera challenge is opened |
| `android.permission.ACTIVITY_RECOGNITION` | Challenge 4 | Required for `TYPE_STEP_DETECTOR` on Android 10+ | When the Step Challenge is opened |

Hardware features (`camera`, `camera.front`, `sensor.proximity`, `sensor.stepdetector`, `sensor.gyroscope`, `sensor.accelerometer`) are declared with `required="false"` so the app still installs everywhere.

Permission requests escalate (`PermissionGate` + `PermissionPolicy`). Each step is triggered when the challenge is opened, or when **Grant permission** is tapped on its card:

| Situation | What the user sees |
|---|---|
| Never asked before | The normal Android permission dialog |
| Denied once | An in-app dialog explaining why the permission is needed → **Continue** shows the Android dialog again |
| Denied permanently (Android stops asking) | An in-app dialog every time, explaining how to enable it → **Open settings** opens the app's settings page |

When the user returns from Settings with the permission granted, the challenge starts automatically. The app stores only a "was asked" flag per permission, which Android needs to tell "never asked" apart from "permanently denied". A denied permission never crashes the app, and the challenge stays incomplete. Reading the ringer mode, screen brightness and battery level needs no permission. The app never changes system settings.

---

## Privacy

- **Camera frames are processed locally** on the device (CameraX + MediaPipe on CPU).
- **Camera frames are not saved.** They exist only in memory, and every `ImageProxy` is closed right after analysis.
- **No personal information is uploaded.** The app has no network code. The only network access is the build-time model download.
- **No external backend** or cloud service is used.
- **Passwords are not stored.** The expected password is computed at the moment of verification and then discarded. The entered password lives only in memory and is cleared after each attempt.
- Authentication sessions are not persisted. `android:allowBackup="false"`.

---

## Security Limitations

Secret Vault is an **educational demonstration** of multi-factor, condition-based authentication flows. It must not be presented or used as a production-grade authentication system.

- **No identity verification.** The challenges prove that *someone* is physically handling *a* device, not *who* that person is. Anyone holding the phone can complete them.
- **The dynamic password is derived from observable information.** Battery percentage and the current time are visible in the status bar, so the "secret" is really the formula, and the formula is documented here.
- **The client is the only enforcer.** All logic runs on a device the user controls. A rooted device, a debugger, a modified APK or spoofed sensor and camera input (e.g. a virtual camera or sensor-injection tools) can bypass every check.
- **No server-side attestation**, rate limiting or lockout. Unlimited password attempts are allowed by design.
- **Sensor heuristics are probabilistic.** Thresholds trade false accepts against false rejects and differ across hardware.
- Nothing is actually protected behind the vault. The success screen only demonstrates the flow.

---

## Testing Instructions

### Automated unit tests

```bash
./gradlew :app:testDebugUnitTest
```

60 JVM tests cover sequential unlocking, prevention of skipping, state transitions, session reset, random targets, password generation (spec examples, battery 0/9/100, variable lengths, leading zeros, midnight, time or battery changing before the press, wrong-password handling), proximity and hold timers, step counting, rotation order and stability, finger-count confirmation and reset, finger counting for left/right/rotated hands, HSV classification and coverage, the 12-color palette naming versus strict sequence matching, the permission escalation policy, and color order and timer resets.

The following must be checked manually on a device: permission dialogs, missing hardware, camera start failures, backgrounding, configuration changes, and the real accuracy of sensors and cameras.

### Manual test plan (physical device)

| # | Success scenario | Failure / edge scenarios |
|---|---|---|
| General | Only Challenge 01 is tappable. Locked rows show "Challenge 0N · Locked" with no name or icon. | Tapping a locked or completed row does nothing. Rotating the device or briefly leaving the app keeps all progress. Swiping the app away from Recents and relaunching starts a fresh session. **Restart** (with confirmation) resets everything. |
| 1 Silent Mode | Open → switch to vibrate (volume keys or the sound settings shortcut) → "Challenge complete" → back to list, Challenge 2 unlocked. | Sound or silent mode doesn't complete. Cancel and reopen still works. |
| 2 Light Check | Open → drag brightness to maximum → percentage updates live → completes above 80%. | At ≤ 80% nothing happens. With adaptive brightness on, the notice is shown. |
| 3 Proximity | Cover the top of the screen for 3 s → ring fills → completes. | Lift your hand at 2 s → countdown resets. Pressing Home mid-hold resets the hold. |
| 4 Steps | Grant permission → walk → "N / 10" increases → completes at 10. | Steps walked before opening aren't counted. Cancel at 6 → row shows "6 / 10 steps" → reopen continues. |
| Permissions (4, 6, 7) | 1st open: Android dialog. | Deny → reopen: the "why" dialog → Continue → Android dialog. Deny again → every later open (or Grant tap) shows the "Open settings" dialog. Enable it in Settings → return → the challenge starts. No crash at any step. To retest from scratch, uninstall the app or clear its data. |
| 5 Rotation | Tilt right (≥ 30°) → tilt left (≤ −30°) → upright → completes. | Tilting left first does not advance. A quick flick (< 0.4 s) doesn't count. |
| 6 Fingers | Grant camera → front preview → show the requested number with one hand for 2 s → completes. | Two hands → "Only one hand, please". Wrong count, or changing the count mid-hold, resets the progress. Deny camera → no crash. Test both left and right hands. |
| 7 Colors | Rear camera → fill the square with each requested color for 2 s, in order → ✓ per color → completes. | Showing a later color first doesn't advance. Switching color mid-hold resets the bar. Every color is named under "Detected" and highlighted in the legend, but only the current target advances. Pale shades are named but don't verify. Mixed scenes show "Unclear". Try a sequence that contains Black, White or Gray as well as a colored target. |
| Password | All 7 done → instruction appears → enter battery% + HHmm (e.g. 85% at 20:34 → `852034`) → Unlock → **Access Granted** with session duration. | A wrong value → error, shake, haptic, field cleared, challenges kept. Typing a value at 20:33 and pressing at 20:34 is rejected. The Unlock button stays disabled with an empty field. |
| Success | Logout → back to a fresh login screen, with new random finger count and colors. | Relaunching after process death never auto-authenticates. |

---

## Screenshots

_Screenshots will be added after testing on a physical device._

| Login | Challenge | Camera challenge | Access Granted |
|---|---|---|---|
| _pending_ | _pending_ | _pending_ | _pending_ |
