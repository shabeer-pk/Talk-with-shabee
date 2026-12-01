package com.shebi.talk

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator

/** Plays the ring sound + vibration and shows the incoming-call notification. Always works on the main thread. */
object Ringer {
    const val ACTION_CLOSE = "com.shebi.talk.CLOSE_INCOMING"

    private val handler = Handler(Looper.getMainLooper())
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var missedJob: Runnable? = null

    fun start(ctx: Context, title: String) {
        val app = ctx.applicationContext
        handler.post {
            halt(app)
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                val r = RingtoneManager.getRingtone(app, uri)
                if (Build.VERSION.SDK_INT >= 28) {
                    r.isLooping = true
                    r.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                }
                r.play()
                ringtone = r
            } catch (e: Exception) { }
            try {
                val v = app.getSystemService(Vibrator::class.java)
                v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0))
                vibrator = v
            } catch (e: Exception) { }
            Notif.incoming(app, title)
            val job = Runnable { halt(app); Notif.missed(app, title) }
            missedJob = job
            handler.postDelayed(job, Cfg.RING_SECONDS * 1000L)
        }
    }

    /** Stop ringing (answered, declined, or caller gave up). */
    fun stop(ctx: Context) {
        val app = ctx.applicationContext
        handler.post { halt(app) }
    }

    private fun halt(app: Context) {
        try { ringtone?.stop() } catch (e: Exception) { }
        ringtone = null
        try { vibrator?.cancel() } catch (e: Exception) { }
        vibrator = null
        missedJob?.let { handler.removeCallbacks(it) }
        missedJob = null
        Notif.cancel(app, Notif.ID_CALL)
        app.sendBroadcast(Intent(ACTION_CLOSE).setPackage(app.packageName))
    }
}
