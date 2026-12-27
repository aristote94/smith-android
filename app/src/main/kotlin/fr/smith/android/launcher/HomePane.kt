package fr.smith.android.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.smith.android.R
import kotlin.math.abs
import kotlin.math.roundToInt

private val Muted = Color(0xFFB8BEC1)

/** Le titre reste en haut, les favoris descendent sous le pouce ; tout défile si la place manque. */
private object TitleTopRestBottom : Arrangement.Vertical {
    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        var y = totalSize - sizes.sum()
        sizes.forEachIndexed { index, size ->
            if (index == 0) {
                outPositions[0] = 0
                y += size
            } else {
                outPositions[index] = y
                y += size
            }
        }
    }
}

@Composable
internal fun HomePane(
    favourites: List<LauncherEntry>,
    canPick: Boolean,
    clock: LauncherEntry?,
    preferences: LauncherPreferences,
    haptics: LauncherHaptics,
    rows: AppRowActions,
    actions: LauncherActions,
    onApps: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onBattery: () -> Unit,
    onPick: () -> Unit,
) {
    val counts by FavouriteBadges.counts.collectAsStateWithLifecycle()
    LifecycleStartEffect(favourites, preferences.badges) {
        FavouriteBadges.packages.value = if (preferences.badges) favourites.map { it.packageName }.toSet() else emptySet()
        onStopOrDispose {
            FavouriteBadges.packages.value = emptySet()
            FavouriteBadges.counts.value = emptyMap()
        }
    }
    val pull = rememberEdgePull(haptics, flick = true, onDown = onSearch, onUp = onApps)
    val openApps by rememberUpdatedState(onApps)
    val openSettings by rememberUpdatedState(onSettings)
    val feedback by rememberUpdatedState(haptics)

    // Copie locale de l'ordre : la liste suit le doigt, la préférence n'est écrite qu'au lâcher.
    var order by remember(favourites) { mutableStateOf(favourites) }
    var dragged by remember(favourites) { mutableStateOf<String?>(null) }
    var dragOffset by remember(favourites) { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableIntStateOf(0) }
    var quick by remember { mutableStateOf<String?>(null) }
    val commit = { actions.preferences(preferences.reorderFavourites(order.map { it.key })) }
    val saveOrder by rememberUpdatedState(commit)
    fun move(key: String, by: Int): Boolean {
        val from = order.indexOfFirst { it.key == key }
        val to = from + by
        if (from < 0 || to !in order.indices) return false
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        return true
    }
    BackHandler(enabled = quick != null) { quick = null }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { quick = null },
                    onLongPress = { feedback.press(); openSettings() },
                )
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
        LazyColumn(
            Modifier.fillMaxSize().offset { IntOffset(0, pull.offset.roundToInt()) }.besideIndex(preferences),
            contentPadding = PaddingValues(top = maxHeight * 0.045f, bottom = 12.dp),
            verticalArrangement = TitleTopRestBottom,
        ) {
            item(key = "title") { HomeTitle(clock, preferences, rows, actions, onSettings, onBattery) }
            if (favourites.isEmpty() && canPick) {
                item(key = "welcome") { Welcome(onPick) }
            }
            itemsIndexed(order, key = { _, entry -> entry.key }) { index, entry ->
                val count = if (preferences.badges) counts[entry.packageName] ?: 0 else 0
                val badgeLabel = stringResource(R.string.launcher_badge_count, count)
                val lifted = dragged == entry.key
                val up = stringResource(R.string.launcher_move_up)
                val down = stringResource(R.string.launcher_move_down)
                val quickLabel = stringResource(R.string.launcher_quick, entry.label)
                SwipeRow(
                    haptics = haptics,
                    toRight = SwipeAction(R.drawable.ui_tune) { quick = entry.key },
                    toLeft = SwipeAction(R.drawable.ui_apps, onApps),
                    modifier = if (lifted) {
                        Modifier.zIndex(1f).graphicsLayer {
                            translationY = dragOffset
                            scaleX = 1.12f
                            scaleY = 1.12f
                        }
                    } else {
                        Modifier.animateItem()
                    },
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(56.dp, 52.dp).onSizeChanged { rowHeight = it.height }
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (lifted) Color(0xFF2B3033) else Color.Transparent)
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
                                            quick = null
                                            feedback.press()
                                        },
                                        onDragEnd = {
                                            dragged = null
                                            dragOffset = 0f
                                            if (travelled < viewConfiguration.touchSlop) quick = entry.key else saveOrder()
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
                                    contentDescription = entry.label
                                    if (count > 0) stateDescription = badgeLabel
                                    customActions = buildList {
                                        add(CustomAccessibilityAction(quickLabel) { quick = entry.key; true })
                                        if (index > 0) {
                                            add(CustomAccessibilityAction(up) { move(entry.key, -1).also { saveOrder() } })
                                        }
                                        if (index < order.lastIndex) {
                                            add(CustomAccessibilityAction(down) { move(entry.key, 1).also { saveOrder() } })
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            HomeIcon(entry, preferences)
                            if (count > 0) {
                                androidx.compose.material3.Badge(
                                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 3.dp)
                                        .clearAndSetSemantics {},
                                    containerColor = Color(0xFFFFCE78),
                                    contentColor = Color(0xFF17130B),
                                ) {
                                    Text(if (count > 99) "99+" else count.toString(), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (quick == entry.key) {
                            QuickView(entry, rows, actions) { quick = null }
                        }
                    }
                }
            }
        }
        PullHint(pull, down = R.string.launcher_search, up = R.string.launcher_apps)
    }
}

