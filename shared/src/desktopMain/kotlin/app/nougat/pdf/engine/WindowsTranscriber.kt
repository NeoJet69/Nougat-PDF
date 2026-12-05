package app.nougat.pdf.engine

import kotlin.concurrent.thread

/**
 * Transcription sur Windows : la reconnaissance vocale de Windows (System.Speech, dictee libre),
 * sans Internet, par un script PowerShell. Il faut la langue de reconnaissance installee dans
 * Windows (Parametres, Heure et langue, Voix) ; sinon on prend celle qui est installee.
 */
internal class WindowsTranscriber : Transcriber {
    @Volatile private var process: Process? = null

    override fun start(language: String, onPartial: (String) -> Unit, onFinal: (String) -> Unit, onError: (String) -> Unit) {
        stop()
        val p = try {
            PowerShellScript.process("dictee", SCRIPT, language).redirectErrorStream(true).start()
        } catch (e: Exception) {
            onError(e.message ?: "PowerShell")
            return
        }
        process = p
        thread(isDaemon = true, name = "nougat-dictee") {
            p.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) when {
                    line.startsWith("F|") -> onFinal(line.substring(2))
                    line.startsWith("P|") -> onPartial(line.substring(2))
                    line.startsWith("E|") -> onError(line.substring(2))
                }
            }
            if (process === p && p.waitFor() != 0) onError("System.Speech")
        }
    }

    override fun stop() {
        process?.let { p -> process = null; p.destroy() }
    }

    companion object {
        val supported: Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows")

        private val SCRIPT = """
            ${'$'}ErrorActionPreference = 'Stop'
            [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
            Add-Type -AssemblyName System.Speech
            ${'$'}lang = ${'$'}args[0]
            ${'$'}installed = [System.Speech.Recognition.SpeechRecognitionEngine]::InstalledRecognizers()
            if (${'$'}installed.Count -eq 0) { [Console]::WriteLine('E|no-recognizer'); exit 3 }
            ${'$'}info = ${'$'}installed | Where-Object { ${'$'}_.Culture.TwoLetterISOLanguageName -eq ${'$'}lang } | Select-Object -First 1
            if (${'$'}info -eq ${'$'}null) { ${'$'}info = ${'$'}installed[0]; [Console]::WriteLine('E|lang:' + ${'$'}info.Culture.Name) }
            ${'$'}engine = New-Object System.Speech.Recognition.SpeechRecognitionEngine(${'$'}info)
            ${'$'}engine.LoadGrammar((New-Object System.Speech.Recognition.DictationGrammar))
            ${'$'}engine.SetInputToDefaultAudioDevice()
            ${'$'}null = Register-ObjectEvent ${'$'}engine SpeechHypothesized -SourceIdentifier hypo
            ${'$'}null = Register-ObjectEvent ${'$'}engine SpeechRecognized -SourceIdentifier done
            ${'$'}engine.RecognizeAsync([System.Speech.Recognition.RecognizeMode]::Multiple)
            while (${'$'}true) {
                ${'$'}e = Wait-Event -Timeout 1
                if (${'$'}e -eq ${'$'}null) { continue }
                ${'$'}text = ${'$'}e.SourceEventArgs.Result.Text
                if (${'$'}e.SourceIdentifier -eq 'done') { [Console]::WriteLine('F|' + ${'$'}text) } else { [Console]::WriteLine('P|' + ${'$'}text) }
                [Console]::Out.Flush()
                Remove-Event -EventIdentifier ${'$'}e.EventIdentifier
            }
        """.trimIndent()
    }
}
