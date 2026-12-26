package fr.smith.android.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LauncherCatalogTest {
    private val camera = LauncherEntry("com.example.photo", "Camera", "Camera")
    private val editor = LauncherEntry("com.example.photo", "Editor", "Editor")
    private val notes = LauncherEntry("org.example.notes", "Main", "Notes")
    private val entries = listOf(camera, editor, notes)

    @Test fun emptyQueryReturnsAll() {
        assertEquals(entries, searchLauncherEntries(entries, "  "))
    }

    @Test fun searchesLabelsCaseInsensitively() {
        assertEquals(listOf(camera), searchLauncherEntries(entries, "  CAM "))
    }

    @Test fun searchesPackagesAndKeepsDistinctActivities() {
        assertEquals(listOf(camera, editor), searchLauncherEntries(entries, "example.photo"))
        assertNotEquals(camera.key, editor.key)
    }

    @Test fun unmatchedQueryReturnsEmpty() {
        assertEquals(emptyList<LauncherEntry>(), searchLauncherEntries(entries, "missing"))
    }

    @Test fun indexGroupsAccentsAndSymbolsWithoutLosingActivities() {
        val accented = notes.copy(label = " École")
        val digits = camera.copy(label = "123")
        val sections = appSections(listOf(digits, accented, editor))
        assertEquals(listOf("#", "E"), sections.keys.toList())
        assertEquals(listOf(accented, editor), sections["E"])
    }
}
