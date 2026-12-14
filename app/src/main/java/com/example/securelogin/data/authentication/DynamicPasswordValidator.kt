package com.example.securelogin.data.authentication

import java.security.MessageDigest
import java.time.LocalTime

/**
 * Password = battery percentage (no padding) concatenated with local time as HHmm.
 * e.g. 7% at 09:05 → "70905". The expected value is computed only at verification time
 * and never stored, logged or returned to the UI.
 */
object DynamicPasswordValidator {

    internal fun expected(batteryPercent: Int, time: LocalTime): String {
        require(batteryPercent in 0..100) { "Battery percentage out of range" }
        // Built from digits directly so device locale can't produce non-ASCII numerals.
        return batteryPercent.toString() + pad2(time.hour) + pad2(time.minute)
    }

    fun isValid(input: String, batteryPercent: Int, time: LocalTime): Boolean {
        // Constant-time compare: response time doesn't leak how many leading digits matched.
        return MessageDigest.isEqual(input.toByteArray(), expected(batteryPercent, time).toByteArray())
    }

    private fun pad2(n: Int) = if (n < 10) "0$n" else n.toString()
}
