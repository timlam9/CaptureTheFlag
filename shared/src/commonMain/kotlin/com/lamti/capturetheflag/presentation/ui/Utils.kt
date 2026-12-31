package com.lamti.capturetheflag.presentation.ui

import androidx.compose.runtime.saveable.Saver
import androidx.navigation.NavHostController

fun getRandomString(length: Int): String {
    val allowedChars = ('A'..'Z') + ('a'..'z') + ('0'..'9')
    return (1..length).map { allowedChars.random() }.joinToString("")
}

const val DEFAULT_GAME_RADIUS = 500f
const val DEFAULT_FLAG_RADIUS = 30f
const val DEFAULT_BATTLE_RANGE = 20f
const val DEFAULT_ZOOM_LEVEL = 16f

fun NavHostController.popNavigate(to: String) {
    navigate(to) {
        popUpTo(0) {
            inclusive = true
        }
    }
}

/** Saves an enum by its name, which every platform can store. */
inline fun <reified T : Enum<T>> enumSaver(): Saver<T, String> = Saver(save = { it.name }, restore = { enumValueOf<T>(it) })
