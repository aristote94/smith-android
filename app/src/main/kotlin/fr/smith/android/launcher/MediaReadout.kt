package fr.smith.android.launcher

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.smith.android.R

/**
 * Lecture en arrière-plan, musique ou vidéo. Toucher ouvre l'application ; glisser à gauche
 * passe au suivant, à droite au précédent. Sans l'accès multimédia, le titre reste inconnu :
 * les commandes marchent et toucher mène au réglage.
 */
@Composable
internal fun NowPlaying(
    state: LauncherMediaState,
    actions: LauncherActions,
    haptics: LauncherHaptics,
    onOpen: () -> Unit,
) {
    val previous = stringResource(R.string.launcher_media_previous)
    SwipeRow(
        haptics = haptics,
        toRight = SwipeAction(R.drawable.ui_previous) { if (state.controls.previous) actions.mediaPrevious() },
        toLeft = SwipeAction(R.drawable.ui_next) { if (state.controls.next) actions.mediaNext() },
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        Surface(color = Color(0xF21E2124), contentColor = Color.White, shape = RoundedCornerShape(22.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpen)
                    .semantics {
                        if (state.controls.previous) {
                            customActions = listOf(CustomAccessibilityAction(previous) { actions.mediaPrevious(); true })
                        }
                    }
                    .heightIn(min = 64.dp).padding(start = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF313A3E)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.art != null) {
                        Image(state.art.asImageBitmap(), null, Modifier.size(44.dp))
                    } else {
                        Icon(painterResource(R.drawable.ui_note), null, Modifier.size(22.dp), tint = Color.White)
                    }
                }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        state.title ?: stringResource(
                            if (state.playing) R.string.launcher_media_playing else R.string.launcher_media_paused,
                        ),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    (state.artist ?: if (state.connected) null else stringResource(R.string.launcher_media_reveal))?.let {
                        Text(
                            it,
                            color = Color(0xFFB8BEC1),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                MediaButton(
                    if (state.playing) R.drawable.ui_pause else R.drawable.ui_play,
                    if (state.playing) R.string.launcher_media_pause else R.string.launcher_media_play,
                    state.controls.toggle, actions.mediaToggle,
                )
                MediaButton(R.drawable.ui_next, R.string.launcher_media_next, state.controls.next, actions.mediaNext)
            }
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
