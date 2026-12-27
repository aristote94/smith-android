package fr.smith.android.launcher

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import fr.smith.android.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private val Muted = Color(0xFFB8BEC1)
private const val SHOWN_APPS = 8

/** Batterie et applications les plus présentes à l'écran ; toucher une ligne ouvre sa page Android. */
@Composable
internal fun BatterySheet(
    entries: List<LauncherEntry>,
    preferences: LauncherPreferences,
    actions: LauncherActions,
    onDismiss: () -> Unit,
) {
    var report by remember { mutableStateOf<BatteryReport?>(null) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        // Relu au retour des réglages Android : l'accès vient peut-être d'être accordé.
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                report = actions.battery()
                delay(30_000L)
            }
        }
    }
    LauncherSheet(onDismiss) { close ->
        SheetTitle(R.string.launcher_battery_title)
        val current = report ?: return@LauncherSheet
        Note(batterySummary(current), Color.White)
        SheetDivider()
        val usage = current.usage
        if (usage == null) {
            Note(stringResource(R.string.launcher_usage_explanation))
            SheetRow(stringResource(R.string.launcher_usage_allow), onClick = actions.usageAccess)
        } else {
            val shown = remember(usage, entries) {
                val byPackage = entries.associateBy { it.packageName }
                usage.filter { it.millis >= 60_000L }
                    .mapNotNull { app -> byPackage[app.packageName]?.let { it to app.millis } }
                    .take(SHOWN_APPS)
            }
            Note(stringResource(if (shown.isEmpty()) R.string.launcher_usage_empty else R.string.launcher_usage_note))
            shown.forEach { (entry, millis) ->
                UsageRow(entry, millis, millis.toFloat() / shown.first().second, preferences) {
                    close { actions.appInfo(entry) }
                }
            }
        }
        SheetDivider()
        SheetRow(stringResource(R.string.launcher_battery_settings), onClick = actions.batterySettings)
        if (usage != null) SheetRow(stringResource(R.string.launcher_usage_manage), onClick = actions.usageAccess)
    }
}

@Composable
private fun UsageRow(
    entry: LauncherEntry,
    millis: Long,
    share: Float,
    preferences: LauncherPreferences,
    onClick: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.launcher_app_info), onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        AppLabel(entry, preferences) {
            Text(duration((millis / 60_000L).toInt()), color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
        Box(
            Modifier.padding(horizontal = 8.dp).fillMaxWidth(share.coerceIn(0.01f, 1f)).height(3.dp)
                .clip(CircleShape).background(Color.White.copy(alpha = 0.7f)),
        )
    }
}

@Composable
private fun Note(text: String, color: Color = Muted) {
    Text(
        text,
        Modifier.padding(horizontal = 24.dp, vertical = 5.dp),
        color = color,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun batterySummary(report: BatteryReport): String = listOfNotNull(
    report.level?.let { stringResource(R.string.launcher_battery, it) },
    if (report.charging) stringResource(R.string.launcher_battery_charging) else null,
    report.minutesToFull?.let { stringResource(R.string.launcher_battery_full_in, duration(it)) },
    report.celsius?.let { stringResource(R.string.launcher_battery_temperature, it) },
).joinToString(" · ")

@Composable
private fun duration(minutes: Int): String =
    if (minutes < 60) {
        stringResource(R.string.launcher_minutes, minutes)
    } else {
        stringResource(R.string.launcher_hours, minutes / 60, minutes % 60)
    }
