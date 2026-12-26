package fr.smith.android.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.smith.android.R

internal data class LauncherActions(
    val launch: (LauncherEntry) -> Unit,
    val retry: () -> Unit,
    val homeSettings: () -> Unit,
    val pack: () -> Unit,
    val preferences: (LauncherPreferences) -> Unit,
    val chooseWallpaper: () -> Unit,
    val clearWallpaper: () -> Unit,
    val mediaSettings: () -> Unit = {},
    val mediaToggle: () -> Unit = {},
    val mediaPrevious: () -> Unit = {},
    val mediaNext: () -> Unit = {},
)

@Composable
internal fun SmithLauncherScreen(
    entries: List<LauncherEntry>?,
    failed: Boolean,
    preferences: LauncherPreferences,
    resetToken: Int,
    actions: LauncherActions,
    media: LauncherMediaState = LauncherMediaState(),
) {
    var drawerOpen by rememberSaveable(resetToken) { mutableStateOf(false) }
    var settingsOpen by rememberSaveable(resetToken) { mutableStateOf(false) }
    var query by rememberSaveable(resetToken) { mutableStateOf("") }
    val sections = remember(entries) { appSections(entries.orEmpty()) }
    val letters = remember(sections) { sections.keys.toList() }
    val catalogue = remember(sections) { sections.values.flatten() }
    val showIndex = !settingsOpen && !failed && query.isEmpty() && letters.size > 1
    var jump by rememberSaveable(resetToken) { mutableStateOf<String?>(null) }
    val readout = homeReadout()
    val openDrawer = { drawerOpen = true; settingsOpen = false }
    val closeDrawer = { jump = null; drawerOpen = false; settingsOpen = false; query = "" }
    val openSettings = { drawerOpen = true; settingsOpen = true }
    val openApp: (LauncherEntry) -> Unit = {
        closeDrawer()
        actions.launch(it)
    }
    BackHandler { if (drawerOpen) closeDrawer() }
    val favourites = preferences.favourites.mapNotNull { key -> entries?.firstOrNull { it.key == key } }
    val closeLabel = stringResource(R.string.launcher_close)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HomeBackdrop(preferences)
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding()
                .pointerInput(resetToken) {
                    var drag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { drag = 0f },
                        onDragEnd = { if (drag < -56.dp.toPx()) openDrawer() },
                        onHorizontalDrag = { _, amount -> drag += amount },
                    )
                }
                .verticalScroll(rememberScrollState()).padding(start = 24.dp, end = if (letters.size > 1) 52.dp else 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.app_name),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    letterSpacing = 4.sp,
                )
                Spacer(Modifier.weight(1f))
                if (readout.battery != null) {
                    Text(
                        stringResource(R.string.launcher_battery, readout.battery),
                        color = Color(0xFFD8D8D8),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                TextButton(onClick = openSettings) {
                    Text(stringResource(R.string.launcher_customize), color = Color.White)
                }
            }

            Spacer(Modifier.height(if (preferences.compactClock) 4.dp else 40.dp))
            Text(
                readout.time,
                color = Color.White,
                fontSize = if (preferences.compactClock || readout.time.length > 6) 48.sp else 72.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                readout.date,
                color = Color(0xFFDDDDDD),
                style = MaterialTheme.typography.bodyLarge,
            )
            HorizontalDivider(color = Color.White.copy(alpha = 0.22f))
            MediaReadout(media, actions)
            Spacer(Modifier.height(8.dp))
            if (favourites.isEmpty() && !entries.isNullOrEmpty()) {
                Text(
                    stringResource(R.string.launcher_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFDDDDDD),
                )
            }
            favourites.forEach { entry ->
                Row(
                    Modifier.fillMaxWidth().clickable { openApp(entry) }.padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LauncherIcon(entry, preferences.smithIcons)
                    Text(
                        entry.label,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            TextButton(onClick = openDrawer) {
                Text(stringResource(R.string.launcher_apps), color = Color.White, letterSpacing = 1.sp)
            }
        }

        if (drawerOpen) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = closeDrawer).semantics { contentDescription = closeLabel },
            )
        }

        AnimatedVisibility(
            visible = drawerOpen,
            modifier = Modifier.align(Alignment.CenterEnd),
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            Surface(
                modifier = Modifier.fillMaxHeight().widthIn(max = 440.dp).fillMaxWidth(0.94f),
                color = Color(0xFF141618),
                contentColor = Color.White,
            ) {
                Column(
                    Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(if (settingsOpen) R.string.launcher_customize else R.string.launcher_apps),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        TextButton(onClick = closeDrawer) { Text(closeLabel) }
                    }
                    if (settingsOpen) {
                        LauncherSettings(preferences, actions)
                    } else {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it; jump = null },
                            singleLine = true,
                            label = { Text(stringResource(R.string.launcher_search)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        when {
                            failed -> {
                                Text(stringResource(R.string.state_error))
                                TextButton(onClick = actions.retry) { Text(stringResource(R.string.launcher_retry)) }
                            }
                            entries == null -> Text(stringResource(R.string.state_loading))
                            else -> {
                                val matches = searchLauncherEntries(catalogue, query)
                                val listState = rememberLazyListState()
                                LaunchedEffect(query, jump, catalogue) {
                                    val first = sections[jump]?.firstOrNull()
                                    if (first != null && query.isEmpty()) {
                                        listState.scrollToItem(catalogue.indexOf(first))
                                        jump = null
                                    }
                                }
                                if (matches.isEmpty()) Text(stringResource(R.string.launcher_empty))
                                LazyColumn(
                                    Modifier.weight(1f).padding(end = if (showIndex) 40.dp else 0.dp),
                                    state = listState,
                                ) {
                                    items(matches, key = { it.key }) { entry ->
                                        Row(
                                            Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                Modifier.weight(1f).clickable { openApp(entry) }.padding(vertical = 6.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                LauncherIcon(entry, preferences.smithIcons)
                                                Text(entry.label, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                            val selected = entry.key in preferences.favourites
                                            val toggle = stringResource(
                                                if (selected) R.string.launcher_unfavourite else R.string.launcher_favourite,
                                                entry.label,
                                            )
                                            TextButton(
                                                onClick = { actions.preferences(preferences.toggleFavourite(entry.key)) },
                                                modifier = Modifier.semantics { contentDescription = toggle },
                                            ) { Text(if (selected) "★" else "☆", fontSize = 23.sp) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (showIndex) {
            AppIndex(
                letters,
                stringResource(R.string.launcher_index),
                Modifier.align(Alignment.CenterEnd).safeDrawingPadding()
                    .padding(end = 4.dp).fillMaxHeight(0.67f),
            ) { letter ->
                jump = letter
                openDrawer()
            }
        }
    }
}

@Composable
private fun LauncherSettings(preferences: LauncherPreferences, actions: LauncherActions) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.launcher_palette), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                LauncherPalette.AMOLED to R.string.launcher_amoled,
                LauncherPalette.GRAPHITE to R.string.launcher_graphite,
            ).forEach { (palette, label) ->
                val choose = { actions.preferences(preferences.copy(palette = palette)) }
                if (preferences.palette == palette) {
                    Button(onClick = choose, modifier = Modifier.weight(1f)) { Text(stringResource(label)) }
                } else {
                    OutlinedButton(onClick = choose, modifier = Modifier.weight(1f)) { Text(stringResource(label)) }
                }
            }
        }
        OutlinedButton(onClick = actions.chooseWallpaper, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.launcher_choose_wallpaper))
        }
        if (preferences.wallpaperUri != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val contrastLabel = stringResource(R.string.launcher_high_contrast)
                Text(contrastLabel, modifier = Modifier.weight(1f))
                Switch(
                    checked = preferences.highContrast,
                    onCheckedChange = { actions.preferences(preferences.copy(highContrast = it)) },
                    modifier = Modifier.semantics { contentDescription = contrastLabel },
                )
            }
            TextButton(onClick = actions.clearWallpaper) { Text(stringResource(R.string.launcher_clear_wallpaper)) }
        }
        OutlinedButton(
            onClick = { actions.preferences(preferences.copy(smithIcons = !preferences.smithIcons)) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (preferences.smithIcons) R.string.launcher_icons_smith else R.string.launcher_icons_original))
        }
        OutlinedButton(
            onClick = { actions.preferences(preferences.copy(compactClock = !preferences.compactClock)) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (preferences.compactClock) R.string.launcher_clock_compact else R.string.launcher_clock_large))
        }
        HorizontalDivider()
        MediaAccessSettings(actions.mediaSettings)
        HorizontalDivider()
        TextButton(onClick = actions.pack) { Text(stringResource(R.string.launcher_open_pack)) }
        TextButton(onClick = actions.homeSettings) { Text(stringResource(R.string.launcher_home_settings)) }
    }
}
