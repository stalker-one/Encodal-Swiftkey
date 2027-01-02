package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.swiftKeyDataStore: DataStore<Preferences> by preferencesDataStore(name = "encodal_swiftkey_prefs")

private const val CLOUD_LINKED_UID = "cloud_linked_uid"
private val DEVICE_ONLY_KEYS = setOf("custom_photo_uri", CLOUD_LINKED_UID)

enum class KeyboardLayoutMode(val label: String, val description: String) {
    STANDARD("Full QWERTY", "Classic edge-to-edge layout"),
    ONE_HANDED_LEFT("One-Handed Left", "Compact keyboard docked left"),
    ONE_HANDED_RIGHT("One-Handed Right", "Compact keyboard docked right"),
    SPLIT_THUMB("Split Thumb", "Divided layout for dual-thumb typing"),
    FLOATING("Floating", "Elevated compact card keyboard")
}

enum class KeyRowPreset(val label: String) {
    AUTO("Auto (Language)"),
    QWERTY("QWERTY"),
    QWERTZ("QWERTZ"),
    AZERTY("AZERTY"),
    COLEMAK("Colemak"),
    DVORAK("Dvorak")
}

enum class SpacebarBehavior(val label: String, val description: String) {
    AUTOCORRECT("Autocorrect current word", "Fix typos when pressing spacebar"),
    INSERT_PREDICTION("Insert middle prediction", "Commit the top center suggestion on space"),
    PLAIN_SPACE("Always insert a space", "Only type a space without altering words")
}

data class KeyboardPreferences(
    val activeThemeId: String = "swiftkey_cobalt",
    val customPhotoUri: String? = null,
    val customPhotoDim: Float = 0.45f,
    val customPhotoKeyOpacity: Float = 0.72f,
    val activeLanguageCodes: List<String> = listOf("en_us", "ur_pk"),
    val currentLanguageCode: String = "en_us",
    val heightScale: Float = 1.0f,
    val keyboardWidthScale: Float = 1.0f,
    val keyboardHorizontalOffsetRatio: Float = 0f,
    val layoutMode: KeyboardLayoutMode = KeyboardLayoutMode.STANDARD,
    val keyRowPreset: KeyRowPreset = KeyRowPreset.AUTO,
    val showNumberRow: Boolean = true,
    val showAlternateSymbolRow: Boolean = false,
    val showArrowKeys: Boolean = false,
    val showQuickEmojiStrip: Boolean = true,
    val dedicatedEmojiKey: Boolean = true,
    val emojiOnEnterKey: Boolean = false,
    val emojiFontStyle: String = "google", // "system" | "google"
    val showKeyBorders: Boolean = true,
    val swipeToTypeEnabled: Boolean = true,
    val showPredictionsAfterFlow: Boolean = true,
    val transliterationEnabled: Boolean = true,
    val autoCorrectEnabled: Boolean = true,
    val undoAutocorrectOnBackspace: Boolean = true,
    val quickPredictionInsert: Boolean = false,
    val autoCapitalizeEnabled: Boolean = true,
    val autoSpaceAfterPunctuation: Boolean = false,
    val doubleSpacePeriod: Boolean = true,
    val spacebarCursorControl: Boolean = true,
    val quickDeleteEnabled: Boolean = true,
    val grammarCheckEnabled: Boolean = false,
    val inlineSpellingEnabled: Boolean = true,
    val incognitoMode: Boolean = false,
    val soundOnKeypress: Boolean = false,
    val hapticOnKeypress: Boolean = true,
    val hapticIntensityLevel: Int = 2, // 1=Light, 2=Medium, 3=Strong
    val soundVolume: Float = 0.65f,
    val soundProfile: String = "thocky", // "thocky" | "clicky" | "soft"
    val longPressDelayMs: Int = 300,
    val emojiPredictionsEnabled: Boolean = true,
    val toolbarOrder: List<String> = DEFAULT_TOOLBAR_ORDER,
    val totalWordsTyped: Int = 0,
    val totalSwipesCompleted: Int = 0,
    val totalKeystrokesSaved: Int = 0,
    val githubRepoSlug: String = "",
    val guestModeEnabled: Boolean = false,
    val rememberCopiedItems: Boolean = true,
    val rememberScreenshots: Boolean = false,
    val clipboardSingleColumn: Boolean = false,
    val clipboardSortOrder: String = "newest",
    val syncClipboardHistory: Boolean = true,
    val syncPredictionsBackup: Boolean = true,
    val syncPinnedAndShortcutsBackup: Boolean = true,
    val backupWifiOnly: Boolean = false,
    val lastBackupTimestampMs: Long = 0L,
    val showLastClipOnPredictionBar: Boolean = true,
    val spacebarBehavior: SpacebarBehavior = SpacebarBehavior.AUTOCORRECT,
    val translateSourceLanguage: String = "Auto-Detect",
    val translateTargetLanguage: String = "Urdu",
    val blockedPredictionWords: Set<String> = emptySet(),
    val activeFontStyleId: String = "normal",
    val amoledPureBlackEnabled: Boolean = false,
    val dynamicColorEnabled: Boolean = false,
    val roundedKeycapsEnabled: Boolean = true,
    val ramblerVoiceEnabled: Boolean = true,
    val clipboardRetentionHours: Int = 24, // 1, 24, 168 (7d), 720 (30d), -1 (Never)
    val autoCheckUpdatesEnabled: Boolean = true,
    val updateNotificationsEnabled: Boolean = true,
    val lastUpdateCheckTimestampMs: Long = 0L
) {
    companion object {
        val ALL_TOOLBAR_TOOLS = listOf(
            "copilot",
            "translate",
            "edit",
            "translit",
            "tone",
            "compose",
            "emoji",
            "gif",
            "stickers",
            "clipboard",
            "voice",
            "fonts",
            "kitchen",
            "ocr",
            "autocorrect",
            "theme",
            "resize"
        )
        val DEFAULT_TOOLBAR_ORDER = listOf(
            "copilot",
            "translate",
            "edit",
            "emoji",
            "fonts",
            "translit",
            "clipboard",
            "voice",
            "tone",
            "compose",
            "gif",
            "stickers",
            "kitchen",
            "ocr",
            "theme",
            "resize"
        )
        const val MAX_ACTIVE_LANGUAGES = 5
        val CLIPBOARD_RETENTION_STEPS: List<Pair<Int, String>> = listOf(
            1 to "1 hour",
            24 to "24 hours",
            168 to "7 days",
            720 to "30 days",
            -1 to "Never"
        )
        fun clipboardRetentionLabel(hours: Int): String =
            CLIPBOARD_RETENTION_STEPS.firstOrNull { it.first == hours }?.second ?: "24 hours"
    }
}

