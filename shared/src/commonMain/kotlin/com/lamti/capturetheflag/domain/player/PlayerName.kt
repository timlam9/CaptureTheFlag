package com.lamti.capturetheflag.domain.player

import kotlin.random.Random

private const val MAX_LENGTH = 20

/** The name that the other players see. Of a full name only the first part, because they may be strangers. */
fun playerName(fullName: String?): String =
    fullName.orEmpty().trim().substringBefore(' ').take(MAX_LENGTH).ifEmpty { "Player${Random.nextInt(1000, 10000)}" }
