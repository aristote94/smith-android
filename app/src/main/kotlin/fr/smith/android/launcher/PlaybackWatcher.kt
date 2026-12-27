package fr.smith.android.launcher

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Repli sans autorisation : Android dit si un média joue (musique ou vidéo), jamais lequel.
 * Les commandes passent par les touches multimédia, comme celles d'un casque.
 */
internal class PlaybackWatcher(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val mutableState = MutableStateFlow(LauncherMediaState())
    val state = mutableState.asStateFlow()

    private val callback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) =
            update(configs.orEmpty())
    }
    private val forget = Runnable { mutableState.value = LauncherMediaState() }

    fun start() {
        audio ?: return
        audio.registerAudioPlaybackCallback(callback, handler)
        update(audio.activePlaybackConfigurations)
    }

    fun stop() {
        audio?.unregisterAudioPlaybackCallback(callback)
        handler.removeCallbacks(forget)
    }

    /** [active] ne contient que les lecteurs en marche ; isMusicActive, lui, tarde après une pause. */
    private fun update(active: List<AudioPlaybackConfiguration>) {
        val playing = active.any { it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA }
        if (!playing && !mutableState.value.hasSession) return
        handler.removeCallbacks(forget)
        mutableState.value = LauncherMediaState(
            hasSession = true,
            playing = playing,
            controls = MediaControls(toggle = true, previous = true, next = true),
        )
        // En pause, l'afficheur reste le temps de pouvoir reprendre.
        if (!playing) handler.postDelayed(forget, KEEP_AFTER_PAUSE_MS)
    }

    fun toggle() = press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    fun previous() = press(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    fun next() = press(KeyEvent.KEYCODE_MEDIA_NEXT)

    private fun press(code: Int) {
        audio?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio?.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private companion object {
        const val KEEP_AFTER_PAUSE_MS = 120_000L
    }
}
