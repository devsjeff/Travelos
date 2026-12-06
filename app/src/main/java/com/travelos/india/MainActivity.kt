// Travel OS India for Android: the website, shown as an app.
package com.travelos.india

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.travelos.india.web.FileOps
import com.travelos.india.web.LocalAssets
import com.travelos.india.web.NativeBridge
import com.travelos.india.web.PageReply
import com.travelos.india.web.SpeechBridge
import com.travelos.india.web.SystemBars
import com.travelos.india.web.TravelChromeClient
import com.travelos.india.web.TravelWebViewClient
import com.travelos.india.web.TtsBridge
import com.travelos.india.web.WebConfig
import org.json.JSONObject
import java.io.File

/**
 * One screen: a full-screen WebView that shows the Travel OS website files packed in assets/www.
 * The look and behaviour are the website's own; this class only supplies what a phone app has to
 * (system bars, Back button, camera/gallery picker, permissions, save/share, voice).
 */
class MainActivity : ComponentActivity() {

    private lateinit var holder: FrameLayout
    private lateinit var bars: SystemBars
    private lateinit var localAssets: LocalAssets
    private lateinit var files: FileOps
    private lateinit var page: PageReply
    private lateinit var speech: SpeechBridge
    private lateinit var tts: TtsBridge

    var webView: WebView? = null
        private set

    // ---- results from other screens (permission dialog, camera/gallery, save-as) --------------------------------

