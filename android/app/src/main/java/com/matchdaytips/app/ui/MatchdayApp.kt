package com.matchdaytips.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.matchdaytips.app.notify.Reminder
import com.matchdaytips.app.notify.Reminders
import kotlinx.coroutines.delay
import java.time.Instant

@Composable
fun MatchdayApp(vm: MainViewModel, dark: Boolean, onDark: (Boolean) -> Unit, openWatch: Boolean = false) {
    val state by vm.state.collectAsStateWithLifecycle()
    // Moves games from upcoming to live to finished while the app is open.
    val now by produceState(Instant.now()) {
        while (true) {
            delay(30_000)
            value = Instant.now()
        }
    }

    val context = LocalContext.current
    val store = remember { Reminders(context.applicationContext) }
    var reminders by remember { mutableStateOf(store.all()) }
    var waiting by remember { mutableStateOf<List<Reminder>>(emptyList()) }
    fun toggle(games: List<Reminder>) {
        val before = reminders
        reminders = store.toggle(games)
        val text = if ((reminders - before).isNotEmpty()) "We'll remind you 15 minutes before kick-off" else "Reminder off"
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) toggle(waiting)
        else Toast.makeText(context, "Allow notifications in your phone's settings to get reminders", Toast.LENGTH_LONG).show()
    }

    AppScreen(
        state,
        onRefresh = vm::refresh,
        adSlot = { AdBanner(it) },
        dark = dark,
        onDark = onDark,
        now = now,
        reminders = reminders,
        onRemind = { games ->
            val allowed = Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (allowed) {
                toggle(games)
            } else {
                waiting = games
                askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        initialTab = if (openWatch) 1 else 0,
    )
}

private data class Dest(val label: String, val icon: ImageVector)

private val DESTS = listOf(
    Dest("Tips", Icons.Outlined.SportsSoccer),
    Dest("Watch", Icons.Outlined.LiveTv),
    Dest("Results", Icons.Outlined.EmojiEvents),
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
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    now: Instant,
    reminders: Set<Reminder> = emptySet(),
    onRemind: (List<Reminder>) -> Unit = {},
    initialTab: Int = 0,
    initialSlip: String = "safe",
    expandAll: Boolean = false,
) {
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    var slip by rememberSaveable { mutableStateOf(initialSlip) }
    var filter by rememberSaveable { mutableStateOf(WatchFilter.ALL) }
    var schedule by rememberSaveable { mutableStateOf(false) }
    val lists = listOf(rememberLazyListState(), rememberLazyListState(), rememberLazyListState())
    val tips = state.tips
    val config = state.config
    val watch = tips?.let { watchData(it, config, now) }

    Column(Modifier.fillMaxSize().background(pal.bg)) {
        Box(Modifier.weight(1f).statusBarsPadding()) {
            PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = lists[tab],
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    config?.notice?.takeIf { it.isNotBlank() }?.let { item(key = "notice") { Banner(it, isError = false) } }
                    state.error?.let { item(key = "error") { Banner(it, isError = true) } }
                    when {
                        tips == null && state.refreshing -> item { EmptyState("Loading today's tips…", "") }
                        tips == null -> item { EmptyState("No tips yet", "Pull down to try again.") }
                        tab == 0 -> tipsContent(tips, slip, { slip = it }, now, expandAll)
                        tab == 1 -> watchContent(watch!!, filter, { filter = it }, schedule, { schedule = it }, reminders, onRemind, dark, onDark)
                        else -> resultsContent(tips.record, tips.recent, dark, onDark, expandAll)
                    }
                    item(key = "disclaimer") { Disclaimer() }
                }
            }
            val open = tips?.slips?.firstOrNull { it.id == slip }?.takeIf { it.legs.isNotEmpty() }
            val inGames by remember(lists[0]) { derivedStateOf { lists[0].scrolledIntoSlip() } }
            androidx.compose.animation.AnimatedVisibility(visible = tab == 0 && open != null && inGames, enter = fadeIn(), exit = fadeOut()) {
                open?.let { SlipBar(it) }
            }
        }

        Column(Modifier.background(pal.card)) {
            config?.ads?.takeIf { it.enabled && it.bannerUnitId.isNotBlank() }?.let { ads ->
                HorizontalDivider(color = pal.line)
                Text("SPONSORED", color = pal.muted, fontSize = 8.sp, lineHeight = 10.sp, modifier = Modifier.padding(start = 6.dp, top = 3.dp))
                Box(Modifier.fillMaxWidth().padding(top = 1.dp, bottom = 5.dp)) { adSlot(ads.bannerUnitId) }
            }
            HorizontalDivider(color = pal.line)
            BottomBar(tab, live = watch?.live?.isNotEmpty() == true) { tab = it }
        }
    }
}

/** True once the open slip's games have reached the top of the list. */
private fun LazyListState.scrolledIntoSlip(): Boolean {
    val top = layoutInfo.visibleItemsInfo.firstOrNull { it.offset + it.size > 0 } ?: return false
    return (top.key as? String)?.startsWith(SLIP_BODY) == true
}

@Composable
private fun BottomBar(selected: Int, live: Boolean, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().navigationBarsPadding()) {
        DESTS.forEachIndexed { i, d ->
            val on = i == selected
            val color = if (on) pal.accent else pal.muted
            Column(
                Modifier.weight(1f).selectable(on, role = Role.Tab) { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.width(32.dp).height(3.dp).background(if (on) pal.accent else Color.Transparent, RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)))
                Spacer(Modifier.height(8.dp))
                Box {
                    Icon(d.icon, null, tint = color, modifier = Modifier.size(25.dp))
                    if (i == 1 && live) Box(Modifier.align(Alignment.TopEnd).size(8.dp).background(pal.live, CircleShape))
                }
                Spacer(Modifier.height(3.dp))
                Text(d.label, color = color, fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun Banner(text: String, isError: Boolean) {
    Text(
        text,
        color = if (isError) pal.loss else pal.text,
        fontSize = 13.sp, lineHeight = 18.sp,
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isError) pal.lossSoft else pal.raised, RoundedCornerShape(12.dp))
            .padding(12.dp),
    )
}
