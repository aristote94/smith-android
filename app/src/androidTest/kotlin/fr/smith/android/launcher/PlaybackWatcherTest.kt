package fr.smith.android.launcher

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Joue un vrai son : la détection dépend d'Android, pas seulement de notre code. */
class PlaybackWatcherTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test fun detectsPlaybackThenKeepsControlsWhilePaused() {
        lateinit var watcher: PlaybackWatcher
        instrumentation.runOnMainSync {
            watcher = PlaybackWatcher(instrumentation.targetContext)
            watcher.start()
        }
        val track = silentLoop()
        try {
            assertFalse(watcher.state.value.hasSession)
            track.play()
            assertTrue("lecture non détectée", eventually { watcher.state.value.playing })
            track.pause()
            assertTrue("pause non détectée", eventually { !watcher.state.value.playing })
            assertTrue(watcher.state.value.hasSession)
            assertTrue(watcher.state.value.controls.toggle)
        } finally {
            track.release()
            instrumentation.runOnMainSync { watcher.stop() }
        }
    }

    private fun silentLoop(): AudioTrack {
        val frames = 22_050
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
            )
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(frames).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
            )
            .setBufferSizeInBytes(frames * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build().apply {
                write(ShortArray(frames), 0, frames)
                setLoopPoints(0, frames, -1)
            }
    }

    private fun eventually(condition: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + 8_000
        while (SystemClock.uptimeMillis() < end) {
            if (condition()) return true
            SystemClock.sleep(50)
        }
        return false
    }
}
