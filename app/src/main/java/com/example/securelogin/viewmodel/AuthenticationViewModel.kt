package com.example.securelogin.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.securelogin.data.authentication.DynamicPasswordValidator
import com.example.securelogin.data.camera.HandFrame
import com.example.securelogin.data.device.DeviceStateMonitor
import com.example.securelogin.data.sensors.SensorController
import com.example.securelogin.domain.challenge.ChallengeManager
import com.example.securelogin.domain.challenge.ColorSequenceVerifier
import com.example.securelogin.domain.challenge.FingerVerifier
import com.example.securelogin.domain.challenge.ProximityVerifier
import com.example.securelogin.domain.challenge.RotationSequenceDetector
import com.example.securelogin.domain.challenge.StepGoal
import com.example.securelogin.domain.model.AuthenticationUiState
import com.example.securelogin.domain.model.ChallengeProgress
import com.example.securelogin.domain.model.ChallengeType
import com.example.securelogin.domain.model.RingerState
import com.example.securelogin.domain.model.RotationStage
import com.example.securelogin.domain.model.ColorReading
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * Owns the authentication session. Survives configuration changes (ViewModel) but not process
 * death, so a killed app always starts a fresh session. All methods are called on the main thread.
 */
class AuthenticationViewModel(app: Application) : AndroidViewModel(app) {

    private val sensors = SensorController(app)
    private val device = DeviceStateMonitor(app)
    private fun now() = SystemClock.elapsedRealtime()

    // Per-session verifier state (recreated by newSession()).
    private lateinit var proximity: ProximityVerifier
    private lateinit var steps: StepGoal
    private lateinit var rotation: RotationSequenceDetector
    private lateinit var fingers: FingerVerifier
    private lateinit var colors: ColorSequenceVerifier
    private var sessionStart = 0L

    private val _state = MutableStateFlow(newSession())
    val state: StateFlow<AuthenticationUiState> = _state.asStateFlow()

    /** Sensor collection for the active challenge; only runs while its screen is resumed. */
    private var monitorJob: Job? = null
    /** Camera frames are only accepted while the camera challenge screen is resumed. */
    private var cameraActive = false

    private fun newSession(): AuthenticationUiState {
        sessionStart = now()
        val session = ChallengeManager.newSession()
        proximity = ProximityVerifier()
        steps = StepGoal()
        rotation = RotationSequenceDetector()
        fingers = FingerVerifier(session.fingerTarget)
        colors = ColorSequenceVerifier(session.colorSequence)
        return session
    }

    // ------------------------------------------------------------ navigation

    fun openChallenge(type: ChallengeType) {
        val s = _state.value
        if (s.activeChallenge != null) return
        val list = ChallengeManager.start(s.challenges, type) ?: return
        _state.update {
            it.copy(challenges = list, activeChallenge = type, issue = null, justCompleted = false,
                progress = it.progress ?: initialProgress(type))
        }
    }

    /** Cancel: the challenge stays IN_PROGRESS with its progress so it can be resumed. */
    fun closeChallenge() {
        if (_state.value.justCompleted) return
        pauseChallenge()
        _state.update { it.copy(activeChallenge = null, issue = null) }
    }

    /** Called when the challenge screen is resumed (and any needed permission is granted). */
    fun resumeChallenge() {
        val s = _state.value
        val type = s.activeChallenge ?: return
        if (s.justCompleted || !hasPermission(type)) return
        if (type.usesCamera) {
            cameraActive = true
            return
        }
        monitorJob?.cancel()
        monitorJob = viewModelScope.launch { monitor(type) }
    }

    /** Challenge screen paused/disposed. Ignored if another challenge is active by now (exit animation). */
    fun onChallengeScreenPaused(type: ChallengeType) {
        if (_state.value.activeChallenge == type) pauseChallenge()
    }

    /** Stop sensors and camera analysis and break any running hold. */
    private fun pauseChallenge() {
        monitorJob?.cancel()
        monitorJob = null
        cameraActive = false
        proximity.reset()
        rotation.resetHold()
        fingers.reset()
        colors.resetHold()
        _state.update { s ->
            s.copy(progress = when (val p = s.progress) {
                is ChallengeProgress.Proximity -> p.copy(covered = false, fraction = 0f)
                is ChallengeProgress.Fingers -> p.copy(handCount = 0, detected = null, fraction = 0f)
                is ChallengeProgress.Colors -> p.copy(detected = null, fraction = 0f)
                else -> p
            })
        }
    }

    // ------------------------------------------------------------ sensor challenges

