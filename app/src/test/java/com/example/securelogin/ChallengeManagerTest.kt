package com.example.securelogin

import com.example.securelogin.domain.challenge.ChallengeManager
import com.example.securelogin.domain.model.AuthenticationUiState
import com.example.securelogin.domain.model.ChallengeDifficulty
import com.example.securelogin.domain.model.ChallengeStatus.AVAILABLE
import com.example.securelogin.domain.model.ChallengeStatus.COMPLETED
import com.example.securelogin.domain.model.ChallengeStatus.IN_PROGRESS
import com.example.securelogin.domain.model.ChallengeStatus.LOCKED
import com.example.securelogin.domain.model.ChallengeType
import com.example.securelogin.domain.model.PaletteColor
import com.example.securelogin.domain.model.SecurityChallenge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChallengeManagerTest {

    private fun statuses(list: List<SecurityChallenge>) = list.map { it.status }

    /** Runs start + complete for the given challenge. */
    private fun pass(list: List<SecurityChallenge>, type: ChallengeType) =
        ChallengeManager.complete(ChallengeManager.start(list, type)!!, type)!!

    @Test fun `seven challenges ordered 3 easy, 2 medium, 2 hard`() {
        val d = ChallengeType.entries.map { it.difficulty }
        assertEquals(List(3) { ChallengeDifficulty.EASY } + List(2) { ChallengeDifficulty.MEDIUM } + List(2) { ChallengeDifficulty.HARD }, d)
    }

    @Test fun `only first challenge is available initially`() {
        assertEquals(listOf(AVAILABLE) + List(6) { LOCKED }, statuses(ChallengeManager.initial()))
    }

    @Test fun `locked challenge cannot be started (no skipping)`() {
        val list = ChallengeManager.initial()
        ChallengeType.entries.drop(1).forEach { assertNull(ChallengeManager.start(list, it)) }
    }

    @Test fun `challenge cannot be completed without being started`() {
        assertNull(ChallengeManager.complete(ChallengeManager.initial(), ChallengeType.SILENT_MODE))
    }

    @Test fun `locked challenge cannot be completed`() {
        assertNull(ChallengeManager.complete(ChallengeManager.initial(), ChallengeType.COLOR_SEQUENCE))
    }

    @Test fun `start moves available to in progress`() {
        val list = ChallengeManager.start(ChallengeManager.initial(), ChallengeType.SILENT_MODE)!!
        assertEquals(IN_PROGRESS, list[0].status)
    }

    @Test fun `completing unlocks exactly the next challenge`() {
        val list = pass(ChallengeManager.initial(), ChallengeType.SILENT_MODE)
        assertEquals(listOf(COMPLETED, AVAILABLE) + List(5) { LOCKED }, statuses(list))
    }

    @Test fun `completed challenge cannot be restarted or completed again`() {
        val list = pass(ChallengeManager.initial(), ChallengeType.SILENT_MODE)
        assertNull(ChallengeManager.start(list, ChallengeType.SILENT_MODE))
        assertNull(ChallengeManager.complete(list, ChallengeType.SILENT_MODE))
    }

    @Test fun `in progress challenge can be reopened after cancel`() {
        val list = ChallengeManager.start(ChallengeManager.initial(), ChallengeType.SILENT_MODE)!!
        assertNotNull(ChallengeManager.start(list, ChallengeType.SILENT_MODE))
    }

    @Test fun `full sequence completes all seven and earlier ones stay completed`() {
        var list = ChallengeManager.initial()
        ChallengeType.entries.forEachIndexed { i, type ->
            list = pass(list, type)
            assertTrue(list.take(i + 1).all { it.status == COMPLETED })
        }
        val state = AuthenticationUiState(list, 3, ChallengeManager.randomColorSequence())
        assertTrue(state.allCompleted)
        assertEquals(7, state.completedCount)
    }

    @Test fun `unlock requires all challenges and a password`() {
        var list = ChallengeManager.initial()
        ChallengeType.entries.dropLast(1).forEach { list = pass(list, it) }
        val partial = AuthenticationUiState(list, 3, emptyList(), password = "123")
        assertTrue(!partial.canUnlock)
        list = pass(list, ChallengeType.COLOR_SEQUENCE)
        assertTrue(!partial.copy(challenges = list, password = "").canUnlock)
        assertTrue(partial.copy(challenges = list).canUnlock)
    }

    @Test fun `new session discards all progress, password and auth`() {
        val s = ChallengeManager.newSession(Random(1))
        assertEquals(listOf(AVAILABLE) + List(6) { LOCKED }, statuses(s.challenges))
        assertEquals("", s.password)
        assertNull(s.passwordError)
        assertNull(s.activeChallenge)
        assertNull(s.progress)
        assertTrue(!s.authenticated)
        assertEquals(0, s.completedCount)
    }

    @Test fun `new sessions get new random camera targets`() {
        val sessions = List(50) { ChallengeManager.newSession(Random(it)) }
        assertTrue(sessions.map { it.fingerTarget to it.colorSequence }.toSet().size > 1)
    }

    @Test fun `random finger target is 1 to 5`() {
        val r = Random(42)
        val values = List(500) { ChallengeManager.randomFingerTarget(r) }
        assertTrue(values.all { it in 1..5 })
        assertEquals(setOf(1, 2, 3, 4, 5), values.toSet())
    }

    @Test fun `color sequence is three distinct colors drawn from the whole palette`() {
        val r = Random(7)
        val seen = mutableSetOf<PaletteColor>()
        repeat(500) {
            val seq = ChallengeManager.randomColorSequence(r)
            assertEquals(3, seq.size)
            assertEquals(3, seq.toSet().size)
            seen += seq
        }
        assertEquals(PaletteColor.entries.toSet(), seen)
    }
}
