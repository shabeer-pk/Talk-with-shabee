package com.shebi.talk

object Cfg {
    /** when Decline was tapped: the caller's reminder alert must not ring again right after it */
    @Volatile var declinedAt = 0L

    fun decline() { declinedAt = System.currentTimeMillis(); onDecline?.invoke() }

    const val APP_URL = "https://call.kl10mallu.com/"
    const val OLD_URL = "https://shabeer-pk.github.io/Talk-with-shabee/"
    /** the old address stays allowed: older call links use it, and it hands the saved links over to the new one */
    val APP_HOSTS = setOf("call.kl10mallu.com", "shabeer-pk.github.io")
    const val KEY_MOVED = "movedHome"   // true once the page has arrived on APP_URL with the saved data
    const val PREFS = "talk"
    const val RELEASES_API = "https://api.github.com/repos/shabeer-pk/Talk-with-shabee/releases/latest"
    const val APK_URL = "https://github.com/shabeer-pk/Talk-with-shabee/releases/latest/download/TalkWithShebi.apk"
    const val KEY_UPD_CHECK = "updCheck"
    const val KEY_LINKS = "links"   // JSON [{k, exp}] of links that may ring, set by the web page
    /** call alerts: Firebase Realtime Database, see firebase-rules.json and "CLOUD" in index.html */
    const val CLOUD = "https://talk-with-shebee-default-rtdb.asia-southeast1.firebasedatabase.app/"
    const val KEY_CODE = "boxCode"      // this host's code, set by the web page
    const val KEY_SECRET = "boxSecret"  // needed to read its alerts
    const val KEY_SEEN = "seenAt"       // server time of the newest alert handled
    const val RING_SECONDS = 45

    /** set by MainActivity: while the app is on screen (or a call is on) the web page handles calls itself, so no extra ring */
    @Volatile var visible = false
    @Volatile var inCall = false
    /** set by MainActivity: Decline on the ring screen also declines the call waiting on the page, so the caller is told */
    @Volatile var onDecline: (() -> Unit)? = null
}
