package com.mira.companion
import android.app.Activity
import android.content.Intent
import android.os.*
import android.speech.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.WindowManager
import androidx.compose.runtime.*
import java.util.Locale

class Voice(private val a: Activity) {
    var phase by mutableStateOf("idle")
    var live by mutableStateOf(false)
    var onText: (String) -> Unit = {}
    var lang = "en-US"
    var speed = 1f
    private var errors = 0
    private var rec: SpeechRecognizer? = null
    private val main = Handler(Looper.getMainLooper())
    private val tts = TextToSpeech(a) {}

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) = next()
            @Deprecated("Deprecated in Java") override fun onError(id: String?) = next()
        })
    }
    private fun next() { main.post { if (live) listen() else phase = "idle" } }
    fun start() {
        live = true; errors = 0
        a.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        listen()
    }
    fun stop() {
        live = false; phase = "idle"
        main.removeCallbacksAndMessages(null)
        rec?.destroy(); rec = null; tts.stop()
        a.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    fun listen() {
        if (!live) return
        main.removeCallbacksAndMessages(null)
        tts.stop(); rec?.destroy()
        if (!SpeechRecognizer.isRecognitionAvailable(a)) { stop(); return }
        rec = SpeechRecognizer.createSpeechRecognizer(a).also {
            it.setRecognitionListener(object : RecognitionListener {
                override fun onResults(r: Bundle?) {
                    val said = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (said.isNullOrBlank()) next() else { errors = 0; phase = "thinking"; onText(said) }
                }
                override fun onError(e: Int) {
                    if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS || ++errors > 8) stop()
                    else main.postDelayed({ listen() }, 700)
                }
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(p: Bundle?) {}
                override fun onEvent(t: Int, p: Bundle?) {}
            })
            it.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang))
        }
        phase = "listening"
    }
    fun speak(text: String) {
        phase = "speaking"
        tts.language = if (text.any { it in '\u0600'..'\u06FF' }) Locale("ur", "PK") else Locale.US
        tts.setSpeechRate(speed); tts.setPitch(1.1f)
        if (tts.speak(text.take(3900), TextToSpeech.QUEUE_FLUSH, null, "r") == TextToSpeech.ERROR) next()
    }
    fun close() { stop(); tts.shutdown() }
}
