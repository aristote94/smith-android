package fr.smith.android.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class LauncherPreferencesTest {
    @Test fun photoOverridesWallpaperAndClearingItRestoresPreviousChoice() {
        val initial = LauncherPreferences()
        assertEquals(true, initial.showsSystemWallpaper)
        assertEquals(false, initial.texture)
        for (system in listOf(true, false)) {
            val photo = initial.copy(systemWallpaper = system, wallpaperUri = "content://example/image")
            assertEquals(false, photo.showsSystemWallpaper)
            assertEquals(system, photo.copy(wallpaperUri = null).showsSystemWallpaper)
        }
    }

    @Test fun favouritesRemainOrderedAndUnique() {
        val initial = LauncherPreferences()
        val state = initial.toggleFavourite("a/A").toggleFavourite("b/B")
            .toggleFavourite("a/A").toggleFavourite("a/A")
        assertEquals(listOf("b/B", "a/A"), state.favourites)
        assertEquals(emptyList<String>(), initial.favourites)
    }

    @Test fun changingFavouritePreservesAppearance() {
        val initial = LauncherPreferences(
            palette = LauncherPalette.GRAPHITE,
            smithIcons = false,
            compactClock = true,
            highContrast = true,
            wallpaperUri = "content://example/image",
        )
        assertEquals(initial.copy(favourites = listOf("a/A")), initial.toggleFavourite("a/A"))
    }

    @Test fun reorderingKeepsUninstalledFavouritesInPlace() {
        val initial = LauncherPreferences(favourites = listOf("a", "gone", "b", "c"))
        assertEquals(listOf("c", "gone", "a", "b"), initial.reorderFavourites(listOf("c", "a", "b")).favourites)
    }

    @Test fun reorderingIgnoresUnknownOrDuplicateKeys() {
        val initial = LauncherPreferences(favourites = listOf("a", "b"))
        assertEquals(initial, initial.reorderFavourites(listOf("b", "x")))
        assertEquals(initial, initial.reorderFavourites(listOf("b", "b")))
    }
}
