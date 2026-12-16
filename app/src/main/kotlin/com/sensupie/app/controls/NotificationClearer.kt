package com.sensupie.app.controls

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.sensupie.app.data.NowPlayingState
import com.sensupie.app.data.PieStateRepository

class NotificationClearer : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        refreshState()
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshState()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshState()
    }

    private fun refreshState() {
        runCatching {
            val count = activeNotifications?.count { it.isClearable } ?: 0
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val comp = ComponentName(this, NotificationClearer::class.java)
            val controllers = msm.getActiveSessions(comp)
            activeController = controllers.firstOrNull()
            val c = activeController
            if (c != null) {
                val meta = c.metadata
                val pb = c.playbackState
                val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                    ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
                val state = NowPlayingState(
                    isPlaying = pb?.state == PlaybackState.STATE_PLAYING,
                    title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                    artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty(),
                    packageName = c.packageName.orEmpty(),
                    positionMs = pb?.position ?: 0L,
                    durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
                    artBitmap = art,
                )
                PieStateRepository.updateNowPlaying(state, count)
            } else {
                PieStateRepository.updateNowPlaying(NowPlayingState(), count)
            }
        }
    }

    companion object {
        private var instance: NotificationClearer? = null
        private var activeController: MediaController? = null

        fun clearAllActive() {
            runCatching { instance?.cancelAllNotifications() }
        }

        fun seekToFraction(fraction: Float) {
            val c = activeController ?: return
            val dur = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: return
            if (dur > 0L) {
                c.transportControls.seekTo((dur * fraction).toLong())
            }
        }
    }
}
