package fr.smith.android.launcher

import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory exchange between the visible home screen and the Android listener. */
internal object FavouriteBadges {
    val packages = MutableStateFlow(emptySet<String>())
    val counts = MutableStateFlow(emptyMap<String, Int>())
}

internal data class BadgeEntry(
    val packageName: String,
    val currentUser: Boolean,
    val clearable: Boolean,
    val summary: Boolean,
    val allowed: Boolean,
)

internal fun badgeCounts(entries: Sequence<BadgeEntry>, favourites: Set<String>): Map<String, Int> =
    entries.filter {
        it.currentUser && it.clearable && !it.summary && it.allowed && it.packageName in favourites
    }.groupingBy { it.packageName }.eachCount()
