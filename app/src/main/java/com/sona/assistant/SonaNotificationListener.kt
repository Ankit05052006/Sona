package com.sona.assistant

import android.service.notification.NotificationListenerService

/**
 * Reads notifications only after the user turns on Notification access in Settings.
 * It keeps no history: Sona asks Android for the current list each time.
 */
class SonaNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotifyStore.attach(this)
    }

    override fun onListenerDisconnected() {
        NotifyStore.detach(this)
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        NotifyStore.detach(this)
        super.onDestroy()
    }
}
