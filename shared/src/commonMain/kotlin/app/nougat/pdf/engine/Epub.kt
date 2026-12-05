package app.nougat.pdf.engine

/*
 * Livre numerique EPUB 3 a partir du Markdown d'un PDF (idee reprise de PDF Craft) : un chapitre
 * par titre de premier ou deuxieme niveau, table des matieres, texte qui s'adapte a l'ecran de la
 * liseuse. Tout est ecrit ici, sans bibliotheque : le fichier est une archive ZIP « stockee ».
 */
object EpubWriter {
    /** Un chapitre : son titre et ses blocs. */
    internal class Chapter(val title: String, val blocks: List<MdBlock>)

    /**
     * Le fichier EPUB (octets) du texte Markdown [markdown], intitule [title], en langue [language].
     * [author] : l'auteur enregistre dans le PDF ; [cover] : la premiere page en JPEG (couverture) ;
     * [images] : les images citees par le Markdown (« images/... »), en JPEG.
     */
    fun build(
        markdown: String,
        title: String,
        language: String,
        id: String,
        author: String? = null,
        cover: ByteArray? = null,
        images: Map<String, ByteArray> = emptyMap(),
    ): ByteArray {
        val chapters = placeNotes(chapters(MarkdownParser.parse(markdown), title))
        val zip = StoredZip()
        // Le fichier « mimetype » doit etre le premier, non compresse.
        zip.add("mimetype", "application/epub+zip".encodeToByteArray())
        zip.add(
            "META-INF/container.xml",
            """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles>
</container>
""".encodeToByteArray(),
        )
        val lang = xml(language.ifBlank { "fr" })
        val manifest = StringBuilder()
        val spine = StringBuilder()
        val nav = StringBuilder()
        if (cover != null) {
            zip.add("OEBPS/images/cover.jpg", cover)
            manifest.append("    <item id=\"cover-img\" href=\"images/cover.jpg\" media-type=\"image/jpeg\" properties=\"cover-image\"/>\n")
            manifest.append("    <item id=\"cover\" href=\"cover.xhtml\" media-type=\"application/xhtml+xml\"/>\n")
            spine.append("    <itemref idref=\"cover\" linear=\"no\"/>\n")
            zip.add("OEBPS/cover.xhtml", page(title, lang, "  <div class=\"cover\"><img src=\"images/cover.jpg\" alt=\"${xml(title)}\"/></div>").encodeToByteArray())
        }
        images.entries.sortedBy { it.key }.forEachIndexed { k, (name, bytes) ->
            val safe = imageFile(name)
            zip.add("OEBPS/images/$safe", bytes)
            manifest.append("    <item id=\"img${k + 1}\" href=\"images/$safe\" media-type=\"image/jpeg\"/>\n")
        }
        chapters.forEachIndexed { i, ch ->
            val file = "chap${i + 1}.xhtml"
            val body = html(ch.blocks, images.keys.map(::imageFile).toSet())
            zip.add("OEBPS/$file", page(ch.title, lang, body).encodeToByteArray())
            // Une page avec des formules doit le dire (MathML).
            val props = if ("<math " in body) " properties=\"mathml\"" else ""
            manifest.append("    <item id=\"c${i + 1}\" href=\"$file\" media-type=\"application/xhtml+xml\"$props/>\n")
            spine.append("    <itemref idref=\"c${i + 1}\"/>\n")
            nav.append("      <li><a href=\"$file\">${xml(ch.title)}</a></li>\n")
        }
        zip.add("OEBPS/style.css", CSS.encodeToByteArray())
        zip.add(
            "OEBPS/nav.xhtml",
            page(title, lang, "<nav epub:type=\"toc\" id=\"toc\">\n    <h1>${xml(title)}</h1>\n    <ol>\n$nav    </ol>\n  </nav>").encodeToByteArray(),
        )
        zip.add(
            "OEBPS/content.opf",
            """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="bookid" xml:lang="$lang">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="bookid">urn:nougat:${xml(id)}</dc:identifier>
    <dc:title>${xml(title)}</dc:title>
    <dc:language>$lang</dc:language>
${author?.takeIf { it.isNotBlank() }?.let { "    <dc:creator>${xml(it)}</dc:creator>\n" }.orEmpty()}    <meta name="generator" content="Nougat PDF"/>
${if (cover != null) "    <meta name=\"cover\" content=\"cover-img\"/>\n" else ""}    <meta property="dcterms:modified">2026-01-01T00:00:00Z</meta>
  </metadata>
  <manifest>
    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
    <item id="css" href="style.css" media-type="text/css"/>
$manifest  </manifest>
  <spine>
$spine  </spine>
</package>
""".encodeToByteArray(),
        )
        return zip.bytes()
    }

