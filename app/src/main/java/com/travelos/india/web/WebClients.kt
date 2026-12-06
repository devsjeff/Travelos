package com.travelos.india.web

import android.Manifest
import android.app.AlertDialog
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import com.travelos.india.BuildConfig
import com.travelos.india.MainActivity
import com.travelos.india.R

/** Page loading and navigation. */
class TravelWebViewClient(
    private val activity: MainActivity,
    private val assets: LocalAssets,
    /** Called with the page title when a page finishes loading (used by the overlay toolbar). */
    private val onPageTitle: ((String?) -> Unit)? = null,
    /** What to do when the web engine's process dies. Default: start the main page again. */
    private val onCrash: () -> Unit = { activity.rebuildWebView() },
) : WebViewClient() {

    override fun onPageFinished(view: WebView, url: String?) {
        onPageTitle?.invoke(view.title)
    }

    /** The website's own files come from inside the app; everything else (maps, weather, fonts) goes to the internet as usual. */
    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
        assets.intercept(request)

    /** A tap that would leave the app (WhatsApp, call, other sites) opens in the matching Android app instead. */
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        if (!request.isForMainFrame) return false
        val uri = request.url
        if (ExternalLinks.isInApp(uri)) return false
        ExternalLinks.open(activity, uri)
        return true
    }

    /** The web engine's helper process was killed (low memory). Start a fresh page instead of crashing the app. */
    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        val crashed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) detail.didCrash() else null
        Log.w("TravelOS", "web renderer gone (crashed=$crashed), rebuilding")
        onCrash()
        return true
    }
}

/** Things a browser normally does for a page: pickers, permission questions, pop-ups, alert boxes. */
class TravelChromeClient(private val activity: MainActivity) : WebChromeClient() {

    override fun onShowFileChooser(
        webView: WebView,
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: FileChooserParams,
    ): Boolean = activity.showFileChooser(fileChooserParams, filePathCallback)

    /** "Use my location" (City Planner, Ride, Weather, SOS). Android asks the person; the page only gets an answer. */
    override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
        if (!origin.trimEnd('/').equals(WebConfig.ORIGIN, ignoreCase = true)) {
            callback.invoke(origin, false, false)
            return
        }
        activity.withPermission(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
        ) { granted -> callback.invoke(origin, granted, false) }
    }

    /**
     * window.open / target="_blank". On the website these open in a new tab and the page you were on stays as it was.
     * Here: the app's own pages (privacy, terms) open in an overlay on top, so a half-filled form behind is kept;
     * everything else goes to the right Android app.
     */
    override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
        val popup = WebView(view.context)
        var handled = false
        val route = fun(uri: Uri) {
            if (handled) return
            handled = true
            if (ExternalLinks.isInApp(uri)) activity.openInAppPage(uri) else ExternalLinks.open(activity, uri)
            Handler(Looper.getMainLooper()).post {
                popup.stopLoading()
                popup.destroy()
            }
        }
        popup.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest): Boolean {
                route(request.url)
                return true
            }

            override fun onPageStarted(v: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                if (!url.isNullOrEmpty() && url != "about:blank") route(Uri.parse(url))
            }

            // The pop-up is thrown away straight after routing; if its process dies first there is nothing to rebuild.
            override fun onRenderProcessGone(v: WebView, detail: RenderProcessGoneDetail): Boolean = true
        }
        (resultMsg.obj as WebView.WebViewTransport).webView = popup
        resultMsg.sendToTarget()
        return true
    }

    // The page uses confirm() before deleting things; a WebView shows nothing unless the app does.
    override fun onJsAlert(view: WebView, url: String?, message: String?, result: JsResult): Boolean {
        if (activity.isFinishing) { result.cancel(); return true }
        AlertDialog.Builder(activity)
            .setTitle(R.string.app_name)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok) { _, _ -> result.confirm() }
            .setOnCancelListener { result.cancel() }
            .show()
        return true
    }

    override fun onJsConfirm(view: WebView, url: String?, message: String?, result: JsResult): Boolean {
        if (activity.isFinishing) { result.cancel(); return true }
        AlertDialog.Builder(activity)
            .setTitle(R.string.app_name)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok) { _, _ -> result.confirm() }
            .setNegativeButton(android.R.string.cancel) { _, _ -> result.cancel() }
            .setOnCancelListener { result.cancel() }
            .show()
        return true
    }

    override fun onJsPrompt(
        view: WebView,
        url: String?,
        message: String?,
        defaultValue: String?,
        result: JsPromptResult,
    ): Boolean {
        if (activity.isFinishing) { result.cancel(); return true }
        val input = EditText(activity).apply { setText(defaultValue.orEmpty()); setSingleLine() }
        AlertDialog.Builder(activity)
            .setTitle(R.string.app_name)
            .setMessage(message)
            .setView(input)
            .setPositiveButton(android.R.string.ok) { _, _ -> result.confirm(input.text.toString()) }
            .setNegativeButton(android.R.string.cancel) { _, _ -> result.cancel() }
            .setOnCancelListener { result.cancel() }
            .show()
        return true
    }

    /** In debug builds the page's console.log / errors show up in Logcat under "TravelOSWeb". */
    override fun onConsoleMessage(m: ConsoleMessage): Boolean {
        if (!BuildConfig.DEBUG) return false
        Log.d("TravelOSWeb", "${m.messageLevel()}: ${m.message()} (${m.sourceId()}:${m.lineNumber()})")
        return true
    }
}
