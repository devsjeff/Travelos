package com.travelos.india.web

import android.graphics.Color

/** The few fixed values of the web shell, in one place. */
object WebConfig {
    /**
     * The website files inside the app (assets/www) are shown from this address.
     * It is a reserved name for exactly this purpose: it never goes to the internet, it only looks like a normal
     * secure (https) website to the page, so service-worker-free PWAs, localStorage, geolocation etc. all behave
     * as they do on the real site.
     */
    const val HOST = "appassets.androidplatform.net"
    const val ORIGIN = "https://$HOST"
    const val START_URL = "$ORIGIN/index.html"

    /** Name of the JavaScript object the page uses to talk to the app (see assets/native/shim.js). */
    const val BRIDGE = "TravelOSNative"

    /** Same colour as the website's manifest background_color, so there is no white flash while it opens. */
    val BACKGROUND: Int = Color.parseColor("#05060C")

    /** Folder inside assets/ that holds the website exactly as it is deployed. */
    const val WEB_DIR = "www"

    /** Phone-ability script injected into the page (see assets/native/shim.js). */
    const val SHIM_ASSET = "native/shim.js"
}
