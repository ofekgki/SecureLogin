package com.example.securelogin

import com.example.securelogin.domain.challenge.PermissionPolicy.nextStep
import com.example.securelogin.domain.challenge.PermissionStep
import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionPolicyTest {

    @Test fun `first time shows the normal system dialog`() {
        assertEquals(PermissionStep.REQUEST, nextStep(askedBefore = false, shouldShowRationale = false))
    }

    @Test fun `after one denial explain why before asking again`() {
        assertEquals(PermissionStep.RATIONALE, nextStep(askedBefore = true, shouldShowRationale = true))
    }

    @Test fun `after permanent denial always point to settings`() {
        repeat(3) { assertEquals(PermissionStep.SETTINGS, nextStep(askedBefore = true, shouldShowRationale = false)) }
    }
}
