package com.custom.oneuiaod

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class AodNotificationListener : NotificationListenerService() {

    companion object {
        var instance: AodNotificationListener? = null
        var activePackages: List<String> = emptyList()
        var onUpdateListener: (() -> Unit)? = null
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        refreshNotifications()
    }

    override fun onListenerDisconnected() {
        instance = null
        activePackages = emptyList()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    fun refreshNotifications() {
        try {
            val list = activeNotifications ?: emptyArray()
            val pkgs = list
                .filter { !it.isOngoing }
                .map { it.packageName }
                .filter { it != packageName && it != "android" && it != "com.android.systemui" }
                .distinct()
                .take(6)

            activePackages = pkgs
            mainHandler.post { onUpdateListener?.invoke() }
        } catch (_: Exception) {
        }
    }

    fun getActiveMediaController(): MediaController? {
        return try {
            val msm = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val sessions = msm.getActiveSessions(
                ComponentName(this, AodNotificationListener::class.java)
            )
            sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: sessions.firstOrNull()
        } catch (_: Exception) {
            null
        }
    }
}
