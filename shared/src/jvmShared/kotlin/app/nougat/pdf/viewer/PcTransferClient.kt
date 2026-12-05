package app.nougat.pdf.viewer

import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Le telephone parle au petit serveur de Nougat sur le PC (meme reseau Wi-Fi) : il telecharge le
 * document ouvert sur le PC, ou lui envoie un fichier. [base] vient toujours de PcLink.parse.
 */
object PcTransferClient {
    /** Telecharge « document » dans [folder] ; le fichier et son nom, ou null si le PC n'a rien d'ouvert. */
    fun download(base: String, folder: File): Pair<File, String>? {
        val c = (URL(base + "document").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 60_000
        }
        try {
            if (c.responseCode != 200) return null
            val name = nameOf(c.getHeaderField("Content-Disposition")) ?: "document.pdf"
            folder.mkdirs()
            val target = File(folder, "pc-${System.nanoTime()}.pdf")
            c.inputStream.use { input -> target.outputStream().use { input.copyTo(it) } }
            return target to name
        } finally {
            c.disconnect()
        }
    }

    /** Envoie [file] sous le nom [name] ; vrai si le PC l'a garde. */
    fun upload(base: String, file: File, name: String): Boolean {
        val c = (URL(base + "upload").openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 60_000
            requestMethod = "POST"
            doOutput = true
            setFixedLengthStreamingMode(file.length())
            setRequestProperty("Content-Type", "application/octet-stream")
            setRequestProperty("X-File-Name", URLEncoder.encode(name, "UTF-8"))
        }
        try {
            c.outputStream.use { out -> file.inputStream().use { it.copyTo(out) } }
            return c.responseCode == 200
        } finally {
            c.disconnect()
        }
    }

    /** « attachment; filename*=UTF-8''Devis%202026.pdf » -> « Devis 2026.pdf ». */
    internal fun nameOf(disposition: String?): String? {
        val raw = disposition?.substringAfter("filename*=UTF-8''", "")?.substringBefore(';')?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return runCatching { URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8") }.getOrNull()
            ?.replace(Regex("[\\\\/:*?\"<>|]"), "_")?.takeIf { it.isNotBlank() }
    }
}
