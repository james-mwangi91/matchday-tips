package com.matchdaytips.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.matchdaytips.app.data.parseConfig
import com.matchdaytips.app.data.parseTips
import com.matchdaytips.app.ui.AppScreen
import com.matchdaytips.app.ui.MatchdayTheme
import com.matchdaytips.app.ui.UiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real screens with sample data into PNGs under build/screenshots.
 * Run: ./gradlew recordRoborazziDebug
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h890dp-xxhdpi")
class ScreenshotTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private val state = UiState(tips = parseTips(res("sample_tips.json")), config = parseConfig(res("sample_config.json")))

    private val fakeAd: @Composable (String) -> Unit = {
        Box(Modifier.fillMaxWidth().height(50.dp).background(Color(0xFF2A2F2C)), contentAlignment = Alignment.Center) {
            Text("Ad banner (320 × 50)", color = Color.LightGray)
        }
    }

    private fun shot(name: String, tab: Int = 0, slip: String = "safe", expand: Boolean = false) =
        captureRoboImage("build/screenshots/$name.png") {
            MatchdayTheme { AppScreen(state, onRefresh = {}, adSlot = fakeAd, initialTab = tab, initialSlip = slip, expandAll = expand) }
        }

    @Test fun tipsSafe() = shot("1_tips_safe")
    @Test fun tipsDoubleInfoOpen() = shot("2_tips_double_info_open", slip = "double", expand = true)
    @Test fun tipsMulti() = shot("3_tips_multi", slip = "multi")
    @Test fun watch() = shot("4_watch", tab = 1)
    @Test fun results() = shot("5_results", tab = 2)

    @Config(qualifiers = "w400dp-h2400dp-xxhdpi")
    @Test fun tipsSafeFullPage() = shot("6_tips_safe_full_page")

    @Test fun tipsBanker() = shot("8_tips_banker", slip = "banker", expand = true)

    @Config(qualifiers = "w320dp-h700dp-xhdpi")
    @Test fun tipsSmallPhone() = shot("9_tips_small_phone")

    @Config(qualifiers = "w320dp-h700dp-xhdpi")
    @Test fun resultsSmallPhone() = shot("10_results_small_phone", tab = 2)

    @Config(qualifiers = "w400dp-h2400dp-xhdpi")
    @Test fun resultsOpenFullPage() = shot("11_results_open_full_page", tab = 2, expand = true)

    @Config(qualifiers = "w320dp-h1500dp-xhdpi")
    @Test fun resultsOpenSmallPhone() = shot("12_results_open_small_phone", tab = 2, expand = true)

    @Config(qualifiers = "w400dp-h2400dp-xxhdpi")
    @Test fun watchFullPage() = shot("7_watch_full_page", tab = 1)
}