class KeyboardPreferencesRepository(private val context: Context) {
    private object Keys {
        val ACTIVE_THEME_ID = stringPreferencesKey("active_theme_id")
        val CUSTOM_PHOTO_URI = stringPreferencesKey("custom_photo_uri")
        val CUSTOM_PHOTO_DIM = floatPreferencesKey("custom_photo_dim")
        val CUSTOM_PHOTO_KEY_OPACITY = floatPreferencesKey("custom_photo_key_opacity")
        val ACTIVE_LANGUAGES = stringPreferencesKey("active_languages")
        val CURRENT_LANGUAGE = stringPreferencesKey("current_language")
        val HEIGHT_SCALE = floatPreferencesKey("height_scale")
        val LAYOUT_MODE = stringPreferencesKey("layout_mode")
        val KEY_ROW_PRESET = stringPreferencesKey("key_row_preset")
        val SHOW_NUMBER_ROW = booleanPreferencesKey("show_number_row")
        val SHOW_ALTERNATE_SYMBOL_ROW = booleanPreferencesKey("show_alternate_symbol_row")
        val SHOW_ARROW_KEYS = booleanPreferencesKey("show_arrow_keys")
        val SHOW_QUICK_EMOJI_STRIP = booleanPreferencesKey("show_quick_emoji_strip")
        val SHOW_KEY_BORDERS = booleanPreferencesKey("show_key_borders")
        val SWIPE_ENABLED = booleanPreferencesKey("swipe_enabled")
        val AUTOCORRECT_ENABLED = booleanPreferencesKey("autocorrect_enabled")
        val AUTOCAP_ENABLED = booleanPreferencesKey("autocap_enabled")
        val DOUBLE_SPACE_PERIOD = booleanPreferencesKey("double_space_period")
        val SOUND_ON_KEY = booleanPreferencesKey("sound_on_key")
        val HAPTIC_ON_KEY = booleanPreferencesKey("haptic_on_key")
        val HAPTIC_INTENSITY_LEVEL = intPreferencesKey("haptic_intensity_level")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val SOUND_PROFILE = stringPreferencesKey("sound_profile")
        val LONG_PRESS_DELAY_MS = intPreferencesKey("long_press_delay_ms")
        val EMOJI_PREDICTIONS = booleanPreferencesKey("emoji_predictions")
        val TOOLBAR_ORDER = stringPreferencesKey("toolbar_order")
        val TOTAL_WORDS_TYPED = intPreferencesKey("total_words_typed")
        val TOTAL_SWIPES = intPreferencesKey("total_swipes")
        val TOTAL_SAVED_KEYS = intPreferencesKey("total_saved_keys")
        val GITHUB_REPO_SLUG = stringPreferencesKey("github_repo_slug")
        val GUEST_MODE_ENABLED = booleanPreferencesKey("guest_mode_enabled")
        val KEYBOARD_WIDTH_SCALE = floatPreferencesKey("keyboard_width_scale")
        val KEYBOARD_OFFSET_RATIO = floatPreferencesKey("keyboard_offset_ratio")
        val DEDICATED_EMOJI_KEY = booleanPreferencesKey("dedicated_emoji_key")
        val EMOJI_ON_ENTER_KEY = booleanPreferencesKey("emoji_on_enter_key")
        val EMOJI_FONT_STYLE = stringPreferencesKey("emoji_font_style")
        val TRANSLITERATION_ENABLED = booleanPreferencesKey("transliteration_enabled")
        val UNDO_AUTOCORRECT_BACKSPACE = booleanPreferencesKey("undo_autocorrect_backspace")
        val QUICK_PREDICTION_INSERT = booleanPreferencesKey("quick_prediction_insert")
        val AUTO_SPACE_PUNCTUATION = booleanPreferencesKey("auto_space_punctuation")
        val SPACEBAR_CURSOR_CONTROL = booleanPreferencesKey("spacebar_cursor_control")
        val QUICK_DELETE_ENABLED = booleanPreferencesKey("quick_delete_enabled")
        val SHOW_PREDICTIONS_AFTER_FLOW = booleanPreferencesKey("show_predictions_after_flow")
        val GRAMMAR_CHECK_ENABLED = booleanPreferencesKey("grammar_check_enabled")
        val INLINE_SPELLING_ENABLED = booleanPreferencesKey("inline_spelling_enabled")
        val INCOGNITO_MODE = booleanPreferencesKey("incognito_mode")
        val REMEMBER_COPIED_ITEMS = booleanPreferencesKey("remember_copied_items")
        val REMEMBER_SCREENSHOTS = booleanPreferencesKey("remember_screenshots")
        val CLIPBOARD_SINGLE_COLUMN = booleanPreferencesKey("clipboard_single_column")
        val CLIPBOARD_SORT_ORDER = stringPreferencesKey("clipboard_sort_order")
        val SYNC_CLIPBOARD_HISTORY = booleanPreferencesKey("sync_clipboard_history")
        val SYNC_PREDICTIONS_BACKUP = booleanPreferencesKey("sync_predictions_backup")
        val SYNC_PINNED_AND_SHORTCUTS_BACKUP = booleanPreferencesKey("sync_pinned_and_shortcuts_backup")
        val BACKUP_WIFI_ONLY = booleanPreferencesKey("backup_wifi_only")
        val LAST_BACKUP_TIMESTAMP_MS = longPreferencesKey("last_backup_timestamp_ms")
        val SHOW_LAST_CLIP_ON_PREDICTION_BAR = booleanPreferencesKey("show_last_clip_on_prediction_bar")
        val SPACEBAR_BEHAVIOR = stringPreferencesKey("spacebar_behavior")
        val TRANSLATE_SOURCE_LANG = stringPreferencesKey("translate_source_lang")
        val TRANSLATE_TARGET_LANG = stringPreferencesKey("translate_target_lang")
        val BLOCKED_PREDICTION_WORDS = stringPreferencesKey("blocked_prediction_words")
        val ACTIVE_FONT_STYLE_ID = stringPreferencesKey("active_font_style_id")
        val AMOLED_PURE_BLACK_ENABLED = booleanPreferencesKey("amoled_pure_black_enabled")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val ROUNDED_KEYCAPS_ENABLED = booleanPreferencesKey("rounded_keycaps_enabled")
        val RAMBLER_VOICE_ENABLED = booleanPreferencesKey("rambler_voice_enabled")
        val CLIPBOARD_RETENTION_HOURS = intPreferencesKey("clipboard_retention_hours")
        val AUTO_CHECK_UPDATES_ENABLED = booleanPreferencesKey("auto_check_updates_enabled")
        val UPDATE_NOTIFICATIONS_ENABLED = booleanPreferencesKey("update_notifications_enabled")
        val LAST_UPDATE_CHECK_TIMESTAMP_MS = longPreferencesKey("last_update_check_timestamp_ms")
    }


