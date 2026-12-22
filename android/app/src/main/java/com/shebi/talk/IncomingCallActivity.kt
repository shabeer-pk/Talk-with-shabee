package com.shebi.talk

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

/** Full-screen "Incoming call" screen that appears over the lock screen. */
class IncomingCallActivity : Activity() {
    private val closer = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { finish() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val title = intent.getStringExtra("title") ?: "Incoming call"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(Color.parseColor("#0B1D2E"))
            setPadding(dp(24), dp(96), dp(24), dp(72))
        }
        root.addView(label("Talk with Shebi", 15f, Color.parseColor("#9FB4C8"), false))
        root.addView(label("Incoming call", 22f, Color.WHITE, false).apply { setPadding(0, dp(10), 0, 0) })
        root.addView(label(title, 30f, Color.WHITE, true).apply { setPadding(0, dp(28), 0, 0) })
        root.addView(android.view.View(this), LinearLayout.LayoutParams(0, 0, 1f))

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        row.addView(button("Decline", "#E5484D") { Ringer.stop(this); Cfg.onDecline?.invoke(); finish() })
        row.addView(android.view.View(this), LinearLayout.LayoutParams(dp(40), 1))
        row.addView(button("Answer", "#2BB673") { answer() })
        root.addView(row)
        setContentView(root)

        ContextCompat.registerReceiver(this, closer, IntentFilter(Ringer.ACTION_CLOSE), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onDestroy() {
        try { unregisterReceiver(closer) } catch (e: Exception) { }
        super.onDestroy()
    }

    private fun answer() {
        val go = {
            startActivity(
                Intent(this, MainActivity::class.java).putExtra("answer", true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            finish()
        }
        val km = getSystemService(KeyguardManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && km.isKeyguardLocked) {
            km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { go() }
                override fun onDismissError() { go() }
            })
        } else go()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun label(t: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color); gravity = Gravity.CENTER
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun button(t: String, color: String, onClick: () -> Unit) = TextView(this).apply {
        text = t; textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setTypeface(typeface, Typeface.BOLD)
        background = GradientDrawable().apply { cornerRadius = dp(40).toFloat(); setColor(Color.parseColor(color)) }
        layoutParams = LinearLayout.LayoutParams(dp(130), dp(64))
        setOnClickListener { onClick() }
    }

}
