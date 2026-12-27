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
    val indexOnLeft: Boolean = false,
    val haptics: Boolean = true,
    val texture: Boolean = false,
    val systemWallpaper: Boolean = true,
    val badges: Boolean = true,
    val lineIcons: Boolean = true,
) {
    val showsSystemWallpaper: Boolean get() = systemWallpaper && wallpaperUri == null

    fun toggleFavourite(key: String): LauncherPreferences = copy(
        favourites = if (key in favourites) favourites.filterNot { it == key } else favourites + key,
    )

    /**
     * Applique le nouvel ordre des favoris affichés. Ceux dont l'application est absente
     * (mise à jour en cours, carte SD retirée) gardent leur rang au lieu d'être perdus.
     */
    fun reorderFavourites(visible: List<String>): LauncherPreferences {
        val shown = visible.toSet()
        if (shown.size != visible.size || !favourites.containsAll(shown)) return this
        val next = visible.iterator()
        return copy(favourites = favourites.map { if (it in shown) next.next() else it })
    }
}

/** Local, no network/permissions. Favourites start in order of selection and can be reordered. */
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
        indexOnLeft = storage.getBoolean("index_on_left", false),
        haptics = storage.getBoolean("haptics", true),
        // Old builds wrote texture=true even when the user never chose it.
        systemWallpaper = storage.getBoolean("system_wallpaper", storage.getBoolean("texture", true)),
        texture = storage.contains("system_wallpaper") && storage.getBoolean("texture", false),
        badges = storage.getBoolean("badges", true),
        lineIcons = storage.getBoolean("line_icons", true),
    )

    fun write(value: LauncherPreferences) {
        storage.edit()
            .putString("palette", value.palette.name)
            .putBoolean("smith_icons", value.smithIcons)
            .putString("favourites", value.favourites.joinToString("\n"))
            .putString("wallpaper_uri", value.wallpaperUri)
            .putBoolean("high_contrast", value.highContrast)
            .putBoolean("compact_clock", value.compactClock)
            .putBoolean("index_on_left", value.indexOnLeft)
            .putBoolean("haptics", value.haptics)
            .putBoolean("system_wallpaper", value.systemWallpaper)
            .putBoolean("texture", value.texture)
            .putBoolean("badges", value.badges)
            .putBoolean("line_icons", value.lineIcons)
            .apply()
    }
}

/** Only accept content URIs selected through Android's document picker. */
fun Uri.isLauncherWallpaper(): Boolean = scheme == "content"
