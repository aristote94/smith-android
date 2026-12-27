package fr.smith.android.launcher

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import androidx.core.content.ContextCompat

internal data class AppUsage(val packageName: String, val millis: Long)

/** [usage] vaut null tant que l'accès aux données d'utilisation n'est pas accordé. */
internal data class BatteryReport(
    val level: Int? = null,
    val charging: Boolean = false,
    val celsius: Float? = null,
    val minutesToFull: Int? = null,
    val usage: List<AppUsage>? = null,
)

internal enum class ScreenChange { SHOWN, PAUSED, STOPPED, ALL_HIDDEN }

internal data class ScreenEvent(
    val change: ScreenChange,
    val time: Long,
    val packageName: String = "",
    val activity: String = "",
)

/**
 * Temps passé à l'écran par application, de la plus utilisée à la moins utilisée. Deux
 * applications côte à côte comptent toutes les deux ; un écran éteint n'en compte aucune.
 */
internal fun screenTime(events: List<ScreenEvent>, start: Long, end: Long): List<AppUsage> {
    val total = HashMap<String, Long>()
    val since = HashMap<String, Long>()
    val visible = HashMap<String, MutableSet<String>>()
    fun hide(packageName: String, at: Long) {
        visible.remove(packageName)
        since.remove(packageName)?.let { total[packageName] = (total[packageName] ?: 0L) + at - it }
    }
    events.forEachIndexed { index, event ->
        when (event.change) {
            ScreenChange.SHOWN -> {
                visible.getOrPut(event.packageName) { HashSet() } += event.activity
                since.getOrPut(event.packageName) { event.time }
            }
            ScreenChange.PAUSED, ScreenChange.STOPPED -> {
                val activities = visible[event.packageName]
                if (activities != null) {
                    if (activities.remove(event.activity) && activities.isEmpty()) hide(event.packageName, event.time)
                } else if (index == 0 && event.change == ScreenChange.PAUSED) {
                    // Déjà à l'écran quand la période commence : son ouverture n'est pas dans la liste.
                    total[event.packageName] = event.time - start
                }
            }
            ScreenChange.ALL_HIDDEN -> since.keys.toList().forEach { hide(it, event.time) }
        }
    }
    since.keys.toList().forEach { hide(it, end) }
    return total.map { AppUsage(it.key, it.value) }.sortedByDescending { it.millis }
}

/**
 * État de la batterie et temps d'écran, lus à la demande et jamais conservés. Android réserve
 * la consommation de chaque application au système : le temps d'écran en est l'indice public.
 */
internal class BatteryUsage(private val context: Context) {
    fun read(now: Long = System.currentTimeMillis()): BatteryReport {
        val status = ContextCompat.registerReceiver(
            context, null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        val level = status?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = status?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val charging = status?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_CHARGING
        val tenths = status?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        return BatteryReport(
            level = if (level >= 0 && scale > 0) level * 100 / scale else null,
            charging = charging,
            // Zéro : capteur absent.
            celsius = if (tenths == 0) null else tenths / 10f,
            minutesToFull = if (charging) minutesToFull() else null,
            usage = if (allowed()) usage(now - PERIOD, now) else null,
        )
    }

    private fun minutesToFull(): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val millis = context.getSystemService(BatteryManager::class.java)?.computeChargeTimeRemaining() ?: -1
        return if (millis > 0) (millis / 60_000).toInt().coerceAtLeast(1) else null
    }

    private fun allowed(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun usage(start: Long, end: Long): List<AppUsage> {
        val source = context.getSystemService(UsageStatsManager::class.java)?.queryEvents(start, end)
            ?: return emptyList()
        val events = ArrayList<ScreenEvent>()
        val event = UsageEvents.Event()
        while (source.getNextEvent(event)) {
            val change = CHANGES[event.eventType] ?: continue
            events += ScreenEvent(change, event.timeStamp, event.packageName.orEmpty(), event.className.orEmpty())
        }
        // L'accueil lui-même n'est pas une application que l'on choisit d'utiliser.
        return screenTime(events, start, end).filter { it.packageName != context.packageName }
    }

    private companion object {
        const val PERIOD = 24 * 60 * 60 * 1000L

        /** Valeurs publiques de UsageEvents.Event ; les plus récentes ne sont jamais émises avant leur version. */
        val CHANGES = mapOf(
            1 to ScreenChange.SHOWN, // ACTIVITY_RESUMED
            2 to ScreenChange.PAUSED, // ACTIVITY_PAUSED
            23 to ScreenChange.STOPPED, // ACTIVITY_STOPPED, Android 10
            16 to ScreenChange.ALL_HIDDEN, // SCREEN_NON_INTERACTIVE, Android 9
            26 to ScreenChange.ALL_HIDDEN, // DEVICE_SHUTDOWN, Android 10
        )
    }
}
