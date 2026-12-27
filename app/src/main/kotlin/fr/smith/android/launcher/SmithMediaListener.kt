package fr.smith.android.launcher

import android.annotation.SuppressLint
import android.app.Notification
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Optional Android notification-listener component for media sessions and favourite badges.
 * Does not read notification contents, persist media metadata or collect data.
 */
class SmithMediaListener : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private var manager: MediaSessionManager? = null
    private var controllers = emptyList<MediaController>()
    private var listening = false

    private var badgeJob: Job? = null
    private var pending = false
    private val recount = Runnable {
        pending = false
        val packages = FavouriteBadges.packages.value
        if (packages.isEmpty()) return@Runnable
        FavouriteBadges.counts.value = try {
            val ranking = currentRanking
            val item = Ranking()
            val user = Process.myUserHandle()
            val entries = activeNotifications.orEmpty().asSequence()
                .filter { it.packageName in packages }
                .map {
                    BadgeEntry(
                        it.packageName,
                        it.user == user,
                        it.isClearable,
                        it.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
                        ranking.getRanking(it.key, item) && item.canShowBadge(),
                    )
                }
            badgeCounts(entries, packages)
        } catch (_: SecurityException) {
            emptyMap()
        }
    }

    private fun scheduleRecount() {
        if (badgeJob != null && FavouriteBadges.packages.value.isNotEmpty() && !pending) {
            pending = true
            handler.postDelayed(recount, 100L)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = scheduleRecount()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = scheduleRecount()
    override fun onNotificationRankingUpdate(rankingMap: RankingMap) = scheduleRecount()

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
        stopBadges()
        badgeJob = CoroutineScope(Dispatchers.Main).launch {
            FavouriteBadges.packages.collect {
                FavouriteBadges.counts.value = emptyMap()
                scheduleRecount()
            }
        }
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

    private fun stopBadges() {
        badgeJob?.cancel()
        badgeJob = null
        handler.removeCallbacks(recount)
        pending = false
        FavouriteBadges.counts.value = emptyMap()
    }

    override fun onListenerDisconnected() {
        stopBadges()
        disconnect()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        stopBadges()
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
