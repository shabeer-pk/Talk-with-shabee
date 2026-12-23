package com.shebi.talk

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Keeps one streaming connection open to this phone's call alerts in the Firebase Realtime Database.
 * A caller whose call is not answered by the web page writes an alert there, and the phone rings like for a normal call.
 */
class ListenerService : Service() {
    @Volatile private var running = false
    @Volatile private var conn: HttpURLConnection? = null
    @Volatile private var connBox = ""
    private var worker: Thread? = null
    /** server clock minus phone clock, so that a wrong phone clock does not make fresh calls look old */
    private var skew = 0L
    private var ringingKey = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Notif.channels(this)
        val n = Notif.listening(this)
        if (Build.VERSION.SDK_INT >= 34) startForeground(Notif.ID_LISTEN, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(Notif.ID_LISTEN, n)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // the code may have changed: drop the old stream so the loop reconnects with the new one
        if (connBox.isNotEmpty() && box() != connBox) { val c = conn; Thread { try { c?.disconnect() } catch (e: Exception) { } }.start() }
        if (!running) {
            running = true
            worker = Thread { loop() }.also { it.isDaemon = true; it.start() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        val c = conn
        Thread { try { c?.disconnect() } catch (e: Exception) { } }.start()
        super.onDestroy()
    }

    private fun prefs() = getSharedPreferences(Cfg.PREFS, Context.MODE_PRIVATE)
    private fun box() = (prefs().getString(Cfg.KEY_CODE, "") ?: "") + "/" + (prefs().getString(Cfg.KEY_SECRET, "") ?: "")

    /** Alert keys all sort before "~", so this query returns everything; the database checks the secret in it. */
    private fun open(stream: Boolean): HttpURLConnection {
        val code = prefs().getString(Cfg.KEY_CODE, "") ?: ""
        val secret = prefs().getString(Cfg.KEY_SECRET, "") ?: ""
        val c = URL(Cfg.CLOUD + "alerts/$code.json?orderBy=%22%24key%22&endAt=%22~$secret%22").openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = if (stream) 90000 else 15000          // the stream sends a keep-alive every 30 s
        if (stream) c.setRequestProperty("Accept", "text/event-stream")
        return c
    }

    private fun loop() {
        var wait = 3000L
        while (running) {
            val b = box()
            if (b.length < 20) { sleep(5000); continue }
            connBox = b
            try {
                val c = open(true)
                conn = c
                c.inputStream.bufferedReader().use { r ->
                    val date = c.date
                    if (date > 0) skew = date - System.currentTimeMillis()
                    wait = 3000L
                    var event = ""
                    while (running) {
                        val line = r.readLine() ?: break
                        if (line.startsWith("event:")) event = line.substring(6).trim()
                        else if (line.startsWith("data:")) {
                            if (event == "put" || event == "patch") changed(event, line.substring(5).trim())
                            else if (event == "cancel" || event == "auth_revoked") break
                        }
                    }
                }
            } catch (e: Exception) {
                // no network, or the page has not registered this phone yet: retry below
            }
            try { conn?.disconnect() } catch (e: Exception) { }
            conn = null
            sleep(wait)
            wait = minOf(wait * 2, 60000L)
        }
    }

    private fun changed(event: String, data: String) {
        try {
            val o = JSONObject(data)
            val path = o.optString("path").split("/").filter { it.isNotEmpty() }
            val v = o.optJSONObject("data")
            if (event == "put" && path.size == 2 && v != null) { handle(listOf(Triple(path[0], path[1], v))); return }
            if (event == "put" && path.isEmpty()) { all(v); return }
            // anything else: read the whole (small) list again
            val c = open(false)
            try { all(JSONObject(c.inputStream.bufferedReader().use { it.readText() })) } finally { c.disconnect() }
        } catch (e: Exception) { }
    }

    private fun all(o: JSONObject?) {
        if (o == null) return
        val l = mutableListOf<Triple<String, String, JSONObject>>()
        for (k in o.keys()) {
            val a = o.optJSONObject(k) ?: continue
            for (x in a.keys()) a.optJSONObject(x)?.let { l += Triple(k, x, it) }
        }
        handle(l)
    }

    /** k = link key, x = "c" (call) or "m" (message) */
    private fun handle(list: List<Triple<String, String, JSONObject>>) {
        val p = prefs()
        for ((k, x, a) in list.sortedBy { it.third.optLong("t") }) {
            val t = a.optLong("t")
            if (t <= p.getLong(Cfg.KEY_SEEN, 0L)) continue
            p.edit().putLong(Cfg.KEY_SEEN, t).apply()
            val name = a.optString("n").ifBlank { "Someone" }.take(30)
            if (x == "m") { if (!Cfg.visible) Notif.message(this, name, a.optString("x").take(500)); continue }
            if (a.optBoolean("e")) { if (k == ringingKey) Ringer.stop(this); continue }          // the caller hung up
            val now = System.currentTimeMillis()
            if (now + skew - t > Cfg.RING_SECONDS * 1000L) continue                                // old alert read after a reconnect
            if (Cfg.visible || Cfg.inCall) continue                                                // the open app / current call deals with it
            if (now - Cfg.declinedAt < 60000L && k == ringingKey) continue                         // just declined
            if (!linkMayRing(p.getString(Cfg.KEY_LINKS, null), k)) continue                        // disabled / expired link: stay quiet
            ringingKey = k
            Ringer.start(this, name + if (a.optBoolean("g")) " wants to join the group call" else " is calling")
        }
    }

    /** The page tells us which links are live. A call on any other link must not ring. Unknown list = ring. */
    private fun linkMayRing(json: String?, k: String): Boolean {
        if (json.isNullOrBlank()) return true
        return try {
            val a = JSONArray(json)
            val now = System.currentTimeMillis()
            (0 until a.length()).any { i ->
                val l = a.getJSONObject(i)
                l.optString("k") == k && (l.optLong("exp", 0L) == 0L || now < l.optLong("exp"))
            }
        } catch (e: Exception) { true }
    }

    private fun sleep(ms: Long) { try { Thread.sleep(ms) } catch (e: InterruptedException) { } }
}
