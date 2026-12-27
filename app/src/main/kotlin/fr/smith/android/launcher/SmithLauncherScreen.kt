package fr.smith.android.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
    val appInfo: (LauncherEntry) -> Unit = {},
    val shortcuts: suspend (LauncherEntry) -> List<AppShortcut> = { emptyList() },
    val launchShortcut: (AppShortcut) -> Unit = {},
    val calendar: () -> Unit = {},
    val shortcutsAllowed: () -> Boolean = { true },
    val searchWeb: (String) -> Unit = {},
    val battery: suspend () -> BatteryReport = { BatteryReport() },
    val batterySettings: () -> Unit = {},
    val usageAccess: () -> Unit = {},
)

/** PICK est la liste des applications, où toucher une ligne choisit un favori. */
internal enum class LauncherPane { HOME, APPS, PICK, SEARCH }

@Composable
internal fun SmithLauncherScreen(
    entries: List<LauncherEntry>?,
    failed: Boolean,
    preferences: LauncherPreferences,
    resetToken: Int,
    actions: LauncherActions,
    media: LauncherMediaState = LauncherMediaState(),
) {
    // Le bouton Home incrémente resetToken : tout état de navigation repart de l'accueil.
    var pane by rememberSaveable(resetToken) { mutableStateOf(LauncherPane.HOME) }
    var query by rememberSaveable(resetToken) { mutableStateOf("") }
    var settingsOpen by rememberSaveable(resetToken) { mutableStateOf(false) }
    var batteryOpen by rememberSaveable(resetToken) { mutableStateOf(false) }
    var menuKey by rememberSaveable(resetToken) { mutableStateOf<String?>(null) }
    val scrubbed = remember(resetToken) { mutableStateOf<String?>(null) }

    val haptics = rememberLauncherHaptics(preferences.haptics)
    val sections = remember(entries) { appSections(entries.orEmpty()) }
    val positions = remember(sections) { sectionPositions(sections) }
    val letters = remember(sections) { listOf(INDEX_HOME) + sections.keys }
    val byKey = remember(entries) { entries.orEmpty().associateBy { it.key } }
    val favourites = remember(byKey, preferences.favourites) { preferences.favourites.mapNotNull(byKey::get) }
    val appsState = rememberLazyListState()

    val goHome = { pane = LauncherPane.HOME; query = "" }
    val showApps = { appsState.requestScrollToItem(0); pane = LauncherPane.APPS }
    val search = { query = ""; pane = LauncherPane.SEARCH }
    val toggleFavourite: (LauncherEntry) -> Unit = {
        haptics.tick()
        actions.preferences(preferences.toggleFavourite(it.key))
    }
    // Instance stable : sinon chaque recomposition de l'écran entraîne toutes les lignes.
    val rows = remember(goHome, actions, toggleFavourite) {
        AppRowActions(
            open = { goHome(); actions.launch(it) },
            menu = { menuKey = it.key },
            toggleFavourite = toggleFavourite,
        )
    }
    val focus = remember(scrubbed) { { scrubbed.value } }
    val target = remember(entries, query) { bestLauncherMatch(entries.orEmpty(), query) }
    val searchWeb = {
        val words = query.trim()
        goHome()
        actions.searchWeb(words)
    }
    BackHandler { goHome() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HomeBackdrop(preferences, quiet = pane != LauncherPane.HOME)
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Box(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = pane,
                    transitionSpec = {
                        val direction = if (targetState == LauncherPane.HOME) -1 else 1
                        (fadeIn() + slideInVertically { direction * it / 12 }) togetherWith
                            (fadeOut() + slideOutVertically { -direction * it / 12 })
                    },
                    // PICK et APPS partagent la même liste : pas d'animation entre les deux.
                    contentKey = { if (it == LauncherPane.PICK) LauncherPane.APPS else it },
                    label = "pane",
                ) { shown ->
                    when {
                        shown == LauncherPane.HOME -> HomePane(
                            favourites = favourites,
                            canPick = !entries.isNullOrEmpty(),
                            clock = remember(entries) { entries?.firstOrNull { it.packageName in CLOCK_PACKAGES } },
                            preferences = preferences,
                            haptics = haptics,
                            rows = rows,
                            actions = actions,
                            onApps = showApps,
                            onSearch = search,
                            onSettings = { settingsOpen = true },
                            onBattery = { batteryOpen = true },
                            onPick = { appsState.requestScrollToItem(0); pane = LauncherPane.PICK },
                        )
                        failed || entries == null -> CatalogueStatus(failed, actions.retry)
                        shown == LauncherPane.SEARCH -> SearchPane(
                            results = remember(entries, query, favourites) {
                                if (query.isBlank()) favourites.ifEmpty { entries } else searchLauncherEntries(entries, query)
                            },
                            query = query,
                            target = target,
                            onWeb = searchWeb,
                            preferences = preferences,
                            haptics = haptics,
                            rows = rows,
                            onDismiss = goHome,
                        )
                        else -> AppsPane(
                            sections = sections,
                            state = appsState,
                            picking = pane == LauncherPane.PICK,
                            focus = focus,
                            preferences = preferences,
                            haptics = haptics,
                            rows = rows,
                            onDismiss = goHome,
                        )
                    }
                }
                if (pane != LauncherPane.SEARCH && !failed && sections.size > 1) {
                    AppIndex(
                        letters = letters,
                        description = stringResource(R.string.launcher_index),
                        onLeft = preferences.indexOnLeft,
                        haptics = haptics,
                        modifier = Modifier
                            // En bas, sur la moitié de l'écran : tout l'alphabet d'un seul geste du pouce.
                            .align(if (preferences.indexOnLeft) AbsoluteAlignment.BottomLeft else AbsoluteAlignment.BottomRight)
                            .padding(bottom = 8.dp)
                            .heightIn(min = 300.dp)
                            .fillMaxHeight(0.5f),
                    ) { letter ->
                        scrubbed.value = letter
                        if (letter == INDEX_HOME) {
                            goHome()
                        } else if (letter != null) {
                            positions[letter]?.let { appsState.requestScrollToItem(it) }
                            if (pane == LauncherPane.HOME) pane = LauncherPane.APPS
                        }
                    }
                }
            }
            AnimatedVisibility(pane == LauncherPane.HOME && media.hasSession) {
                NowPlaying(media, actions, haptics) {
                    val player = entries?.firstOrNull { it.packageName == media.packageName }
                    if (player != null) actions.launch(player) else if (!media.connected) actions.mediaSettings()
                }
            }
            LauncherBar(
                pane = pane,
                query = query,
                onQuery = { query = it },
                onSubmit = {
                    if (query.isNotBlank()) target?.let(rows.open) ?: searchWeb()
                },
                onSearch = search,
                onApps = showApps,
                onHome = goHome,
            )
        }

        menuKey?.let(byKey::get)?.let { entry ->
            AppMenuSheet(
                entry = entry,
                preferences = preferences,
                actions = actions,
                onToggleFavourite = { toggleFavourite(entry) },
                onDismiss = { menuKey = null },
            )
        }
        if (settingsOpen) {
            SettingsSheet(
                preferences = preferences,
                actions = actions,
                onBattery = { batteryOpen = true },
                onDismiss = { settingsOpen = false },
            )
        }
        if (batteryOpen) {
            BatterySheet(entries.orEmpty(), preferences, actions, onDismiss = { batteryOpen = false })
        }
    }
}

/** Aucune catégorie Android standard pour l'horloge ; absente de la liste, l'heure reste un simple texte. */
private val CLOCK_PACKAGES = setOf(
    "com.google.android.deskclock",
    "com.android.deskclock",
    "com.sec.android.app.clockpackage",
)
