package fr.smith.android.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class FavouriteBadgesTest {
    private val alert = BadgeEntry("mail", currentUser = true, clearable = true, summary = false, allowed = true)

    @Test fun countsOnlyEligibleFavouriteNotifications() {
        val active = sequenceOf(
            alert, alert, alert.copy(summary = true), alert.copy(currentUser = false),
            alert.copy(allowed = false), alert.copy(clearable = false), alert.copy(packageName = "other"),
        )
        assertEquals(mapOf("mail" to 2), badgeCounts(active, setOf("mail")))
    }

    @Test fun removingLastAlertOrFavouriteClearsCount() {
        assertEquals(emptyMap<String, Int>(), badgeCounts(emptySequence(), setOf("mail")))
        assertEquals(emptyMap<String, Int>(), badgeCounts(sequenceOf(alert), emptySet()))
    }
}
