package app.nougat.pdf.viewer

import app.nougat.pdf.engine.imagePageLayout
import app.nougat.pdf.i18n.Str
import app.nougat.pdf.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory
import java.awt.Frame
import java.io.File
import app.nougat.pdf.engine.PowerShellScript
import javax.imageio.ImageIO
import javax.swing.JOptionPane

/**
 * Scanner sur Windows : le scanner ou l'imprimante multifonction branche a l'ordinateur, par WIA
 * (le service de numerisation de Windows, appele par PowerShell). La fenetre de Windows permet de
 * choisir l'appareil, la couleur et la resolution.
 *
 * Chargeur de documents (bac ADF) : s'il y a des feuilles dedans, tout le paquet est scanne d'un
 * coup (facture fournisseur de plusieurs pages). Sinon, une page a la fois sur la vitre ; apres
 * chaque page, Nougat demande s'il faut en scanner une autre. Toutes les pages forment un PDF.
 */
internal object WindowsScanner {
    val supported: Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows")

    /** Scanne une page dans [target] ; faux si l'utilisateur annule. Leve une exception sans scanner. */
    private fun scanPage(target: File): Boolean {
        val script = """
            ${'$'}ErrorActionPreference = 'Stop'
            ${'$'}dialog = New-Object -ComObject WIA.CommonDialog
            ${'$'}image = ${'$'}dialog.ShowAcquireImage(1, 0, 131072, '{B96B3CAE-0728-11D3-9D7B-0000F81EF32E}', ${'$'}false, ${'$'}true, ${'$'}false)
            if (${'$'}image -eq ${'$'}null) { exit 2 }
            ${'$'}image.SaveFile(${'$'}args[0])
            exit 0
        """.trimIndent()
        val process = PowerShellScript.process("scanner", script, target.absolutePath)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        return when (process.waitFor()) {
            0 -> target.isFile && target.length() > 0
            2 -> false
            else -> throw IllegalStateException(output.lines().firstOrNull { it.isNotBlank() } ?: "WIA")
        }
    }

    /** Resultat du chargeur : les pages, ou rien a faire (annule, pas de chargeur, chargeur vide). */
    private sealed interface FeederResult {
        class Pages(val files: List<File>) : FeederResult
        data object Cancelled : FeederResult
        data object NoFeeder : FeederResult
    }

    /**
     * Le chargeur (bac ADF) : choix de l'appareil, puis toutes les feuilles du bac, 300 dpi en gris.
     * Proprietes WIA : 3086 capacites (1 = chargeur), 3088 source (1 = chargeur), 3087 etat
     * (1 = papier pret), 3096 pages par transfert ; 6146 intention (2 = gris), 6147/6148 dpi.
     */
    private fun scanFeeder(dir: File): FeederResult {
        val script = """
            ${'$'}ErrorActionPreference = 'Stop'
            function Get-Prop(${'$'}props, ${'$'}id) { foreach (${'$'}p in ${'$'}props) { if (${'$'}p.PropertyID -eq ${'$'}id) { return ${'$'}p.Value } }; return ${'$'}null }
            function Set-Prop(${'$'}props, ${'$'}id, ${'$'}value) {
                foreach (${'$'}p in ${'$'}props) { if (${'$'}p.PropertyID -eq ${'$'}id) { try { ${'$'}p.Value = ${'$'}value; return ${'$'}true } catch { return ${'$'}false } } }
                return ${'$'}false
            }
            ${'$'}dialog = New-Object -ComObject WIA.CommonDialog
            ${'$'}device = ${'$'}dialog.ShowSelectDevice(1, ${'$'}false, ${'$'}false)
            if (${'$'}device -eq ${'$'}null) { exit 2 }
            ${'$'}caps = Get-Prop ${'$'}device.Properties 3086
            if (${'$'}caps -eq ${'$'}null -or -not (${'$'}caps -band 1)) { exit 4 }
            if (-not (Set-Prop ${'$'}device.Properties 3088 1)) { exit 4 }
            Set-Prop ${'$'}device.Properties 3096 1 | Out-Null
            ${'$'}status = Get-Prop ${'$'}device.Properties 3087
            if (${'$'}status -ne ${'$'}null -and -not (${'$'}status -band 1)) { exit 4 }
            ${'$'}item = ${'$'}device.Items.Item(1)
            Set-Prop ${'$'}item.Properties 6146 2 | Out-Null
            Set-Prop ${'$'}item.Properties 6147 300 | Out-Null
            Set-Prop ${'$'}item.Properties 6148 300 | Out-Null
            ${'$'}n = 0
            while (${'$'}n -lt 500) {
                try {
                    ${'$'}image = ${'$'}dialog.ShowTransfer(${'$'}item, '{B96B3CAE-0728-11D3-9D7B-0000F81EF32E}', ${'$'}false)
                } catch {
                    # Bac vide (WIA_ERROR_PAPER_EMPTY) : fin du paquet.
                    if (${'$'}n -gt 0) { break } else { exit 4 }
                }
                if (${'$'}image -eq ${'$'}null) { break }
                ${'$'}n++
                ${'$'}image.SaveFile((Join-Path ${'$'}args[0] ('page{0:D3}.jpg' -f ${'$'}n)))
                ${'$'}status = Get-Prop ${'$'}device.Properties 3087
                if (${'$'}status -ne ${'$'}null -and -not (${'$'}status -band 1)) { break }
            }
            if (${'$'}n -eq 0) { exit 4 }
            exit 0
        """.trimIndent()
        dir.mkdirs()
        val process = PowerShellScript.process("scanner-feeder", script, dir.absolutePath)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        return when (process.waitFor()) {
            0 -> FeederResult.Pages(dir.listFiles { f -> f.name.endsWith(".jpg") }.orEmpty().sortedBy { it.name })
            2 -> FeederResult.Cancelled
            4 -> FeederResult.NoFeeder
            else -> throw IllegalStateException(output.lines().firstOrNull { it.isNotBlank() } ?: "WIA")
        }
    }

