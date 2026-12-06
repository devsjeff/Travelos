package com.travelos.india.web

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.travelos.india.R

/** Opens links that leave the app (WhatsApp, phone dialer, maps, UPI apps, other websites) in the right Android app. */
object ExternalLinks {

    private val VIEW_SCHEMES = setOf("http", "https", "tel", "geo", "upi", "whatsapp", "market", "google.navigation")
    private val SEND_SCHEMES = setOf("mailto", "sms", "smsto")

    /** True for the address the app itself serves (the website files); those stay inside the WebView. */
    fun isInApp(uri: Uri): Boolean =
        uri.scheme.equals("https", ignoreCase = true) && uri.host.equals(WebConfig.HOST, ignoreCase = true)

    fun open(activity: Activity, uri: Uri) {
        val scheme = uri.scheme?.lowercase() ?: return
        val intent = when {
            scheme in VIEW_SCHEMES -> Intent(Intent.ACTION_VIEW, uri)
            scheme in SEND_SCHEMES -> Intent(Intent.ACTION_SENDTO, uri)
            scheme == "intent" -> parseIntentScheme(activity, uri) ?: return
            else -> return   // javascript:, file:, content: ... are never opened
        }
        intent.addCategory(Intent.CATEGORY_BROWSABLE)
        try {
            activity.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(activity, R.string.no_app_for_link, Toast.LENGTH_SHORT).show()
        }
    }

    /** "intent://..." links (used by some payment and map pages). Reduced to a safe, ordinary VIEW intent. */
    private fun parseIntentScheme(activity: Activity, uri: Uri): Intent? {
        val parsed = try {
            Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
        } catch (e: Exception) {
            return null
        }
        // A web page must never choose an app's private screen, an action like CALL, or extra data:
        // keep only "view this address" (optionally in the named app).
        val data = parsed.data
        if (data == null) {
            val fallback = parsed.getStringExtra("browser_fallback_url")?.let(Uri::parse)
            return if (fallback != null && fallback.scheme.equals("https", ignoreCase = true)) Intent(Intent.ACTION_VIEW, fallback) else null
        }
        return Intent(Intent.ACTION_VIEW, data).apply { `package` = parsed.`package` }
    }
}
