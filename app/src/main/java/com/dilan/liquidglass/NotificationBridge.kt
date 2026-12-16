package com.dilan.liquidglass

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.content.Intent
import android.os.Build

class NotificationBridge : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val notification = sbn.notification ?: return
        val extras = notification.extras
        val title = extras.getCharSequence("android.title")?.toString() ?: sbn.packageName
        val text = extras.getCharSequence("android.bigText")?.toString()
            ?: extras.getCharSequence("android.text")?.toString().orEmpty()
        val update = Intent(ACTION_NOTIFICATION).apply {
            setPackage(packageName)
            putExtra("title", title)
            putExtra("text", text)
            putExtra("package", sbn.packageName)
        }
        sendBroadcast(update)
    }

    companion object {
        const val ACTION_NOTIFICATION = "com.dilan.liquidglass.NOTIFICATION"
    }
}
