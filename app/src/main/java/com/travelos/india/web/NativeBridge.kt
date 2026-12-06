package com.travelos.india.web

import android.graphics.Color
import android.net.Uri
import android.util.Log
import android.webkit.WebView
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import org.json.JSONException
import org.json.JSONObject

/**
 * Receives messages from assets/native/shim.js. Registered with WebMessageListener, which (unlike the old
 * addJavascriptInterface) only answers pages from the app's own address and only from the top frame, so a
 * map or other embedded frame can never call into the app.
 */
class NativeBridge(
    private val page: PageReply,
    private val bars: SystemBars,
    private val files: FileOps,
    private val speech: SpeechBridge,
    private val tts: TtsBridge,
) : WebViewCompat.WebMessageListener {

    override fun onPostMessage(
        view: WebView,
        message: WebMessageCompat,
        sourceOrigin: Uri,
        isMainFrame: Boolean,
        replyProxy: JavaScriptReplyProxy,
    ) {
        if (!isMainFrame || sourceOrigin.toString().trimEnd('/') != WebConfig.ORIGIN) return
        val json = try {
            JSONObject(message.data ?: return)
        } catch (e: JSONException) {
            return
        }
        page.attach(replyProxy)
        when (json.optString("op")) {
            "bars" -> {
                val top = color(json.optString("top")) ?: return
                val bottom = color(json.optString("bottom")) ?: return
                bars.setColors(top, bottom)
            }
            "save" -> files.save(json.optString("name"), json.optString("mime"), json.optString("data"))
            "share" -> files.share(
                json.optString("name").ifEmpty { null },
                json.optString("mime").ifEmpty { null },
                json.optString("data").ifEmpty { null },
                json.optString("text").ifEmpty { null },
            )
            "sr.start" -> speech.start(json.optString("lang", "en-IN"), json.optBoolean("interim"))
            "sr.stop" -> speech.stop()
            "sr.abort" -> speech.abort()
            "tts.voices" -> tts.sendVoices()
            "tts.speak" -> tts.speak(
                id = json.optInt("id"),
                text = json.optString("text"),
                lang = json.optString("lang"),
                voice = json.optString("voice"),
                rate = json.optDouble("rate", 1.0).toFloat(),
                pitch = json.optDouble("pitch", 1.0).toFloat(),
                volume = json.optDouble("volume", 1.0).toFloat(),
            )
            "tts.cancel" -> tts.cancel()
            else -> Log.d("TravelOS", "unknown message from page: ${json.optString("op")}")
        }
    }

    private fun color(s: String): Int? = try { Color.parseColor(s) } catch (e: IllegalArgumentException) { null }
}
