package fr.smith.android.launcher

import android.media.session.PlaybackState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherMediaTest {
    @Test fun noActionsDisableAllControls() {
        assertEquals(MediaControls(), mediaControls(0L, false))
    }

    @Test fun playAndPauseCapabilitiesDependOnState() {
        assertTrue(mediaControls(PlaybackState.ACTION_PLAY, false).toggle)
        assertFalse(mediaControls(PlaybackState.ACTION_PLAY, true).toggle)
        assertTrue(mediaControls(PlaybackState.ACTION_PAUSE, true).toggle)
        assertFalse(mediaControls(PlaybackState.ACTION_PAUSE, false).toggle)
    }

    @Test fun toggleAndSkipFlagsAreIndependent() {
        val actions = PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT
        assertEquals(MediaControls(toggle = true, next = true), mediaControls(actions, true))
        assertEquals(MediaControls(toggle = true, next = true), mediaControls(actions, false))
    }
}