    /** Scanne une ou plusieurs pages et renvoie un PDF (dans [tempDir]) ; null si rien n'a ete scanne. */
    suspend fun scan(tempDir: String, frame: Frame?): String? = withContext(Dispatchers.IO) {
        val pages = ArrayList<File>()
        val feederDir = File(tempDir, "feeder-${System.nanoTime()}")
        try {
            // D'abord le chargeur ; s'il n'y en a pas (ou qu'il est vide), la vitre, page par page.
            val feeder = runCatching { scanFeeder(feederDir) }.getOrDefault(FeederResult.NoFeeder)
            when (feeder) {
                FeederResult.Cancelled -> return@withContext null
                is FeederResult.Pages -> pages += feeder.files
                FeederResult.NoFeeder -> Unit
            }
            while (feeder == FeederResult.NoFeeder) {
                val file = File(tempDir, "scan-${System.nanoTime()}.img")
                if (!scanPage(file)) break
                pages += file
                val more = withContext(Dispatchers.Main) {
                    JOptionPane.showConfirmDialog(
                        frame, tr(Str.ScanAnotherPage, pages.size), tr(Str.ScanDocument), JOptionPane.YES_NO_OPTION,
                    ) == JOptionPane.YES_OPTION
                }
                if (!more) break
            }
            if (pages.isEmpty()) return@withContext null
            val out = File(tempDir, "scan-${System.nanoTime()}.pdf")
            PDDocument().use { doc ->
                for (file in pages) {
                    val image = ImageIO.read(file) ?: continue
                    // JPEG : un scan en BMP serait enorme dans le PDF.
                    val rgb = if (image.type == java.awt.image.BufferedImage.TYPE_INT_RGB) image else
                        java.awt.image.BufferedImage(image.width, image.height, java.awt.image.BufferedImage.TYPE_INT_RGB).also {
                            val g = it.createGraphics(); g.color = java.awt.Color.WHITE; g.fillRect(0, 0, it.width, it.height); g.drawImage(image, 0, 0, null); g.dispose()
                        }
                    val pdfImage = JPEGFactory.createFromImage(doc, rgb, 0.85f)
                    val l = imagePageLayout(rgb.width, rgb.height)
                    val page = PDPage(PDRectangle(l[0], l[1]))
                    doc.addPage(page)
                    PDPageContentStream(doc, page).use { it.drawImage(pdfImage, l[2], l[3], l[4], l[5]) }
                }
                if (doc.numberOfPages == 0) return@withContext null
                doc.save(out)
            }
            out.absolutePath
        } finally {
            pages.forEach { it.delete() }
            feederDir.deleteRecursively()
        }
    }
}
