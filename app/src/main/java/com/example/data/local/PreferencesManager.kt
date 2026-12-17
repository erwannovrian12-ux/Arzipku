package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode(val label: String) {
    SYSTEM("Ikut Sistem"),
    LIGHT("Terang"),
    DARK("Gelap")
}

enum class AppAccentColor(val label: String, val previewHex: Long) {
    TOSCA("Hijau Toska", 0xFF2DD4A8),
    OCEAN_BLUE("Biru Samudra", 0xFF38BDF8),
    ROYAL_INDIGO("Nila Elegan", 0xFF818CF8),
    WARM_AMBER("Emas Hangat", 0xFFFBBF24),
    ROSE_CORAL("Koral Mawar", 0xFFFB7185),
    DYNAMIC("Dinamis", 0xFF2DD4A8)
}

enum class AppVisualStyle(val label: String, val description: String) {
    MATERIAL("Material 3", "Bersih & modern"),
    NEO_BRUTALISM("Neo Brutalism", "Tegas & berbayang solid"),
    CLAYMORPHISM("Claymorphism", "Empuk 3D & lembut")
}

data class UserPreferences(
    val hasCompletedOnboarding: Boolean = false,
    val isSignedIn: Boolean = false,
    val userEmail: String? = null,
    val userName: String? = null,
    val userPhotoUrl: String? = null,
    val driveVaultFolderId: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColor: AppAccentColor = AppAccentColor.TOSCA,
    val visualStyle: AppVisualStyle = AppVisualStyle.MATERIAL,
    val appLockEnabled: Boolean = false,
    val preferBiometric: Boolean = true,
    val hasPinConfigured: Boolean = false,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val blockScreenshots: Boolean = true,
    val lastSyncMillis: Long = 0L,
    val localMetadataUpdatedAtMillis: Long = 0L
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "arzipku_prefs")

@Singleton
class PreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val IS_SIGNED_IN = booleanPreferencesKey("is_signed_in")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_PHOTO_URL = stringPreferencesKey("user_photo_url")
        val DRIVE_FOLDER_ID = stringPreferencesKey("drive_folder_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val VISUAL_STYLE = stringPreferencesKey("visual_style")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val PREFER_BIOMETRIC = booleanPreferencesKey("prefer_biometric")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
        val LOCAL_METADATA_UPDATED_AT_MILLIS = longPreferencesKey("local_metadata_updated_at_millis")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM)
        val accentStr = prefs[Keys.ACCENT_COLOR] ?: AppAccentColor.TOSCA.name
        val accent = runCatching { AppAccentColor.valueOf(accentStr) }.getOrDefault(AppAccentColor.TOSCA)
        val visualStyleStr = prefs[Keys.VISUAL_STYLE] ?: AppVisualStyle.MATERIAL.name
        val visualStyle = runCatching { AppVisualStyle.valueOf(visualStyleStr) }.getOrDefault(AppVisualStyle.MATERIAL)
        val pinHash = prefs[Keys.PIN_HASH]
        val pinSalt = prefs[Keys.PIN_SALT]

        UserPreferences(
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
            isSignedIn = prefs[Keys.IS_SIGNED_IN] ?: false,
            userEmail = prefs[Keys.USER_EMAIL],
            userName = prefs[Keys.USER_NAME],
            userPhotoUrl = prefs[Keys.USER_PHOTO_URL],
            driveVaultFolderId = prefs[Keys.DRIVE_FOLDER_ID],
            themeMode = theme,
            accentColor = accent,
            visualStyle = visualStyle,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            preferBiometric = prefs[Keys.PREFER_BIOMETRIC] ?: true,
            hasPinConfigured = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank(),
            pinHash = pinHash,
            pinSalt = pinSalt,
            blockScreenshots = prefs[Keys.BLOCK_SCREENSHOTS] ?: true,
            lastSyncMillis = prefs[Keys.LAST_SYNC_MILLIS] ?: 0L,
            localMetadataUpdatedAtMillis = prefs[Keys.LOCAL_METADATA_UPDATED_AT_MILLIS] ?: 0L
        )
    }

    suspend fun saveSignedInUser(email: String, name: String?, photoUrl: String?) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DONE] = true
            prefs[Keys.IS_SIGNED_IN] = true
            prefs[Keys.USER_EMAIL] = email
            if (name != null) prefs[Keys.USER_NAME] = name else prefs.remove(Keys.USER_NAME)
            if (photoUrl != null) prefs[Keys.USER_PHOTO_URL] = photoUrl else prefs.remove(Keys.USER_PHOTO_URL)
        }
    }

    suspend fun setDriveFolderId(folderId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DRIVE_FOLDER_ID] = folderId
        }
    }

    suspend fun updateLastSyncMillis(timestamp: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_MILLIS] = timestamp
        }
    }

    suspend fun markLocalMetadataUpdated(timestamp: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LOCAL_METADATA_UPDATED_AT_MILLIS] = timestamp
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setAccentColor(color: AppAccentColor) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACCENT_COLOR] = color.name
        }
    }

    suspend fun setVisualStyle(style: AppVisualStyle) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VISUAL_STYLE] = style.name
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setPreferBiometric(prefer: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PREFER_BIOMETRIC] = prefer
        }
    }

    suspend fun savePinCredentials(hash: String, salt: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PIN_HASH] = hash
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.APP_LOCK_ENABLED] = true
        }
    }

    suspend fun clearPinCredentials() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_SALT)
        }
    }

    suspend fun setBlockScreenshots(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BLOCK_SCREENSHOTS] = enabled
        }
    }

    suspend fun signOut() {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_SIGNED_IN] = false
            prefs.remove(Keys.USER_EMAIL)
            prefs.remove(Keys.USER_NAME)
            prefs.remove(Keys.USER_PHOTO_URL)
            prefs.remove(Keys.DRIVE_FOLDER_ID)
            prefs.remove(Keys.LAST_SYNC_MILLIS)
            prefs.remove(Keys.LOCAL_METADATA_UPDATED_AT_MILLIS)
        }
    }
}
