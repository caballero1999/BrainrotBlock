package de.hendrik.brainrotblock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object Notifs {
    private const val CH_STATUS = "status"
    private const val CH_ALERT = "alert"
    const val ID_VPN = 1
    private const val ID_ALERT = 2

    fun ensure(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_STATUS, "Schutz aktiv", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(CH_ALERT, "Warnungen", NotificationManager.IMPORTANCE_HIGH))
    }

    private fun openApp(c: Context) = PendingIntent.getActivity(
        c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    fun vpn(c: Context): Notification {
        ensure(c)
        return Notification.Builder(c, CH_STATUS)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("Porn-Free-Modus aktiv")
            .setContentText("Über 990.000 Seiten blockiert · SafeSearch an")
            .setOngoing(true)
            .setContentIntent(openApp(c))
            .build()
    }

    fun alert(c: Context, title: String, text: String) {
        ensure(c)
        val n = Notification.Builder(c, CH_ALERT)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openApp(c))
            .build()
        try { c.getSystemService(NotificationManager::class.java).notify(ID_ALERT, n) } catch (_: Exception) { }
    }
}
