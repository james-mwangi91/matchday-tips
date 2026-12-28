package com.matchdaytips.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.matchdaytips.app.data.parseConfig
import com.matchdaytips.app.data.parseTips
import com.matchdaytips.app.notify.Reminder
import com.matchdaytips.app.ui.AppScreen
import com.matchdaytips.app.ui.MatchdayTheme
import com.matchdaytips.app.ui.UiState
import com.matchdaytips.app.ui.shortCode
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.util.TimeZone

/**
 * Renders the real screens with sample data into PNGs under build/screenshots,
 * and taps through the main controls.
 * Run: ./gradlew recordRoborazziDebug
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h800dp-xhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @Before fun nairobi() = TimeZone.setDefault(TimeZone.getTimeZone("Africa/Nairobi"))

    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private val config = parseConfig(res("sample_config.json"))
    private val quiet = UiState(tips = parseTips(res("sample_tips.json")), config = config)
    private val matchday = UiState(tips = parseTips(res("sample_matchday.json")), config = config)
    private val quietNow = Instant.parse("2026-12-28T13:13:00Z")
    private val matchNow = Instant.parse("2026-12-12T16:20:00Z")

    private val fakeAd: @Composable (String) -> Unit = {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(320.dp, 50.dp).background(Color.White).border(1.dp, Color.LightGray), contentAlignment = Alignment.Center) {
                Text("Ad banner (320 × 50)", color = Color.DarkGray)
            }
        }
    }

    private fun show(state: UiState, dark: Boolean, tab: Int, slip: String = "multi", expand: Boolean = false) {
        val now = if (state === matchday) matchNow else quietNow
        compose.setContent {
            var isDark by remember { mutableStateOf(dark) }
            var reminders by remember { mutableStateOf(emptySet<Reminder>()) }
            MatchdayTheme(isDark) {
                AppScreen(
                    state, onRefresh = {}, adSlot = fakeAd, dark = isDark, onDark = { isDark = it }, now = now,
                    reminders = reminders,
                    onRemind = { reminders = if (reminders.containsAll(it)) reminders - it.toSet() else reminders + it },
                    initialTab = tab, initialSlip = slip, expandAll = expand,
                )
            }
        }
    }

    private fun save(name: String) = compose.onRoot().captureRoboImage("build/screenshots/$name.png")

    private fun shot(name: String, state: UiState, dark: Boolean, tab: Int, slip: String = "multi", expand: Boolean = false) {
        show(state, dark, tab, slip, expand)
        save(name)
    }

    @Test fun tipsDark() = shot("tips_dark", quiet, true, 0)
    @Test fun tipsLight() = shot("tips_light", quiet, false, 0)
    @Test fun watchQuietDark() = shot("watch_quiet_dark", quiet, true, 1)
    @Test fun watchQuietLight() = shot("watch_quiet_light", quiet, false, 1)
    @Test fun watchLiveDark() = shot("watch_live_dark", matchday, true, 1)
    @Test fun watchLiveLight() = shot("watch_live_light", matchday, false, 1)
    @Test fun resultsDark() = shot("results_dark", quiet, true, 2)
    @Test fun resultsLight() = shot("results_light", quiet, false, 2)

    @Test fun slipBarDark() = slipBar(true, "slip_dark")
    @Test fun slipBarLight() = slipBar(false, "slip_light")

    private fun slipBar(dark: Boolean, name: String) {
        show(quiet, dark, 0)
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(5)
        compose.onNodeWithText("Multibet • 7 games").assertIsDisplayed()
        save(name)
    }

    @Config(qualifiers = "w393dp-h1900dp-xhdpi")
    @Test fun tipsInfoOpen() = shot("tips_info_open_dark", quiet, true, 0, slip = "safe", expand = true)

    @Config(qualifiers = "w393dp-h1700dp-xhdpi")
    @Test fun resultsOpenDark() = shot("results_open_dark", quiet, true, 2, expand = true)

    @Config(qualifiers = "w393dp-h1700dp-xhdpi")
    @Test fun resultsOpenLight() = shot("results_open_light", quiet, false, 2, expand = true)

    @Config(qualifiers = "w320dp-h1100dp-xhdpi")
    @Test fun smallTips() = shot("small_tips", quiet, true, 0)

    @Config(qualifiers = "w320dp-h1100dp-xhdpi")
    @Test fun smallWatch() = shot("small_watch", quiet, false, 1)

    @Config(qualifiers = "w320dp-h1100dp-xhdpi")
    @Test fun smallLive() = shot("small_live", matchday, true, 1)

    @Config(qualifiers = "w320dp-h1100dp-xhdpi")
    @Test fun smallResults() = shot("small_results", quiet, false, 2)

    // ---- Tapping ----

    @Test fun themeSwitch() {
        show(quiet, true, 2)
        compose.onNodeWithContentDescription("Switch to light mode").performClick()
        compose.onNodeWithContentDescription("Switch to dark mode").assertIsDisplayed()
    }

    @Config(qualifiers = "w393dp-h1700dp-xhdpi")
    @Test fun resultOpensAndCloses() {
        show(quiet, true, 2)
        assertEquals(0, compose.onAllNodesWithText("Santa Clara vs CF Estrela").fetchSemanticsNodes().size)
        compose.onAllNodesWithText("2 Odds").fetchSemanticsNodes().let { check(it.size >= 2) }
        compose.onNodeWithText("1 of 1 won • odds 1.89").performClick()
        compose.onNodeWithText("Santa Clara vs CF Estrela").assertIsDisplayed()
        compose.onNodeWithText("1 of 1 won • odds 1.89").performClick()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText("Santa Clara vs CF Estrela").fetchSemanticsNodes().size)
    }

    @Test fun tabsSlipsAndSchedule() {
        show(quiet, true, 0)
        compose.onNodeWithText("Safe Picks").performClick()
        compose.onNodeWithText("3-5 games • total odds 3-5").assertIsDisplayed()
        compose.onNodeWithText("Watch").performClick()
        compose.onNodeWithText("Notify Me When Live").performClick()
        compose.onNodeWithText("Reminders on").assertIsDisplayed()
        compose.onNodeWithText("View Full Schedule").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Real Madrid"))
        compose.onNodeWithText("Real Madrid").assertIsDisplayed()
    }

    @Test fun shortCodes() {
        assertEquals(listOf("LEE", "ARS", "MCI", "MUN", "RMA", "TOT"),
            listOf("Leeds United", "Arsenal", "Manchester City", "Manchester United", "Real Madrid", "Tottenham Hotspur").map(::shortCode))
    }

    @Test fun watchFilters() {
        show(matchday, true, 1)
        compose.onNodeWithText("Upcoming").performClick()
        assertEquals(0, compose.onAllNodesWithText("LIVE").fetchSemanticsNodes().size)
        compose.onAllNodesWithText("Notify").onFirst().performClick()
        compose.onNodeWithText("Reminder on").assertIsDisplayed()
    }
}
