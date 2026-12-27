package fr.smith.android.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTimeTest {
    private fun shown(time: Long, app: String, activity: String = "Main") =
        ScreenEvent(ScreenChange.SHOWN, time, app, activity)
    private fun paused(time: Long, app: String, activity: String = "Main") =
        ScreenEvent(ScreenChange.PAUSED, time, app, activity)
    private fun stopped(time: Long, app: String, activity: String = "Main") =
        ScreenEvent(ScreenChange.STOPPED, time, app, activity)
    private fun times(vararg events: ScreenEvent) =
        screenTime(events.toList(), start = 1_000, end = 2_000).associate { it.packageName to it.millis }

    @Test fun `additionne les passages et classe du plus long au plus court`() {
        val events = listOf(
            shown(1_100, "a"), paused(1_150, "a"), stopped(1_160, "a"),
            shown(1_200, "b"), paused(1_500, "b"),
            shown(1_600, "a"), paused(1_650, "a"),
        )
        assertEquals(
            listOf(AppUsage("b", 300), AppUsage("a", 100)),
            screenTime(events, start = 1_000, end = 2_000),
        )
    }

    @Test fun `passer d'un ecran a l'autre dans une application ne compte pas deux fois`() {
        assertEquals(
            mapOf("a" to 300L),
            times(shown(1_100, "a", "Un"), shown(1_200, "a", "Deux"), paused(1_210, "a", "Un"), paused(1_400, "a", "Deux")),
        )
    }

    @Test fun `application deja ouverte au debut et encore ouverte a la fin`() {
        assertEquals(mapOf("a" to 200L, "b" to 700L), times(paused(1_200, "a"), stopped(1_210, "a"), shown(1_300, "b")))
    }

    @Test fun `ecran eteint arrete tout sans compter la pause tardive`() {
        assertEquals(
            mapOf("a" to 100L),
            times(shown(1_100, "a"), ScreenEvent(ScreenChange.ALL_HIDDEN, 1_200), paused(1_900, "a")),
        )
    }

    @Test fun `un arret sans pause ferme l'application`() {
        assertEquals(mapOf("a" to 50L), times(shown(1_100, "a"), stopped(1_150, "a")))
    }

    @Test fun `sans evenement la liste est vide`() = assertEquals(emptyMap<String, Long>(), times())
}
