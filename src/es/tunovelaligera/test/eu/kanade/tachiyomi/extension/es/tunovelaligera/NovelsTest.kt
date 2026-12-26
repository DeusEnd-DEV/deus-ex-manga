package eu.kanade.tachiyomi.extension.es.tunovelaligera

import keiyoushi.source.model.SManga
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Test

class NovelsTest {
    private val base = "https://tunovelaligera.com/"

    @Test
    fun `the address of a novel is always the same`() {
        listOf("novelas/mi-novela/", "novelas/mi-novela", "novelas/mi-novela/?lcp_page0=1", "novelas/mi-novela/#comentarios")
            .forEach { assertEquals("/novelas/mi-novela/", pathOf(base + it)) }
        assertEquals("/novelas/corazón/", pathOf(base + "novelas/coraz%c3%b3n/"))
    }

    @Test
    fun `reads a listing`() {
        val novel = Jsoup.parse(
            """
            <div class="page-item-detail"><div class="item-thumb"><a href="${base}novelas/uno/?lcp_page0=1"><img src="http://tunovelaligera.com/wp-content/uno.jpg"></a></div>
            <div class="post-title"><h3 class="h5"><a href="${base}novelas/uno/?lcp_page0=1">Uno</a></h3></div>
            <div class="list-chapter"><a href="${base}novelas/uno/capitulo-3/">Capítulo 3</a></div></div>
            """,
            base,
        ).parseNovels().single()
        assertEquals("/novelas/uno/", novel.url)
        assertEquals("Uno", novel.title)
        assertEquals("https://tunovelaligera.com/wp-content/uno.jpg", novel.thumbnailUrl)
    }

    @Test
    fun `asks for the covers with decomposed accents`() {
        val composed = "espa\u00F1ol"
        val item = """<div class="page-item-detail"><img src="/wp-content/$composed.jpg"><div class="post-title"><a href="/novelas/uno/">Uno</a></div></div>"""
        assertEquals("https://tunovelaligera.com/wp-content/espan\u0303ol.jpg", Jsoup.parse(item, base).parseNovels().single().thumbnailUrl)
    }

    @Test
    fun `reads the details`() {
        fun item(label: String, value: String) = """<div class="post-content_item"><div class="summary-heading"><h5> $label </h5></div><div class="summary-content"> $value </div></div>"""
        val novel = Jsoup.parse(
            """
            <div class="post-title"><h1> Uno </h1></div><div class="summary_image"><a><img src="/uno.jpg"></a></div>
            ${item("Autor(es)", "<a>Alguien</a>")}${item("Género(s)", """<a rel="tag">Acción</a>, <a rel="tag">Drama</a>""")}${item("Estado", "OnGoing")}
            <div class="summary__content"><p>Primero.</p><p>&nbsp;</p><p>Segundo.</p><p><a href="/uno/capitulo-1/"><button>Leer Primer capitulo</button></a></p><ul id="lcp_instance_1"><li><a href="/uno/capitulo-1/">Capítulo 1</a></li></ul></div>
            """,
            base,
        ).parseDetails("/novelas/uno/")
        assertEquals("Uno", novel.title)
        assertEquals("https://tunovelaligera.com/uno.jpg", novel.thumbnailUrl)
        assertEquals("Alguien", novel.author)
        assertEquals(listOf("Acción", "Drama"), novel.genres)
        assertEquals(SManga.Status.ONGOING, novel.status)
        assertEquals("Primero.\n\nSegundo.", novel.description)
    }
}
