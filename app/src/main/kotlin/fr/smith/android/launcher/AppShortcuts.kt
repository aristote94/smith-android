package fr.smith.android.launcher

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.os.Process
import androidx.core.graphics.drawable.toBitmap

data class AppShortcut(val packageName: String, val id: String, val label: String, val icon: Bitmap?)

/**
 * Raccourcis publiés par les applications (« Nouveau message »…). Android ne les donne qu'au
 * launcher choisi par défaut : dans tous les autres cas la liste est simplement vide.
 */
class AppShortcuts(context: Context) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val density = context.resources.displayMetrics.densityDpi

    fun allowed(): Boolean = try {
        launcherApps?.hasShortcutHostPermission() == true
    } catch (_: IllegalStateException) {
        false
    }

    fun read(entry: LauncherEntry): List<AppShortcut> = try {
        if (launcherApps == null || !allowed()) {
            emptyList()
        } else {
            val query = LauncherApps.ShortcutQuery()
                .setActivity(ComponentName(entry.packageName, entry.activityName))
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST,
                )
            launcherApps.getShortcuts(query, Process.myUserHandle()).orEmpty()
                .filter { it.isEnabled }
                .sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank }))
                .take(MAX_SHORTCUTS)
                .mapNotNull { info ->
                    val label = info.shortLabel?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val icon = launcherApps.getShortcutIconDrawable(info, density)?.toBitmap(96, 96)
                    AppShortcut(info.`package`, info.id, label, icon)
                }
        }
    } catch (_: SecurityException) {
        emptyList()
    } catch (_: IllegalStateException) {
        // Profil verrouillé.
        emptyList()
    }

    /** @return false si Android refuse : raccourci disparu ou rôle HOME perdu entre-temps. */
    fun launch(shortcut: AppShortcut): Boolean = attempt {
        startShortcut(shortcut.packageName, shortcut.id, null, null, Process.myUserHandle())
    }

    fun openInfo(entry: LauncherEntry): Boolean = attempt {
        startAppDetailsActivity(
            ComponentName(entry.packageName, entry.activityName), Process.myUserHandle(), null, null,
        )
    }

    private fun attempt(action: LauncherApps.() -> Unit): Boolean = try {
        launcherApps?.action() != null
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalStateException) {
        false
    }

    private companion object {
        const val MAX_SHORTCUTS = 4
    }
}
