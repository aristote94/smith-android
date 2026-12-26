package fr.smith.android.launcher

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.smith.android.R

internal class AppRowActions(
    val open: (LauncherEntry) -> Unit,
    val menu: (LauncherEntry) -> Unit,
    val toggleFavourite: (LauncherEntry) -> Unit,
)

@Composable
internal fun favouriteLabel(entry: LauncherEntry, favourite: Boolean): String = stringResource(
    if (favourite) R.string.launcher_unfavourite else R.string.launcher_favourite,
    entry.label,
)

/** Icône et nom ; commun à l'accueil, à la liste et à la recherche. */
@Composable
internal fun AppLabel(
    entry: LauncherEntry,
    preferences: LauncherPreferences,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LauncherIcon(entry, preferences.smithIcons)
        Text(
            entry.label,
            modifier = Modifier.weight(1f),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing()
    }
}

/** Toucher : ouvrir. Glisser à droite ou appui long : menu. Glisser à gauche : favori. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AppRow(
    entry: LauncherEntry,
    preferences: LauncherPreferences,
    haptics: LauncherHaptics,
    rows: AppRowActions,
    modifier: Modifier = Modifier,
    picking: Boolean = false,
    highlighted: Boolean = false,
) {
    val favourite = entry.key in preferences.favourites
    val menuLabel = stringResource(R.string.launcher_menu, entry.label)
    val toggleLabel = favouriteLabel(entry, favourite)
    SwipeRow(
        haptics = haptics,
        toRight = SwipeAction(R.drawable.ui_tune) { rows.menu(entry) },
        toLeft = SwipeAction(if (favourite) R.drawable.ui_star else R.drawable.ui_star_outline) {
            rows.toggleFavourite(entry)
        },
        modifier = modifier,
    ) {
        AppLabel(
            entry,
            preferences,
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(if (highlighted) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                .combinedClickable(
                    onClickLabel = if (picking) toggleLabel else null,
                    onLongClickLabel = menuLabel,
                    onLongClick = { rows.menu(entry) },
                    onClick = { if (picking) rows.toggleFavourite(entry) else rows.open(entry) },
                )
                .semantics {
                    if (picking) selected = favourite
                    customActions = listOf(
                        CustomAccessibilityAction(menuLabel) { rows.menu(entry); true },
                        CustomAccessibilityAction(toggleLabel) { rows.toggleFavourite(entry); true },
                    )
                },
        ) {
            if (picking || favourite) {
                Icon(
                    painterResource(if (favourite) R.drawable.ui_star else R.drawable.ui_star_outline),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = if (picking) 0.95f else 0.45f),
                    modifier = Modifier.size(if (picking) 24.dp else 16.dp),
                )
            }
        }
    }
}
