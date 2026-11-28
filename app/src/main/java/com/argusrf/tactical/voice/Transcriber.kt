package com.argusrf.tactical.voice
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
class Transcriber(private val ctx: Context) {
private var sr: SpeechRecognizer? = null
private var cb: ((String, Boolean) -> Unit)? = null
fun disponible() = SpeechRecognizer.isRecognitionAvailable(ctx)
fun start(listener: (String, Boolean) -> Unit) {
cb = listener
sr = SpeechRecognizer.createSpeechRecognizer(ctx).also { s ->
s.setRecognitionListener(object : RecognitionListener {
override fun onPartialResults(b: Bundle?) {
b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
?.firstOrNull()?.let { cb?.invoke(it, false) }
}
override fun onResults(b: Bundle?) {
b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
?.firstOrNull()?.let { cb?.invoke(it, true) }
reiniciar()
}
override fun onError(e: Int) { cb?.invoke(codigo(e), true) }
override fun onReadyForSpeech(p: Bundle?) {}
override fun onBeginningOfSpeech() {}
override fun onRmsChanged(r: Float) {}
override fun onBufferReceived(b: ByteArray?) {}
override fun onEndOfSpeech() {}
override fun onEvent(t: Int, b: Bundle?) {}
})
}
sr?.startListening(intent())
}
private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
}
private fun reiniciar() { sr?.startListening(intent()) }
private fun codigo(e: Int) = when (e) {
SpeechRecognizer.ERROR_NO_MATCH -> "sin coincidencia"
SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "silencio"
SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "falta permiso de micrófono"
SpeechRecognizer.ERROR_NETWORK -> "sin red (motor en línea)"
SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "motor ocupado"
else -> "error $e"
}
fun stop() { sr?.stopListening(); sr?.destroy(); sr = null; cb = null }
}
