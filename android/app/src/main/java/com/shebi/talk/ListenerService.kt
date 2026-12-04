package com.shebi.talk

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Keeps one streaming connection to ntfy.sh for the host's secret topic.
 * When the web page publishes "<name> is calling", the phone rings like a normal call.
 */
class ListenerService : Service() {
    @Volatile private var running = false
    @Volatile private var conn: HttpURLConnection? = null
    @Volatile private var connTopic = ""
    private var worker: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Notif.channels(this)
        val n = Notif.listening(this)
        if (Build.VERSION.SDK_INT >= 34) startForeground(Notif.ID_LISTEN, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(Notif.ID_LISTEN, n)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // topic may have changed: drop the old stream so the loop reconnects with the new one
        val topic = prefs().getString(Cfg.KEY_TOPIC, "") ?: ""
        if (topic != connTopic) { try { conn?.disconnect() } catch (e: Exception) { } }
        if (!running) {
            running = true
            worker = Thread { loop() }.also { it.isDaemon = true; it.start() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        try { conn?.disconnect() } catch (e: Exception) { }
        super.onDestroy()
    }

    private fun prefs() = getSharedPreferences(Cfg.PREFS, Context.MODE_PRIVATE)

    private fun loop() {
        var wait = 3000L
        while (running) {
            val topic = prefs().getString(Cfg.KEY_TOPIC, "") ?: ""
            if (topic.isEmpty()) { sleep(5000); continue }
            try {
                connTopic = topic
                val since = prefs().getLong(Cfg.KEY_SINCE, System.currentTimeMillis() / 1000)
                val c = URL("https://ntfy.sh/$topic/json?since=$since").openConnection() as HttpURLConnection
                c.connectTimeout = 15000
                c.readTimeout = 120000          // ntfy sends a keepalive about every 55 s
                conn = c
                c.inputStream.bufferedReader().use { r ->
                    wait = 3000L
                    while (running) {
                        val line = r.readLine() ?: break
                        handle(line)
                    }
                }
            } catch (e: Exception) {
                // network dropped: retry below
            }
            conn = null
            sleep(wait)
            wait = minOf(wait * 2, 60000L)
        }
    }

    private fun handle(line: String) {
        try {
            val o = JSONObject(line)
            val ev = o.optString("event")
            // the caller hung up (or Shebi answered elsewhere): the web page clears the alert, so stop ringing
            if (ev == "message_clear" || ev == "message_delete") { Ringer.stop(this); return }
            if (ev != "message") return
            val id = o.optString("id")
            val time = o.optLong("time", 0L)
            val p = prefs()
            if (id == p.getString(Cfg.KEY_LAST_ID, "")) return
            p.edit().putString(Cfg.KEY_LAST_ID, id).putLong(Cfg.KEY_SINCE, time).apply()
            if (System.currentTimeMillis() / 1000 - time > Cfg.RING_SECONDS) return      // old message replayed after a reconnect
            if (Cfg.visible || Cfg.inCall) return                                           // the open app / current call deals with it
            if (!linkMayRing(p.getString(Cfg.KEY_LINKS, null), o.optString("sequence_id"))) return  // disabled / expired link: stay quiet
            val title = o.optString("title").ifBlank { "Incoming call" }.replace("📞", "").trim()
            Ringer.start(this, title)
        } catch (e: Exception) { }
    }

    /** The page tells us which links are live. A call on any other link must not ring. Unknown list (old page) = ring. */
    private fun linkMayRing(json: String?, seq: String): Boolean {
        if (json.isNullOrBlank() || !seq.startsWith("c-")) return true
        return try {
            val k = seq.removePrefix("c-")
            val a = org.json.JSONArray(json)
            val now = System.currentTimeMillis()
            (0 until a.length()).any { i ->
                val l = a.getJSONObject(i)
                l.optString("k") == k && (l.optLong("exp", 0L) == 0L || now < l.optLong("exp"))
            }
        } catch (e: Exception) { true }
    }

        private fun sleep(ms: Long) { try { Thread.sleep(ms) } catch (e: InterruptedException) { } }
}
