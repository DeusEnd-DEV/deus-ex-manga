package eu.kanade.tachiyomi.extension.es.tunovelaligera

import keiyoushi.source.model.SChapter
import kotlinx.coroutines.runBlocking
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ChaptersTest {
    private fun chapter(number: Int) = SChapter(url = "/novela/capitulo-$number/", name = "Capítulo $number")
    private fun chapters(numbers: IntProgression) = numbers.map(::chapter)
    private fun List<SChapter>.urls() = map { it.url }

    // 10 chapters in pages of 3, newest first
    private val pages = chapters(10 downTo 1).chunked(3)
    private val requested = mutableListOf<Int>()

    private fun update(known: List<SChapter>, fetchPage: suspend (Int) -> List<SChapter> = { pages[it - 1] }) = runBlocking {
        updatedChapters(known, pages[0], pages.size) { page ->
            requested.add(page)
            fetchPage(page)
        }
    }

    @Test
    fun `first load asks for every page`() {
        assertEquals(chapters(10 downTo 1).urls(), update(emptyList()).urls())
        assertEquals(listOf(2, 3, 4), requested)
    }

    @Test
    fun `update without news only needs the first page`() {
        assertEquals(chapters(10 downTo 1).urls(), update(chapters(10 downTo 1)).urls())
        assertTrue(requested.isEmpty())
    }

    @Test
    fun `update asks for pages until a known chapter`() {
        assertEquals(chapters(10 downTo 1).urls(), update(chapters(5 downTo 1)).urls())
        assertEquals(listOf(2), requested)
    }

    @Test
    fun `chapters that moved to the next page aren't repeated`() {
        val moved = update(emptyList()) { page -> pages[page - 2].takeLast(1) + pages[page - 1] }
        assertEquals(chapters(10 downTo 1).urls(), moved.urls())
    }

    @Test
    fun `an update keeps the dates that the pages lack`() {
        val known = chapters(10 downTo 1).onEach { it.dateUpload = 5 }
        assertTrue(update(known).all { it.dateUpload == 5L })
    }

    @Test
    fun `a list with other addresses replaces the known one`() {
        val old = listOf(SChapter(url = "/antigua/capitulo-1/", name = "Capítulo 1"))
        assertEquals(chapters(10 downTo 1).urls(), update(old).urls())
    }

    @Test
    fun `a failed, empty or repeated page fails the update`() {
        assertThrows(IOException::class.java) { update(emptyList()) { if (it == 3) throw IOException("HTTP error 503") else pages[it - 1] } }
        assertThrows(Exception::class.java) { update(emptyList()) { if (it == 3) emptyList() else pages[it - 1] } }
        assertThrows(Exception::class.java) { update(emptyList()) { pages[0] } }
    }

    @Test
    fun `reads the number from clear names`() {
        mapOf(
            "Martial Peak – Capítulo 6064, usa muchas palabras duras" to 6064.0,
            "Robando tu corazón – Capítulo – 1073 – FIN" to 1073.0,
            "Dios de la Guerra – CH 3048" to 3048.0,
            "Capítulo 315 - 315 Ustedes son personas" to 315.0,
            "Capítulo 600Fin - Capítulo 600: Capítulo final" to 600.0,
            "Chapter 597 - Chapter 597: Falling" to 597.0,
            "capitulo 12.5" to 12.5,
            "Capítulo 23.- La situacion de List" to 23.0,
            "NONE" to Double.NaN,
            "Epílogo 5" to Double.NaN,
        ).forEach { (name, number) -> assertEquals(name, number, chapterNumber(name), 0.0) }
    }

    @Test
    fun `reads a list in pages`() {
        val document = Jsoup.parse(
            """
            <ul class="lcp_catlist" id="lcp_instance_1"><li><a href="https://tunovelaligera.com/novela/novela-capitulo-2/">Novela – Capítulo 2</a></li>
            <ul id='lcp_paginator_1'><li class='lcp_currentpage'>1</li><li><a href='?lcp_page0=2' title='2'>2</a></li><li><a href='?lcp_page0=87' title='87'>87</a></li><li><a href='?lcp_page0=2'>&gt;&gt;</a></li></ul></ul>
            """,
            "https://tunovelaligera.com/novelas/novela/",
        )
        assertEquals(listOf("/novela/novela-capitulo-2/"), document.parsePagedChapters().urls())
        assertEquals(87, document.lastChapterPage())
    }

    @Test
    fun `sorts a whole list by number unless the numbers repeat`() {
        fun list(vararg names: String) = Jsoup.parse(
            names.withIndex().joinToString("") { (i, name) ->
                """<li class="wp-manga-chapter"><a href="/novelas/n/$i/"> $name </a><span class="chapter-release-date"><i>enero 20, 2025</i></span></li>"""
            },
            "https://tunovelaligera.com/",
        ).parseWholeChapterList()

        assertEquals(listOf("Capítulo 3", "Chapter 2", "Capítulo 1"), list("Chapter 2", "Capítulo 3", "Capítulo 1").map { it.name })
        assertEquals(listOf("Capítulo 1", "Capítulo 2", "Capítulo 1"), list("Capítulo 1", "Capítulo 2", "Capítulo 1").map { it.name })
        assertEquals(1737331200000, list("Capítulo 1").single().dateUpload)
    }
}