    /** Coupe les blocs en chapitres aux titres # et ## ; ce qui precede le premier titre est l'introduction. */
    internal fun chapters(blocks: List<MdBlock>, bookTitle: String): List<Chapter> {
        val result = ArrayList<Chapter>()
        var title = bookTitle
        var current = ArrayList<MdBlock>()
        val split = if (blocks.any { it is MdBlock.Heading && it.level == 1 } && blocks.count { it is MdBlock.Heading && it.level == 1 } >= 2) 1 else 2
        for (b in blocks) {
            if (b is MdBlock.Heading && b.level <= split) {
                if (current.isNotEmpty()) result.add(Chapter(title, current))
                title = b.spans.joinToString("") { it.text }.ifBlank { bookTitle }
                current = ArrayList()
            }
            current.add(b)
        }
        if (current.isNotEmpty() || result.isEmpty()) result.add(Chapter(title, current))
        return result
    }

    /**
     * Chaque note de bas de page va a la fin du chapitre qui l'appelle : la liseuse l'ouvre dans une
     * bulle quand on touche l'appel, sans changer de page.
     */
    internal fun placeNotes(chapters: List<Chapter>): List<Chapter> {
        val notes = chapters.flatMap { ch -> ch.blocks.filterIsInstance<MdBlock.Footnote>() }
        if (notes.isEmpty()) return chapters
        fun calls(b: MdBlock): List<String> = when (b) {
            is MdBlock.Heading -> b.spans.mapNotNull { it.note }
            is MdBlock.Paragraph -> b.spans.mapNotNull { it.note }
            is MdBlock.ListItem -> b.spans.mapNotNull { it.note }
            is MdBlock.Quote -> b.spans.mapNotNull { it.note }
            is MdBlock.Table -> b.rows.flatten().flatten().mapNotNull { it.note }
            else -> emptyList()
        }
        val home = HashMap<String, Int>()
        chapters.forEachIndexed { i, ch -> ch.blocks.flatMap(::calls).forEach { home.putIfAbsent(it, i) } }
        return chapters.mapIndexed { i, ch ->
            val mine = notes.filter { (home[it.label] ?: chapters.lastIndex) == i }
            Chapter(ch.title, ch.blocks.filter { it !is MdBlock.Footnote } + mine)
        }.filter { it.blocks.isNotEmpty() || chapters.size == 1 }
    }

    /** « images/page3-1.jpg » -> « page3-1.jpg », sans caractere genant. */
    private fun imageFile(name: String) = name.substringAfterLast('/').filter { it.isLetterOrDigit() || it in "-_." }.ifEmpty { "image.jpg" }

    /** [images] : les fichiers d'images presents dans le livre ; une image absente ne garde que sa legende. */
    internal fun html(blocks: List<MdBlock>, images: Set<String> = emptySet()): String {
        val out = StringBuilder()
        var list: String? = null
        fun closeList() {
            if (list != null) out.append("  </").append(list).append(">\n")
            list = null
        }
        for (b in blocks) {
            val wanted = (b as? MdBlock.ListItem)?.let { if (it.marker.first().isDigit()) "ol" else "ul" }
            if (wanted != list) {
                closeList()
                if (wanted != null) out.append("  <").append(wanted).append(">\n")
                list = wanted
            }
            when (b) {
                is MdBlock.Heading -> out.append("  <h${b.level}>").append(spans(b.spans)).append("</h${b.level}>\n")
                is MdBlock.Paragraph -> out.append("  <p>").append(spans(b.spans)).append("</p>\n")
                is MdBlock.ListItem -> out.append("    <li>").append(spans(b.spans)).append("</li>\n")
                is MdBlock.Quote -> out.append("  <blockquote><p>").append(spans(b.spans)).append("</p></blockquote>\n")
                is MdBlock.Code -> out.append("  <pre><code>").append(xml(b.lines.joinToString("\n"))).append("</code></pre>\n")
                is MdBlock.Rule -> out.append("  <hr/>\n")
                is MdBlock.Math -> out.append("  <div class=\"math\">").append(Formulas.mathml(b.latex, display = true)).append("</div>\n")
                is MdBlock.Image -> {
                    val file = imageFile(b.src)
                    val caption = if (b.caption.isNotEmpty()) "<figcaption>" + spans(b.caption) + "</figcaption>" else ""
                    if (file in images) {
                        out.append("  <figure><img src=\"images/").append(xml(file)).append("\" alt=\"").append(xml(b.alt)).append("\"/>").append(caption).append("</figure>\n")
                    } else if (caption.isNotEmpty()) {
                        out.append("  <p class=\"caption\">").append(spans(b.caption)).append("</p>\n")
                    }
                }
                is MdBlock.Footnote -> out.append("  <aside epub:type=\"footnote\" id=\"fn-").append(xml(b.label)).append("\"><p><strong>")
                    .append(xml(b.label)).append(".</strong> ").append(spans(b.spans)).append("</p></aside>\n")
                is MdBlock.Table -> {
                    out.append("  <table>\n")
                    b.rows.forEachIndexed { r, row ->
                        val tag = if (r == 0) "th" else "td"
                        out.append("    <tr>")
                        row.forEach { cell -> out.append("<$tag>").append(spans(cell)).append("</$tag>") }
                        out.append("</tr>\n")
                    }
                    out.append("  </table>\n")
                }
            }
        }
        closeList()
        return out.toString()
    }

