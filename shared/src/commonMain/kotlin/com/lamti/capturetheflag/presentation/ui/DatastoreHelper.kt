package com.lamti.capturetheflag.presentation.ui

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DatastoreHelper(private val dataStore: DataStore<Preferences>) {

    companion object {

        val HAS_PREFERENCES = booleanPreferencesKey("has_preferences")
        val IS_LOADING = booleanPreferencesKey("is_loading")
        val INITIAL_SCREEN = stringPreferencesKey("initial_screen")
        val HAS_GAME_FOUND = booleanPreferencesKey("has_game_found")
    }

    val hasPreferences: Flow<Boolean> = dataStore.data
        .map { preferences ->
            preferences[HAS_PREFERENCES] ?: false
        }

    suspend fun saveHasPreferences(value: Boolean) {
        dataStore.edit { preferences ->
            preferences[HAS_PREFERENCES] = value
        }
    }

    val isLoading: Flow<Boolean> = dataStore.data
        .map { preferences ->
            preferences[IS_LOADING] ?: false
        }

    suspend fun saveIsLoading(value: Boolean) {
        dataStore.edit { preferences ->
            preferences[IS_LOADING] = value
        }
    }

    val initialScreen: Flow<String> = dataStore.data
        .map { preferences ->
            preferences[INITIAL_SCREEN] ?: "onboarding_screen"
        }

    suspend fun saveInitialScreen(value: String) {
        dataStore.edit { preferences ->
            preferences[INITIAL_SCREEN] = value
        }
    }

    val hasGameFound: Flow<Boolean> = dataStore.data
        .map { preferences ->
            preferences[HAS_GAME_FOUND] ?: false
        }

    suspend fun saveHasGameFound(value: Boolean) {
        dataStore.edit { preferences ->
            preferences[HAS_GAME_FOUND] = value
        }
    }

}
