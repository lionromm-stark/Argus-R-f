package com.argusrf.tactical

import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.argusrf.tactical.sensor.*
import com.argusrf.tactical.voice.Transcriber
import org.json.JSONObject

class ArgusBridge(private val act: MainActivity, private val web: WebView) {

    private val audio = AudioSource()
    private val wifi = WifiSource(act)
    private val serial = SerialSdrSource(act)
    private val voice = Transcriber(act)
    private val compass = CompassSource(act)

    @JavascriptInterface
    fun requestPerms() = act.pedirPermisosDesdeJs()

    @JavascriptInterface
    fun readSpectrum(): String? {
        val f = audio.read() ?: serial.read() ?: return null
        return JSONObject().put("bins", f.bins.joinToString(","))
            .put("db", f.dbfs).put("src", f.source).toString()
    }

    @JavascriptInterface
    fun scanWifi(): String = wifi.deltaJson()

    @JavascriptInterface
    fun heading(): Float = compass.current()

    @JavascriptInterface
    fun startVoice() = act.runOnUiThread {
        voice.start { txt, final ->
            web.post {
                web.evaluateJavascript("window.onTranscript(${JSONObject.quote(txt)}, $final)", null)
            }
        }
    }

    @JavascriptInterface
    fun stopVoice() = act.runOnUiThread { voice.stop() }

    @JavascriptInterface
    fun requestUsb() = serial.requestPermission()
}