    private fun spans(spans: List<MdSpan>): String = spans.joinToString("") { s ->
        val t = xml(s.text)
        if (s.math != null) return@joinToString Formulas.mathml(s.math, display = false)
        if (s.note != null) return@joinToString "<a epub:type=\"noteref\" href=\"#fn-${xml(s.note)}\"><sup>${xml(s.note)}</sup></a>"
        when (s.font) {
            FontKind.Bold -> "<strong>$t</strong>"
            FontKind.Italic -> "<em>$t</em>"
            FontKind.BoldItalic -> "<strong><em>$t</em></strong>"
            FontKind.Mono -> "<code>$t</code>"
            FontKind.Regular -> t
        }
    }

    private fun page(title: String, lang: String, body: String) = """<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE html>
<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops" xml:lang="$lang" lang="$lang">
<head>
  <meta charset="UTF-8"/>
  <title>${xml(title)}</title>
  <link rel="stylesheet" type="text/css" href="style.css"/>
</head>
<body>
$body
</body>
</html>
"""

    internal fun xml(s: String) = buildString(s.length) {
        for (c in s) when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            else -> if (c < ' ' && c != '\n' && c != '\t') append(' ') else append(c)
        }
    }

    private const val CSS = """@namespace epub "http://www.idpf.org/2007/ops";
body { font-family: serif; line-height: 1.5; margin: 0 4%; }
h1, h2, h3 { font-family: sans-serif; line-height: 1.2; }
p { margin: 0 0 0.8em 0; text-align: justify; }
table { border-collapse: collapse; margin: 1em 0; }
th, td { border: 1px solid #999; padding: 0.2em 0.5em; }
pre { white-space: pre-wrap; font-size: 0.9em; }
blockquote { margin-left: 1.5em; font-style: italic; }
.cover { text-align: center; margin: 0; }
.cover img { max-width: 100%; max-height: 100vh; }
figure { margin: 1em 0; text-align: center; }
figure img { max-width: 100%; }
div.math { text-align: center; margin: 0.8em 0; }
figcaption, p.caption { font-size: 0.9em; font-style: italic; text-align: center; }
aside { font-size: 0.85em; border-top: 1px solid #ccc; margin-top: 1em; padding-top: 0.3em; }
a[epub|type~="noteref"] { text-decoration: none; }
"""
}

/** Archive ZIP sans compression (methode « stockee »), suffisante pour un EPUB. */
class StoredZip {
    private class Entry(val name: ByteArray, val crc: Int, val size: Int, val offset: Int)

    private val data = ByteBuilder()
    private val entries = ArrayList<Entry>()

    fun add(name: String, content: ByteArray) {
        val n = name.encodeToByteArray()
        val crc = crc32(content)
        val offset = data.size
        data.int(0x04034b50); data.short(20); data.short(0x0800); data.short(0) // signature, version, UTF-8, stockee
        data.short(0); data.short(0x21) // heure, date (1980-01-01)
        data.int(crc); data.int(content.size); data.int(content.size)
        data.short(n.size); data.short(0)
        data.bytes(n); data.bytes(content)
        entries.add(Entry(n, crc, content.size, offset))
    }

    fun bytes(): ByteArray {
        val start = data.size
        for (e in entries) {
            data.int(0x02014b50); data.short(20); data.short(20); data.short(0x0800); data.short(0)
            data.short(0); data.short(0x21)
            data.int(e.crc); data.int(e.size); data.int(e.size)
            data.short(e.name.size); data.short(0); data.short(0); data.short(0); data.short(0); data.int(0)
            data.int(e.offset)
            data.bytes(e.name)
        }
        val dirSize = data.size - start
        data.int(0x06054b50); data.short(0); data.short(0); data.short(entries.size); data.short(entries.size)
        data.int(dirSize); data.int(start); data.short(0)
        return data.toByteArray()
    }

    private class ByteBuilder {
        private var buf = ByteArray(4096)
        var size = 0
            private set

        private fun ensure(n: Int) {
            if (size + n > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, size + n))
        }

        fun short(v: Int) { ensure(2); buf[size++] = v.toByte(); buf[size++] = (v shr 8).toByte() }
        fun int(v: Int) { short(v and 0xFFFF); short(v ushr 16) }
        fun bytes(b: ByteArray) { ensure(b.size); b.copyInto(buf, size); size += b.size }
        fun toByteArray() = buf.copyOf(size)
    }

    companion object {
        private val TABLE = IntArray(256) { n ->
            var c = n
            repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }
            c
        }

        fun crc32(b: ByteArray): Int {
            var c = -1
            for (x in b) c = TABLE[(c xor x.toInt()) and 0xFF] xor (c ushr 8)
            return c.inv()
        }
    }
}
