package com.example.securelogin

import com.example.securelogin.data.authentication.DynamicPasswordValidator.expected
import com.example.securelogin.data.authentication.DynamicPasswordValidator.isValid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class DynamicPasswordValidatorTest {

    private fun t(h: Int, m: Int) = LocalTime.of(h, m)

    @Test fun `spec examples`() {
        assertEquals("852034", expected(85, t(20, 34)))
        assertEquals("70905", expected(7, t(9, 5)))
        assertEquals("1001422", expected(100, t(14, 22)))
        assertEquals("530008", expected(53, t(0, 8)))
        assertEquals("92359", expected(9, t(23, 59)))
    }

    @Test fun `concatenation not addition`() {
        assertEquals("852034", expected(85, t(20, 34)))
        assertTrue(expected(85, t(20, 34)) != (85 + 2034).toString())
    }

    @Test fun `battery edge values 0, 9, 100 and variable lengths`() {
        assertEquals("01200", expected(0, t(12, 0)))
        assertEquals("91200", expected(9, t(12, 0)))
        assertEquals("1001200", expected(100, t(12, 0)))
        assertEquals(listOf(5, 6, 7), listOf(9, 42, 100).map { expected(it, t(12, 0)).length })
    }

    @Test fun `time keeps leading zeros`() {
        assertEquals("500105", expected(50, t(1, 5)))
        assertEquals("500900", expected(50, t(9, 0)))
    }

    @Test fun `midnight`() {
        assertEquals("770000", expected(77, t(0, 0)))
        assertEquals("772359", expected(77, t(23, 59)))
    }

    @Test fun `correct password accepted, wrong rejected`() {
        assertTrue(isValid("852034", 85, t(20, 34)))
        assertFalse(isValid("852035", 85, t(20, 34)))
        assertFalse(isValid("85 2034", 85, t(20, 34)))
        assertFalse(isValid("85:20:34", 85, t(20, 34)))
        assertFalse(isValid("2119", 85, t(20, 34))) // 85 + 2034
        assertFalse(isValid("", 85, t(20, 34)))
    }

    @Test fun `no leading zero added to battery`() {
        assertFalse(isValid("070905", 7, t(9, 5)))
        assertTrue(isValid("70905", 7, t(9, 5)))
    }

    @Test fun `password typed before the minute changes is rejected after it`() {
        // User computes the password at 20:33 but presses Unlock at 20:34.
        val typed = expected(85, t(20, 33))
        assertFalse(isValid(typed, 85, t(20, 34)))
    }

    @Test fun `password typed before midnight is rejected after it`() {
        val typed = expected(60, t(23, 59))
        assertFalse(isValid(typed, 60, t(0, 0)))
    }

    @Test fun `battery change between typing and pressing is rejected`() {
        assertFalse(isValid(expected(50, t(10, 0)), 49, t(10, 0)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `out of range battery is rejected`() {
        expected(101, t(10, 0))
    }
}
