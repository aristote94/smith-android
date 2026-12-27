package fr.smith.android.launcher

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import fr.smith.android.R
import kotlinx.coroutines.launch

/** Feuille basse : se referme en la tirant, par Retour ou en touchant à côté. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LauncherSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.(close: (() -> Unit) -> Unit) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Color(0xFF1A1D1F),
        contentColor = Color.White,
    ) {
        // La feuille a sa propre fenêtre, qui suit le thème clair du système : ses icônes
        // d'état deviendraient noires sur notre fond sombre.
        val view = LocalView.current
        LaunchedEffect(view) {
            (view.parent as? DialogWindowProvider)?.window?.let {
                WindowCompat.getInsetsController(it, view).isAppearanceLightStatusBars = false
            }
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            content { after ->
                scope.launch { state.hide() }.invokeOnCompletion {
                    onDismiss()
                    after()
                }
            }
        }
    }
}

@Composable
internal fun AppMenuSheet(
    entry: LauncherEntry,
    preferences: LauncherPreferences,
    actions: LauncherActions,
    onToggleFavourite: () -> Unit,
    onDismiss: () -> Unit,
) {
    var shortcuts by remember(entry.key) { mutableStateOf(emptyList<AppShortcut>()) }
    LaunchedEffect(entry.key) { shortcuts = actions.shortcuts(entry) }
    LauncherSheet(onDismiss) { close ->
        AppLabel(entry, preferences, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        shortcuts.forEach { shortcut ->
            SheetRow(shortcut.label, onClick = { close { actions.launchShortcut(shortcut) } }) {
                shortcut.icon?.let { Image(it.asImageBitmap(), null, Modifier.size(24.dp)) }
            }
        }
        if (shortcuts.isNotEmpty()) SheetDivider()
        val favourite = entry.key in preferences.favourites
        SheetRow(
            favouriteLabel(entry, favourite),
            if (favourite) R.drawable.ui_star else R.drawable.ui_star_outline,
        ) { close(onToggleFavourite) }
        SheetRow(stringResource(R.string.launcher_app_info), R.drawable.ui_info) { close { actions.appInfo(entry) } }
    }
}

@Composable
internal fun SettingsSheet(
    preferences: LauncherPreferences,
    actions: LauncherActions,
    onBattery: () -> Unit,
    onDismiss: () -> Unit,
) {
    LauncherSheet(onDismiss) { close ->
        SheetTitle(R.string.launcher_appearance)
        if (preferences.wallpaperUri == null) {
            SheetSwitch(R.string.launcher_system_wallpaper, preferences.systemWallpaper) {
                actions.preferences(preferences.copy(systemWallpaper = it))
            }
        }
        SheetRow(stringResource(R.string.launcher_choose_wallpaper), onClick = actions.chooseWallpaper)
        if (preferences.wallpaperUri != null) {
            SheetRow(stringResource(R.string.launcher_clear_wallpaper), onClick = actions.clearWallpaper)
        }
        if (preferences.showsSystemWallpaper || preferences.wallpaperUri != null) {
            SheetSwitch(R.string.launcher_high_contrast, preferences.highContrast) {
                actions.preferences(preferences.copy(highContrast = it))
            }
        } else {
            Choice(
                R.string.launcher_palette,
                LauncherPalette.AMOLED to R.string.launcher_amoled,
                LauncherPalette.GRAPHITE to R.string.launcher_graphite,
                selected = preferences.palette,
            ) { actions.preferences(preferences.copy(palette = it)) }
            SheetSwitch(R.string.launcher_texture, preferences.texture) {
                actions.preferences(preferences.copy(texture = it))
            }
        }
        SheetSwitch(R.string.launcher_badges, preferences.badges) {
            actions.preferences(preferences.copy(badges = it))
        }
        SheetSwitch(R.string.launcher_line_icons, preferences.lineIcons) {
            actions.preferences(preferences.copy(lineIcons = it))
        }
        SheetSwitch(R.string.launcher_icons_smith, preferences.smithIcons) {
            actions.preferences(preferences.copy(smithIcons = it))
        }
        SheetSwitch(R.string.launcher_clock_compact, preferences.compactClock) {
            actions.preferences(preferences.copy(compactClock = it))
        }
        SheetDivider()
        SheetTitle(R.string.launcher_gestures)
        Choice(
            R.string.launcher_index,
            true to R.string.launcher_left,
            false to R.string.launcher_right,
            selected = preferences.indexOnLeft,
        ) { actions.preferences(preferences.copy(indexOnLeft = it)) }
        SheetSwitch(R.string.launcher_haptics, preferences.haptics) {
            actions.preferences(preferences.copy(haptics = it))
        }
        listOf(
            R.string.launcher_gesture_index,
            R.string.launcher_gesture_vertical,
            R.string.launcher_gesture_row,
            R.string.launcher_gesture_star,
            R.string.launcher_gesture_reorder,
            R.string.launcher_gesture_media,
            R.string.launcher_gesture_settings,
        ).forEach {
            Text(
                stringResource(it),
                Modifier.padding(horizontal = 24.dp, vertical = 5.dp),
                color = Color(0xFFB8BEC1),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        SheetDivider()
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MediaAccessSettings(actions.mediaSettings)
        }
        SheetDivider()
        SheetRow(stringResource(R.string.launcher_battery_title), onClick = { close(onBattery) })
        SheetRow(stringResource(R.string.launcher_open_pack), onClick = actions.pack)
        SheetRow(stringResource(R.string.launcher_home_settings), onClick = actions.homeSettings)
    }
}

@Composable
internal fun SheetDivider() = HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 10.dp), color = Color(0xFF313A3E))

@Composable
internal fun SheetTitle(@StringRes text: Int) {
    Text(
        stringResource(text),
        Modifier.padding(horizontal = 24.dp, vertical = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
private fun SheetRow(label: String, @DrawableRes icon: Int, onClick: () -> Unit) {
    SheetRow(label, onClick) { Icon(painterResource(icon), null, Modifier.size(24.dp)) }
}

@Composable
internal fun SheetRow(label: String, onClick: () -> Unit, leading: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 54.dp).padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SheetSwitch(@StringRes label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 54.dp).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(
            checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                uncheckedThumbColor = Color(0xFF9CA4A7),
                uncheckedTrackColor = Color.Transparent,
                uncheckedBorderColor = Color(0xFF9CA4A7),
            ),
        )
    }
}

@Composable
private fun <T> Choice(
    @StringRes label: Int,
    vararg options: Pair<T, Int>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 24.dp).clip(RoundedCornerShape(8.dp)),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        options.forEach { (value, text) ->
            FilterChip(value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(text)) })
        }
    }
}