    private suspend fun monitor(type: ChallengeType) {
        when (type) {
            ChallengeType.SILENT_MODE -> device.ringerMode().collect { mode ->
                setProgress(ChallengeProgress.Ringer(mode))
                if (mode == RingerState.VIBRATE) complete(type)
            }

            ChallengeType.LIGHT_CHECK -> device.brightness().collect { reading ->
                setProgress(ChallengeProgress.Brightness(reading.percent, reading.automatic))
                if (reading.percent > 80) complete(type)
            }

            ChallengeType.PROXIMITY_LOCK -> {
                val flow = sensors.proximity() ?: return reportIssue(MISSING_PROXIMITY)
                var covered = false
                coroutineScope {
                    launch { flow.collect { covered = it } }
                    // The sensor only reports changes, so a ticker drives the 3 s countdown.
                    while (isActive) {
                        val fraction = proximity.update(covered, now())
                        setProgress(ChallengeProgress.Proximity(covered, fraction))
                        if (fraction >= 1f) complete(type)
                        delay(50)
                    }
                }
            }

            ChallengeType.STEP_CHALLENGE -> {
                val flow = sensors.steps() ?: return reportIssue(MISSING_STEP)
                flow.collect {
                    steps.onStep()
                    setProgress(ChallengeProgress.Steps(steps.count, steps.target))
                    if (steps.reached) complete(type)
                }
            }

            ChallengeType.ROTATION -> {
                val flow = sensors.tilt() ?: return reportIssue(MISSING_ROTATION)
                flow.collect { tilt ->
                    val stage = rotation.update(tilt, now())
                    setProgress(ChallengeProgress.Rotation(stage, tilt))
                    if (stage == RotationStage.DONE) complete(type)
                }
            }

            ChallengeType.FINGER_RECOGNITION, ChallengeType.COLOR_SEQUENCE -> Unit // camera-driven
        }
    }

    // ------------------------------------------------------------ camera challenges

    fun onHandFrame(frame: HandFrame) {
        if (!cameraActive || _state.value.activeChallenge != ChallengeType.FINGER_RECOGNITION) return
        val fraction = fingers.update(frame.handCount, frame.fingers, now())
        setProgress(ChallengeProgress.Fingers(frame.handCount, frame.fingers, fraction))
        if (fraction >= 1f) complete(ChallengeType.FINGER_RECOGNITION)
    }

    fun onColorFrame(reading: ColorReading) {
        if (!cameraActive || _state.value.activeChallenge != ChallengeType.COLOR_SEQUENCE) return
        val fraction = colors.update(reading.match, now())
        setProgress(ChallengeProgress.Colors(colors.verified, reading.detected, fraction))
        if (colors.done) complete(ChallengeType.COLOR_SEQUENCE)
    }

    fun onCameraError(message: String) = reportIssue(message)

    // ------------------------------------------------------------ password

    fun onPasswordChange(value: String) {
        val digits = value.filter(Char::isDigit).take(MAX_PASSWORD_LENGTH)
        _state.update { it.copy(password = digits, passwordError = null) }
    }

    fun unlock() {
        val s = _state.value
        if (!s.canUnlock) return
        // Expected password is derived here, at the moment of the press, and never kept.
        val battery = device.batteryPercent()
        if (battery == null) {
            _state.update { it.copy(passwordError = "Unable to read the battery level. Please try again.") }
            return
        }
        if (DynamicPasswordValidator.isValid(s.password, battery, LocalTime.now())) {
            _state.update { it.copy(authenticated = true, password = "", passwordError = null, sessionDurationMs = now() - sessionStart) }
        } else {
            _state.update {
                it.copy(password = "", passwordError = "Incorrect password. Check the current conditions and try again.",
                    failedAttempts = it.failedAttempts + 1)
            }
        }
    }

    /** Logout and "Restart session" both discard everything, including random targets. */
    fun restartSession() {
        pauseChallenge()
        _state.value = newSession()
    }

    // ------------------------------------------------------------ helpers

    private fun complete(type: ChallengeType) {
        val list = ChallengeManager.complete(_state.value.challenges, type) ?: return
        cameraActive = false
        _state.update { it.copy(challenges = list, justCompleted = true, progress = null, issue = null) }
        monitorJob?.cancel()
        monitorJob = null
        // Short success beat on the challenge screen, then back to the list.
        viewModelScope.launch {
            delay(900)
            _state.update { if (it.activeChallenge == type) it.copy(activeChallenge = null, justCompleted = false) else it }
        }
    }

    private fun setProgress(p: ChallengeProgress) {
        if (_state.value.justCompleted) return
        _state.update { it.copy(progress = p) }
    }

    private fun reportIssue(message: String) = _state.update { it.copy(issue = message) }

    private fun initialProgress(type: ChallengeType): ChallengeProgress? = when (type) {
        ChallengeType.PROXIMITY_LOCK -> ChallengeProgress.Proximity(false, 0f)
        ChallengeType.STEP_CHALLENGE -> ChallengeProgress.Steps(steps.count, steps.target)
        ChallengeType.ROTATION -> ChallengeProgress.Rotation(rotation.stage, 0f)
        ChallengeType.FINGER_RECOGNITION -> ChallengeProgress.Fingers(0, null, 0f)
        ChallengeType.COLOR_SEQUENCE -> ChallengeProgress.Colors(colors.verified, null, 0f)
        else -> null // ringer / brightness are read immediately on resume
    }

    private fun hasPermission(type: ChallengeType): Boolean {
        val permission = requiredPermission(type) ?: return true
        return ContextCompat.checkSelfPermission(getApplication(), permission) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        const val MAX_PASSWORD_LENGTH = 12

        fun requiredPermission(type: ChallengeType): String? = when {
            type.usesCamera -> Manifest.permission.CAMERA
            type == ChallengeType.STEP_CHALLENGE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                Manifest.permission.ACTIVITY_RECOGNITION
            else -> null
        }

        private const val MISSING_PROXIMITY =
            "This device has no proximity sensor, so this challenge cannot be completed here."
        private const val MISSING_STEP =
            "This device has no step detector, so this challenge cannot be completed here."
        private const val MISSING_ROTATION =
            "This device has no motion sensors for tilt detection, so this challenge cannot be completed here."
    }
}
