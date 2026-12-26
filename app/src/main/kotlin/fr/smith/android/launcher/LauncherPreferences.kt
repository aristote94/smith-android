package fr.smith.android.launcher

import android.content.Context
import android.net.Uri

enum class LauncherPalette { AMOLED, GRAPHITE }

data class LauncherPreferences(
    val palette: LauncherPalette = LauncherPalette.AMOLED,
    val smithIcons: Boolean = true,
    val favourites: List<String> = emptyList(),
    val wallpaperUri: String? = null,
    val compactClock: Boolean = false,
    val highContrast: Boolean = false,
) {
    fun toggleFavourite(key: String): LauncherPreferences = copy(
        favourites = if (key in favourites) favourites.filterNot { it == key } else favourites + key,
    )
}

/** Local, no network/permissions. Order of favourites is order of selection. */
class LauncherPreferenceStore(context: Context) {
    private val storage = context.getSharedPreferences("smith_launcher_v2", Context.MODE_PRIVATE)

    fun read(): LauncherPreferences = LauncherPreferences(
        palette = LauncherPalette.entries.firstOrNull {
            it.name == storage.getString("palette", null)
        } ?: LauncherPalette.AMOLED,
        smithIcons = storage.getBoolean("smith_icons", true),
        favourites = storage.getString("favourites", "").orEmpty()
            .lineSequence().filter { it.isNotBlank() }.distinct().toList(),
        wallpaperUri = storage.getString("wallpaper_uri", null),
        highContrast = storage.getBoolean("high_contrast", false),
        compactClock = storage.getBoolean("compact_clock", false),
    )

    fun write(value: LauncherPreferences) {
        storage.edit()
            .putString("palette", value.palette.name)
            .putBoolean("smith_icons", value.smithIcons)
            .putString("favourites", value.favourites.joinToString("\n"))
            .putString("wallpaper_uri", value.wallpaperUri)
            .putBoolean("high_contrast", value.highContrast)
            .putBoolean("compact_clock", value.compactClock)
            .apply()
    }
}

/** Only accept content URIs selected through Android's document picker. */
fun Uri.isLauncherWallpaper(): Boolean = scheme == "content"
