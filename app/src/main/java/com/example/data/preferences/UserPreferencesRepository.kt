package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.NoteType
import com.example.ui.theme.AppAccentColor
import com.example.ui.theme.AppFontSizeScale
import com.example.ui.theme.AppFontStyle
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.CardAppearance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "notenode_prefs")

enum class NotesLayoutMode(val label: String) {
    GRID("Masonry Grid"),
    LIST("List View")
}

enum class NotesSortOrder(val label: String) {
    MODIFIED_DESC("Recently Modified"),
    CREATED_DESC("Recently Created"),
    TITLE_ASC("Title A–Z")
}

enum class FabTapAction(val label: String) {
    OPEN_MENU("Quick Capture Menu"),
    BLANK_NOTE("Instant Blank Note")
}

enum class AutoLockTimeout(val label: String, val millis: Long) {
    IMMEDIATE("Immediately", 0L),
    ONE_MIN("1 minute", 60_000L),
    FIVE_MIN("5 minutes", 300_000L),
    FIFTEEN_MIN("15 minutes", 900_000L),
    NEVER("Manual only", Long.MAX_VALUE)
}

enum class TrashRetentionDays(val label: String, val days: Int) {
    SEVEN("7 days", 7),
    FIFTEEN("15 days", 15),
    THIRTY("30 days", 30),
    NEVER("Never auto-delete", -1)
}

