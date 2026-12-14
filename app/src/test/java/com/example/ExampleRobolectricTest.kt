package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.ui.ChanakyaApp
import com.example.voice.AudioFocusRecoveryController
import com.example.voice.AudioRecoveryState
import android.telephony.TelephonyManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app name matches Chanakya`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Chanakya", context.getString(R.string.app_name))
    }

    // Regression #6: Verify call interruption pauses & auto-recovers listening cleanly
    @Test
    fun `bug6 audio focus recovery controller pauses on call and recovers on idle`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var pausedCount = 0
        var recoveredCount = 0
        val controller = AudioFocusRecoveryController(
            context = context,
            onInterruptionPause = { pausedCount++ },
            onRecoveryReady = { recoveredCount++ }
        )

        controller.handleCallState(TelephonyManager.CALL_STATE_RINGING)
        assertEquals(AudioRecoveryState.PAUSED_INCOMING_CALL, controller.state.value)
        assertEquals(1, pausedCount)

        controller.handleCallState(TelephonyManager.CALL_STATE_IDLE)
        assertEquals(AudioRecoveryState.READY, controller.state.value)
        assertEquals(1, recoveredCount)
    }

    @Test
    fun `cuj navigate tabs and stage termux confirmation card`() {
        composeRule.setContent {
            ChanakyaApp()
        }
        composeRule.waitForIdle()

        // Verify Orb console renders
        composeRule.onNodeWithTag("intelligence_orb").assertIsDisplayed()
        composeRule.onNodeWithText("CHANAKYA").assertIsDisplayed()

        // Submit Hinglish command -> Termux confirmation preview card appears
        composeRule.onNodeWithTag("command_input_field").performTextInput("Termux mein python server chalao")
        composeRule.onNodeWithTag("send_command_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("action_confirmation_card").assertIsDisplayed()
        composeRule.onNodeWithTag("cancel_plan_button").performClick()
        composeRule.waitForIdle()

        // Navigate to JEE Focus tab
        composeRule.onNodeWithTag("nav_jee").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("jee_lazy_list").performScrollToNode(hasTestTag("start_focus_button"))
        composeRule.onNodeWithTag("start_focus_button").assertIsDisplayed()

        // Navigate to Memory & OCR tab
        composeRule.onNodeWithTag("nav_memory").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("memory_lazy_list").performScrollToNode(hasTestTag("ocr_pick_image_button"))
        composeRule.onNodeWithTag("ocr_pick_image_button").assertIsDisplayed()

        // Navigate to System & Research tab and run live NLU benchmark
        composeRule.onNodeWithTag("nav_system").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("system_lazy_list").performScrollToNode(hasTestTag("run_benchmark_button"))
        composeRule.onNodeWithTag("run_benchmark_button").performClick()
        composeRule.waitForIdle()
        assertTrue(true)
    }
}
