package fr.smith.android.launcher

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.smith.android.R

/** Titre en cours ; glisser à gauche passe au suivant, à droite revient au précédent. */
@Composable
internal fun MediaReadout(state: LauncherMediaState, actions: LauncherActions, haptics: LauncherHaptics) {
    // Accès refusé ou rien en lecture : l'accueil reste épuré, l'explication est dans les réglages.
    if (!state.connected || !state.hasSession) return
    SwipeRow(
        haptics = haptics,
        toRight = SwipeAction(R.drawable.ui_previous) { if (state.controls.previous) actions.mediaPrevious() },
        toLeft = SwipeAction(R.drawable.ui_next) { if (state.controls.next) actions.mediaNext() },
        modifier = Modifier.padding(top = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    state.title ?: stringResource(R.string.launcher_media_untitled),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                state.artist?.let {
                    Text(it, color = Color(0xFFB8BEC1), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            MediaButton(
                R.drawable.ui_previous, R.string.launcher_media_previous,
                state.controls.previous, actions.mediaPrevious,
            )
            MediaButton(
                if (state.playing) R.drawable.ui_pause else R.drawable.ui_play,
                if (state.playing) R.string.launcher_media_pause else R.string.launcher_media_play,
                state.controls.toggle, actions.mediaToggle,
            )
            MediaButton(R.drawable.ui_next, R.string.launcher_media_next, state.controls.next, actions.mediaNext)
        }
    }
}

@Composable
private fun MediaButton(@DrawableRes icon: Int, @StringRes label: Int, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(painterResource(icon), stringResource(label), tint = Color.White.copy(alpha = if (enabled) 1f else 0.3f))
    }
}

@Composable
internal fun MediaAccessSettings(onOpenSettings: () -> Unit) {
    Text(stringResource(R.string.launcher_media_access), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.launcher_media_access_explanation),
        style = MaterialTheme.typography.bodyMedium,
    )
    OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.launcher_media_settings), color = Color.White)
    }
}