data class UserPreferences(
    val hasCompletedOnboarding: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.AMOLED_BLACK,
    val accentColor: AppAccentColor = AppAccentColor.NOTHING_RED,
    val cardAppearance: CardAppearance = CardAppearance.BORDERED,
    val layoutMode: NotesLayoutMode = NotesLayoutMode.GRID,
    val fontSizeScale: AppFontSizeScale = AppFontSizeScale.MEDIUM,
    val fontStyle: AppFontStyle = AppFontStyle.DEFAULT,
    val compactSpacing: Boolean = false,

    val defaultNoteType: NoteType = NoteType.TEXT,
    val defaultFolderId: Long? = null,
    val defaultSortOrder: NotesSortOrder = NotesSortOrder.MODIFIED_DESC,
    val autoSaveEnabled: Boolean = true,
    val moveCheckedToBottom: Boolean = false,
    val showTimestamps: Boolean = true,
    val previewMaxLines: Int = 5,
    val defaultMarkdownMode: Boolean = false,
    val fabTapAction: FabTapAction = FabTapAction.OPEN_MENU,

    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.ONE_MIN,
    val screenshotProtection: Boolean = true,
    val hideLockedPreviews: Boolean = true,
    val encryptedBackupsByDefault: Boolean = true,

    val reminderNotificationsEnabled: Boolean = true,
    val reminderSoundEnabled: Boolean = true,
    val reminderVibrationEnabled: Boolean = true,
    val defaultSnoozeMinutes: Int = 15,

    val trashRetention: TrashRetentionDays = TrashRetentionDays.THIRTY,
    val autoLocalBackupEnabled: Boolean = false,
    val lastBackupTimestamp: Long = 0L
) {
    val hasPinConfigured: Boolean
        get() = pinHash.isNotBlank() && pinSalt.isNotBlank()
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDED = booleanPreferencesKey("has_completed_onboarding")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val CARD_APPEARANCE = stringPreferencesKey("card_appearance")
        val LAYOUT_MODE = stringPreferencesKey("layout_mode")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val COMPACT_SPACING = booleanPreferencesKey("compact_spacing")

        val DEFAULT_NOTE_TYPE = stringPreferencesKey("default_note_type")
        val DEFAULT_FOLDER_ID = longPreferencesKey("default_folder_id")
        val DEFAULT_SORT = stringPreferencesKey("default_sort")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val MOVE_CHECKED_BOTTOM = booleanPreferencesKey("move_checked_bottom")
        val SHOW_TIMESTAMPS = booleanPreferencesKey("show_timestamps")
        val PREVIEW_LINES = intPreferencesKey("preview_lines")
        val DEFAULT_MARKDOWN = booleanPreferencesKey("default_markdown")
        val FAB_TAP_ACTION = stringPreferencesKey("fab_tap_action")

        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val AUTO_LOCK_TIMEOUT = stringPreferencesKey("auto_lock_timeout")
        val SCREENSHOT_PROTECTION = booleanPreferencesKey("screenshot_protection")
        val HIDE_LOCKED_PREVIEWS = booleanPreferencesKey("hide_locked_previews")
        val ENCRYPTED_BACKUP_DEFAULT = booleanPreferencesKey("encrypted_backup_default")

        val REMINDER_NOTIF = booleanPreferencesKey("reminder_notif")
        val REMINDER_SOUND = booleanPreferencesKey("reminder_sound")
        val REMINDER_VIBRATE = booleanPreferencesKey("reminder_vibrate")
        val DEFAULT_SNOOZE_MIN = intPreferencesKey("default_snooze_min")

        val TRASH_RETENTION = stringPreferencesKey("trash_retention")
        val AUTO_LOCAL_BACKUP = booleanPreferencesKey("auto_local_backup")
        val LAST_BACKUP_TS = longPreferencesKey("last_backup_ts")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            hasCompletedOnboarding = prefs[Keys.ONBOARDED] ?: false,
            themeMode = enumOrDefault(prefs[Keys.THEME_MODE], AppThemeMode.AMOLED_BLACK),
            accentColor = enumOrDefault(prefs[Keys.ACCENT_COLOR], AppAccentColor.NOTHING_RED),
            cardAppearance = enumOrDefault(prefs[Keys.CARD_APPEARANCE], CardAppearance.BORDERED),
            layoutMode = enumOrDefault(prefs[Keys.LAYOUT_MODE], NotesLayoutMode.GRID),
            fontSizeScale = enumOrDefault(prefs[Keys.FONT_SIZE], AppFontSizeScale.MEDIUM),
            fontStyle = enumOrDefault(prefs[Keys.FONT_STYLE], AppFontStyle.DEFAULT),
            compactSpacing = prefs[Keys.COMPACT_SPACING] ?: false,
            defaultNoteType = enumOrDefault(prefs[Keys.DEFAULT_NOTE_TYPE], NoteType.TEXT),
            defaultFolderId = prefs[Keys.DEFAULT_FOLDER_ID]?.takeIf { it > 0L },
            defaultSortOrder = enumOrDefault(prefs[Keys.DEFAULT_SORT], NotesSortOrder.MODIFIED_DESC),
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            moveCheckedToBottom = prefs[Keys.MOVE_CHECKED_BOTTOM] ?: false,
            showTimestamps = prefs[Keys.SHOW_TIMESTAMPS] ?: true,
            previewMaxLines = prefs[Keys.PREVIEW_LINES] ?: 5,
            defaultMarkdownMode = prefs[Keys.DEFAULT_MARKDOWN] ?: false,
            fabTapAction = enumOrDefault(prefs[Keys.FAB_TAP_ACTION], FabTapAction.OPEN_MENU),
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: "",
            autoLockTimeout = enumOrDefault(prefs[Keys.AUTO_LOCK_TIMEOUT], AutoLockTimeout.ONE_MIN),
            screenshotProtection = prefs[Keys.SCREENSHOT_PROTECTION] ?: true,
            hideLockedPreviews = prefs[Keys.HIDE_LOCKED_PREVIEWS] ?: true,
            encryptedBackupsByDefault = prefs[Keys.ENCRYPTED_BACKUP_DEFAULT] ?: true,
            reminderNotificationsEnabled = prefs[Keys.REMINDER_NOTIF] ?: true,
            reminderSoundEnabled = prefs[Keys.REMINDER_SOUND] ?: true,
            reminderVibrationEnabled = prefs[Keys.REMINDER_VIBRATE] ?: true,
            defaultSnoozeMinutes = prefs[Keys.DEFAULT_SNOOZE_MIN] ?: 15,
            trashRetention = enumOrDefault(prefs[Keys.TRASH_RETENTION], TrashRetentionDays.THIRTY),
            autoLocalBackupEnabled = prefs[Keys.AUTO_LOCAL_BACKUP] ?: false,
            lastBackupTimestamp = prefs[Keys.LAST_BACKUP_TS] ?: 0L
        )
    }

    suspend fun setOnboarded(completed: Boolean) = edit { it[Keys.ONBOARDED] = completed }
    suspend fun setThemeMode(mode: AppThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun setAccentColor(color: AppAccentColor) = edit { it[Keys.ACCENT_COLOR] = color.name }
    suspend fun setCardAppearance(appearance: CardAppearance) = edit { it[Keys.CARD_APPEARANCE] = appearance.name }
    suspend fun setLayoutMode(mode: NotesLayoutMode) = edit { it[Keys.LAYOUT_MODE] = mode.name }
    suspend fun setFontSizeScale(scale: AppFontSizeScale) = edit { it[Keys.FONT_SIZE] = scale.name }
    suspend fun setFontStyle(style: AppFontStyle) = edit { it[Keys.FONT_STYLE] = style.name }
    suspend fun setCompactSpacing(compact: Boolean) = edit { it[Keys.COMPACT_SPACING] = compact }

    suspend fun setDefaultNoteType(type: NoteType) = edit { it[Keys.DEFAULT_NOTE_TYPE] = type.name }
    suspend fun setDefaultFolderId(id: Long?) = edit { it[Keys.DEFAULT_FOLDER_ID] = id ?: -1L }
    suspend fun setDefaultSortOrder(sort: NotesSortOrder) = edit { it[Keys.DEFAULT_SORT] = sort.name }
    suspend fun setAutoSaveEnabled(enabled: Boolean) = edit { it[Keys.AUTO_SAVE] = enabled }
    suspend fun setMoveCheckedToBottom(move: Boolean) = edit { it[Keys.MOVE_CHECKED_BOTTOM] = move }
    suspend fun setShowTimestamps(show: Boolean) = edit { it[Keys.SHOW_TIMESTAMPS] = show }
    suspend fun setPreviewMaxLines(lines: Int) = edit { it[Keys.PREVIEW_LINES] = lines }
    suspend fun setDefaultMarkdownMode(enabled: Boolean) = edit { it[Keys.DEFAULT_MARKDOWN] = enabled }
    suspend fun setFabTapAction(action: FabTapAction) = edit { it[Keys.FAB_TAP_ACTION] = action.name }

    suspend fun setPinCredential(hash: String, salt: String, enableAppLock: Boolean) = edit {
        it[Keys.PIN_HASH] = hash
        it[Keys.PIN_SALT] = salt
        it[Keys.APP_LOCK_ENABLED] = enableAppLock
    }

    suspend fun setAppLockEnabled(enabled: Boolean) = edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    suspend fun setBiometricEnabled(enabled: Boolean) = edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    suspend fun setAutoLockTimeout(timeout: AutoLockTimeout) = edit { it[Keys.AUTO_LOCK_TIMEOUT] = timeout.name }
    suspend fun setScreenshotProtection(enabled: Boolean) = edit { it[Keys.SCREENSHOT_PROTECTION] = enabled }
    suspend fun setHideLockedPreviews(hide: Boolean) = edit { it[Keys.HIDE_LOCKED_PREVIEWS] = hide }
    suspend fun setEncryptedBackupsByDefault(encrypted: Boolean) = edit { it[Keys.ENCRYPTED_BACKUP_DEFAULT] = encrypted }

    suspend fun setReminderNotificationsEnabled(enabled: Boolean) = edit { it[Keys.REMINDER_NOTIF] = enabled }
    suspend fun setReminderSoundEnabled(enabled: Boolean) = edit { it[Keys.REMINDER_SOUND] = enabled }
    suspend fun setReminderVibrationEnabled(enabled: Boolean) = edit { it[Keys.REMINDER_VIBRATE] = enabled }
    suspend fun setDefaultSnoozeMinutes(minutes: Int) = edit { it[Keys.DEFAULT_SNOOZE_MIN] = minutes }

    suspend fun setTrashRetention(retention: TrashRetentionDays) = edit { it[Keys.TRASH_RETENTION] = retention.name }
    suspend fun setAutoLocalBackupEnabled(enabled: Boolean) = edit { it[Keys.AUTO_LOCAL_BACKUP] = enabled }
    suspend fun setLastBackupTimestamp(ts: Long) = edit { it[Keys.LAST_BACKUP_TS] = ts }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
        if (raw == null) return default
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}
