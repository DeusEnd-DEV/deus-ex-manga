package eu.kanade.tachiyomi.extension.es.tunovelaligera

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Tag

/**
 * The text of a chapter page as one `<p>` per paragraph. Readers keep their place by paragraph number, so a change in what
 * counts as a paragraph moves everyone's progress.
 */
fun String.parseChapterText(baseUrl: String): String {
    val content = Jsoup.parse(escapeLooseBrackets(), baseUrl).selectFirst("div.entry-content_wrap")
        ?: throw Exception("No se ha encontrado el texto del capítulo")
    content.select(NOT_TEXT).remove()
    // Links between paragraphs are navigation or ads; inside one they are part of the sentence.
    content.select("a").filter { it.closest("p") == null }.forEach { it.remove() }

    val paragraphs = ParagraphCollector().apply { collect(content) }.paragraphs
        .filterNot { (text) -> promoRegexes.any { it.containsMatchIn(text) } }
        .dropWhile { it.isTitle }
        .dropLastWhile { it.text == "." }
    if (paragraphs.isEmpty()) throw Exception("No se ha encontrado el texto del capítulo")

    return paragraphs.joinToString("\n") { "<p>${it.html}</p>" }
}

/** The site doesn't escape names such as `<Star Stream>`, which would be taken for tags and lost. */
private fun String.escapeLooseBrackets(): String = looseBracketsRegex.replace(this) { match ->
    if (Tag.isKnownTag(match.groupValues[1].lowercase())) match.value else "&lt;${match.value.drop(1).dropLast(1)}&gt;"
}

private data class Paragraph(val text: String, val html: String, val isHeading: Boolean) {
    val isTitle get() = isHeading || (text.length < 200 && titleRegex.containsMatchIn(text))
}

private class ParagraphCollector {
    val paragraphs = mutableListOf<Paragraph>()

    private val text = mutableListOf<String>()
    private val html = mutableListOf<String>()
    private val wantedTags = mutableListOf<String>()
    private val openTags = mutableListOf<String>()
    private var pendingSpace = false

    fun collect(content: Element) {
        content.childNodes().forEach { visit(it, inHeading = false) }
        endParagraph(isHeading = false)
    }

    private fun visit(node: Node, inHeading: Boolean) {
        when {
            node is TextNode -> append(node.wholeText)
            node !is Element -> Unit
            node.normalName() == "br" -> endParagraph(inHeading)
            node.isBlock -> {
                endParagraph(inHeading)
                val isHeading = inHeading || node.normalName() in headings
                node.childNodes().forEach { visit(it, isHeading) }
                endParagraph(isHeading)
            }
            node.normalName() in keptTags -> {
                wantedTags.add(node.normalName())
                node.childNodes().forEach { visit(it, inHeading) }
                wantedTags.removeAt(wantedTags.lastIndex)
            }
            else -> node.childNodes().forEach { visit(it, inHeading) }
        }
    }

    private fun append(content: String) {
        val visible = content.filter { it !in invisibleChars }
        val words = visible.split(whitespaceRegex).filter { it.isNotEmpty() }
        if (words.isEmpty()) {
            if (visible.isNotEmpty()) pendingSpace = true
            return
        }

        if (visible.first().isWhitespace()) pendingSpace = true
        syncTags()
        val run = words.joinToString(" ")
        text.add(run)
        html.add(run.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"))
        pendingSpace = visible.last().isWhitespace()
    }

    /** Tags are written along with their first letter, so there are no empty ones and none crosses paragraphs. */
    private fun syncTags() {
        val common = openTags.zip(wantedTags).takeWhile { (open, wanted) -> open == wanted }.size
        closeTags(downTo = common)
        if (pendingSpace && text.isNotEmpty()) {
            text.add(" ")
            html.add(" ")
        }
        wantedTags.drop(common).forEach {
            html.add("<$it>")
            openTags.add(it)
        }
    }

    private fun closeTags(downTo: Int) {
        while (openTags.size > downTo) html.add("</${openTags.removeAt(openTags.lastIndex)}>")
    }

    private fun endParagraph(isHeading: Boolean) {
        closeTags(downTo = 0)
        if (text.isNotEmpty()) paragraphs.add(Paragraph(text.joinToString(""), html.joinToString(""), isHeading))
        text.clear()
        html.clear()
        pendingSpace = false
    }
}

private const val NOT_TEXT = "script, style, noscript, iframe, ins, form, input, button, select, textarea, svg, nav, " +
    "[class*=cbxwpbkmark], #foxynovel-banner"

private val keptTags = setOf("b", "i", "u", "strong", "em")
private val headings = setOf("h1", "h2", "h3", "h4", "h5", "h6")
private val invisibleChars = setOf('\u200B', '\u200C', '\u200D', '\u2060', '\uFEFF', '\u00AD')

private val whitespaceRegex = Regex("""[\s\p{Z}]+""")
private val looseBracketsRegex = Regex("""<(\p{Lu}[^\s<>/=]*)[^<>=]*>""")
private val titleRegex = Regex("""^(?:\p{Lu}{2,6} )?(?i:cap[iíÍ]tulo|chapter)\s*\d+""")

private val promoRegexes = listOf(
    """\bFoxyNovel\b""",
    """^Lee gratis\b""",
    """^Anuncios de PubRev$""",
    """^Si encuentra algún error \(enlaces rotos""",
    """^Sugerencia: Puede usar las teclas izquierda, derecha""",
    """^Si desea leer más capítulos, visite \S+\.com\b""",
).map { Regex(it, RegexOption.IGNORE_CASE) }