    private var permissionCallback: ((Map<String, Boolean>) -> Unit)? = null
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            val cb = permissionCallback
            permissionCallback = null
            cb?.invoke(result)
        }

    private var chooserCallback: ValueCallback<Array<Uri>>? = null
    private var cameraFile: File? = null
    private val chooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult(), ::onChooserResult)

    private class PendingSave(val bytes: ByteArray)
    private var pendingSave: PendingSave? = null
    private val saveAsLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val save = pendingSave
            pendingSave = null
            val uri = result.data?.data
            if (save != null && uri != null && result.resultCode == RESULT_OK) files.writeTo(uri, save.bytes)
        }

    // ---- lifecycle ---------------------------------------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true)

        // Edge to edge: the app draws under the status and navigation bars and paints them itself (SystemBars).
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setBackgroundDrawable(ColorDrawable(WebConfig.BACKGROUND))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false

        localAssets = LocalAssets(applicationContext)
        files = FileOps(this)
        page = PageReply()
        speech = SpeechBridge(this, page)
        tts = TtsBridge(this, page)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(WebConfig.BACKGROUND)
        }
        val top = View(this)
        val bottom = View(this)
        holder = FrameLayout(this)
        root.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0))
        root.addView(holder, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(bottom, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0))
        setContentView(root)
        bars = SystemBars(window, top, bottom)

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(sys.left, 0, sys.right, 0)
            // When the keyboard is open the bottom strip becomes the keyboard's height, so the page shrinks above it.
            bars.setHeights(sys.top, maxOf(sys.bottom, ime.bottom))
            WindowInsetsCompat.CONSUMED
        }
        ViewCompat.requestApplyInsets(root)

        onBackPressedDispatcher.addCallback(this, backCallback)

        if (WebViewCompat.getCurrentWebViewPackage(this) == null) {
            holder.addView(
                TextView(this).apply {
                    setText(R.string.web_view_missing)
                    setTextColor(0xFFFFFFFF.toInt())
                    textSize = 16f
                    setPadding(48, 48, 48, 48)
                },
            )
            return
        }
        rebuildWebView()
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
    }

    override fun onPause() {
        webView?.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        speech.release()
        tts.release()
        closeOverlay()
        webView?.let { holder.removeView(it); it.destroy() }
        webView = null
        super.onDestroy()
    }

    // ---- the WebView -------------------------------------------------------------------------------------------

    /** Creates a fresh WebView with the website loaded (first start, or after the web engine's process was killed). */
    fun rebuildWebView() {
        webView?.let { holder.removeView(it); it.destroy() }
        val wv = createWebView()
        webView = wv
        holder.addView(wv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        wv.loadUrl(WebConfig.START_URL)
    }

    // ---- overlay for the app's own extra pages (privacy.html, terms.html) --------------------------------------
    // On the website they open in a new tab and the page you were on stays as it was. Here they open in a layer
    // on top, so a half-filled sign-up form underneath is still there when you come back.

    private var overlay: View? = null
    private var overlayWeb: WebView? = null

    fun openInAppPage(uri: Uri) {
        overlayWeb?.let { it.loadUrl(uri.toString()); return }

        val toolbarText = if (bars.isLight(bars.topColor)) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
        val title = TextView(this).apply {
            setTextColor(toolbarText)
            textSize = 16f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val back = TextView(this).apply {
            text = "←"
            textSize = 24f
            setTextColor(toolbarText)
            gravity = android.view.Gravity.CENTER
            contentDescription = getString(R.string.close_page)
            setOnClickListener { closeOverlay() }
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setBackgroundColor(bars.topColor)
            addView(back, LinearLayout.LayoutParams(dp(56), dp(48)))
            addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        val web = WebView(this).apply {
            setBackgroundColor(0xFFFFFFFF.toInt())
            configure(settings)
            webViewClient = TravelWebViewClient(
                this@MainActivity, localAssets,
                onPageTitle = { t -> title.text = t.orEmpty() },
                onCrash = { closeOverlay() },
            )
            webChromeClient = TravelChromeClient(this@MainActivity)
        }
        val layer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFFFFFFF.toInt())
            isClickable = true                      // taps must not fall through to the page underneath
            addView(toolbar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)))
            addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        holder.addView(layer, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        overlay = layer
        overlayWeb = web
        web.loadUrl(uri.toString())
    }

    /** Closes the overlay if one is open. Returns true when it did. */
    fun closeOverlay(): Boolean {
        val layer = overlay ?: return false
        holder.removeView(layer)
        overlayWeb?.destroy()
        overlay = null
        overlayWeb = null
        return true
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun createWebView(): WebView {
        val wv = WebView(this)
        wv.setBackgroundColor(WebConfig.BACKGROUND)
        configure(wv.settings)
        wv.webViewClient = TravelWebViewClient(this, localAssets)
        wv.webChromeClient = TravelChromeClient(this)

        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(
                wv, WebConfig.BRIDGE, setOf(WebConfig.ORIGIN), NativeBridge(page, bars, files, speech, tts),
            )
        } else {
            Log.w(TAG, "WebView too old for WebMessageListener: voice, save, share and bar colours are off")
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            val caps = JSONObject()
                .put("speech", speech.available)
                .put("tts", tts.available)
                .put("sdk", Build.VERSION.SDK_INT)
                .put("app", BuildConfig.VERSION_NAME)
            val shim = assets.open(WebConfig.SHIM_ASSET).bufferedReader().use { it.readText() }
            WebViewCompat.addDocumentStartJavaScript(wv, "window.__tosCaps=$caps;\n$shim", setOf(WebConfig.ORIGIN))
        } else {
            Log.w(TAG, "WebView too old for document-start scripts: the page runs without the phone shim")
        }
        return wv
    }

    @Suppress("DEPRECATION")
    private fun configure(s: WebSettings) {
        s.javaScriptEnabled = true
        s.domStorageEnabled = true                       // the website keeps bookings, settings and chats in localStorage
        s.setGeolocationEnabled(true)
        s.mediaPlaybackRequiresUserGesture = false
        s.setSupportMultipleWindows(true)                // so window.open / target=_blank reach onCreateWindow
        s.javaScriptCanOpenWindowsAutomatically = true
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        // The app only ever shows its own files: no file:// or content:// access for the page.
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.allowFileAccessFromFileURLs = false
        s.allowUniversalAccessFromFileURLs = false
        s.userAgentString = s.userAgentString + " TravelOSIndiaApp/" + BuildConfig.VERSION_NAME
        // Keep the website's own colours: no automatic dark mode applied on top of its dark/light themes.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(s, false)
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            WebSettingsCompat.setForceDark(s, WebSettingsCompat.FORCE_DARK_OFF)
        }
    }

    // ---- Back button -------------------------------------------------------------------------------------------

    /** Closes whatever is on top in the website (chat drawer, photo studio, inner screen), then goes Home, then leaves. */
    private val backCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            val ov = overlayWeb
            if (ov != null) {
                if (ov.canGoBack()) ov.goBack() else closeOverlay()
                return
            }
            val wv = webView
            if (wv == null) { finish(); return }
            if (wv.canGoBack()) { wv.goBack(); return }
            wv.evaluateJavascript("window.__tosBack ? window.__tosBack() : 'exit'") { answer ->
                if (answer?.contains("handled") != true) finish()
            }
        }
    }

    // ---- permissions -------------------------------------------------------------------------------------------

    /** Runs [done] with true when at least one of [permissions] is (or has just been) granted. */
    fun withPermission(permissions: Array<String>, done: (Boolean) -> Unit) {
        if (permissions.any { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) {
            done(true)
            return
        }
        permissionCallback?.invoke(emptyMap())           // an older, unanswered question is dropped
        permissionCallback = { result -> done(permissions.any { result[it] == true }) }
        permissionLauncher.launch(permissions)
    }

    // ---- <input type="file"> : gallery and camera --------------------------------------------------------------

    fun showFileChooser(params: WebChromeClient.FileChooserParams, callback: ValueCallback<Array<Uri>>): Boolean {
        chooserCallback?.onReceiveValue(null)
        chooserCallback = callback

        val accepts = params.acceptTypes.filter { it.isNotBlank() }
        val imagesAllowed = accepts.isEmpty() || accepts.any { it.startsWith("image") }
        val camera = if (imagesAllowed) newCameraIntent() else null

        fun gallery(): Intent {
            val chooser = Intent.createChooser(params.createIntent(), getString(R.string.choose_file))
            if (camera != null) chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(camera))
            return chooser
        }

        try {
            // capture="environment" means "open the camera directly"
            chooserLauncher.launch(if (params.isCaptureEnabled && camera != null) camera else gallery())
        } catch (e: ActivityNotFoundException) {
            try {
                chooserLauncher.launch(gallery())
            } catch (e2: ActivityNotFoundException) {
                chooserCallback = null
                callback.onReceiveValue(null)
            }
        }
        return true
    }

    private fun newCameraIntent(): Intent? = try {
        val dir = File(cacheDir, "camera").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val file = File.createTempFile("IMG_", ".jpg", dir)
        cameraFile = file
        val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
        Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri("", uri)
        }
    } catch (e: Exception) {
        Log.w(TAG, "camera intent unavailable", e)
        null
    }

    private fun onChooserResult(result: ActivityResult) {
        val callback = chooserCallback ?: return
        chooserCallback = null
        var picked = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
        if (picked.isNullOrEmpty() && result.resultCode == RESULT_OK) {
            // A camera photo comes back without data: it is the file we asked the camera to write.
            val photo = cameraFile
            if (photo != null && photo.length() > 0) {
                picked = arrayOf(FileProvider.getUriForFile(this, "$packageName.files", photo))
            }
        }
        cameraFile = null
        callback.onReceiveValue(picked)
    }

    // ---- save-as (Android 9 and older only; newer phones save straight to Downloads) ---------------------------

    fun saveWithPicker(name: String, mime: String, bytes: ByteArray) {
        pendingSave = PendingSave(bytes)
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_TITLE, name)
        }
        try {
            saveAsLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            pendingSave = null
        }
    }

    private companion object {
        const val TAG = "TravelOS"
    }
}
