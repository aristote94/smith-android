package fr.smith.android.launcher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.smith.android.R

@Composable
internal fun MediaReadout(state: LauncherMediaState, actions: LauncherActions) {
    // When not authorised, keep home uncluttered; the explanation is available in settings.
    if (!state.connected) return
    if (!state.hasSession) {
        Text(
            stringResource(R.string.launcher_media_idle),
            color = Color(0xFFDDDDDD),
            style = MaterialTheme.typography.bodyMedium,
        )
        return
    }
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            state.title ?: stringResource(R.string.launcher_media_untitled),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        state.artist?.let {
            Text(it, color = Color(0xFFDDDDDD), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = actions.mediaPrevious, enabled = state.controls.previous) {
                Text(stringResource(R.string.launcher_media_previous))
            }
            TextButton(onClick = actions.mediaToggle, enabled = state.controls.toggle) {
                Text(stringResource(if (state.playing) R.string.launcher_media_pause else R.string.launcher_media_play))
            }
            TextButton(onClick = actions.mediaNext, enabled = state.controls.next) {
                Text(stringResource(R.string.launcher_media_next))
            }
        }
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
        Text(stringResource(R.string.launcher_media_settings))
    }
}
