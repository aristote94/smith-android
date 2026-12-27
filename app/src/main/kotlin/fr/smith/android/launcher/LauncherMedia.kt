package fr.smith.android.launcher

import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class MediaControls(
    val toggle: Boolean = false,
    val previous: Boolean = false,
    val next: Boolean = false,
)

internal fun mediaControls(actions: Long, playing: Boolean): MediaControls = MediaControls(
    toggle = (actions and (PlaybackState.ACTION_PLAY_PAUSE or
        (if (playing) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY))) != 0L,
    previous = actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L,
    next = actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L,
)

internal data class LauncherMediaState(
    val connected: Boolean = false,
    val hasSession: Boolean = false,
    val title: String? = null,
    val artist: String? = null,
    val playing: Boolean = false,
    val controls: MediaControls = MediaControls(),
    val packageName: String? = null,
    val art: Bitmap? = null,
)

/** RAM only. All session access and user-initiated commands run on the main thread. */
internal object LauncherMedia {
    private val mutableState = MutableStateFlow(LauncherMediaState())
    val state = mutableState.asStateFlow()
    private var active: MediaController? = null

    fun publish(controllers: List<MediaController>) {
        val selected = controllers.firstOrNull { it.playbackState.isPlaying() }
            ?: controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
            ?: controllers.firstOrNull()
        active = selected
        val playback = selected?.playbackState
        val metadata = selected?.metadata
        mutableState.value = LauncherMediaState(
            connected = true,
            hasSession = selected != null,
            title = metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.ifBlank { null }
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.ifBlank { null },
            artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.ifBlank { null },
            playing = playback.isPlaying(),
            controls = mediaControls(playback?.actions ?: 0L, playback.isPlaying()),
            packageName = selected?.packageName,
            art = metadata?.let(::thumbnail),
        )
    }

    /** Vignette réduite : la pochette d'origine peut peser plusieurs mégaoctets. */
    private fun thumbnail(metadata: MediaMetadata): Bitmap? {
        val source = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: return null
        val side = minOf(source.width, source.height)
        if (side <= 0) return null
        val scale = THUMBNAIL_PX.toFloat() / side
        return try {
            Bitmap.createBitmap(
                source, (source.width - side) / 2, (source.height - side) / 2, side, side,
                Matrix().apply { setScale(scale, scale) }, true,
            )
        } catch (_: RuntimeException) {
            null
        }
    }

    private const val THUMBNAIL_PX = 132

    fun clear() {
        active = null
        mutableState.value = LauncherMediaState()
    }

    fun toggle() {
        val controller = active ?: return
        val playback = controller.playbackState ?: return
        val playing = playback.isPlaying()
        val bits = playback.actions
        if (!mediaControls(bits, playing).toggle) return
        safely {
            when {
                playing && bits and PlaybackState.ACTION_PAUSE != 0L -> controller.transportControls.pause()
                !playing && bits and PlaybackState.ACTION_PLAY != 0L -> controller.transportControls.play()
                else -> {
                    controller.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
                    controller.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
                }
            }
        }
    }

    fun previous() {
        val controller = active ?: return
        val bits = controller.playbackState?.actions ?: return
        if (bits and PlaybackState.ACTION_SKIP_TO_PREVIOUS != 0L) {
            safely { controller.transportControls.skipToPrevious() }
        }
    }

    fun next() {
        val controller = active ?: return
        val bits = controller.playbackState?.actions ?: return
        if (bits and PlaybackState.ACTION_SKIP_TO_NEXT != 0L) {
            safely { controller.transportControls.skipToNext() }
        }
    }

    private fun safely(action: () -> Unit) {
        try {
            action()
        } catch (_: RuntimeException) {
            // The session may have disappeared while the user pressed a control.
        }
    }
}

private fun PlaybackState?.isPlaying(): Boolean =
    this?.state == PlaybackState.STATE_PLAYING || this?.state == PlaybackState.STATE_BUFFERING
