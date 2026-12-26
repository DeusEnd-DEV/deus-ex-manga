package eu.kanade.tachiyomi.extension.es.tunovelaligera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ChapterTextTest {
    private fun text(content: String) = """<html><body><h1 id="chapter-heading">Novela</h1><div class="entry-content"><div class="entry-content_wrap">$content</div></div></body></html>"""
        .parseChapterText("https://tunovelaligera.com")

    @Test
    fun `keeps the paragraphs in order without attributes`() {
        assertEquals("<p>Uno.</p>\n<p>Dos.</p>", text("""<p class="Ayuda2-12"> Uno. </p><p style="color:red">Dos.</p>"""))
    }

    @Test
    fun `keeps the basic formatting only`() {
        assertEquals(
            "<p>Un <strong>golpe</strong> <em>muy <b>seco</b></em>, dijo.</p>",
            text("<p>Un <strong>golpe</strong> <em>muy <b>seco</b></em><i></i><span>, dijo</span>.</p>"),
        )
    }

    @Test
    fun `wraps the text left outside of the paragraphs`() {
        assertEquals("<p>Suelto.</p>\n<p>Dos.</p>\n<p>Final.</p>", text("""<div id="chaptercontent"> Suelto.</p><p>Dos.</p>Final.</div>"""))
    }

    @Test
    fun `splits by line breaks and closes the formatting`() {
        assertEquals("<p><em>Uno</em></p>\n<p><em>Dos</em></p>", text("<p><em>Uno<br /><br />Dos</em></p>"))
    }

    @Test
    fun `drops the empty paragraphs`() {
        assertEquals("<p>Uno.</p>", text("<p>&nbsp;</p><p>\u200B</p><p>Uno.</p></p><p><strong> </strong></p>"))
    }

    @Test
    fun `drops scripts, bookmarks, banners and links between paragraphs`() {
        val junk = """
            <div class="cbxwpbkmarkwrap"><a href="#">Guardar Capitulo</a></div><script>var a = "<p>no</p>";</script><style>p{}</style>
            <a href="https://tunovelaligeras.com"><span>tunovelaligeras.com</span></a>
            <div id="foxynovel-banner"><span>Descarga la app</span><button>x</button></div>
        """
        assertEquals("<p>Uno.</p>", text("<p>Uno.</p>$junk"))
    }

    @Test
    fun `drops the promotional paragraphs only`() {
        assertEquals(
            "<p>El anuncio era gratis.</p>\n<p>Lee gratamente.</p>",
            text(
                "<p>El anuncio era gratis.</p><p>Leen novelas en FoxyNovel</p><p>Lee Gratis en la web</p><div>Anuncios de PubRev</div>" +
                    "<p>Lee gratamente.</p><p> Si encuentra algún error (enlaces rotos, etc.), háganoslo saber.</p>" +
                    "<p>Sugerencia: Puede usar las teclas izquierda, derecha, A y D del teclado.</p>",
            ),
        )
    }

    @Test
    fun `drops the title from the start only`() {
        assertEquals("<p>Uno.</p>\n<p>Capítulo 3: el libro.</p>", text("<h3>El inicio</h3><p>Capítulo 2: El inicio</p><p>Uno.</p><p>Capítulo 3: el libro.</p>"))
        assertEquals("<p>Uno.</p>", text("<h4>ED Capítulo 3047: No</h4><p>Uno.</p>"))
        assertEquals("<p>El Capítulo 2 no existe.</p>", text("<p>El Capítulo 2 no existe.</p>"))
    }

    @Test
    fun `drops the dots that fill the end only`() {
        assertEquals("<p>Uno.</p>\n<p>.</p>\n<p>Dos.</p>", text("<p>Uno.</p><p>.</p><p>Dos.</p><p> .</p>"))
    }

    @Test
    fun `keeps the names in angle brackets`() {
        assertEquals("<p>La &lt;Star Stream&gt; y A &amp; B.</p>", text("<p>La <Star Stream> y A &amp; B.</p>"))
        assertEquals("<p>Uno.</p>", text("<P>Uno.</P><saukt></saukt>"))
    }

    @Test
    fun `fails without text`() {
        assertThrows(Exception::class.java) { text("<p> </p><script></script>") }
        assertThrows(Exception::class.java) { "<html><body><p>Mantenimiento</p></body></html>".parseChapterText("https://tunovelaligera.com") }
    }
}
