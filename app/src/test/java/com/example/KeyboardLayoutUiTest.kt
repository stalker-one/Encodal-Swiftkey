package com.example

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.example.keyboard.ui.KeyboardView
import com.example.keyboard.ui.ShiftMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KeyboardLayoutUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun keyboardView_supportsNumbersAndSymbolPages() {
        val typed = mutableListOf<String>()
        composeTestRule.setContent {
            KeyboardView(
                showNumberRow = true,
                onKeyText = { typed.add(it) }
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("kb_number_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_key_5").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("5"), typed)

        // Open primary symbols (?123)
        composeTestRule.onNodeWithTag("kb_key_symbols").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_symbols_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_sym_key_@").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("5", "@"), typed)

        // Switch to extended symbols (=\<)
        composeTestRule.onNodeWithTag("kb_key_symbol_page").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_sym_key_€").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("5", "@", "€"), typed)

        // Return to ABC letters
        composeTestRule.onNodeWithTag("kb_key_symbols").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_key_rows").assertIsDisplayed()
    }

    @Test
    fun keyboardView_handlesShiftOffOnceAndCapsLockStates() {
        val typed = mutableListOf<String>()
        var shiftState by mutableStateOf(ShiftMode.OFF)

        composeTestRule.setContent {
            KeyboardView(
                shiftMode = shiftState,
                onShiftModeChange = { shiftState = it },
                onKeyText = { typed.add(it) }
            )
        }
        composeTestRule.waitForIdle()

        // OFF -> lowercase 'a'
        composeTestRule.onNodeWithContentDescription("Shift off").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_key_letter_a").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("a"), typed)

        // Tap Shift -> ONCE -> uppercase 'A' then auto-reverts to OFF -> lowercase 'b'
        composeTestRule.onNodeWithTag("kb_key_shift").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ShiftMode.ONCE, shiftState)
        composeTestRule.onNodeWithContentDescription("Shift on").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_key_letter_a").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ShiftMode.OFF, shiftState)
        composeTestRule.onNodeWithTag("kb_key_letter_b").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("a", "A", "b"), typed)

        // Tap Shift twice -> CAPS_LOCK -> stays uppercase for multiple letters
        composeTestRule.onNodeWithTag("kb_key_shift").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_key_shift").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ShiftMode.CAPS_LOCK, shiftState)
        composeTestRule.onNodeWithContentDescription("Caps lock active").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_key_letter_b").performClick()
        composeTestRule.onNodeWithTag("kb_key_letter_c").performClick()
        composeTestRule.waitForIdle()
        assertEquals(ShiftMode.CAPS_LOCK, shiftState)
        assertEquals(listOf("a", "A", "b", "B", "C"), typed)
        composeTestRule.onNodeWithText("C").assertIsDisplayed()
    }

    @Test
    fun keyboardView_emitsSwipePathAndRendersVisualTrail() {
        val capturedSwipes = mutableListOf<List<Offset>>()

        composeTestRule.setContent {
            KeyboardView(
                swipeEnabled = true,
                onSwipePathFinished = { capturedSwipes.add(it) }
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("kb_key_rows").performTouchInput {
            down(Offset(width * 0.15f, height * 0.25f))
            moveBy(Offset(width * 0.22f, height * 0.10f))
            moveBy(Offset(width * 0.22f, -height * 0.05f))
            moveBy(Offset(width * 0.22f, height * 0.15f))
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_swipe_trail_canvas").assertIsDisplayed()

        composeTestRule.onNodeWithTag("kb_key_rows").performTouchInput {
            up()
        }
        composeTestRule.waitForIdle()

        assertEquals(1, capturedSwipes.size)
        assertTrue(capturedSwipes.first().size >= 4)
        assertTrue(capturedSwipes.first().all { it.x in 0f..1f && it.y in 0f..1f })
    }

    @Test
    fun keyboardView_togglesNumberAndAlternateSymbolRowsSmoothly() {
        val typed = mutableListOf<String>()
        var showNumbers by mutableStateOf(false)
        var showAltSymbols by mutableStateOf(false)

        composeTestRule.setContent {
            KeyboardView(
                showNumberRow = showNumbers,
                showAlternateSymbolRow = showAltSymbols,
                onKeyText = { typed.add(it) }
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("kb_number_row").assertDoesNotExist()
        composeTestRule.onNodeWithTag("kb_alt_symbol_row").assertDoesNotExist()

        showNumbers = true
        showAltSymbols = true
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("kb_number_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_alt_symbol_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_alt_sym_key_@").performClick()
        composeTestRule.onNodeWithTag("kb_key_7").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("@", "7"), typed)
    }

    @Test
    fun keyboardView_supportsZeroAndFiveHundredMsLongPressDelaysForFastTaps() {
        val typed = mutableListOf<String>()
        var delayMs by mutableStateOf(0)

        composeTestRule.setContent {
            KeyboardView(
                longPressDelayMs = delayMs,
                shiftMode = ShiftMode.OFF,
                onKeyText = { typed.add(it) }
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("kb_key_letter_a").performClick()
        composeTestRule.waitForIdle()

        delayMs = 500
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_key_letter_s").performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf("a", "s"), typed)
    }

    @Test
    fun soundAndVibrationCard_updatesLongPressDelayViaPresetChips() {
        var selectedDelay by mutableStateOf(300)
        composeTestRule.setContent {
            com.example.ui.theme.EncodalSwiftKeyTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    com.example.ui.screens.SoundAndVibrationSettingsCard(
                        prefs = com.example.data.prefs.KeyboardPreferences(longPressDelayMs = selectedDelay),
                        onToggleHaptic = {},
                        onToggleSound = {},
                        onHapticLevelChange = {},
                        onSoundVolumeChange = {},
                        onLongPressDelayChange = { selectedDelay = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_long_press_preset_0")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, selectedDelay)

        composeTestRule.onNodeWithTag("settings_long_press_preset_500")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(500, selectedDelay)
    }

    @Test
    fun settingsScreen_supportsLiveSearchFilteringAndAccountDiagnostics() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.example.ui.SwiftKeyViewModel(app)
        composeTestRule.setContent {
            com.example.ui.theme.EncodalSwiftKeyTheme {
                com.example.ui.screens.SettingsScreen(
                    viewModel = vm,
                    cloudSyncViewModel = null,
                    isFirebaseAvailable = true,
                    userDisplayName = null,
                    userEmail = null,
                    onSignOut = {},
                    onNavigateToThemes = {},
                    onNavigateToLanguages = {},
                    onOpenUpdateModal = {},
                    onShowSnackbar = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_hub_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_hub_account").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_search_input").assertIsDisplayed()

        // Search filters down to matching sections & quick toggles
        composeTestRule.onNodeWithTag("settings_search_input").performTextInput("delay")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_hub_sound_vibration").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_hub_themes").assertDoesNotExist()

        // Clear search and verify Account -> Backup & Sync controls + App Check diagnostics card
        composeTestRule.onNodeWithTag("settings_search_input").performTextReplacement("")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_hub_account").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("account_backups_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_predictions_toggle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_pinned_clips_toggle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_wifi_only_toggle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("copy_between_devices_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("clipboard_sync_toggle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("swiftkey_file_backup_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_import_vocab_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_import_clips_btn").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_app_check_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_refresh_app_check_btn")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_enter_debug_token_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_copy_debug_token_btn").assertDoesNotExist()
    }

    @Test
    fun translatorPanel_hidesInsertAndReplaceWhenInputIsEmptyAndShowsWhenTyped() {
        var editorText by mutableStateOf("")
        var translatedOutput by mutableStateOf("آپ کا شکریہ")
        val theme = com.example.keyboard.model.KeyboardThemeCatalog.allThemes.first()

        composeTestRule.setContent {
            com.example.keyboard.ui.TranslatorInlinePanel(
                theme = theme,
                currentEditorText = editorText,
                sourceLang = "English (US)",
                targetLang = "Urdu",
                preferFreeGoogle = true,
                liveBarEnabled = false,
                aiOutput = translatedOutput,
                isLoading = false,
                errorMessage = null,
                onSourceLangChange = {},
                onTargetLangChange = {},
                onTogglePreferFreeGoogle = {},
                onToggleLiveBar = {},
                onTranslate = { txt, _, _, _ ->
                    if (txt.isBlank()) translatedOutput = ""
                },
                onInsertOutput = {},
                onReplaceEditorText = {},
                onClose = {}
            )
        }
        composeTestRule.waitForIdle()

        // Even if stale output is passed while input is empty, Replace/Insert must stay hidden
        composeTestRule.onNodeWithTag("kb_translate_insert").assertDoesNotExist()
        composeTestRule.onNodeWithTag("kb_translate_replace").assertDoesNotExist()

        // Once non-empty text is entered and output is available, Insert/Replace appear
        editorText = "Thank you"
        translatedOutput = "آپ کا شکریہ"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_translate_insert").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_translate_replace").assertIsDisplayed()
    }

    @Test
    fun keyboardSurface_hidesQuickPasteDuringTranslateAndHidesLiveInsertWhenEmpty() {
        var editorText by mutableStateOf("")
        var liveOutput by mutableStateOf("آپ کا")
        val sampleClip = com.example.data.local.ClipboardItemEntity(
            id = 1L,
            text = "Copied sample clip",
            isPinned = false,
            createdAt = 1_000L
        )

        composeTestRule.setContent {
            com.example.keyboard.ui.SwiftKeyKeyboardSurface(
                prefs = com.example.data.prefs.KeyboardPreferences(
                    showLastClipOnPredictionBar = true,
                    translateTargetLanguage = "Urdu"
                ),
                predictions = com.example.keyboard.engine.PredictionResult(
                    left = "I",
                    center = "the",
                    right = "you",
                    isActivelyTyping = false
                ),
                currentEditorText = editorText,
                clipboardItems = listOf(sampleClip),
                recentCopiedText = sampleClip.text,
                topLearnedEmojis = listOf("👍"),
                copilotOutput = liveOutput,
                copilotLoading = false,
                copilotError = null,
                isVoiceListening = false,
                letterRows = listOf(
                    listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                    listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                    listOf("z", "x", "c", "v", "b", "n", "m")
                ),
                callbacks = testKeyboardCallbacks(
                    onTranslateText = { txt, _, _, _ -> if (txt.isBlank()) liveOutput = "" }
                )
            )
        }
        composeTestRule.waitForIdle()

        // Quick-paste chip is visible on normal prediction bar when not typing
        composeTestRule.onNodeWithTag("kb_pred_quick_paste").assertIsDisplayed()

        // Open Live Translate via toolbar button -> Quick-paste disappears, Insert hidden while empty
        composeTestRule.onNodeWithTag("kb_tool_translate").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_live_translate_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_pred_quick_paste").assertDoesNotExist()
        composeTestRule.onNodeWithTag("kb_live_translate_insert").assertDoesNotExist()

        // Type into Live Translate input and produce output -> Insert becomes visible, Quick-paste remains hidden
        composeTestRule.onNodeWithTag("kb_live_translate_input").performTextInput("Hello")
        liveOutput = "سلام"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_live_translate_insert").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_pred_quick_paste").assertDoesNotExist()
    }

    @Test
    fun keyboardView_urduLayoutHidesShiftAndShows123Key() {
        composeTestRule.setContent {
            KeyboardView(
                letterRows = listOf(
                    listOf("ق", "و", "ع", "ر", "ت", "ے", "ء", "ی", "ہ", "پ"),
                    listOf("ا", "س", "د", "ف", "گ", "ھ", "ج", "ک", "ل"),
                    listOf(";", "-", "ز", "ش", "چ", "ط", "ب", "ن", "م")
                ),
                isUrduLayout = true,
                activeLanguageLabel = "اردو"
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("kb_key_shift").assertDoesNotExist()
        composeTestRule.onNodeWithText("123").assertIsDisplayed()
        composeTestRule.onNodeWithText("ق").assertIsDisplayed()
        composeTestRule.onNodeWithText("پ").assertIsDisplayed()
    }

    @Test
    fun soundAndVibrationCard_selectsMechanicalSoundProfile() {
        var selectedProfile by mutableStateOf("thocky")
        composeTestRule.setContent {
            com.example.ui.theme.EncodalSwiftKeyTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    com.example.ui.screens.SoundAndVibrationSettingsCard(
                        prefs = com.example.data.prefs.KeyboardPreferences(
                            soundOnKeypress = true,
                            soundProfile = selectedProfile
                        ),
                        onToggleHaptic = {},
                        onToggleSound = {},
                        onHapticLevelChange = {},
                        onSoundVolumeChange = {},
                        onLongPressDelayChange = {},
                        onSoundProfileChange = { selectedProfile = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_sound_profile_thocky").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_sound_profile_clicky").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("clicky", selectedProfile)

        composeTestRule.onNodeWithTag("settings_sound_profile_soft").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("soft", selectedProfile)
    }

    @Test
    fun appUpdateModal_transitionsThroughInAppDownloadAndInstallStates() {
        val sampleRelease = com.example.update.ReleaseUpdateInfo(
            tagName = "v2.0",
            title = "Encodal SwiftKey 2.0",
            whatsNewBody = "Faster typing and mechanical switch audio.",
            htmlUrl = "https://github.com/example/encodal/releases/tag/v2.0",
            publishedDate = "2026-12-31",
            apkAssetName = "encodal-v2.0.apk",
            apkDownloadUrl = "https://github.com/example/encodal/releases/download/v2.0/encodal-v2.0.apk",
            apkSizeBytes = 10_000_000L,
            isNewerThanCurrent = true
        )
        var dlState by mutableStateOf<com.example.ui.components.ApkDownloadUiState>(
            com.example.ui.components.ApkDownloadUiState.Idle
        )
        var downloadTriggered = false
        var installTriggeredPath: String? = null

        composeTestRule.setContent {
            com.example.ui.theme.EncodalSwiftKeyTheme {
                com.example.ui.components.AppUpdateModal(
                    configuredRepoSlug = "example/encodal",
                    updateState = com.example.ui.components.UpdateCheckUiState.Available(sampleRelease),
                    apkDownloadState = dlState,
                    onSaveAndCheckRepo = {},
                    onStartInAppDownload = { downloadTriggered = true },
                    onInstallDownloadedApk = { installTriggeredPath = it },
                    onDismiss = {},
                    onShowSnackbar = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("update_modal_download_apk_btn").performScrollTo().performClick()
        assertTrue(downloadTriggered)

        dlState = com.example.ui.components.ApkDownloadUiState.Downloading(
            fileName = "encodal-v2.0.apk",
            bytesDownloaded = 5_000_000L,
            totalBytes = 10_000_000L
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("update_modal_download_progress_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("update_modal_cancel_download_btn").performScrollTo().assertIsDisplayed()

        dlState = com.example.ui.components.ApkDownloadUiState.ReadyToInstall(
            fileName = "encodal-v2.0.apk",
            filePath = "/tmp/encodal-v2.0.apk",
            sizeBytes = 10_000_000L,
            isMatchingPackage = true,
            archiveVersionName = "2.0"
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("update_modal_install_apk_btn").performScrollTo().performClick()
        assertEquals("/tmp/encodal-v2.0.apk", installTriggeredPath)

        dlState = com.example.ui.components.ApkDownloadUiState.NeedsInstallPermission(
            fileName = "encodal-v2.0.apk",
            filePath = "/tmp/encodal-v2.0.apk"
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("update_modal_allow_install_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun emojiDrawer_rendersSwipeablePagerAndKitchenStickerMixerTab() {
        val theme = com.example.keyboard.model.KeyboardThemeCatalog.allThemes.first()
        composeTestRule.setContent {
            com.example.keyboard.ui.EmojiGifStickerPanel(
                theme = theme,
                topLearnedEmojis = listOf("😂", "🔥"),
                onEmojiTap = {},
                onStickerTap = {},
                onKaomojiTap = {},
                onSendKitchenSticker = { _, _ -> },
                onBackspace = {},
                onClose = {}
            )
        }
        composeTestRule.waitForIdle()

        // Swipeable HorizontalPager renders Recent initially and bottom bar switches category page
        composeTestRule.onNodeWithTag("kb_emoji_pager").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_emoji_page_label").assertIsDisplayed()
        composeTestRule.onNodeWithText("Recent & Frequent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_emoji_cat_4").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Nature").assertIsDisplayed()

        // Open Kitchen sticker mixer tab and verify preview, styles & send button
        composeTestRule.onNodeWithTag("kb_rich_tab_6").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_emoji_kitchen_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_kitchen_preview_image").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_kitchen_shuffle_btn").performClick()
        composeTestRule.onNodeWithTag("kb_kitchen_send_btn").assertIsDisplayed()
    }

    @Test
    fun updateModal_displaysLiveDownloadSpeedAndAutoCheckSwitch() {
        val sampleRelease = com.example.update.ReleaseUpdateInfo(
            tagName = "v2.5.0",
            title = "Speed Update",
            whatsNewBody = "Faster updates",
            htmlUrl = "https://github.com/example/repo/releases/tag/v2.5.0",
            publishedDate = "2026-12-31",
            apkAssetName = "encodal-v2.5.0.apk",
            apkDownloadUrl = "https://github.com/example/repo/releases/download/v2.5.0/encodal-v2.5.0.apk",
            apkSizeBytes = 10_000_000L,
            isNewerThanCurrent = true
        )
        var autoCheck = true
        composeTestRule.setContent {
            com.example.ui.components.AppUpdateModal(
                configuredRepoSlug = "example/repo",
                updateState = com.example.ui.components.UpdateCheckUiState.Available(sampleRelease),
                apkDownloadState = com.example.ui.components.ApkDownloadUiState.Downloading(
                    fileName = "encodal-v2.5.0.apk",
                    bytesDownloaded = 5_000_000L,
                    totalBytes = 10_000_000L,
                    speedBytesPerSec = 1_250_000L
                ),
                autoCheckUpdatesEnabled = autoCheck,
                onToggleAutoCheckUpdates = { autoCheck = it },
                onSaveAndCheckRepo = {},
                onDismiss = {},
                onShowSnackbar = {}
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("update_modal_auto_check_switch").assertIsDisplayed().performClick()
        assertFalse(autoCheck)
        composeTestRule.onNodeWithTag("update_modal_download_speed_text").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun fancyFontsInlinePanel_filtersAndSelectsFontStyle() {
        val theme = com.example.keyboard.model.KeyboardThemeCatalog.allThemes.first()
        var chosenStyle by mutableStateOf("normal")
        composeTestRule.setContent {
            com.example.keyboard.ui.FancyFontsInlinePanel(
                theme = theme,
                activeStyleId = chosenStyle,
                onSelectStyle = { chosenStyle = it },
                onClose = {}
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("kb_fonts_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_fonts_search_input").performTextInput("Bold")
        composeTestRule.waitForIdle()
        val firstBold = com.example.keyboard.model.FancyFontCatalog.styles.first {
            it.name.contains("Bold", ignoreCase = true)
        }
        composeTestRule.onNodeWithTag("kb_font_item_${firstBold.id}").performClick()
        composeTestRule.waitForIdle()
        assertEquals(firstBold.id, chosenStyle)
        composeTestRule.onNodeWithTag("kb_fonts_reset_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals("normal", chosenStyle)
    }

    @Test
    fun keyboardSurface_displaysGeminiRamblerLiveTranscriptAndFillerBadge() {
        var listening by mutableStateOf(true)
        var refining by mutableStateOf(false)
        composeTestRule.setContent {
            com.example.keyboard.ui.SwiftKeyKeyboardSurface(
                prefs = com.example.data.prefs.KeyboardPreferences(),
                predictions = com.example.keyboard.engine.PredictionResult("The", "I", "Hey"),
                currentEditorText = "",
                clipboardItems = emptyList(),
                topLearnedEmojis = emptyList(),
                copilotOutput = "",
                copilotLoading = false,
                copilotError = null,
                isVoiceListening = listening,
                isVoiceRefining = refining,
                liveVoiceTranscript = "Let's meet at five",
                liveFillersRemovedCount = 2,
                liveRemovedFillers = listOf("uh", "um"),
                letterRows = listOf(listOf("q", "w", "e"), listOf("a", "s", "d")),
                callbacks = testKeyboardCallbacks()
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_voice_status_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_voice_waveform").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_voice_filler_status_row").assertIsDisplayed()
        composeTestRule.onNodeWithText("Voice Typing • Listening...").assertIsDisplayed()
        composeTestRule.onNodeWithText("Removed 'uh', 'um' live — transcript cleaned automatically").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_voice_partial_transcript").assertIsDisplayed()
        composeTestRule.onNodeWithText("Let's meet at five").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_voice_fillers_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 fillers removed").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_voice_stop_btn").assertIsDisplayed()

        // Transition to AI voice polishing state
        listening = false
        refining = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_voice_waveform").assertIsDisplayed()
        composeTestRule.onNodeWithText("Voice Typing • Polishing...").assertIsDisplayed()
        composeTestRule.onNodeWithText("Polishing grammar & punctuation • 2 fillers cleaned").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_voice_stop_btn").assertDoesNotExist()
    }

    @Test
    fun keyboardSurface_doesNotShowSavedClipboardItemsAsQuickPasteSuggestion() {
        val savedPinnedClip = com.example.data.local.ClipboardItemEntity(
            id = 99L,
            text = "Saved old pinned note",
            isPinned = true,
            createdAt = 1_000L
        )
        val recentUnpinned = com.example.data.local.ClipboardItemEntity(
            id = 100L,
            text = "Recent snippet note",
            isPinned = false,
            createdAt = System.currentTimeMillis() - 60_000L
        )
        var clips by mutableStateOf(listOf(savedPinnedClip))
        var activeCopied by mutableStateOf<String?>(null)
        var pastedText: String? = null

        composeTestRule.setContent {
            com.example.keyboard.ui.SwiftKeyKeyboardSurface(
                prefs = com.example.data.prefs.KeyboardPreferences(showLastClipOnPredictionBar = true),
                predictions = com.example.keyboard.engine.PredictionResult("I", "the", "you", isActivelyTyping = false),
                currentEditorText = "",
                clipboardItems = clips,
                recentCopiedText = activeCopied,
                topLearnedEmojis = emptyList(),
                copilotOutput = "",
                copilotLoading = false,
                copilotError = null,
                isVoiceListening = false,
                letterRows = listOf(listOf("q", "w", "e"), listOf("a", "s", "d")),
                callbacks = testKeyboardCallbacks(onPasteClipboard = { pastedText = it })
            )
        }
        composeTestRule.waitForIdle()
        // Saved/pinned clip must NOT appear when nothing is actively copied
        composeTestRule.onNodeWithTag("kb_pred_quick_paste").assertDoesNotExist()

        // Actively copied link MUST appear with clean preview alongside recent unpinned clipboard snippets
        clips = listOf(savedPinnedClip, recentUnpinned)
        activeCopied = "https://github.com/stalker-one/Encodal-Swiftkey"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_clipboard_candidate_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_pred_quick_paste").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Paste copied link").assertIsDisplayed()
        composeTestRule.onNodeWithText("github.com/stalker-one/Enco…").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kb_pred_quick_paste").performClick()
        assertEquals("https://github.com/stalker-one/Encodal-Swiftkey", pastedText)

        composeTestRule.onNodeWithTag("kb_recent_clip_chip_0").assertIsDisplayed().performClick()
        assertEquals("Recent snippet note ", pastedText)

        // Switching to Words restores prediction slots cleanly
        composeTestRule.onNodeWithTag("kb_clip_strip_show_words").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kb_pred_center").assertIsDisplayed()
    }

    private fun testKeyboardCallbacks(
        onTranslateText: (text: String, sourceLang: String, targetLang: String, preferFreeGoogle: Boolean) -> Unit = { _, _, _, _ -> },
        onPasteClipboard: (String) -> Unit = {}
    ) = com.example.keyboard.ui.KeyboardCallbacks(
        onKeyText = {},
        onBackspace = {},
        onBackspaceWord = {},
        onEnter = {},
        onSpace = {},
        onPredictionClick = {},
        onEmojiClick = {},
        onStickerClick = {},
        onSwipePathFinished = {},
        onCycleLanguage = {},
        onVoiceClick = {},
        onArrowKey = {},
        onOpenThemesHub = {},
        onAskCopilot = {},
        onRewriteTone = { _, _ -> },
        onComposeDraft = { _, _ -> },
        onTranslateText = onTranslateText,
        onReplaceEditorText = {},
        onSelectAll = {},
        onCopyAll = {},
        onCutAll = {},
        onMoveCursorHome = {},
        onMoveCursorEnd = {},
        onMoveToolbarItem = { _, _ -> },
        onToggleToolbarItem = {},
        onResetToolbarOrder = {},
        onPasteClipboard = onPasteClipboard,
        onToggleClipboardPin = {},
        onDeleteClipboard = {},
        onClearUnpinnedClipboard = {},
        onHeightChange = {},
        onLayoutChange = {},
        onKeyRowPresetChange = {},
        onToggleNumberRow = {},
        onToggleArrows = {},
        onToggleQuickEmojiStrip = {}
    )
}

