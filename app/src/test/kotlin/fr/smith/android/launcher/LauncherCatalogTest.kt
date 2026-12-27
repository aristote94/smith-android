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

    @Test fun ranksPrefixThenWordThenInitialsThenInside() {
        fun app(label: String) = LauncherEntry("org.example.${label.hashCode()}", "Main", label)
        val inside = app("Instagram")
        val initials = app("Super Tapis Rouge")
        val word = app("Jeu Station")
        val prefix = app("Stock")
        val all = listOf(inside, word, prefix, initials)
        assertEquals(listOf(prefix, word, initials, inside), searchLauncherEntries(all, "st"))
    }

    @Test fun searchIgnoresAccentsBothWays() {
        val screen = notes.copy(label = "Écran")
        assertEquals(listOf(screen), searchLauncherEntries(listOf(screen, camera), "ecran"))
        assertEquals(listOf(camera), searchLauncherEntries(listOf(screen, camera), "caméra"))
    }

    @Test fun sectionPositionsCountHeaders() {
        val sections = appSections(listOf(camera, camera.copy(activityName = "B"), editor, notes))
        assertEquals(mapOf("C" to 0, "E" to 3, "N" to 5), sectionPositions(sections))
    }

    @Test fun enterTargetsAppOnlyWhenAWordStartsWithTheQuery() {
        assertEquals(camera, bestLauncherMatch(entries, "cam"))
        assertEquals(null, bestLauncherMatch(entries, "example"))
        assertEquals(null, bestLauncherMatch(entries, "camera pas chère"))
        assertEquals(null, bestLauncherMatch(entries, " "))
    }
}
