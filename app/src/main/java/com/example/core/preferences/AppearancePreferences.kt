package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class AppearanceMode(val storageValue: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system");

    companion object {
        fun fromStorageValue(raw: String?): AppearanceMode {
            return values().firstOrNull {
                it.storageValue.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: SYSTEM
        }
    }
}

enum class AppTheme(val storageValue: String) {
    BLUE("blue"),
    PINK("pink");

    companion object {
        fun fromStorageValue(raw: String?): AppTheme {
            return values().firstOrNull {
                it.storageValue.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: BLUE
        }
    }
}

fun resolveIsDarkTheme(mode: AppearanceMode, isSystemDark: Boolean): Boolean {
    return when (mode) {
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
        AppearanceMode.SYSTEM -> isSystemDark
    }
}

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "veto_appearance_preferences"
)

class AppearancePreferencesStore internal constructor(
    private val dataStore: DataStore<Preferences>
) {

    constructor(context: Context) : this(context.appearanceDataStore)

    private val appearanceModeKey = stringPreferencesKey("appearance_mode")
    private val appThemeKey = stringPreferencesKey("app_theme")

    val appearanceModeFlow: Flow<AppearanceMode> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppearanceMode.fromStorageValue(prefs[appearanceModeKey])
        }

    val appThemeFlow: Flow<AppTheme> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppTheme.fromStorageValue(prefs[appThemeKey])
        }

    suspend fun setAppearanceMode(mode: AppearanceMode) {
        dataStore.edit { prefs ->
            prefs[appearanceModeKey] = mode.storageValue
        }
    }

    suspend fun setAppTheme(theme: AppTheme) {
        dataStore.edit { prefs ->
            prefs[appThemeKey] = theme.storageValue
        }
    }
}
