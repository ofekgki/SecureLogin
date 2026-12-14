package com.example.securelogin.domain.challenge

import com.example.securelogin.domain.model.PaletteColor
import com.example.securelogin.domain.model.AuthenticationUiState
import com.example.securelogin.domain.model.ChallengeStatus.AVAILABLE
import com.example.securelogin.domain.model.ChallengeStatus.COMPLETED
import com.example.securelogin.domain.model.ChallengeStatus.IN_PROGRESS
import com.example.securelogin.domain.model.ChallengeStatus.LOCKED
import com.example.securelogin.domain.model.ChallengeType
import com.example.securelogin.domain.model.SecurityChallenge
import kotlin.random.Random

/**
 * Pure sequential-unlock rules. Every function returns a new list, or null when the
 * transition is not allowed (locked, skipped, already completed...).
 */
object ChallengeManager {

    fun initial(): List<SecurityChallenge> =
        ChallengeType.entries.map { SecurityChallenge(it, if (it.ordinal == 0) AVAILABLE else LOCKED) }

    /** Opening a challenge: only the current AVAILABLE one, or reopening the IN_PROGRESS one. */
    fun start(list: List<SecurityChallenge>, type: ChallengeType): List<SecurityChallenge>? {
        val target = list.firstOrNull { it.type == type } ?: return null
        if (target.status != AVAILABLE && target.status != IN_PROGRESS) return null
        return list.map { if (it.type == type) it.copy(status = IN_PROGRESS) else it }
    }

    /** Marks the IN_PROGRESS challenge completed and unlocks the next one. Only verifiers call this. */
    fun complete(list: List<SecurityChallenge>, type: ChallengeType): List<SecurityChallenge>? {
        val index = list.indexOfFirst { it.type == type }
        if (index < 0 || list[index].status != IN_PROGRESS) return null
        return list.mapIndexed { i, c ->
            when {
                i == index -> c.copy(status = COMPLETED)
                i == index + 1 && c.status == LOCKED -> c.copy(status = AVAILABLE)
                else -> c
            }
        }
    }

    /** A brand-new session: first challenge available, fresh random camera targets, nothing entered. */
    fun newSession(random: Random = Random.Default) = AuthenticationUiState(
        challenges = initial(),
        fingerTarget = randomFingerTarget(random),
        colorSequence = randomColorSequence(random),
    )

    fun randomFingerTarget(random: Random = Random.Default): Int = random.nextInt(1, 6)

    fun randomColorSequence(random: Random = Random.Default): List<PaletteColor> =
        PaletteColor.entries.shuffled(random).take(3) // any 3 distinct of the 12
}
