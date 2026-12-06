package com.travelos.india.web

import android.annotation.SuppressLint
import androidx.webkit.JavaScriptReplyProxy
import org.json.JSONObject

/**
 * The line back to the web page. Every message the page sends carries a reply channel; the latest one is kept here
 * so the voice bridges can answer later (when the recogniser or speech engine has something to say).
 */
class PageReply {
    @Volatile
    private var proxy: JavaScriptReplyProxy? = null

    fun attach(p: JavaScriptReplyProxy) {
        proxy = p
    }

    // A reply channel only exists once the page has used the WEB_MESSAGE_LISTENER bridge, so the feature is present.
    @SuppressLint("RequiresFeature")
    fun send(o: JSONObject) {
        try {
            proxy?.postMessage(o.toString())
        } catch (e: Exception) {
            // The page has gone (reload / closing): nothing to tell.
        }
    }
}