    /**
     * Exports the actual DataStore key/value state so future preference keys can be
     * included without maintaining a second, manually curated settings list.
     * Device-local custom-photo URIs are deliberately excluded because they may not
     * be readable on another device.
     */
    /** Account whose backup this install has already restored. */
    suspend fun cloudLinkedUid(): String =
        context.swiftKeyDataStore.data.first()[stringPreferencesKey(CLOUD_LINKED_UID)].orEmpty()

    suspend fun setCloudLinkedUid(uid: String) {
        context.swiftKeyDataStore.edit { it[stringPreferencesKey(CLOUD_LINKED_UID)] = uid }
    }

    suspend fun exportPreferencesSnapshot(): String {
        val json = JSONObject()
        context.swiftKeyDataStore.data.first().asMap().forEach { (key, value) ->
            if (key.name in DEVICE_ONLY_KEYS) return@forEach
            // JSONObject stores a raw Set as its toString(), which cannot be restored.
            json.put(key.name, if (value is Set<*>) JSONArray(value.toList()) else value)
        }
        return json.toString()
    }

    /**
     * Restores only preference keys known to this app version. Unknown/newer cloud
     * keys are ignored, and type checks prevent malformed snapshots corrupting settings.
     */
    suspend fun restorePreferencesSnapshot(snapshot: String) {
        if (snapshot.isBlank()) return
        val json = runCatching { JSONObject(snapshot) }.getOrNull() ?: return
        val knownKeys = Keys::class.java.declaredFields.mapNotNull { field ->
            runCatching {
                field.isAccessible = true
                val key = field.get(Keys) as? Preferences.Key<*> ?: return@runCatching null
                Triple(key.name, key, field.genericType.typeName)
            }.getOrNull()
        }
        context.swiftKeyDataStore.edit { current ->
            knownKeys.forEach { (name, key, genericType) ->
                if (name in DEVICE_ONLY_KEYS || !json.has(name) || json.isNull(name)) return@forEach
                runCatching {
                    when {
                        // Check Set first: Set<String> also contains "java.lang.String".
                        genericType.contains("java.util.Set") -> {
                            val array = json.getJSONArray(name)
                            current[key as Preferences.Key<Set<String>>] =
                                (0 until array.length()).map { array.getString(it) }.toSet()
                        }
                        genericType.contains("java.lang.String") ->
                            current[key as Preferences.Key<String>] = json.getString(name)
                        genericType.contains("java.lang.Boolean") ->
                            current[key as Preferences.Key<Boolean>] = json.getBoolean(name)
                        genericType.contains("java.lang.Integer") ->
                            current[key as Preferences.Key<Int>] = json.getInt(name)
                        genericType.contains("java.lang.Float") ->
                            current[key as Preferences.Key<Float>] = json.getDouble(name).toFloat()
                        genericType.contains("java.lang.Long") ->
                            current[key as Preferences.Key<Long>] = json.getLong(name)
                    }
                }
            }
        }
    }

