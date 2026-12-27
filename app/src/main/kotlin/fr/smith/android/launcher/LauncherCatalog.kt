package fr.smith.android.launcher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** Une activité lançable, pas seulement un paquet (plusieurs entrées possibles par application). */
data class LauncherEntry(val packageName: String, val activityName: String, val label: String) {
    val key: String get() = "$packageName/$activityName"
}

fun searchLauncherEntries(entries: List<LauncherEntry>, query: String): List<LauncherEntry> {
    val needle = query.trim().searchable()
    if (needle.isEmpty()) return entries
    // Tri stable : à pertinence égale, l'ordre alphabétique du catalogue est conservé.
    return entries.mapNotNull { entry -> searchRank(entry, needle)?.let { it to entry } }
        .sortedBy { it.first }.map { it.second }
}

/** Application que vise sans ambiguïté la saisie (début d'un mot) ; sinon la recherche part sur le web. */
fun bestLauncherMatch(entries: List<LauncherEntry>, query: String): LauncherEntry? {
    val needle = query.trim().searchable()
    if (needle.isEmpty()) return null
    return searchLauncherEntries(entries, query).firstOrNull()?.takeIf { (searchRank(it, needle) ?: 9) <= 1 }
}

/** Du plus au moins pertinent ; null si l'application ne correspond pas. */
private fun searchRank(entry: LauncherEntry, needle: String): Int? {
    val label = entry.label.trim().searchable()
    val words = label.split(' ', '-', '_', '.').filter { it.isNotEmpty() }
    return when {
        label.startsWith(needle) -> 0
        words.any { it.startsWith(needle) } -> 1
        needle.length > 1 && words.joinToString("") { it.take(1) }.startsWith(needle) -> 2
        needle in label -> 3
        needle in entry.packageName.lowercase(Locale.ROOT) -> 4
        else -> null
    }
}

private val DIACRITICS = Regex("\\p{Mn}+")

/** « Écran » se trouve en tapant « ecran ». */
private fun String.searchable(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(DIACRITICS, "").lowercase(Locale.ROOT)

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
