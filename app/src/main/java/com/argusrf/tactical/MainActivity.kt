package com.argusrf.tactical

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.webkit.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.webkit.WebViewAssetLoader

class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private lateinit var bridge: ArgusBridge
    private var permisosOk = false

    private val perms = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { g ->
        permisosOk = g[Manifest.permission.RECORD_AUDIO] == true
        web.evaluateJavascript("window.onNativePerms($permisosOk)", null)
    }

    fun pedirPermisosDesdeJs() = runOnUiThread {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED) {
            permisosOk = true
            web.evaluateJavascript("window.onNativePerms(true)", null)
        } else {
            perms.launch(arrayOf(
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.CAMERA
            ))
        }
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        web = WebView(this).apply {
            setBackgroundColor(0xFF05080A.toInt())
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                allowFileAccess = true
                cacheMode = WebSettings.LOAD_NO_CACHE
            }
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest) =
                    assetLoader.shouldInterceptRequest(r.url)
            }
            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(req: PermissionRequest) = runOnUiThread {
                    val audio = req.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)
                    val ok = if (audio) ContextCompat.checkSelfPermission(
                        this@MainActivity, Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED else true
                    if (ok) req.grant(req.resources) else {
                        req.deny()
                        web.evaluateJavascript("window.onMicDenegado()", null)
                    }
                }
            }
        }
        bridge = ArgusBridge(this, web)
        web.addJavascriptInterface(bridge, "ArgusNative")
        setContentView(web)
        web.loadUrl("https://androidplatform.net")
        pedirPermisosDesdeJs()
    }

    private val assetLoader by lazy {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }
}
