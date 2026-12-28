package com.matchdaytips.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun MatchdayApp(vm: MainViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    AppScreen(state, onRefresh = vm::refresh, adSlot = { AdBanner(it) })
}

private data class Dest(val label: String, val icon: ImageVector)

private val DESTS = listOf(
    Dest("Tips", Icons.Filled.SportsSoccer),
    Dest("Watch", Icons.Filled.LiveTv),
    Dest("Results", Icons.Filled.EmojiEvents),
)

/**
 * The whole app UI for a given state. [adSlot] draws the banner for an ad
 * unit id; screenshot tests pass a placeholder instead of a real AdMob view.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
    state: UiState,
    onRefresh: () -> Unit,
    adSlot: @Composable (String) -> Unit,
    initialTab: Int = 0,
    initialSlip: String = "safe",
    expandAll: Boolean = false,
) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    var slip by rememberSaveable { mutableStateOf(initialSlip) }
    val tips = state.tips
    val config = state.config
    val streams = config?.live.orEmpty()

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                config?.notice?.takeIf { it.isNotBlank() }?.let { item { Banner(it, isError = false) } }
                state.error?.let { item { Banner(it, isError = true) } }
                when {
                    tips == null && state.refreshing -> item { EmptyState("Loading today's tips…", "") }
                    tips == null -> item { EmptyState("No tips yet", "Pull down to try again.") }
                    tab == 0 -> tipsContent(tips, slip, { slip = it }, expandAll)
                    tab == 1 -> watchContent(streams, tips.topGames, config?.watchAll)
                    else -> resultsContent(tips.record, tips.recent, expandAll)
                }
                item { Disclaimer() }
            }
        }

        config?.ads?.takeIf { it.enabled && it.bannerUnitId.isNotBlank() }?.let { ads ->
            HorizontalDivider(color = Line)
            Box(Modifier.fillMaxWidth().background(Surface1)) {
                Text(
                    "AD", color = Muted, fontSize = 9.sp,
                    modifier = Modifier.padding(start = 6.dp, top = 2.dp),
                )
                Box(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { adSlot(ads.bannerUnitId) }
            }
        }

        NavigationBar(containerColor = Surface1, tonalElevation = 0.dp) {
            DESTS.forEachIndexed { i, d ->
                NavigationBarItem(
                    selected = tab == i,
                    onClick = { tab = i },
                    icon = {
                        if (i == 1 && streams.isNotEmpty()) {
                            BadgedBox(badge = { Badge(containerColor = LiveColor) }) { Icon(d.icon, d.label) }
                        } else {
                            Icon(d.icon, d.label)
                        }
                    },
                    label = { Text(d.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Brand,
                        selectedTextColor = Brand,
                        indicatorColor = Brand.copy(alpha = 0.14f),
                        unselectedIconColor = Muted,
                        unselectedTextColor = Muted,
                    ),
                )
            }
        }
    }
}

@Composable
private fun Banner(text: String, isError: Boolean) {
    Text(
        text,
        color = if (isError) Loss else TextHi,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isError) Loss.copy(alpha = 0.12f) else Surface2, RoundedCornerShape(14.dp))
            .padding(12.dp),
    )
}
