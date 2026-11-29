package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "data_recovery_pro_preferences"
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val languageCode: String = "system",
    val includeThumbnails: Boolean = true,
    val includeHiddenCaches: Boolean = true,
    val skipTinyFiles: Boolean = true,
    val recoveryDestinationUri: String? = null,
    val recoveryDestinationLabel: String? = null,
    val linkedSafUris: Set<String> = emptySet(),
    val linkedWhatsAppSafUris: Set<String> = emptySet()
)

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.applicationContext.userPreferencesDataStore)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val INCLUDE_THUMBNAILS = booleanPreferencesKey("include_thumbnails")
        val INCLUDE_HIDDEN_CACHES = booleanPreferencesKey("include_hidden_caches")
        val SKIP_TINY_FILES = booleanPreferencesKey("skip_tiny_files")
        val RECOVERY_DESTINATION_URI = stringPreferencesKey("recovery_destination_uri")
        val RECOVERY_DESTINATION_LABEL = stringPreferencesKey("recovery_destination_label")
        val LINKED_SAF_URIS = stringSetPreferencesKey("linked_saf_uris")
        val LINKED_WHATSAPP_SAF_URIS = stringSetPreferencesKey("linked_whatsapp_saf_uris")
    }

    val preferencesFlow: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserPreferences(
                themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
                languageCode = prefs[Keys.LANGUAGE_CODE] ?: "system",
                includeThumbnails = prefs[Keys.INCLUDE_THUMBNAILS] ?: true,
                includeHiddenCaches = prefs[Keys.INCLUDE_HIDDEN_CACHES] ?: true,
                skipTinyFiles = prefs[Keys.SKIP_TINY_FILES] ?: true,
                recoveryDestinationUri = prefs[Keys.RECOVERY_DESTINATION_URI],
                recoveryDestinationLabel = prefs[Keys.RECOVERY_DESTINATION_LABEL],
                linkedSafUris = prefs[Keys.LINKED_SAF_URIS] ?: emptySet(),
                linkedWhatsAppSafUris = prefs[Keys.LINKED_WHATSAPP_SAF_URIS] ?: emptySet()
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.storageKey
        }
    }

    suspend fun setLanguageCode(code: String) {
        dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_CODE] = code
        }
    }

    suspend fun setIncludeThumbnails(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.INCLUDE_THUMBNAILS] = enabled
        }
    }

    suspend fun setIncludeHiddenCaches(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.INCLUDE_HIDDEN_CACHES] = enabled
        }
    }

    suspend fun setSkipTinyFiles(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SKIP_TINY_FILES] = enabled
        }
    }

    suspend fun setRecoveryDestination(uri: String?, label: String?) {
        dataStore.edit { prefs ->
            if (uri == null) {
                prefs.remove(Keys.RECOVERY_DESTINATION_URI)
                prefs.remove(Keys.RECOVERY_DESTINATION_LABEL)
            } else {
                prefs[Keys.RECOVERY_DESTINATION_URI] = uri
                if (label != null) {
                    prefs[Keys.RECOVERY_DESTINATION_LABEL] = label
                }
            }
        }
    }

    suspend fun addLinkedSafUri(uri: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.LINKED_SAF_URIS] ?: emptySet()
            prefs[Keys.LINKED_SAF_URIS] = current + uri
        }
    }

    suspend fun removeLinkedSafUri(uri: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.LINKED_SAF_URIS] ?: emptySet()
            prefs[Keys.LINKED_SAF_URIS] = current - uri
        }
    }

    suspend fun addLinkedWhatsAppSafUri(uri: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.LINKED_WHATSAPP_SAF_URIS] ?: emptySet()
            prefs[Keys.LINKED_WHATSAPP_SAF_URIS] = current + uri
        }
    }

    suspend fun removeLinkedWhatsAppSafUri(uri: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.LINKED_WHATSAPP_SAF_URIS] ?: emptySet()
            prefs[Keys.LINKED_WHATSAPP_SAF_URIS] = current - uri
        }
    }
}
