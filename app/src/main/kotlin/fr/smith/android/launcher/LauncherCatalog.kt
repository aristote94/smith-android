package fr.smith.android.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.text.Collator
import java.util.Locale

/** Une activité lançable, pas seulement un paquet (plusieurs entrées possibles par application). */
data class LauncherEntry(val packageName: String, val activityName: String, val label: String) {
    val key: String get() = "$packageName/$activityName"
}

fun searchLauncherEntries(entries: List<LauncherEntry>, query: String): List<LauncherEntry> {
    val needle = query.trim()
    return if (needle.isEmpty()) entries else entries.filter {
        it.label.contains(needle, ignoreCase = true) ||
            it.packageName.contains(needle, ignoreCase = true)
    }
}

/** Visibilité limitée aux activités MAIN/LAUNCHER ; ne demande pas QUERY_ALL_PACKAGES. */
class LauncherCatalog(private val context: Context) {
    @Suppress("DEPRECATION")
    fun read(): List<LauncherEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val results = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            pm.queryIntentActivities(intent, 0)
        }
        val collator = Collator.getInstance(Locale.getDefault())
        return results.mapNotNull { result ->
            val activity = result.activityInfo ?: return@mapNotNull null
            if (activity.packageName == context.packageName || !activity.exported) {
                return@mapNotNull null
            }
            LauncherEntry(
                packageName = activity.packageName,
                activityName = activity.name,
                label = result.loadLabel(pm).toString().ifBlank { activity.packageName },
            )
        }.distinctBy { it.key }.sortedWith { a, b ->
            collator.compare(a.label, b.label).takeIf { it != 0 } ?: a.key.compareTo(b.key)
        }
    }

    fun launch(entry: LauncherEntry) {
        context.startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName(entry.packageName, entry.activityName))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
        )
    }
}
