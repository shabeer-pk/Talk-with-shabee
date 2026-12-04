package com.shebi.talk

object Cfg {
    val APP_URL: String = BuildConfig.APP_URL   // Shebi's app, or ...?me=<name> for a person's own app
    const val APP_HOST = "shabeer-pk.github.io"
    const val PREFS = "talk"
    const val RELEASES_API = "https://api.github.com/repos/shabeer-pk/Talk-with-shabee/releases?per_page=60"
    const val KEY_UPD_CHECK = "updCheck"
    const val KEY_LINKS = "links"   // JSON [{k, exp}] of links that may ring, set by the web page
    const val KEY_TOPIC = "topic"
    const val KEY_SINCE = "since"
    const val KEY_LAST_ID = "lastId"
    const val RING_SECONDS = 45

    /** set by MainActivity: while the app is on screen (or a call is on) the web page handles calls itself, so no extra ring */
    @Volatile var visible = false
    @Volatile var inCall = false
}
