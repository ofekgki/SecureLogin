package com.example.securelogin.domain.challenge

/** What happens when a missing permission is requested. */
enum class PermissionStep {
    /** Never asked: show the normal system dialog. */
    REQUEST,
    /** Denied once: explain why first, then show the system dialog again. */
    RATIONALE,
    /** Denied permanently: the system dialog won't appear any more, so point to Settings. */
    SETTINGS,
}

object PermissionPolicy {
    /**
     * [askedBefore]: we already showed the system dialog at least once (persisted by the app).
     * [shouldShowRationale]: Android's shouldShowRequestPermissionRationale. It is true after one denial
     * and false both before the first request and after a permanent denial, hence [askedBefore].
     */
    fun nextStep(askedBefore: Boolean, shouldShowRationale: Boolean): PermissionStep = when {
        !askedBefore -> PermissionStep.REQUEST
        shouldShowRationale -> PermissionStep.RATIONALE
        else -> PermissionStep.SETTINGS
    }
}
