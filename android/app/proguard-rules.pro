# WebView JavaScript interfaces are not used; no API credentials are bundled.
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
