package app.nougat.pdf.engine

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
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
            // D'abord sur l'appareil (langue telechargee) ; si elle manque, on retombe sur la
            // reconnaissance de Google par Internet, plutot que de bloquer la personne.
            var offline = true
            fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, offline)
                // Laisser parler : ne pas couper a la premiere pause.
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            fun again() {
                if (running) main.postDelayed({ if (running && recognizer === r) r.startListening(intent()) }, 150)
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
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            if (offline) {
                                offline = false
                                onError("online")
                                again()
                            } else {
                                running = false
                                onError("lang")
                            }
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
            r.startListening(intent())
        }
    }

    override fun stop() {
        main.post { stopNow() }
    }

    override val canInstallLanguage: Boolean get() = true

    /** Garde le client du telechargement en vie le temps qu'il se fasse. */
    private var downloader: SpeechRecognizer? = null

    override fun installLanguage(language: String): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            val started = runCatching {
                val d = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                d.triggerModelDownload(
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language),
                )
                downloader?.let { old -> runCatching { old.destroy() } }
                downloader = d
                main.postDelayed({ if (downloader === d) { runCatching { d.destroy() }; downloader = null } }, 300_000)
            }.isSuccess
            if (started) return true
        }
        // Sinon : les reglages vocaux du telephone (Saisie vocale Google, Reconnaissance hors connexion).
        runCatching { context.startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        return false
    }

    private fun stopNow() {
        running = false
        recognizer?.let { runCatching { it.stopListening() }; runCatching { it.destroy() } }
        recognizer = null
    }
}
