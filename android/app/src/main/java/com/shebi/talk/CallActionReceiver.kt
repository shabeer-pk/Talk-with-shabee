package com.shebi.talk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "decline") { Ringer.stop(context); Cfg.onDecline?.invoke() }
    }
}
