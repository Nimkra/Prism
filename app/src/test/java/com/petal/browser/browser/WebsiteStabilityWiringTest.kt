package com.petal.browser.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Source-level guards for the crash/history/runtime fixes (no device needed). */
class WebsiteStabilityWiringTest {

    private fun src(path: String): String {
        val base = "src/main/java/com/petal/browser/"
        val f = File(base + path).takeIf { it.exists() } ?: File("app/$base$path")
        assertTrue("$path must exist", f.exists())
        return f.readText()
    }

    @Test
    fun glassHeaderLayoutNeverForcesInfiniteContentHeight() {
        val t = src("ui/components/ExpressiveHeader.kt")
        assertTrue(t.contains("hasBoundedHeight"))
        assertFalse(t.contains("Constraints(w, w, contentHeight, contentHeight))\n        layout(w, constraints.maxHeight)"))
    }

    @Test
    fun normalNavigationHistoryIsNotPersisted() {
        val engineStore = src("engine/gecko/PetalEngineStore.kt")
        assertTrue(engineStore.contains("historyTrackingDelegate = null"))
        assertFalse(engineStore.contains("feature.session.HistoryDelegate"))

        val controller = src("browser/PetalTabViewController.kt")
        assertTrue(controller.contains("GeckoResult.fromValue(false)"))
        assertFalse(src("database/HistoryBookmarkRepository.kt").contains("fun listHistory("))
        assertFalse(src("database/HistoryBookmarkRepository.kt").contains("fun addHistory("))
    }

    @Test
    fun tabNavigationHistoryRemainsAvailable() {
        val tabHistory = src("browser/PetalTabHistoryState.kt")
        assertTrue(tabHistory.contains("data class Entry"))
        assertTrue(tabHistory.contains("data class TabHistory"))
        assertTrue(tabHistory.contains("fun update("))
    }

    @Test
    fun contentTrackingOnlyUnderStrictAndAboutConfigDebugOnly() {
        val t = src("engine/gecko/PetalGeckoRuntime.kt")
        assertTrue(t.contains(".aboutConfigEnabled(isDebug)"))
        assertFalse(t.contains("ContentBlocking.AntiTracking.CONTENT or ContentBlocking.AntiTracking.STP"))
    }
}
