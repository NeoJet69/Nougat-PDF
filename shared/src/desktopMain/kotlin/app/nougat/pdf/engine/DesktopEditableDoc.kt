package app.nougat.pdf.engine

import org.apache.pdfbox.Loader
import org.apache.pdfbox.multipdf.LayerUtility
import org.apache.pdfbox.multipdf.PDFMergerUtility
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.encryption.AccessPermission
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.apache.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import org.apache.pdfbox.util.Matrix
import java.io.ByteArrayOutputStream
import java.io.File

/** Ouvre, modifie et enregistre un PDF avec PDFBox (version ordinateur). */
internal fun editWithPdfBox(src: String, password: String?, dst: String, block: (EditableDoc) -> Unit) {
    Loader.loadPDF(File(src), password ?: "").use { doc ->
        val editable = DesktopEditableDoc(doc, password)
        try {
            block(editable)
            editable.applySecurity()
            doc.save(File(dst))
        } finally {
            editable.closeSources()
        }
    }
}

/** Cree un nouveau PDF avec PDFBox (version ordinateur). */
internal fun createWithPdfBox(dst: String, block: (EditableDoc) -> Unit) {
    PDDocument().use { doc ->
        val editable = DesktopEditableDoc(doc, null)
        try {
            block(editable)
            if (doc.numberOfPages == 0) doc.addPage(PDPage(PDRectangle(A4_WIDTH, A4_HEIGHT)))
            editable.applySecurity()
            doc.save(File(dst))
        } finally {
            editable.closeSources()
        }
    }
}

private class DesktopEditableDoc(private val doc: PDDocument, private var password: String?) : EditableDoc {
    private val sources = ArrayList<PDDocument>()

    /** Droits a appliquer en enregistrant (null : seulement [password]). */
    private var protection: PdfProtection? = null

    /** Un document deja limite (copie interdite...) garde ses droits quand on le modifie. */
    private val inherited: AccessPermission? =
        if (doc.isEncrypted && !doc.currentAccessPermission.isOwnerPermission) doc.currentAccessPermission else null
    private val font by lazy { PDType1Font(Standard14Fonts.FontName.HELVETICA) }
    private val translationFonts by lazy { TranslationFonts(doc) }

    override val pageCount: Int get() = doc.numberOfPages

    override fun geometry(index: Int): PageGeometry {
        val page = doc.getPage(index)
        val box = page.cropBox
        return PageGeometry(box.lowerLeftX, box.lowerLeftY, box.width, box.height, normalizeRotation(page.rotation))
    }

    override fun setRotation(index: Int, degrees: Int) {
        doc.getPage(index).rotation = normalizeRotation(degrees)
    }

    override fun reorder(order: List<Int>) {
        require(order.distinct().size == order.size) { "Page en double" }
        val pages = (0 until doc.numberOfPages).map { doc.getPage(it) }
        val tree = doc.pages
        pages.forEach { tree.remove(it) }
        order.forEach { tree.add(pages[it]) }
    }

    override fun insertBlankPage(at: Int, width: Float, height: Float) {
        val page = PDPage(PDRectangle(width, height))
        if (at >= doc.numberOfPages) doc.addPage(page) else doc.pages.insertBefore(page, doc.getPage(at))
    }

    override fun appendPdf(path: String, password: String?) {
        var other = Loader.loadPDF(File(path), password ?: "")
        if (other.isEncrypted) {
            // PDFBox refuse de fusionner un PDF chiffre : on passe par une copie en clair.
            other.isAllSecurityToBeRemoved = true
            val bytes = ByteArrayOutputStream().also { other.save(it) }.toByteArray()
            other.close()
            other = Loader.loadPDF(bytes)
        }
        sources.add(other)
        PDFMergerUtility().appendDocument(doc, other)
    }

    override fun appendImages(paths: List<String>) {
        for (path in paths) {
            val image = PDImageXObject.createFromFileByContent(File(path), doc)
            val l = imagePageLayout(image.width, image.height)
            val page = PDPage(PDRectangle(l[0], l[1]))
            doc.addPage(page)
            PDPageContentStream(doc, page).use { it.drawImage(image, l[2], l[3], l[4], l[5]) }
        }
    }

