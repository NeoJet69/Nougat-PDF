package app.nougat.pdf.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Transcription sur Android : la reconnaissance vocale du telephone (SpeechRecognizer), sur
 * l'appareil quand la langue est telechargee. Elle s'arrete apres chaque phrase : on la relance
 * aussitot, jusqu'a « Arreter ». Il faut la permission du micro (demandee par l'activite).
 */
internal class AndroidTranscriber(private val context: Context) : Transcriber {
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    @Volatile private var running = false

    override fun start(language: String, onPartial: (String) -> Unit, onFinal: (String) -> Unit, onError: (String) -> Unit) {
        main.post {
            stopNow()
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onError("no-recognizer")
                return@post
            }
            running = true
            val r = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = r
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                // Laisser parler : ne pas couper a la premiere pause.
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            fun again() {
                if (running) main.postDelayed({ if (running && recognizer === r) r.startListening(intent) }, 150)
            }
            r.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onFinal)
                    again()
                }

                override fun onPartialResults(partial: Bundle?) {
                    partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onPartial)
                }

                override fun onError(error: Int) {
                    when (error) {
                        // Silence ou rien compris : on continue d'ecouter.
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT, SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> again()
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { running = false; onError("permission") }
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> { running = false; onError("lang") }
                        else -> again()
                    }
                }

                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            r.startListening(intent)
        }
    }

    override fun stop() {
        main.post { stopNow() }
    }

    private fun stopNow() {
        running = false
        recognizer?.let { runCatching { it.stopListening() }; runCatching { it.destroy() } }
        recognizer = null
    }
}
