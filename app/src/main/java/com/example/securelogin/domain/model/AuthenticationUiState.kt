package com.example.securelogin.domain.model

enum class Screen { LOGIN, CHALLENGE, SUCCESS }

data class AuthenticationUiState(
    val challenges: List<SecurityChallenge>,
    val fingerTarget: Int,
    val colorSequence: List<PaletteColor>,
    /** Challenge whose screen is open, if any. */
    val activeChallenge: ChallengeType? = null,
    /** Live progress of the current (not yet completed) challenge; kept while paused so a reopen resumes. */
    val progress: ChallengeProgress? = null,
    /** True for a short moment after the active challenge was verified. */
    val justCompleted: Boolean = false,
    /** Hardware / permission / camera problem to show on the challenge screen. */
    val issue: String? = null,
    val password: String = "",
    val passwordError: String? = null,
    /** Increments on every failed attempt so the UI can replay its shake + haptic. */
    val failedAttempts: Int = 0,
    val authenticated: Boolean = false,
    val sessionDurationMs: Long = 0,
) {
    val completedCount: Int get() = challenges.count { it.status == ChallengeStatus.COMPLETED }
    val allCompleted: Boolean get() = completedCount == challenges.size
    val canUnlock: Boolean get() = allCompleted && password.isNotEmpty()

    val screen: Screen
        get() = when {
            authenticated -> Screen.SUCCESS
            activeChallenge != null -> Screen.CHALLENGE
            else -> Screen.LOGIN
        }

    fun instructionFor(type: ChallengeType): String = when (type) {
        ChallengeType.SILENT_MODE -> "Switch your device to vibration mode."
        ChallengeType.LIGHT_CHECK -> "Increase your device's screen brightness above 80%."
        ChallengeType.PROXIMITY_LOCK -> "Cover your device's proximity sensor for 3 seconds."
        ChallengeType.STEP_CHALLENGE -> "Walk 10 steps while holding your device."
        ChallengeType.ROTATION -> "Tilt your device right, then left, and return it to the center."
        ChallengeType.FINGER_RECOGNITION -> "Show $fingerTarget finger${if (fingerTarget == 1) "" else "s"} to the camera."
        ChallengeType.COLOR_SEQUENCE ->
            "Show the following colors to the camera in order: ${colorSequence.joinToString(" → ") { it.label }}."
    }
}
