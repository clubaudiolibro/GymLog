package it.clubaudiolibro.gymlog.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import it.clubaudiolibro.gymlog.MainActivity
import it.clubaudiolibro.gymlog.R

/**
 * Notifica silenziosa con il conto alla rovescia di sistema (cronometro): la disegna Android da solo,
 * l'app non fa niente mentre aspetta. Si chiude da sola alla fine (timeout). Niente servizi in primo piano,
 * niente WorkManager, niente wakelock, niente sveglie esatte.
 */
class TimerNotifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    private fun ensureChannel() {
        val ch = NotificationChannel(CHANNEL, "Timer di riposo", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Conto alla rovescia del riposo quando esci dall'app"
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
            setShowBadge(false)
        }
        manager.createNotificationChannel(ch)
    }

    /** Mostra il conto alla rovescia (se le notifiche sono consentite). */
    fun show(remainingMs: Long) {
        if (remainingMs <= 0 || !manager.areNotificationsEnabled()) return
        ensureChannel()
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Riposo")
            .setContentText("Prossima serie tra poco")
            .setWhen(System.currentTimeMillis() + remainingMs)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOnlyAlertOnce(true)
            .setOngoing(false)
            .setCategory(Notification.CATEGORY_STOPWATCH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(remainingMs + 2_000L)
            .build()
        manager.notify(ID, n)
    }

    fun cancel() = manager.cancel(ID)

    private companion object {
        const val CHANNEL = "timer"
        const val ID = 1
    }
}
