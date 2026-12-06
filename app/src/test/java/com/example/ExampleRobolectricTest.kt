package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app launches switches between French and English creates task and opens settings`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("PRIORITIS", context.getString(R.string.app_name))

        composeTestRule.waitForIdle()
        // Verify dashboard launched cleanly
        composeTestRule.onNodeWithTag("create_task_fab").assertIsDisplayed()

        // Toggle language to French and verify French UI renders immediately
        composeTestRule.onNodeWithTag("hero_language_switch_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Réglages").assertIsDisplayed()

        // Open task editor, test Date Picker dialog, enter a title, and save
        composeTestRule.onNodeWithTag("create_task_fab").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pick_date_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Valider").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("editor_title_input").performScrollTo().performTextInput("Appeler le médecin")
        composeTestRule.onNodeWithTag("editor_save_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithText("1").fetchSemanticsNodes().isNotEmpty()
        }

        // Navigate to Settings tab and switch back to English
        composeTestRule.onNodeWithTag("nav_tab_setup").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("language_option_en").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("PRIORITIS Settings").assertIsDisplayed()
    }
}
