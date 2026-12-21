package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.weldPrefsDataStore by preferencesDataStore(name = "weld_inspector_prefs")

class AppPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_INSPECTOR_NAME = stringPreferencesKey("default_inspector_name")
        val DEFAULT_VERIFICATION_SOURCE = stringPreferencesKey("default_verification_source")
    }

    val themeModeFlow: Flow<ThemeMode> = context.weldPrefsDataStore.data.map { prefs ->
        ThemeMode.fromCode(prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.code)
    }

    val defaultInspectorNameFlow: Flow<String> = context.weldPrefsDataStore.data.map { prefs ->
        prefs[Keys.DEFAULT_INSPECTOR_NAME].orEmpty()
    }

    val defaultVerificationSourceFlow: Flow<String> = context.weldPrefsDataStore.data.map { prefs ->
        prefs[Keys.DEFAULT_VERIFICATION_SOURCE] ?: "فحص ميداني معتمد"
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.weldPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.code
        }
    }

    suspend fun setDefaultInspectorName(name: String) {
        context.weldPrefsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_INSPECTOR_NAME] = name.trim()
        }
    }

    suspend fun setDefaultVerificationSource(source: String) {
        context.weldPrefsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_VERIFICATION_SOURCE] = source.trim()
        }
    }
}
