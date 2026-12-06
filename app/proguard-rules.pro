# The app is a WebView shell. The web UI is plain files in assets/www, so there is nothing to keep for it.
# The JavaScript bridge uses androidx.webkit WebMessageListener (no @JavascriptInterface classes).
-keepattributes *Annotation*, InnerClasses
