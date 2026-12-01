package com.shebi.talk

object Cfg {
    const val APP_URL = "https://shabeer-pk.github.io/Talk-with-shabee/"
    const val APP_HOST = "shabeer-pk.github.io"
    const val PREFS = "talk"
    const val KEY_TOPIC = "topic"
    const val KEY_SINCE = "since"
    const val KEY_LAST_ID = "lastId"
    const val RING_SECONDS = 45

    /** set by MainActivity: while the app is on screen (or a call is on) the web page handles calls itself, so no extra ring */
    @Volatile var visible = false
    @Volatile var inCall = false
}
