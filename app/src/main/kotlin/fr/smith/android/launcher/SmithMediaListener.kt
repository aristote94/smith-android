package fr.smith.android.launcher

import android.annotation.SuppressLint
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService

/**
 * Optional Android notification-listener component exclusively for MediaSession access.
 * Does not read notification contents, persist media metadata or collect data.
 */
class SmithMediaListener : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private var manager: MediaSessionManager? = null
    private var controllers = emptyList<MediaController>()
    private var listening = false

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onSessionDestroyed() = refreshSessions()
    }

    private val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { sessions ->
        if (listening) replaceSessions(sessions.orEmpty())
    }

    // Enabled notification listener is the documented alternative to privileged MEDIA_CONTENT_CONTROL.
    @SuppressLint("MissingPermission")
    override fun onListenerConnected() {
        super.onListenerConnected()
        disconnect()
        val sessionManager = getSystemService(MediaSessionManager::class.java) ?: return
        manager = sessionManager
        try {
            sessionManager.addOnActiveSessionsChangedListener(
                sessionListener, ComponentName(this, SmithMediaListener::class.java), handler,
            )
            listening = true
            refreshSessions()
        } catch (_: SecurityException) {
            disconnect()
        }
    }

    @SuppressLint("MissingPermission")
    private fun refreshSessions() {
        if (!listening) return
        try {
            val sessionManager = manager ?: return
            replaceSessions(sessionManager.getActiveSessions(ComponentName(this, SmithMediaListener::class.java)))
        } catch (_: SecurityException) {
            disconnect()
        }
    }

    private fun replaceSessions(sessions: List<MediaController>) {
        controllers.forEach { runCatching { it.unregisterCallback(mediaCallback) } }
        controllers = sessions
        controllers.forEach { it.registerCallback(mediaCallback, handler) }
        publish()
    }

    private fun publish() {
        if (!listening) return
        try {
            LauncherMedia.publish(controllers)
        } catch (_: SecurityException) {
            disconnect()
        }
    }

    override fun onListenerDisconnected() {
        disconnect()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }

    private fun disconnect() {
        listening = false
        runCatching { manager?.removeOnActiveSessionsChangedListener(sessionListener) }
        manager = null
        controllers.forEach { runCatching { it.unregisterCallback(mediaCallback) } }
        controllers = emptyList()
        LauncherMedia.clear()
    }
}
