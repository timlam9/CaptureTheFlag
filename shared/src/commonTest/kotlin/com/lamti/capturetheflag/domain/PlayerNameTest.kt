package com.lamti.capturetheflag.domain

import com.lamti.capturetheflag.domain.player.playerName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlayerNameTest {

    @Test
    fun otherPlayersSeeOnlyTheFirstName() = assertEquals("Gina", playerName(" Gina Papas "))

    @Test
    fun longNamesAreCut() = assertEquals(20, playerName("a".repeat(50)).length)

    @Test
    fun missingNamesAreReplaced() = listOf(null, "", "  ").forEach {
        assertTrue(Regex("Player\\d{4}").matches(playerName(it)))
    }
}
