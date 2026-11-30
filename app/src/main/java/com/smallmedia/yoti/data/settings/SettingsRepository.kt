package com.smallmedia.yoti.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class Settings(
    val mediaRootUri: String? = null,
    /** How long the warm Ready screen stays on with no card before the screen turns off. */
    val readyWindowSeconds: Int = 60,
    /** 0 means never. */
    val photoTimeoutSeconds: Int = 45,
)

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    val settings: Flow<Settings> = store.data.map { prefs ->
        Settings(
            mediaRootUri = prefs[MEDIA_ROOT],
            readyWindowSeconds = prefs[READY_WINDOW] ?: 60,
            photoTimeoutSeconds = prefs[PHOTO_TIMEOUT] ?: 45,
        )
    }

    suspend fun setMediaRoot(uri: String) = store.edit { it[MEDIA_ROOT] = uri }

    suspend fun setReadyWindowSeconds(seconds: Int) = store.edit { it[READY_WINDOW] = seconds.coerceIn(30, 300) }

    suspend fun setPhotoTimeoutSeconds(seconds: Int) = store.edit { it[PHOTO_TIMEOUT] = seconds.coerceAtLeast(0) }

    private companion object {
        val MEDIA_ROOT = stringPreferencesKey("media_root_uri")
        val READY_WINDOW = intPreferencesKey("ready_window_seconds")
        val PHOTO_TIMEOUT = intPreferencesKey("photo_timeout_seconds")
    }
}