    val preferences: Flow<KeyboardPreferences> = context.swiftKeyDataStore.data.map { prefs ->
        val langsRaw = prefs[Keys.ACTIVE_LANGUAGES] ?: "en_us,ur_pk"
        val langs = langsRaw.split(",").filter { it.isNotBlank() }.take(KeyboardPreferences.MAX_ACTIVE_LANGUAGES)
            .ifEmpty { listOf("en_us") }
        val currentLang = prefs[Keys.CURRENT_LANGUAGE]?.takeIf { it in langs } ?: langs.first()
        val layoutModeName = prefs[Keys.LAYOUT_MODE] ?: KeyboardLayoutMode.STANDARD.name
        val layoutMode = runCatching { KeyboardLayoutMode.valueOf(layoutModeName) }
            .getOrDefault(KeyboardLayoutMode.STANDARD)
        val keyRowPresetName = prefs[Keys.KEY_ROW_PRESET] ?: KeyRowPreset.AUTO.name
        val keyRowPreset = runCatching { KeyRowPreset.valueOf(keyRowPresetName) }
            .getOrDefault(KeyRowPreset.AUTO)
        val toolbarRaw = prefs[Keys.TOOLBAR_ORDER]
        val toolbarOrder = if (toolbarRaw.isNullOrBlank()) {
            KeyboardPreferences.DEFAULT_TOOLBAR_ORDER
        } else {
            val saved = toolbarRaw.split(",").filter { it.isNotBlank() }.toMutableList()
            // Ensure newly added core tools ('translate', 'edit', 'translit') are surfaced if user still has the legacy default set
            if ("translate" !in saved && "edit" !in saved && saved.containsAll(listOf("copilot", "emoji", "clipboard"))) {
                val copilotIdx = saved.indexOf("copilot").coerceAtLeast(0)
                saved.add((copilotIdx + 1).coerceAtMost(saved.size), "edit")
                saved.add((copilotIdx + 1).coerceAtMost(saved.size), "translate")
            }
            if ("translit" !in saved && saved.contains("edit")) {
                val editIdx = saved.indexOf("edit")
                saved.add((editIdx + 1).coerceAtMost(saved.size), "translit")
            }
            if ("fonts" !in saved && saved.contains("emoji")) {
                val emojiIdx = saved.indexOf("emoji")
                saved.add((emojiIdx + 1).coerceAtMost(saved.size), "fonts")
            }
            if ("ocr" !in saved && saved.contains("clipboard")) {
                val clipIdx = saved.indexOf("clipboard")
                saved.add((clipIdx + 1).coerceAtMost(saved.size), "ocr")
            }
            saved
        }

        val autoCorrect = prefs[Keys.AUTOCORRECT_ENABLED] ?: true
        val quickPred = prefs[Keys.QUICK_PREDICTION_INSERT] ?: false
        val spacebarBehavior = prefs[Keys.SPACEBAR_BEHAVIOR]?.let { name ->
            runCatching { SpacebarBehavior.valueOf(name) }.getOrNull()
        } ?: when {
            quickPred -> SpacebarBehavior.INSERT_PREDICTION
            autoCorrect -> SpacebarBehavior.AUTOCORRECT
            else -> SpacebarBehavior.PLAIN_SPACE
        }

        KeyboardPreferences(
            activeThemeId = prefs[Keys.ACTIVE_THEME_ID] ?: "swiftkey_cobalt",
            customPhotoUri = prefs[Keys.CUSTOM_PHOTO_URI]?.takeIf { it.isNotBlank() },
            customPhotoDim = prefs[Keys.CUSTOM_PHOTO_DIM] ?: 0.45f,
            customPhotoKeyOpacity = prefs[Keys.CUSTOM_PHOTO_KEY_OPACITY] ?: 0.72f,
            activeLanguageCodes = langs,
            currentLanguageCode = currentLang,
            heightScale = (prefs[Keys.HEIGHT_SCALE] ?: 1.0f).coerceIn(0.75f, 1.45f),
            keyboardWidthScale = (prefs[Keys.KEYBOARD_WIDTH_SCALE] ?: 1.0f).coerceIn(0.72f, 1.0f),
            keyboardHorizontalOffsetRatio = (prefs[Keys.KEYBOARD_OFFSET_RATIO] ?: 0f).coerceIn(-1f, 1f),
            layoutMode = layoutMode,
            keyRowPreset = keyRowPreset,
            showNumberRow = prefs[Keys.SHOW_NUMBER_ROW] ?: true,
            showAlternateSymbolRow = prefs[Keys.SHOW_ALTERNATE_SYMBOL_ROW] ?: false,
            showArrowKeys = prefs[Keys.SHOW_ARROW_KEYS] ?: false,
            showQuickEmojiStrip = prefs[Keys.SHOW_QUICK_EMOJI_STRIP] ?: true,
            dedicatedEmojiKey = prefs[Keys.DEDICATED_EMOJI_KEY] ?: true,
            emojiOnEnterKey = prefs[Keys.EMOJI_ON_ENTER_KEY] ?: false,
            emojiFontStyle = prefs[Keys.EMOJI_FONT_STYLE] ?: "google",
            showKeyBorders = prefs[Keys.SHOW_KEY_BORDERS] ?: true,
            swipeToTypeEnabled = prefs[Keys.SWIPE_ENABLED] ?: true,
            showPredictionsAfterFlow = prefs[Keys.SHOW_PREDICTIONS_AFTER_FLOW] ?: true,
            transliterationEnabled = prefs[Keys.TRANSLITERATION_ENABLED] ?: true,
            autoCorrectEnabled = autoCorrect,
            undoAutocorrectOnBackspace = prefs[Keys.UNDO_AUTOCORRECT_BACKSPACE] ?: true,
            quickPredictionInsert = quickPred,
            autoCapitalizeEnabled = prefs[Keys.AUTOCAP_ENABLED] ?: true,
            autoSpaceAfterPunctuation = prefs[Keys.AUTO_SPACE_PUNCTUATION] ?: false,
            doubleSpacePeriod = prefs[Keys.DOUBLE_SPACE_PERIOD] ?: true,
            spacebarCursorControl = prefs[Keys.SPACEBAR_CURSOR_CONTROL] ?: true,
            quickDeleteEnabled = prefs[Keys.QUICK_DELETE_ENABLED] ?: true,
            grammarCheckEnabled = prefs[Keys.GRAMMAR_CHECK_ENABLED] ?: false,
            inlineSpellingEnabled = prefs[Keys.INLINE_SPELLING_ENABLED] ?: true,
            incognitoMode = prefs[Keys.INCOGNITO_MODE] ?: false,
            soundOnKeypress = prefs[Keys.SOUND_ON_KEY] ?: false,
            hapticOnKeypress = prefs[Keys.HAPTIC_ON_KEY] ?: true,
            hapticIntensityLevel = (prefs[Keys.HAPTIC_INTENSITY_LEVEL] ?: 2).coerceIn(1, 3),
            soundVolume = (prefs[Keys.SOUND_VOLUME] ?: 0.65f).coerceIn(0.1f, 1.0f),
            soundProfile = prefs[Keys.SOUND_PROFILE]?.takeIf { it.isNotBlank() } ?: "thocky",
            longPressDelayMs = (prefs[Keys.LONG_PRESS_DELAY_MS] ?: 300).coerceIn(0, 500),
            emojiPredictionsEnabled = prefs[Keys.EMOJI_PREDICTIONS] ?: true,
            toolbarOrder = toolbarOrder,
            totalWordsTyped = prefs[Keys.TOTAL_WORDS_TYPED] ?: 0,
            totalSwipesCompleted = prefs[Keys.TOTAL_SWIPES] ?: 0,
            totalKeystrokesSaved = prefs[Keys.TOTAL_SAVED_KEYS] ?: 0,
            githubRepoSlug = prefs[Keys.GITHUB_REPO_SLUG] ?: "",
            guestModeEnabled = prefs[Keys.GUEST_MODE_ENABLED] ?: false,
            rememberCopiedItems = prefs[Keys.REMEMBER_COPIED_ITEMS] ?: true,
            rememberScreenshots = prefs[Keys.REMEMBER_SCREENSHOTS] ?: false,
            clipboardSingleColumn = prefs[Keys.CLIPBOARD_SINGLE_COLUMN] ?: false,
            clipboardSortOrder = prefs[Keys.CLIPBOARD_SORT_ORDER]?.takeIf { it in setOf("newest", "oldest", "pinned") } ?: "newest",
            syncClipboardHistory = prefs[Keys.SYNC_CLIPBOARD_HISTORY] ?: true,
            syncPredictionsBackup = prefs[Keys.SYNC_PREDICTIONS_BACKUP] ?: true,
            syncPinnedAndShortcutsBackup = prefs[Keys.SYNC_PINNED_AND_SHORTCUTS_BACKUP] ?: true,
            backupWifiOnly = prefs[Keys.BACKUP_WIFI_ONLY] ?: false,
            lastBackupTimestampMs = prefs[Keys.LAST_BACKUP_TIMESTAMP_MS] ?: 0L,
            showLastClipOnPredictionBar = prefs[Keys.SHOW_LAST_CLIP_ON_PREDICTION_BAR] ?: true,
            spacebarBehavior = spacebarBehavior,
            translateSourceLanguage = prefs[Keys.TRANSLATE_SOURCE_LANG]?.takeIf { it.isNotBlank() } ?: "Auto-Detect",
            translateTargetLanguage = prefs[Keys.TRANSLATE_TARGET_LANG]?.takeIf { it.isNotBlank() } ?: "Urdu",
            blockedPredictionWords = (prefs[Keys.BLOCKED_PREDICTION_WORDS] ?: "")
                .split("\n")
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet(),
            activeFontStyleId = prefs[Keys.ACTIVE_FONT_STYLE_ID]?.takeIf { it.isNotBlank() } ?: "normal",
            amoledPureBlackEnabled = prefs[Keys.AMOLED_PURE_BLACK_ENABLED] ?: false,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR_ENABLED] ?: false,
            roundedKeycapsEnabled = prefs[Keys.ROUNDED_KEYCAPS_ENABLED] ?: true,
            ramblerVoiceEnabled = prefs[Keys.RAMBLER_VOICE_ENABLED] ?: true,
            clipboardRetentionHours = prefs[Keys.CLIPBOARD_RETENTION_HOURS]?.takeIf { h ->
                KeyboardPreferences.CLIPBOARD_RETENTION_STEPS.any { it.first == h }
            } ?: 24,
            autoCheckUpdatesEnabled = prefs[Keys.AUTO_CHECK_UPDATES_ENABLED] ?: true,
            updateNotificationsEnabled = prefs[Keys.UPDATE_NOTIFICATIONS_ENABLED] ?: true,
            lastUpdateCheckTimestampMs = prefs[Keys.LAST_UPDATE_CHECK_TIMESTAMP_MS] ?: 0L
        )
    }

    suspend fun setTheme(themeId: String) {
        context.swiftKeyDataStore.edit { it[Keys.ACTIVE_THEME_ID] = themeId }
    }

    suspend fun setCustomPhotoTheme(uriString: String, dim: Float = 0.45f, keyOpacity: Float = 0.72f) {
        context.swiftKeyDataStore.edit {
            it[Keys.CUSTOM_PHOTO_URI] = uriString
            it[Keys.CUSTOM_PHOTO_DIM] = dim
            it[Keys.CUSTOM_PHOTO_KEY_OPACITY] = keyOpacity
            it[Keys.ACTIVE_THEME_ID] = "custom_photo"
        }
    }

    suspend fun updateCustomPhotoTuning(dim: Float, keyOpacity: Float) {
        context.swiftKeyDataStore.edit {
            it[Keys.CUSTOM_PHOTO_DIM] = dim
            it[Keys.CUSTOM_PHOTO_KEY_OPACITY] = keyOpacity
        }
    }

    suspend fun toggleActiveLanguage(code: String): Boolean {
        var changed = false
        context.swiftKeyDataStore.edit { prefs ->
            val current = (prefs[Keys.ACTIVE_LANGUAGES] ?: "en_us,ur_pk")
                .split(",").filter { it.isNotBlank() }.toMutableList()
            if (code in current) {
                if (current.size > 1) {
                    current.remove(code)
                    prefs[Keys.ACTIVE_LANGUAGES] = current.joinToString(",")
                    if (prefs[Keys.CURRENT_LANGUAGE] == code) {
                        prefs[Keys.CURRENT_LANGUAGE] = current.first()
                    }
                    changed = true
                }
            } else if (current.size < KeyboardPreferences.MAX_ACTIVE_LANGUAGES) {
                current.add(code)
                prefs[Keys.ACTIVE_LANGUAGES] = current.joinToString(",")
                prefs[Keys.CURRENT_LANGUAGE] = code
                changed = true
            }
        }
        return changed
    }

    suspend fun setCurrentLanguage(code: String) {
        context.swiftKeyDataStore.edit { it[Keys.CURRENT_LANGUAGE] = code }
    }

    suspend fun cycleNextLanguage() {
        context.swiftKeyDataStore.edit { prefs ->
            val langs = (prefs[Keys.ACTIVE_LANGUAGES] ?: "en_us,ur_pk")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
            if (langs.isNotEmpty()) {
                val cur = prefs[Keys.CURRENT_LANGUAGE]?.trim()
                val idx = langs.indexOfFirst { it.equals(cur, ignoreCase = true) }
                val next = if (langs.size == 1) langs.first() else langs[(idx + 1).mod(langs.size)]
                prefs[Keys.CURRENT_LANGUAGE] = next
                prefs[Keys.ACTIVE_LANGUAGES] = langs.joinToString(",")
            }
        }
    }

    suspend fun setHeightScale(scale: Float) {
        context.swiftKeyDataStore.edit { it[Keys.HEIGHT_SCALE] = scale.coerceIn(0.75f, 1.45f) }
    }

    suspend fun setKeyboardSizeAndPosition(
        heightScale: Float? = null,
        widthScale: Float? = null,
        offsetRatio: Float? = null
    ) {
        context.swiftKeyDataStore.edit { prefs ->
            heightScale?.let { prefs[Keys.HEIGHT_SCALE] = it.coerceIn(0.75f, 1.45f) }
            widthScale?.let { prefs[Keys.KEYBOARD_WIDTH_SCALE] = it.coerceIn(0.72f, 1.0f) }
            offsetRatio?.let { prefs[Keys.KEYBOARD_OFFSET_RATIO] = it.coerceIn(-1f, 1f) }
        }
    }

    suspend fun resetKeyboardSizeAndPosition() {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.HEIGHT_SCALE] = 1.0f
            prefs[Keys.KEYBOARD_WIDTH_SCALE] = 1.0f
            prefs[Keys.KEYBOARD_OFFSET_RATIO] = 0f
        }
    }

    suspend fun setLayoutMode(mode: KeyboardLayoutMode) {
        context.swiftKeyDataStore.edit { it[Keys.LAYOUT_MODE] = mode.name }
    }

    suspend fun setKeyRowPreset(preset: KeyRowPreset) {
        context.swiftKeyDataStore.edit { it[Keys.KEY_ROW_PRESET] = preset.name }
    }

    suspend fun setEmojiFontStyle(style: String) {
        context.swiftKeyDataStore.edit { it[Keys.EMOJI_FONT_STYLE] = style }
    }

    suspend fun updateTypingToggles(
        showNumberRow: Boolean? = null,
        showArrowKeys: Boolean? = null,
        showKeyBorders: Boolean? = null,
        swipeToTypeEnabled: Boolean? = null,
        autoCorrectEnabled: Boolean? = null,
        autoCapitalizeEnabled: Boolean? = null,
        doubleSpacePeriod: Boolean? = null,
        soundOnKeypress: Boolean? = null,
        hapticOnKeypress: Boolean? = null,
        emojiPredictionsEnabled: Boolean? = null,
        showQuickEmojiStrip: Boolean? = null,
        dedicatedEmojiKey: Boolean? = null,
        emojiOnEnterKey: Boolean? = null,
        transliterationEnabled: Boolean? = null,
        undoAutocorrectOnBackspace: Boolean? = null,
        quickPredictionInsert: Boolean? = null,
        autoSpaceAfterPunctuation: Boolean? = null,
        spacebarCursorControl: Boolean? = null,
        quickDeleteEnabled: Boolean? = null,
        showPredictionsAfterFlow: Boolean? = null,
        grammarCheckEnabled: Boolean? = null,
        inlineSpellingEnabled: Boolean? = null,
        incognitoMode: Boolean? = null,
        showAlternateSymbolRow: Boolean? = null
    ) {
        context.swiftKeyDataStore.edit { prefs ->
            showNumberRow?.let { prefs[Keys.SHOW_NUMBER_ROW] = it }
            showAlternateSymbolRow?.let { prefs[Keys.SHOW_ALTERNATE_SYMBOL_ROW] = it }
            showArrowKeys?.let { prefs[Keys.SHOW_ARROW_KEYS] = it }
            showKeyBorders?.let { prefs[Keys.SHOW_KEY_BORDERS] = it }
            swipeToTypeEnabled?.let { prefs[Keys.SWIPE_ENABLED] = it }
            autoCorrectEnabled?.let { prefs[Keys.AUTOCORRECT_ENABLED] = it }
            autoCapitalizeEnabled?.let { prefs[Keys.AUTOCAP_ENABLED] = it }
            doubleSpacePeriod?.let { prefs[Keys.DOUBLE_SPACE_PERIOD] = it }
            soundOnKeypress?.let { prefs[Keys.SOUND_ON_KEY] = it }
            hapticOnKeypress?.let { prefs[Keys.HAPTIC_ON_KEY] = it }
            emojiPredictionsEnabled?.let { prefs[Keys.EMOJI_PREDICTIONS] = it }
            showQuickEmojiStrip?.let { prefs[Keys.SHOW_QUICK_EMOJI_STRIP] = it }
            dedicatedEmojiKey?.let { prefs[Keys.DEDICATED_EMOJI_KEY] = it }
            emojiOnEnterKey?.let { prefs[Keys.EMOJI_ON_ENTER_KEY] = it }
            transliterationEnabled?.let { prefs[Keys.TRANSLITERATION_ENABLED] = it }
            undoAutocorrectOnBackspace?.let { prefs[Keys.UNDO_AUTOCORRECT_BACKSPACE] = it }
            quickPredictionInsert?.let { prefs[Keys.QUICK_PREDICTION_INSERT] = it }
            autoSpaceAfterPunctuation?.let { prefs[Keys.AUTO_SPACE_PUNCTUATION] = it }
            spacebarCursorControl?.let { prefs[Keys.SPACEBAR_CURSOR_CONTROL] = it }
            quickDeleteEnabled?.let { prefs[Keys.QUICK_DELETE_ENABLED] = it }
            showPredictionsAfterFlow?.let { prefs[Keys.SHOW_PREDICTIONS_AFTER_FLOW] = it }
            grammarCheckEnabled?.let { prefs[Keys.GRAMMAR_CHECK_ENABLED] = it }
            inlineSpellingEnabled?.let { prefs[Keys.INLINE_SPELLING_ENABLED] = it }
            incognitoMode?.let { prefs[Keys.INCOGNITO_MODE] = it }
        }
    }

    suspend fun setFeedbackTuning(
        hapticIntensityLevel: Int? = null,
        soundVolume: Float? = null,
        longPressDelayMs: Int? = null,
        soundProfile: String? = null
    ) {
        context.swiftKeyDataStore.edit { prefs ->
            hapticIntensityLevel?.let { prefs[Keys.HAPTIC_INTENSITY_LEVEL] = it.coerceIn(1, 3) }
            soundVolume?.let { prefs[Keys.SOUND_VOLUME] = it.coerceIn(0.1f, 1.0f) }
            longPressDelayMs?.let { prefs[Keys.LONG_PRESS_DELAY_MS] = it.coerceIn(0, 500) }
            soundProfile?.takeIf { it.isNotBlank() }?.let { prefs[Keys.SOUND_PROFILE] = it.lowercase() }
        }
    }

    suspend fun moveToolbarItem(fromIndex: Int, toIndex: Int) {
        context.swiftKeyDataStore.edit { prefs ->
            val list = (prefs[Keys.TOOLBAR_ORDER]?.split(",")?.filter { it.isNotBlank() }
                ?: KeyboardPreferences.DEFAULT_TOOLBAR_ORDER).toMutableList()
            if (fromIndex in list.indices && toIndex in list.indices) {
                val item = list.removeAt(fromIndex)
                list.add(toIndex, item)
                prefs[Keys.TOOLBAR_ORDER] = list.joinToString(",")
            }
        }
    }

    suspend fun toggleToolbarItem(toolId: String) {
        context.swiftKeyDataStore.edit { prefs ->
            val list = (prefs[Keys.TOOLBAR_ORDER]?.split(",")?.filter { it.isNotBlank() }
                ?: KeyboardPreferences.DEFAULT_TOOLBAR_ORDER).toMutableList()
            if (toolId in list) {
                if (list.size > 2) {
                    list.remove(toolId)
                }
            } else {
                list.add(toolId)
            }
            prefs[Keys.TOOLBAR_ORDER] = list.joinToString(",")
        }
    }

    suspend fun resetToolbarOrder() {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.TOOLBAR_ORDER] = KeyboardPreferences.DEFAULT_TOOLBAR_ORDER.joinToString(",")
        }
    }

    suspend fun incrementTypingStats(wordsDelta: Int = 0, swipesDelta: Int = 0, savedKeysDelta: Int = 0) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.TOTAL_WORDS_TYPED] = (prefs[Keys.TOTAL_WORDS_TYPED] ?: 0) + wordsDelta
            prefs[Keys.TOTAL_SWIPES] = (prefs[Keys.TOTAL_SWIPES] ?: 0) + swipesDelta
            prefs[Keys.TOTAL_SAVED_KEYS] = (prefs[Keys.TOTAL_SAVED_KEYS] ?: 0) + savedKeysDelta
        }
    }

    suspend fun setGithubRepoSlug(slug: String) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.GITHUB_REPO_SLUG] = slug.trim()
        }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.GUEST_MODE_ENABLED] = enabled
        }
    }

    suspend fun updateClipboardSettings(
        rememberCopiedItems: Boolean? = null,
        rememberScreenshots: Boolean? = null,
        clipboardSingleColumn: Boolean? = null,
        clipboardSortOrder: String? = null,
        syncClipboardHistory: Boolean? = null,
        showLastClipOnPredictionBar: Boolean? = null,
        clipboardRetentionHours: Int? = null
    ) {
        context.swiftKeyDataStore.edit { prefs ->
            rememberCopiedItems?.let { prefs[Keys.REMEMBER_COPIED_ITEMS] = it }
            rememberScreenshots?.let { prefs[Keys.REMEMBER_SCREENSHOTS] = it }
            clipboardSingleColumn?.let { prefs[Keys.CLIPBOARD_SINGLE_COLUMN] = it }
            clipboardSortOrder?.takeIf { it in setOf("newest", "oldest", "pinned") }?.let { prefs[Keys.CLIPBOARD_SORT_ORDER] = it }
            syncClipboardHistory?.let { prefs[Keys.SYNC_CLIPBOARD_HISTORY] = it }
            showLastClipOnPredictionBar?.let { prefs[Keys.SHOW_LAST_CLIP_ON_PREDICTION_BAR] = it }
            clipboardRetentionHours?.let { hours ->
                if (KeyboardPreferences.CLIPBOARD_RETENTION_STEPS.any { it.first == hours }) {
                    prefs[Keys.CLIPBOARD_RETENTION_HOURS] = hours
                }
            }
        }
    }

    suspend fun updateBackupSettings(
        syncPredictionsBackup: Boolean? = null,
        syncPinnedAndShortcutsBackup: Boolean? = null,
        backupWifiOnly: Boolean? = null,
        syncClipboardHistory: Boolean? = null
    ) {
        context.swiftKeyDataStore.edit { prefs ->
            syncPredictionsBackup?.let { prefs[Keys.SYNC_PREDICTIONS_BACKUP] = it }
            syncPinnedAndShortcutsBackup?.let { prefs[Keys.SYNC_PINNED_AND_SHORTCUTS_BACKUP] = it }
            backupWifiOnly?.let { prefs[Keys.BACKUP_WIFI_ONLY] = it }
            syncClipboardHistory?.let { prefs[Keys.SYNC_CLIPBOARD_HISTORY] = it }
        }
    }

    suspend fun setLastBackupTimestamp(timestampMs: Long) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_TIMESTAMP_MS] = timestampMs
        }
    }

    suspend fun setSpacebarBehavior(behavior: SpacebarBehavior) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.SPACEBAR_BEHAVIOR] = behavior.name
            when (behavior) {
                SpacebarBehavior.AUTOCORRECT -> {
                    prefs[Keys.QUICK_PREDICTION_INSERT] = false
                    prefs[Keys.AUTOCORRECT_ENABLED] = true
                }
                SpacebarBehavior.INSERT_PREDICTION -> {
                    prefs[Keys.QUICK_PREDICTION_INSERT] = true
                }
                SpacebarBehavior.PLAIN_SPACE -> {
                    prefs[Keys.QUICK_PREDICTION_INSERT] = false
                    prefs[Keys.AUTOCORRECT_ENABLED] = false
                }
            }
        }
    }

    suspend fun setTranslatorLanguages(sourceLang: String? = null, targetLang: String? = null) {
        context.swiftKeyDataStore.edit { prefs ->
            sourceLang?.takeIf { it.isNotBlank() }?.let { prefs[Keys.TRANSLATE_SOURCE_LANG] = it }
            targetLang?.takeIf { it.isNotBlank() }?.let { prefs[Keys.TRANSLATE_TARGET_LANG] = it }
        }
    }

    suspend fun addBlockedPredictionWord(word: String) {
        val clean = word.trim().lowercase()
        if (clean.isEmpty()) return
        context.swiftKeyDataStore.edit { prefs ->
            val current = (prefs[Keys.BLOCKED_PREDICTION_WORDS] ?: "")
                .split("\n")
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toMutableSet()
            current.add(clean)
            prefs[Keys.BLOCKED_PREDICTION_WORDS] = current.take(400).joinToString("\n")
        }
    }

    suspend fun clearBlockedPredictionWords() {
        context.swiftKeyDataStore.edit { prefs ->
            prefs.remove(Keys.BLOCKED_PREDICTION_WORDS)
        }
    }

    suspend fun setActiveFontStyle(styleId: String) {
        val clean = styleId.trim().ifEmpty { "normal" }
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_FONT_STYLE_ID] = clean
        }
    }

    suspend fun setAmoledPureBlackEnabled(enabled: Boolean) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.AMOLED_PURE_BLACK_ENABLED] = enabled
        }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR_ENABLED] = enabled
        }
    }

    suspend fun setRoundedKeycapsEnabled(enabled: Boolean) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.ROUNDED_KEYCAPS_ENABLED] = enabled
        }
    }

    suspend fun setRamblerVoiceEnabled(enabled: Boolean) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.RAMBLER_VOICE_ENABLED] = enabled
        }
    }

    suspend fun setAutoCheckUpdatesEnabled(enabled: Boolean) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.AUTO_CHECK_UPDATES_ENABLED] = enabled
        }
    }

    suspend fun setUpdateNotificationsEnabled(enabled: Boolean) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.UPDATE_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setLastUpdateCheckTimestamp(timestampMs: Long) {
        context.swiftKeyDataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_TIMESTAMP_MS] = timestampMs
        }
    }
}