/** Raccourcis d'un favori, à côté de son icône : l'accueil reste visible et en place. */
@Composable
private fun QuickView(entry: LauncherEntry, rows: AppRowActions, actions: LauncherActions, onClose: () -> Unit) {
    var shortcuts by remember(entry.key) { mutableStateOf<List<AppShortcut>?>(null) }
    LaunchedEffect(entry.key) { shortcuts = actions.shortcuts(entry) }
    Surface(
        Modifier.padding(start = 6.dp, top = 4.dp, bottom = 4.dp).widthIn(max = 280.dp),
        color = Color(0xFF24282B),
        contentColor = Color.White,
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(Modifier.padding(vertical = 6.dp)) {
            QuickRow(entry.label, bold = true) { onClose(); rows.open(entry) }
            shortcuts?.take(3)?.forEach { shortcut ->
                QuickRow(
                    shortcut.label,
                    leading = { shortcut.icon?.let { Image(it.asImageBitmap(), null, Modifier.size(22.dp)) } },
                ) { onClose(); actions.launchShortcut(shortcut) }
            }
            // Android réserve les raccourcis au launcher par défaut : le dire plutôt qu'un vide.
            if (shortcuts?.isEmpty() == true && !actions.shortcutsAllowed()) {
                QuickRow(stringResource(R.string.launcher_shortcuts_locked), muted = true) {
                    onClose()
                    actions.homeSettings()
                }
            }
            QuickRow(stringResource(R.string.launcher_options), muted = true) { onClose(); rows.menu(entry) }
        }
    }
}

@Composable
private fun QuickRow(
    label: String,
    bold: Boolean = false,
    muted: Boolean = false,
    leading: @Composable () -> Unit = {},
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 46.dp).padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Text(
            label,
            color = if (muted) Muted else Color.White,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HomeTitle(
    clock: LauncherEntry?,
    preferences: LauncherPreferences,
    rows: AppRowActions,
    actions: LauncherActions,
    onSettings: () -> Unit,
    onBattery: () -> Unit,
) {
    val readout = homeReadout()
    val openClock = if (clock == null) Modifier else Modifier.clickable(onClickLabel = clock.label) { rows.open(clock) }
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                readout.date.uppercase(),
                color = Muted,
                fontSize = 11.sp,
                letterSpacing = 2.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clickable(
                    onClickLabel = stringResource(R.string.launcher_open_calendar),
                    onClick = actions.calendar,
                ).padding(vertical = 14.dp),
            )
            IconButton(onClick = onSettings) {
                Icon(
                    painterResource(R.drawable.ui_tune),
                    stringResource(R.string.launcher_customize),
                    tint = Color.White.copy(alpha = 0.8f),
                )
            }
        }
        if (preferences.compactClock) {
            Text(
                readout.time,
                color = Color.White,
                fontSize = if (readout.time.length > 6) 48.sp else 72.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp,
                maxLines = 1,
                modifier = openClock,
            )
        } else {
            Greeting(readout.day)
        }
        Box(Modifier.padding(vertical = 16.dp).size(34.dp, 4.dp).background(Color.White))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!preferences.compactClock) {
                Text(readout.time, openClock, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
            readout.battery?.let {
                Text(
                    stringResource(R.string.launcher_battery, it),
                    color = Muted,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable(onClickLabel = stringResource(R.string.launcher_battery_title), onClick = onBattery)
                        .padding(
                            start = if (preferences.compactClock) 0.dp else 14.dp,
                            end = 18.dp, top = 14.dp, bottom = 14.dp,
                        ),
                )
            }
        }
    }
}

/** « PASSE UN [BON] SAMEDI » : composition typographique propre à SMITH. */
@Composable
private fun Greeting(day: String) {
    val first = stringResource(R.string.launcher_greeting_first)
    val second = stringResource(R.string.launcher_greeting_second)
    val word = stringResource(R.string.launcher_greeting_word)
    @Composable
    fun Line(text: String, color: Color = Color.White) = Text(
        text.uppercase(),
        color = color,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.sp,
        maxLines = 1,
        softWrap = false,
    )
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Line(first)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Line("$second ")
            Box(Modifier.background(Color.White).padding(horizontal = 8.dp)) { Line(word, Color(0xFF101113)) }
        }
        Line(day)
    }
}

/** Accueil encore vide : les trois gestes à connaître, puis le choix des favoris. */
@Composable
private fun Welcome(onPick: () -> Unit) {
    Surface(
        color = Color(0xE61A1D1F),
        contentColor = Color.White,
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.launcher_welcome), style = MaterialTheme.typography.titleLarge)
            listOf(
                R.string.launcher_gesture_index,
                R.string.launcher_gesture_vertical,
                R.string.launcher_gesture_row,
            ).forEach {
                Text(stringResource(it), color = Color(0xFFDDDDDD), style = MaterialTheme.typography.bodyMedium)
            }
            FilledTonalButton(onClick = onPick) { Text(stringResource(R.string.launcher_pick)) }
        }
    }
}
