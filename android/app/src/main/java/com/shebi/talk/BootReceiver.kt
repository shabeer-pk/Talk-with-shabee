package com.shebi.talk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/** Start listening for calls again after the phone restarts or the app is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val code = context.getSharedPreferences(Cfg.PREFS, Context.MODE_PRIVATE).getString(Cfg.KEY_CODE, "")
        if (!code.isNullOrEmpty()) {
            try { ContextCompat.startForegroundService(context, Intent(context, ListenerService::class.java)) } catch (e: Exception) { }
        }
    }
}
