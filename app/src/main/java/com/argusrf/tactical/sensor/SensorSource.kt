package com.argusrf.tactical.sensor

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.usb.UsbManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.wifi.WifiManager
import com.hoho.android.usbserial.driver.UsbSerialProber
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

data class SpectrumFrame(val bins: FloatArray, val dbfs: Float, val source: String)

class AudioSource {
    private val rate = 44100
    private val bufSize = AudioRecord.getMinBufferSize(
        rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
    ).coerceAtLeast(2048)

    @SuppressLint("MissingPermission")
    private val rec: AudioRecord? = try {
        AudioRecord(MediaRecorder.AudioSource.UNPROCESSED, rate,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize).apply {
            if (state == AudioRecord.STATE_INITIALIZED) startRecording()
        }
    } catch (_: Exception) { null }

    fun read(): SpectrumFrame? {
        val r = rec ?: return null
        if (r.recordingState != AudioRecord.RECORDSTATE_RECORDING) return null
        val buf = ShortArray(1024)
        val n = r.read(buf, 0, buf.size)
        if (n <= 0) return null
        val bins = FloatArray(128)
        var sumSq = 0.0
        for (i in 0 until 128) {
            var acc = 0f
            for (k in 0 until 8) {
                val s = buf.get(i * 8 + k) / 32768f
                acc += abs(s)
                sumSq += s * s
            }
            bins.set(i, (acc / 8f).coerceIn(0f, 1f))
        }
        val rms = sqrt(sumSq / n).coerceAtLeast(1e-6)
        val db = (20.0 * log10(rms)).toFloat()
        return SpectrumFrame(bins, db, "MIC_NATIVE")
    }
}

class WifiSource(ctx: Context) {
    private val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private var prevBssids = emptySet<String>()

    @SuppressLint("MissingPermission")
    fun deltaJson(): String {
        @Suppress("DEPRECATION") wm.startScan()
        val list = wm.scanResults ?: emptyList()
        val current = list.map { it.BSSID }.toSet()
        val lost = prevBssids - current
        val added = current - prevBssids
        prevBssids = current
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("ssid", it.SSID).put("bssid", it.BSSID)
                .put("rssi", it.level).put("freq", it.frequency))
        }
        return JSONObject().put("total", list.size)
            .put("lost", lost.size).put("added", added.size)
            .put("aps", arr).toString()
    }
}

class SerialSdrSource(private val ctx: Context) {
    private val usb = ctx.getSystemService(Context.USB_SERVICE) as UsbManager

    fun requestPermission() {
        val driver = UsbSerialProber.getDefaultProber().findAllDrivers(usb).firstOrNull() ?: return
        val pi = PendingIntent.getBroadcast(ctx, 0, Intent("com.argusrf.USB_PERM"), PendingIntent.FLAG_IMMUTABLE)
        usb.requestPermission(driver.device, pi)
    }

    fun read(): SpectrumFrame? {
        val driver = UsbSerialProber.getDefaultProber().findAllDrivers(usb).firstOrNull() ?: return null
        if (!usb.hasPermission(driver.device)) return null
        val conn = usb.openDevice(driver.device) ?: return null
        val port = driver.ports.firstOrNull() ?: return null
        return try {
            port.open(conn)
            port.setParameters(115200, 8, 1, 0)
            val raw = ByteArray(128)
            val len = port.read(raw, 50)
            port.close()
            if (len <= 0) null else {
                val bins = FloatArray(128) { i -> if (i < len) (raw.get(i).toInt() and 0xFF) / 255f else 0f }
                SpectrumFrame(bins, -45f, "USB_SDR")
            }
        } catch (_: Exception) { null }
    }
}

class CompassSource(ctx: Context) : SensorEventListener {
    private val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    @Volatile private var az = 0f

    init {
        sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let {
            sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun current(): Float = az

    override fun onSensorChanged(e: SensorEvent) {
        val rot = FloatArray(9)
        val ori = FloatArray(3)
        SensorManager.getRotationMatrixFromVector(rot, e.values)
        SensorManager.getOrientation(rot, ori)
        az = ((Math.toDegrees(ori.get(0).toDouble()) + 360.0) % 360.0).toFloat()
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) {}
}
