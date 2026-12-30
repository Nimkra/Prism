package com.petal.browser.feedback

import com.petal.browser.compose.settings.PetalSettingsSearchIndex
import com.petal.browser.compose.settings.SettingsCategory
import org.junit.Assert.*
import org.junit.Test

/**
 * Unit tests for manual diagnostic feedback and its settings search entry.
 */
class PetalFeedbackManagerTest {

    @Test
    fun diagnosticFeedbackFormatting() {
        val body = PetalFeedbackManager.buildDiagnosticFeedbackBody(
            verName = "4.9",
            verCode = 490,
            userComment = "Tab strip flickers",
            buildType = "release",
            osRelease = "15",
            sdkInt = 35,
            manufacturer = "Google",
            model = "Pixel 9"
        )
        assertTrue(body.contains("Tab strip flickers"))
        assertTrue(body.contains("App Version: 4.9 (490)"))
    }

    @Test
    fun searchIndexExposesFeedbackUnderAbout() {
        val items = PetalSettingsSearchIndex.allItems
        assertTrue(items.any { it.id == "about_send_feedback" && it.category == SettingsCategory.ABOUT })
    }
}
