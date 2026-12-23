package com.shebi.talk

import android.Manifest
import android.app.NotificationManager
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Rational
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private var inCall = false
    @Volatile private var autoAnswerUntil = 0L
    private var pendingWebPerm: PermissionRequest? = null
    private var setupStep = 0
    private var declineOnPage: (() -> Unit)? = null

    private val prefs by lazy { getSharedPreferences(Cfg.PREFS, Context.MODE_PRIVATE) }

    // chains the one-time system screens (battery, full-screen call permission)
    private val setupLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { setupNext() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notif.channels(this)

        // Stays "visible" for the page while minimised: Android slows down hidden pages until the line to the call server drops and calls are missed
        web = object : WebView(this) {
            override fun onWindowVisibilityChanged(visibility: Int) { super.onWindowVisibilityChanged(View.VISIBLE) }
        }
        setContentView(FrameLayout(this).apply { addView(web, FrameLayout.LayoutParams(-1, -1)) })

        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = userAgentString + " TalkWithShebiApp/" + BuildConfig.VERSION_NAME
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (u.host in Cfg.APP_HOSTS) return false
                try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (e: Exception) { }
                return true
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread { handleWebPermission(request) }
            }
        }
        web.addJavascriptInterface(Bridge(), "TwsNative")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    inCall -> enterPip()
                    web.canGoBack() -> web.goBack()
                    else -> moveTaskToBack(true)
                }
            }
        })

        val page = web
        declineOnPage = {
            page.post {
                page.evaluateJavascript("(function(){var v=document.getElementById('vIncoming');if(v&&!v.classList.contains('hide'))document.getElementById('btnDecline').click();})()", null)
            }
        }
        Cfg.onDecline = declineOnPage

        handleIntent(intent)
        web.loadUrl(intent?.data?.takeIf { it.host in Cfg.APP_HOSTS }?.toString() ?: homeUrl())

        val missing = wantedPermissions().filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) ActivityCompat.requestPermissions(this, missing.toTypedArray(), REQ_BASIC) else setupNext()
        startListenerIfReady()
        checkForUpdate()
    }

    /** First start after the address change goes through the old address, which passes the saved id and links on to the new one. */
    private fun homeUrl() = if (prefs.getBoolean(Cfg.KEY_MOVED, false)) Cfg.APP_URL else Cfg.OLD_URL

    // ---- update notice: new APKs are published on GitHub Releases (tag android-v<versionCode>) ----
    private fun checkForUpdate() {
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(Cfg.KEY_UPD_CHECK, 0L) < 6 * 3600_000L) return
        Thread {
            try {
                val c = URL(Cfg.RELEASES_API).openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                c.setRequestProperty("Accept", "application/vnd.github+json")
                val body = c.inputStream.bufferedReader().use { it.readText() }
                prefs.edit().putLong(Cfg.KEY_UPD_CHECK, now).apply()
                val j = JSONObject(body)
                val code = j.optString("tag_name").substringAfter("android-v", "").toIntOrNull() ?: return@Thread
                if (code <= BuildConfig.VERSION_CODE) return@Thread
                val name = j.optString("name").ifBlank { "a new version" }
                runOnUiThread {
                    if (isFinishing || inCall) return@runOnUiThread
                    AlertDialog.Builder(this)
                        .setTitle("Update available")
                        .setMessage("$name is ready. Download and install it? (Your links and settings stay.)")
                        .setPositiveButton("Download") { _, _ ->
                            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Cfg.APK_URL))) } catch (e: Exception) { }
                        }
                        .setNegativeButton("Later", null)
                        .show()
                }
            } catch (e: Exception) { /* offline or rate-limited: try again next start */ }
        }.start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
        intent.data?.takeIf { it.host in Cfg.APP_HOSTS }?.let { web.loadUrl(it.toString()) }
    }

    private fun handleIntent(i: Intent?) {
        if (i != null && i.getBooleanExtra("answer", false)) {
            autoAnswerUntil = System.currentTimeMillis() + 90_000
            Ringer.stop(this)
            i.removeExtra("answer")
            // the call may already be showing on the page (app was open in the background): answer it now
            if (::web.isInitialized) web.postDelayed({
                web.evaluateJavascript("(function(){var v=document.getElementById('vIncoming');if(v&&!v.classList.contains('hide')&&window.nativeAutoAnswer)nativeAutoAnswer();})()", null)
            }, 400)
        }
    }

    // ---- permissions ----
    private fun wantedPermissions(): List<String> {
        val l = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= 33) l += Manifest.permission.POST_NOTIFICATIONS
        if (Build.VERSION.SDK_INT >= 31) l += Manifest.permission.BLUETOOTH_CONNECT
        return l
    }

    private fun has(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private fun handleWebPermission(req: PermissionRequest) {
        val need = mutableListOf<String>()
        for (r in req.resources) {
            if (r == PermissionRequest.RESOURCE_AUDIO_CAPTURE && !has(Manifest.permission.RECORD_AUDIO)) need += Manifest.permission.RECORD_AUDIO
            if (r == PermissionRequest.RESOURCE_VIDEO_CAPTURE && !has(Manifest.permission.CAMERA)) need += Manifest.permission.CAMERA
        }
        if (need.isEmpty()) answerWebPermission(req)
        else { pendingWebPerm?.deny(); pendingWebPerm = req; ActivityCompat.requestPermissions(this, need.toTypedArray(), REQ_WEB) }
    }

    private fun answerWebPermission(req: PermissionRequest) {
        val ok = req.resources.filter {
            (it == PermissionRequest.RESOURCE_AUDIO_CAPTURE && has(Manifest.permission.RECORD_AUDIO)) ||
                (it == PermissionRequest.RESOURCE_VIDEO_CAPTURE && has(Manifest.permission.CAMERA))
        }
        if (ok.isEmpty()) req.deny() else req.grant(ok.toTypedArray())
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        pendingWebPerm?.let { pendingWebPerm = null; answerWebPermission(it) }
        if (requestCode == REQ_BASIC) setupNext()
    }

    /** One-time extras so calls can ring reliably: battery exemption, then full-screen call permission (Android 14+). */
    private fun setupNext() {
        while (setupStep < 2) {
            val step = setupStep++
            try {
                if (step == 0) {
                    val pm = getSystemService(PowerManager::class.java)
                    if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                        setupLauncher.launch(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                        return
                    }
                } else if (Build.VERSION.SDK_INT >= 34) {
                    val nm = getSystemService(NotificationManager::class.java)
                    if (!nm.canUseFullScreenIntent()) {
                        setupLauncher.launch(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
                        return
                    }
                }
            } catch (e: Exception) { /* screen not available on this phone: go on */ }
        }
    }

    private fun startListenerIfReady() {
        val code = prefs.getString(Cfg.KEY_CODE, "") ?: ""
        if (code.isNotEmpty()) {
            try { ContextCompat.startForegroundService(this, Intent(this, ListenerService::class.java)) } catch (e: Exception) { }
        }
    }

    // ---- picture-in-picture ----
    private fun enterPip() {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) { moveTaskToBack(true); return }
        try {
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(9, 16)).build())
        } catch (e: Exception) { moveTaskToBack(true) }
    }

    override fun onStart() { super.onStart(); Cfg.visible = true; tellPage(true) }
    override fun onStop() { Cfg.visible = false; tellPage(false); super.onStop() }

    private fun tellPage(front: Boolean) { web.evaluateJavascript("window.nativeFront&&nativeFront($front)", null) }

    override fun onDestroy() {
        if (Cfg.onDecline === declineOnPage) Cfg.onDecline = null
        super.onDestroy()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (inCall) enterPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        web.evaluateJavascript("document.body.classList.toggle('pip', $isInPictureInPictureMode)", null)
    }

    /** What the web page can call as window.TwsNative.* */
    inner class Bridge {
        @JavascriptInterface fun isNative(): Boolean = true
        @JavascriptInterface fun newHome(): Boolean = true   // this app can follow the page to its new address
        @JavascriptInterface fun homeReady() { prefs.edit().putBoolean(Cfg.KEY_MOVED, true).apply() }
        @JavascriptInterface fun appVersion(): String = BuildConfig.VERSION_NAME
        @JavascriptInterface fun isFront(): Boolean = Cfg.visible
        /** a call reached the page while the app is minimised: ring like a phone call */
        @JavascriptInterface fun ring(title: String) { if (!Cfg.visible && !Cfg.inCall) Ringer.start(this@MainActivity, title.take(80)) }
        @JavascriptInterface fun stopRing() { Ringer.stop(this@MainActivity) }
        @JavascriptInterface fun setLinks(json: String) { prefs.edit().putString(Cfg.KEY_LINKS, json).apply() }

        /** where this phone's call alerts arrive, and the secret that lets it read them */
        @JavascriptInterface fun setBox(code: String, secret: String) {
            if (!code.matches(Regex("[a-z0-9]{10}")) || !secret.matches(Regex("[a-z0-9]{20,40}"))) return
            if (code != prefs.getString(Cfg.KEY_CODE, "") || secret != prefs.getString(Cfg.KEY_SECRET, "")) {
                prefs.edit().putString(Cfg.KEY_CODE, code).putString(Cfg.KEY_SECRET, secret).apply()
            }
            runOnUiThread { startListenerIfReady() }
        }

        @JavascriptInterface fun callStarted() {
            runOnUiThread {
                if (inCall) return@runOnUiThread
                inCall = true; Cfg.inCall = true
                AudioRoutes.begin(this@MainActivity)
                try { ContextCompat.startForegroundService(this@MainActivity, Intent(this@MainActivity, CallService::class.java)) } catch (e: Exception) { }
            }
        }

        @JavascriptInterface fun callEnded() {
            runOnUiThread {
                if (!inCall) return@runOnUiThread
                inCall = false; Cfg.inCall = false
                AudioRoutes.end(this@MainActivity)
                stopService(Intent(this@MainActivity, CallService::class.java))
            }
        }

        @JavascriptInterface fun routes(): String = AudioRoutes.routesJson(this@MainActivity)
        @JavascriptInterface fun setRoute(id: String) { AudioRoutes.set(this@MainActivity, id) }
        @JavascriptInterface fun enterPip() { runOnUiThread { this@MainActivity.enterPip() } }

        @JavascriptInterface fun takeAutoAnswer(): Boolean {
            val ok = System.currentTimeMillis() < autoAnswerUntil
            autoAnswerUntil = 0L
            return ok
        }
    }

    private companion object {
        const val REQ_BASIC = 1
        const val REQ_WEB = 2
    }
}
