package com.shebi.talk

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object Notif {
    const val CH_LISTEN = "listen"
    const val CH_CALL = "call"
    const val CH_ONGOING = "ongoing"
    const val CH_MISSED = "missed"
    const val ID_LISTEN = 1
    const val ID_CALL = 2
    const val ID_ONGOING = 3
    const val ID_MISSED = 4
    const val ID_MESSAGE = 5
    const val CH_MESSAGE = "message"

    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_LISTEN, "Listening for calls", NotificationManager.IMPORTANCE_MIN).apply {
            description = "Keeps the app ready to ring when someone calls"
            setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(CH_CALL, "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Shown while a call is ringing"
            setSound(null, null)          // the ring sound is played by the app itself
            enableVibration(false)
        })
        nm.createNotificationChannel(NotificationChannel(CH_ONGOING, "Call in progress", NotificationManager.IMPORTANCE_LOW).apply {
            setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(CH_MISSED, "Missed calls", NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_MESSAGE, "Messages", NotificationManager.IMPORTANCE_HIGH))
    }

    private fun openApp(ctx: Context, code: Int): PendingIntent =
        PendingIntent.getActivity(ctx, code, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), FLAGS)

    fun listening(ctx: Context): Notification =
        NotificationCompat.Builder(ctx, CH_LISTEN)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle("Talk with Shebi")
            .setContentText("Ready for calls")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openApp(ctx, 10))
            .build()

    fun ongoing(ctx: Context): Notification =
        NotificationCompat.Builder(ctx, CH_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle("Call in progress")
            .setContentText("Tap to return to the call")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(openApp(ctx, 11))
            .build()

    @SuppressLint("MissingPermission")
    fun incoming(ctx: Context, title: String) {
        val full = PendingIntent.getActivity(
            ctx, 1,
            Intent(ctx, IncomingCallActivity::class.java).putExtra("title", title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS
        )
        val answer = PendingIntent.getActivity(
            ctx, 2,
            Intent(ctx, MainActivity::class.java).putExtra("answer", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), FLAGS
        )
        val decline = PendingIntent.getBroadcast(ctx, 3, Intent(ctx, CallActionReceiver::class.java).setAction("decline"), FLAGS)
        val n = NotificationCompat.Builder(ctx, CH_CALL)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle(title)
            .setContentText("Tap to answer")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setTimeoutAfter(Cfg.RING_SECONDS * 1000L)
            .setFullScreenIntent(full, true)
            .setContentIntent(answer)
            .addAction(0, "Decline", decline)
            .addAction(0, "Answer", answer)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(ID_CALL, n) } catch (e: SecurityException) { }
    }

    @SuppressLint("MissingPermission")
    fun missed(ctx: Context, title: String) {
        val n = NotificationCompat.Builder(ctx, CH_MISSED)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle("Missed call")
            .setContentText(title)
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx, 12))
            .build()
        try { NotificationManagerCompat.from(ctx).notify(ID_MISSED, n) } catch (e: SecurityException) { }
    }

    /** a caller left a message */
    @SuppressLint("MissingPermission")
    fun message(ctx: Context, from: String, text: String) {
        val n = NotificationCompat.Builder(ctx, CH_MESSAGE)
            .setSmallIcon(R.drawable.ic_stat_call)
            .setContentTitle("Message from $from")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx, 13))
            .build()
        try { NotificationManagerCompat.from(ctx).notify(from, ID_MESSAGE, n) } catch (e: SecurityException) { }
    }

    fun cancel(ctx: Context, id: Int) { NotificationManagerCompat.from(ctx).cancel(id) }
}
