package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun readAppNameAndCopyrightFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("AirMouse", context.getString(R.string.app_name))
        assertEquals("© 2026 Jashed", context.getString(R.string.copyright_notice))
    }

    @Test
    fun localizedBengaliResourcesLoadCleanly() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(base.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("bn"))
        }
        val bnContext = base.createConfigurationContext(config)
        assertEquals("ট্র্যাকপ্যাড", bnContext.getString(R.string.tab_trackpad))
    }

    @Test
    fun navigateAllScreensAndActivityResultScreensWithoutCrash() {
        // Overview screen
        composeRule.onNodeWithTag("mode_bluetooth_tile").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_list")
            .performScrollToNode(hasTestTag("quick_trackpad_card"))
        composeRule.onNodeWithTag("quick_trackpad_card").assertIsDisplayed()

        // Navigate to Devices (uses rememberLauncherForActivityResult)
        composeRule.onNodeWithTag("nav_devices").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wifi_discover_button").assertIsDisplayed()

        // Navigate to Trackpad
        composeRule.onNodeWithTag("nav_trackpad").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("trackpad_surface").assertIsDisplayed()

        // Navigate to Keyboard
        composeRule.onNodeWithTag("nav_keyboard").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("keyboard_send_button").assertIsDisplayed()

        // Navigate to Presentation
        composeRule.onNodeWithTag("nav_present").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("present_next_button").assertIsDisplayed()

        // Navigate back to Overview -> Shortcuts & PC Remote & TV Remote & Air Mouse
        composeRule.onNodeWithTag("nav_overview").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("overview_list")
            .performScrollToNode(hasTestTag("quick_shortcuts_card"))
        composeRule.onNodeWithTag("quick_shortcuts_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_shortcut_button").assertIsDisplayed()

        composeRule.onNodeWithTag("top_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overview_list")
            .performScrollToNode(hasTestTag("quick_pcremote_card"))
        composeRule.onNodeWithTag("quick_pcremote_card").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("top_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overview_list")
            .performScrollToNode(hasTestTag("quick_tv_card"))
        composeRule.onNodeWithTag("quick_tv_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tv_ok_button").assertIsDisplayed()

        composeRule.onNodeWithTag("top_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overview_list")
            .performScrollToNode(hasTestTag("quick_airmouse_card"))
        composeRule.onNodeWithTag("quick_airmouse_card").performClick()
        composeRule.waitForIdle()

        // Navigate to TV Apps, Media Cast, Mirroring, Diagnostics
        composeRule.onNodeWithTag("top_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overview_list")
            .performScrollToNode(hasTestTag("quick_tv_apps_card"))
        composeRule.onNodeWithTag("quick_tv_apps_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("add_tv_app_button").assertIsDisplayed()

        composeRule.onNodeWithTag("top_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overview_list")
            .performScrollToNode(hasTestTag("quick_cast_card"))
        composeRule.onNodeWithTag("quick_cast_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cast_pick_photo_button").assertIsDisplayed()

        composeRule.onNodeWithTag("top_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overview_list")
            .performScrollToNode(hasTestTag("quick_mirroring_card"))
        composeRule.onNodeWithTag("quick_mirroring_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("start_mirroring_button").assertIsDisplayed()

        composeRule.onNodeWithTag("top_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("overview_list")
            .performScrollToNode(hasTestTag("quick_diagnostics_card"))
        composeRule.onNodeWithTag("quick_diagnostics_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_refresh_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Navigate to Settings and verify theme toggle + reset button
        composeRule.onNodeWithTag("open_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_dark").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("reset_settings_button"))
        composeRule.onNodeWithTag("reset_settings_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
    }
}
