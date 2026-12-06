package com.travelos.india.web

import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.io.IOException

/**
 * Serves the website files that are packed inside the app (assets/www) to the WebView, as if they came from a
 * real https website. Nothing here is specific to Travel OS: replace the files in assets/www with a newer
 * deployed build and the app shows the new version.
 */
class LocalAssets(private val context: Context) {

    /** The website's own `_headers` file (Content-Security-Policy etc.), so the page runs under the same rules as online. */
    private val pageHeaders: Map<String, String> by lazy { readHeadersFile() }

    /** Returns the file for this request, or null when the request is for somewhere else (the real internet). */
    fun intercept(request: WebResourceRequest): WebResourceResponse? {
        val url = request.url
        if (url.scheme != "https" || !url.host.equals(WebConfig.HOST, ignoreCase = true)) return null
        if (request.method != "GET" && request.method != "HEAD") return status(405, "Method Not Allowed")

        val path = safePath(url.pathSegments, url.path) ?: return status(404, "Not Found")
        // The service worker only exists to cache the site in a browser. The files are already inside the app,
        // so it is switched off here (the page registers it in a try/catch, so nothing visible changes).
        if (path == "sw.js" || path == "_headers") return status(404, "Not Found")

        val stream = try {
            context.assets.open("${WebConfig.WEB_DIR}/$path")
        } catch (e: IOException) {
            return status(404, "Not Found")
        }
        val mime = mimeOf(path)
        val headers = HashMap<String, String>()
        if (mime == "text/html") headers.putAll(pageHeaders)
        headers["Cache-Control"] = "no-cache"
        val encoding = if (mime.startsWith("text/") || mime.endsWith("json") || mime.endsWith("javascript")) "utf-8" else null
        return WebResourceResponse(mime, encoding, 200, "OK", headers, stream)
    }

    /** "/", "/index.html", "/photos/a.jpg" -> relative asset path. Refuses anything that tries to leave the folder. */
    private fun safePath(segments: List<String>, rawPath: String?): String? {
        if (segments.any { it == ".." || it == "." || it.contains('\\') || it.contains('\u0000') }) return null
        val joined = segments.filter { it.isNotEmpty() }.joinToString("/")
        return when {
            joined.isEmpty() -> "index.html"
            rawPath?.endsWith("/") == true -> "$joined/index.html"
            else -> joined
        }
    }

    private fun status(code: Int, reason: String) =
        WebResourceResponse("text/plain", "utf-8", code, reason, emptyMap(), ByteArrayInputStream(ByteArray(0)))

    private fun mimeOf(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
        "html", "htm" -> "text/html"
        "js", "mjs" -> "text/javascript"
        "css" -> "text/css"
        "json" -> "application/json"
        "webmanifest" -> "application/manifest+json"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "svg" -> "image/svg+xml"
        "ico" -> "image/x-icon"
        "txt" -> "text/plain"
        "woff2" -> "font/woff2"
        "woff" -> "font/woff"
        else -> "application/octet-stream"
    }

    /**
     * Reads the "all paths" block of Cloudflare's `_headers` file (a line holding just a slash and a star, followed by
     * indented "Name: value" lines).
     * Strict-Transport-Security is skipped: it means nothing for a page that never touches the network.
     */
    private fun readHeadersFile(): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        try {
            context.assets.open("${WebConfig.WEB_DIR}/_headers").bufferedReader().useLines { lines ->
                var inAll = false
                for (raw in lines) {
                    if (raw.isBlank()) continue
                    if (!raw[0].isWhitespace()) { inAll = raw.trim() == "/*"; continue }
                    if (!inAll) continue
                    val i = raw.indexOf(':')
                    if (i <= 0) continue
                    val name = raw.substring(0, i).trim()
                    if (name.equals("Strict-Transport-Security", ignoreCase = true)) continue
                    out[name] = raw.substring(i + 1).trim()
                }
            }
        } catch (e: IOException) {
            // No _headers file: the page simply runs without them.
        }
        return out
    }
}