    override fun draw(index: Int, block: (PageCanvas) -> Unit) {
        val page = doc.getPage(index)
        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            val m = geometry(index).displayToPdfMatrix()
            cs.transform(Matrix(m[0], m[1], m[2], m[3], m[4], m[5]))
            block(Canvas(cs))
        }
    }

    override fun setPassword(password: String?) {
        this.password = password
        this.protection = null
    }

    override fun setProtection(protection: PdfProtection?) {
        this.password = protection?.openPassword
        this.protection = protection ?: PdfProtection(null)
    }

    override fun replaceText(block: TextBlock, newText: String): TextEditResult =
        replaceTextWithPdfBox(doc, block, newText)

    override fun setFieldValue(name: String, value: String) = setFormFieldValue(doc, name, value)

    override fun recognizeText(options: OcrOptions, progress: (Int, Int) -> Boolean): OcrSummary =
        recognizeDocument(doc, options, ::geometry, ::setRotation, progress)

    override fun writeTranslation(index: Int, paragraphs: List<TranslatedParagraph>, language: String, eraseImages: Boolean) =
        writeTranslationWithPdfBox(doc, index, paragraphs, language, translationFonts, eraseImages)

    override fun eraseUnder(index: Int, areas: List<Pair<NormRect, Int>>) = eraseUnderWithPdfBox(doc, index, areas)

    override fun flatten(dpi: Float) = flattenWithPdfBox(doc, dpi)

    override fun cropMargins(pages: List<Int>): Int = cropMarginsWithPdfBox(doc, pages)

    override fun cropTo(pages: List<Int>, frame: NormRect): Int = cropToWithPdfBox(doc, pages, frame)

    override fun straighten(pages: List<Int>): Int = straightenWithPdfBox(doc, pages)

    override fun rotateContent(pages: List<Int>, degrees: Float): Int = rotateContentWithPdfBox(doc, pages, degrees)

    override fun compressImages(level: CompressLevel): Int = compressImagesWithPdfBox(doc, level)

    override fun moveTextBlocks(index: Int, blocks: List<TextBlock>, dx: Float, dy: Float, scale: Float) =
        moveBlocksWithPdfBox(this, doc, index, blocks, dx, dy, scale)

    override fun addQrBill(bill: SwissQrBill, newPage: Boolean, language: QrLanguage) = addSwissQrBill(bill, newPage, language)

    fun applySecurity() {
        val pwd = password
        val p = protection
        // Droits limites : le mot de passe du proprietaire est different et aleatoire, sinon
        // n'importe qui pourrait lever les limites avec le mot de passe d'ouverture.
        val rights: AccessPermission? = when {
            p != null && p.restricted -> AccessPermission().apply {
                setCanPrint(p.allowPrint)
                setCanPrintFaithful(p.allowPrint)
                setCanExtractContent(p.allowCopy)
                setCanModify(p.allowEdit)
                setCanModifyAnnotations(p.allowEdit)
                setCanFillInForm(p.allowEdit)
                setCanAssembleDocument(p.allowEdit)
            }
            p == null && inherited != null -> inherited
            else -> null
        }
        when {
            rights != null -> {
                val owner = java.util.UUID.randomUUID().toString()
                doc.protect(StandardProtectionPolicy(owner, pwd.orEmpty(), rights).apply { encryptionKeyLength = 256 })
            }
            pwd.isNullOrEmpty() -> if (doc.isEncrypted) doc.isAllSecurityToBeRemoved = true
            else -> doc.protect(StandardProtectionPolicy(pwd, pwd, AccessPermission()).apply { encryptionKeyLength = 256 })
        }
    }

    fun closeSources() {
        sources.forEach { runCatching { it.close() } }
    }

    private inner class Canvas(private val cs: PDPageContentStream) : PageCanvas {

        private fun withOpacity(opacity: Float, body: () -> Unit) {
            cs.saveGraphicsState()
            if (opacity < 1f) {
                cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply {
                    strokingAlphaConstant = opacity
                    nonStrokingAlphaConstant = opacity
                })
            }
            body()
            cs.restoreGraphicsState()
        }

        override fun stroke(points: FloatArray, argb: Int, width: Float, opacity: Float) {
            if (points.size < 2) return
            withOpacity(opacity) {
                cs.setStrokingColor(red(argb), green(argb), blue(argb))
                cs.setLineWidth(width)
                cs.setLineCapStyle(1)
                cs.setLineJoinStyle(1)
                cs.moveTo(points[0], points[1])
                if (points.size == 2) cs.lineTo(points[0] + 0.01f, points[1])
                var i = 2
                while (i + 1 < points.size) {
                    cs.lineTo(points[i], points[i + 1]); i += 2
                }
                cs.stroke()
            }
        }

        override fun fillRect(x: Float, y: Float, width: Float, height: Float, argb: Int, opacity: Float) {
            withOpacity(opacity) {
                cs.setNonStrokingColor(red(argb), green(argb), blue(argb))
                cs.addRect(x, y, width, height)
                cs.fill()
            }
        }

        private val styled = HashMap<FontKind, PDType1Font>()
        private fun fontOf(kind: FontKind) = styled.getOrPut(kind) {
            PDType1Font(
                when (kind) {
                    FontKind.Regular -> Standard14Fonts.FontName.HELVETICA
                    FontKind.Bold -> Standard14Fonts.FontName.HELVETICA_BOLD
                    FontKind.Italic -> Standard14Fonts.FontName.HELVETICA_OBLIQUE
                    FontKind.BoldItalic -> Standard14Fonts.FontName.HELVETICA_BOLD_OBLIQUE
                    FontKind.Mono -> Standard14Fonts.FontName.COURIER
                },
            )
        }

        private fun safe(f: PDType1Font, text: String) = buildString {
            for (c in text) append(if (runCatching { f.encode(c.toString()) }.isSuccess) c else '?')
        }

        override fun styledWidth(text: String, size: Float, font: FontKind): Float {
            val f = fontOf(font)
            return runCatching { f.getStringWidth(safe(f, text)) / 1000f * size }.getOrDefault(text.length * size * 0.5f)
        }

        override fun styledText(x: Float, baseline: Float, text: String, size: Float, argb: Int, font: FontKind) {
            val f = fontOf(font)
            cs.beginText()
            cs.setFont(f, size)
            cs.setNonStrokingColor(red(argb), green(argb), blue(argb))
            cs.newLineAtOffset(x, baseline)
            cs.showText(safe(f, text))
            cs.endText()
        }

        override fun textWidth(text: String, size: Float): Float = runCatching {
            val safe = buildString { for (c in text) append(if (runCatching { font.encode(c.toString()) }.isSuccess) c else '?') }
            font.getStringWidth(safe) / 1000f * size
        }.getOrDefault(text.length * size * 0.5f)

        override fun text(x: Float, baseline: Float, text: String, size: Float, argb: Int) {
            val safe = buildString {
                for (c in text) append(if (runCatching { font.encode(c.toString()) }.isSuccess) c else '?')
            }
            cs.beginText()
            cs.setFont(font, size)
            cs.setNonStrokingColor(red(argb), green(argb), blue(argb))
            cs.newLineAtOffset(x, baseline)
            cs.showText(safe)
            cs.endText()
        }

        override fun rotatedText(cx: Float, cy: Float, angle: Float, text: String, size: Float, argb: Int, opacity: Float, font: FontKind) {
            val f = fontOf(font)
            val t = safe(f, text)
            val w = runCatching { f.getStringWidth(t) / 1000f * size }.getOrDefault(t.length * size * 0.5f)
            withOpacity(opacity) {
                cs.beginText()
                cs.setFont(f, size)
                cs.setNonStrokingColor(red(argb), green(argb), blue(argb))
                val m = Matrix.getRotateInstance(Math.toRadians(angle.toDouble()), cx, cy)
                m.translate(-w / 2f, -size * 0.35f)
                cs.setTextMatrix(m)
                cs.showText(t)
                cs.endText()
            }
        }

        private val images = HashMap<String, PDImageXObject?>()
        private fun imageOf(path: String) = images.getOrPut(path) { runCatching { PDImageXObject.createFromFileByContent(File(path), doc) }.getOrNull() }

        override fun imageSize(path: String): Pair<Int, Int>? = imageOf(path)?.let { it.width to it.height }

        private fun frameMatrix(frame: WatermarkFrame, w: Float, h: Float, x0: Float = 0f, y0: Float = 0f): Matrix {
            val m = Matrix.getTranslateInstance(frame.cx, frame.cy)
            m.rotate(Math.toRadians(frame.angle.toDouble()))
            m.scale(frame.width / w, frame.height / h)
            m.translate(-w / 2f - x0, -h / 2f - y0)
            return m
        }

        override fun image(path: String, frame: WatermarkFrame, opacity: Float) {
            val img = imageOf(path) ?: return
            withOpacity(opacity) { cs.drawImage(img, frameMatrix(frame, 1f, 1f)) }
        }

        private val forms = HashMap<String, org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject?>()
        private fun formOf(path: String, index: Int) = forms.getOrPut("$index:$path") {
            runCatching {
                val other = Loader.loadPDF(File(path))
                sources.add(other)
                LayerUtility(doc).importPageAsForm(other, index.coerceIn(0, other.numberOfPages - 1))
            }.getOrNull()
        }

        override fun pdfPageSize(path: String, index: Int): Pair<Float, Float>? = formOf(path, index)?.bBox?.let { it.width to it.height }

        override fun pdfPage(path: String, index: Int, frame: WatermarkFrame, opacity: Float) {
            val form = formOf(path, index) ?: return
            val box = form.bBox
            withOpacity(opacity) {
                cs.transform(frameMatrix(frame, box.width, box.height, box.lowerLeftX, box.lowerLeftY))
                cs.drawForm(form)
            }
        }
    }
}

private fun red(argb: Int) = ((argb shr 16) and 0xFF) / 255f
private fun green(argb: Int) = ((argb shr 8) and 0xFF) / 255f
private fun blue(argb: Int) = (argb and 0xFF) / 255f
