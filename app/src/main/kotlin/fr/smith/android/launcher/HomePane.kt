package fr.smith.android.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import fr.smith.android.R
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun HomePane(
    favourites: List<LauncherEntry>,
    canPick: Boolean,
    clock: LauncherEntry?,
    preferences: LauncherPreferences,
    media: LauncherMediaState,
    haptics: LauncherHaptics,
    rows: AppRowActions,
    actions: LauncherActions,
    onApps: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onPick: () -> Unit,
) {
    val pull = rememberEdgePull(haptics, flick = true, onDown = onSearch, onUp = onApps)
    val openApps by rememberUpdatedState(onApps)
    val openSettings by rememberUpdatedState(onSettings)
    val feedback by rememberUpdatedState(haptics)

    // Copie locale de l'ordre : la liste suit le doigt, la préférence n'est écrite qu'au lâcher.
    var order by remember(favourites) { mutableStateOf(favourites) }
    var dragged by remember(favourites) { mutableStateOf<String?>(null) }
    var dragOffset by remember(favourites) { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableIntStateOf(0) }
    val commit = { actions.preferences(preferences.reorderFavourites(order.map { it.key })) }
    val saveOrder by rememberUpdatedState(commit)
    val openMenu by rememberUpdatedState(rows.menu)
    fun move(key: String, by: Int): Boolean {
        val from = order.indexOfFirst { it.key == key }
        val to = from + by
        if (from < 0 || to !in order.indices) return false
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        return true
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { feedback.press(); openSettings() })
            }
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -56.dp.toPx()) openApps() },
                ) { _, amount -> total += amount }
            }
            .nestedScroll(pull),
    ) {
        val top = if (preferences.compactClock) 0.02f else 0.08f
        LazyColumn(
            Modifier.fillMaxSize().offset { IntOffset(0, pull.offset.roundToInt()) }.besideIndex(preferences),
            contentPadding = PaddingValues(top = maxHeight * top, bottom = 24.dp),
        ) {
            item(key = "header") {
                HomeHeader(clock, preferences, media, haptics, rows, actions, onSettings)
            }
            if (favourites.isEmpty() && canPick) {
                item(key = "welcome") { Welcome(onPick) }
            }
            itemsIndexed(order, key = { _, entry -> entry.key }) { index, entry ->
                val lifted = dragged == entry.key
                val up = stringResource(R.string.launcher_move_up)
                val down = stringResource(R.string.launcher_move_down)
                val menuLabel = stringResource(R.string.launcher_menu, entry.label)
                SwipeRow(
                    haptics = haptics,
                    toRight = SwipeAction(R.drawable.ui_tune) { rows.menu(entry) },
                    toLeft = SwipeAction(R.drawable.ui_apps, onApps),
                    modifier = if (lifted) {
                        Modifier.zIndex(1f).graphicsLayer {
                            translationY = dragOffset
                            scaleX = 1.04f
                            scaleY = 1.04f
                        }
                    } else {
                        Modifier.animateItem()
                    }.onSizeChanged { rowHeight = it.height },
                ) {
                    AppLabel(
                        entry,
                        preferences,
                        Modifier.clip(RoundedCornerShape(18.dp))
                            .background(if (lifted) Color(0xFF24282B) else Color.Transparent)
                            .clickable { rows.open(entry) }
                            // Après clickable, donc servi avant lui : un appui long n'ouvre jamais l'application.
                            // Clé favourites : l'état du glissement est recréé avec elle.
                            .pointerInput(entry, favourites) {
                                var travelled = 0f
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        travelled = 0f
                                        dragOffset = 0f
                                        dragged = entry.key
                                        feedback.press()
                                    },
                                    onDragEnd = {
                                        dragged = null
                                        dragOffset = 0f
                                        if (travelled < viewConfiguration.touchSlop) openMenu(entry) else saveOrder()
                                    },
                                    onDragCancel = {
                                        dragged = null
                                        dragOffset = 0f
                                        saveOrder()
                                    },
                                ) { change, amount ->
                                    change.consume()
                                    travelled += abs(amount.x) + abs(amount.y)
                                    dragOffset += amount.y
                                    val step = if (dragOffset > 0) 1 else -1
                                    if (rowHeight > 0 && abs(dragOffset) > rowHeight * 0.6f && move(entry.key, step)) {
                                        dragOffset -= step * rowHeight
                                        feedback.tick()
                                    }
                                }
                            }
                            .semantics {
                                customActions = buildList {
                                    add(CustomAccessibilityAction(menuLabel) { rows.menu(entry); true })
                                    if (index > 0) {
                                        add(CustomAccessibilityAction(up) { move(entry.key, -1).also { saveOrder() } })
                                    }
                                    if (index < order.lastIndex) {
                                        add(CustomAccessibilityAction(down) { move(entry.key, 1).also { saveOrder() } })
                                    }
                                }
                            },
                    )
                }
            }
        }
        PullHint(pull, down = R.string.launcher_search, up = R.string.launcher_apps)
    }
}

@Composable
private fun HomeHeader(
    clock: LauncherEntry?,
    preferences: LauncherPreferences,
    media: LauncherMediaState,
    haptics: LauncherHaptics,
    rows: AppRowActions,
    actions: LauncherActions,
    onSettings: () -> Unit,
) {
    val readout = homeReadout()
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                readout.time,
                color = Color.White,
                fontSize = if (preferences.compactClock || readout.time.length > 6) 48.sp else 76.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).then(
                    if (clock == null) Modifier else Modifier.clickable(onClickLabel = clock.label) { rows.open(clock) },
                ),
            )
            IconButton(onClick = onSettings) {
                Icon(
                    painterResource(R.drawable.ui_tune),
                    stringResource(R.string.launcher_customize),
                    tint = Color.White.copy(alpha = 0.7f),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                readout.date,
                color = Color(0xFFDDDDDD),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.clickable(
                    onClickLabel = stringResource(R.string.launcher_open_calendar),
                    onClick = actions.calendar,
                ).padding(vertical = 6.dp),
            )
            readout.battery?.let {
                Text(
                    "  ·  " + stringResource(R.string.launcher_battery, it),
                    color = Color(0xFFB8BEC1),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        MediaReadout(media, actions, haptics)
        Spacer(Modifier.height(if (preferences.compactClock) 12.dp else 28.dp))
    }
}

/** Accueil encore vide : les trois gestes à connaître, puis le choix des favoris. */
@Composable
private fun Welcome(onPick: () -> Unit) {
    Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            stringResource(R.string.launcher_welcome),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
        )
        listOf(
            R.string.launcher_gesture_index,
            R.string.launcher_gesture_vertical,
            R.string.launcher_gesture_row,
        ).forEach {
            Text(stringResource(it), color = Color(0xFFDDDDDD), style = MaterialTheme.typography.bodyLarge)
        }
        FilledTonalButton(onClick = onPick) { Text(stringResource(R.string.launcher_pick)) }
    }
}
