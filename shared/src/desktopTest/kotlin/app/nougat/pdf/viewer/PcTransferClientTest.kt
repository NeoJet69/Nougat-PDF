package app.nougat.pdf.viewer

import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Le telephone (client) contre le vrai petit serveur du PC. */
class PcTransferClientTest {
    private val folder = createTempDirectory("nougat-pc").toFile()
    private val phone = createTempDirectory("nougat-phone").toFile()
    private val transfer = DesktopTransfer(folder)
    private val received = CopyOnWriteArrayList<Pair<String, String>>()
    private val texts = TransferPageTexts("fr", "T", "I", "C", "{0}", "{0}", "{0}", "{0}")
    private val pdf = "%PDF-1.4\n1 0 obj << >> endobj\ntrailer << >>\n%%EOF\n".toByteArray()

    @AfterTest
    fun stop() = transfer.stop()

    @Test
    fun phone_downloads_the_open_document_and_sends_one_back() {
        var open: Pair<String, String>? = null
        transfer.startServer(texts, { open }) { path, name -> received += path to name }
        val base = "http://127.0.0.1:${transfer.port}/${transfer.token}/"

        assertNull(PcTransferClient.download(base, phone), "rien d'ouvert sur le PC")
        val doc = File(folder, "ouvert.pdf").apply { writeBytes(pdf) }
        open = doc.path to "Devis Müller 2026.pdf"
        val (file, name) = PcTransferClient.download(base, phone)!!
        assertEquals("Devis Müller 2026.pdf", name)
        assertContentEquals(pdf, file.readBytes())

        assertTrue(PcTransferClient.upload(base, file, "Facture été + TVA.pdf"))
        assertEquals("Facture été + TVA.pdf", received.single().second)
    }

    @Test
    fun only_local_network_links_from_nougat_are_accepted() {
        assertEquals("http://192.168.1.20:54193/abcdefgh12/", PcLink.parse("http://192.168.1.20:54193/abcdefgh12/"))
        assertEquals("http://10.0.0.5:54193/abcdefgh12/", PcLink.parse(" http://10.0.0.5:54193/abcdefgh12 "))
        assertEquals("http://172.20.1.1:60000/abcdefgh12/", PcLink.parse("http://172.20.1.1:60000/abcdefgh12/"))
        assertNull(PcLink.parse("http://8.8.8.8:54193/abcdefgh12/"), "adresse publique")
        assertNull(PcLink.parse("https://192.168.1.20:54193/abcdefgh12/"))
        assertNull(PcLink.parse("http://192.168.1.20:54193/abc/"), "jeton trop court")
        assertNull(PcLink.parse("http://192.168.1.20:54193/abcdefgh12/../x"))
        assertNull(PcLink.parse("http://192.168.300.1:54193/abcdefgh12/"))
        assertNull(PcLink.parse("WIFI:S:maison;T:WPA;P:secret;;"))
    }

    @Test
    fun file_name_from_the_header() {
        assertEquals("Devis 2026.pdf", PcTransferClient.nameOf("attachment; filename*=UTF-8''Devis%202026.pdf"))
        assertEquals("_.._etc_passwd", PcTransferClient.nameOf("attachment; filename*=UTF-8''%2F..%2Fetc%2Fpasswd"))
        assertNull(PcTransferClient.nameOf(null))
    }
}
