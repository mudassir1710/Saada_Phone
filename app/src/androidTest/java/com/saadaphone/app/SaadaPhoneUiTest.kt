package com.saadaphone.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.saadaphone.app.data.model.defaultFamilyContacts
import com.saadaphone.app.ui.confirmation.ConfirmCallScreen
import com.saadaphone.app.ui.home.HomeScreen
import com.saadaphone.app.ui.theme.SaadaPhoneTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SaadaPhoneUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeScreenDisplaysFourFamilyTilesCallMeAndMic() {
        composeRule.setContent {
            SaadaPhoneTheme {
                HomeScreen(
                    contacts = defaultFamilyContacts(),
                    transientBanner = null,
                    onFamilyTileClick = {},
                    onCallMeClick = {},
                    onMicClick = {},
                    onOpenSettingsUnlocked = {},
                    onDismissBanner = {}
                )
            }
        }

        composeRule.onNodeWithTag("family_tile_0").assertIsDisplayed()
        composeRule.onNodeWithTag("family_tile_1").assertIsDisplayed()
        composeRule.onNodeWithTag("family_tile_2").assertIsDisplayed()
        composeRule.onNodeWithTag("family_tile_3").assertIsDisplayed()
        composeRule.onNodeWithTag("home_call_me_button").assertIsDisplayed()
        composeRule.onNodeWithTag("home_mic_button").assertIsDisplayed()
    }

    @Test
    fun tappingFamilyTileOpensConfirmationAndRedCancelNeverCalls() {
        var callConfirmed = false
        var showConfirm by mutableStateOf(false)
        val contacts = defaultFamilyContacts().mapIndexed { idx, c ->
            if (idx == 0) c.copy(phoneNumber = "+923001234567") else c
        }

        composeRule.setContent {
            SaadaPhoneTheme {
                if (!showConfirm) {
                    HomeScreen(
                        contacts = contacts,
                        transientBanner = null,
                        onFamilyTileClick = { showConfirm = true },
                        onCallMeClick = {},
                        onMicClick = {},
                        onOpenSettingsUnlocked = {},
                        onDismissBanner = {}
                    )
                } else {
                    ConfirmCallScreen(
                        contact = contacts[0],
                        isPlayingAudio = false,
                        fromVoiceMatch = false,
                        onReplayAudio = {},
                        onConfirmCall = { callConfirmed = true },
                        onCancel = { showConfirm = false }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("family_tile_0").performClick()
        composeRule.onNodeWithTag("confirm_call_green_button").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_call_red_cancel").assertIsDisplayed()

        // Cancel with Red button
        composeRule.onNodeWithTag("confirm_call_red_cancel").performClick()
        assertFalse(callConfirmed)
        composeRule.onNodeWithTag("family_tile_0").assertIsDisplayed()
    }

    @Test
    fun fiveSecondLongPressUnlocksSettingsWhileShortPressDoesNot() {
        var unlocked = false

        composeRule.setContent {
            SaadaPhoneTheme {
                HomeScreen(
                    contacts = defaultFamilyContacts(),
                    transientBanner = null,
                    onFamilyTileClick = {},
                    onCallMeClick = {},
                    onMicClick = {},
                    onOpenSettingsUnlocked = { unlocked = true },
                    onDismissBanner = {}
                )
            }
        }

        // Short 1-second press must NOT unlock settings
        composeRule.onNodeWithTag("settings_hold_trigger").performTouchInput {
            down(center)
            advanceEventTime(1_000L)
            up()
        }
        composeRule.waitForIdle()
        assertFalse(unlocked)

        // Full 5.2-second press must unlock settings
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("settings_hold_trigger").performTouchInput {
            down(center)
        }
        composeRule.mainClock.advanceTimeBy(5_200L)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertTrue(unlocked)
    }

    @Test
    fun greenConfirmCallsOnlyAfterExplicitGreenTapAndCallMeDisplaysMessage() {
        var callConfirmed = false
        var smsOpened = false
        var showCallMe by mutableStateOf(false)
        val contact = defaultFamilyContacts()[0].copy(phoneNumber = "+923001234567")

        composeRule.setContent {
            SaadaPhoneTheme {
                if (!showCallMe) {
                    ConfirmCallScreen(
                        contact = contact,
                        isPlayingAudio = false,
                        fromVoiceMatch = false,
                        onReplayAudio = {},
                        onConfirmCall = { callConfirmed = true },
                        onCancel = { showCallMe = true }
                    )
                } else {
                    com.saadaphone.app.ui.confirmation.ConfirmCallMeScreen(
                        recipientName = contact.displayName,
                        recipientNumber = contact.phoneNumber,
                        recipientPhotoPath = null,
                        messageText = "Main theek haan, menu phone kar lo.",
                        isPlayingAudio = false,
                        onReplayAudio = {},
                        onConfirmOpenSms = { smsOpened = true },
                        onCancel = {}
                    )
                }
            }
        }

        assertFalse(callConfirmed)
        composeRule.onNodeWithTag("confirm_call_green_button").performClick()
        assertTrue(callConfirmed)

        composeRule.onNodeWithTag("confirm_call_red_cancel").performClick()
        composeRule.onNodeWithText("\"Main theek haan, menu phone kar lo.\"").assertIsDisplayed()
        assertFalse(smsOpened)
        composeRule.onNodeWithTag("confirm_sms_green_button").performClick()
        assertTrue(smsOpened)
    }
}
