package eu.kanade.tachiyomi.extension.es.tunovelaligera

import keiyoushi.source.model.SChapter
import keiyoushi.utils.tryParseDate
import org.jsoup.nodes.Document
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

fun Document.parsePagedChapters(): List<SChapter> = select("ul[id*=lcp_instance] > li > a[href]").map { link ->
    val name = link.text()
    SChapter(url = pathOf(link.absUrl("href")), name = name, number = chapterNumber(name))
}

fun Document.lastChapterPage(): Int = select("ul[id*=lcp_paginator] a[title]").mapNotNull { it.attr("title").toIntOrNull() }.maxOrNull() ?: 1

fun Document.parseWholeChapterList(): List<SChapter> {
    val chapters = select("li.wp-manga-chapter").mapNotNull { item ->
        val link = item.selectFirst("a[href]") ?: return@mapNotNull null
        val name = link.text()
        SChapter(
            url = pathOf(link.absUrl("href")),
            name = name,
            number = chapterNumber(name),
            dateUpload = dateFormat.tryParseDate(item.selectFirst(".chapter-release-date i")?.text(), ZoneOffset.UTC),
        )
    }.distinctBy { it.url }

    // The site sorts by name, so «Chapter 597» comes before «Capítulo 600». Volumes repeat numbers and keep its order.
    val numbers = chapters.mapNotNull { chapter -> chapter.number?.takeIf { it.isFinite() } }
    val sortable = numbers.size == chapters.size && numbers.distinct().size == numbers.size
    return if (sortable) chapters.sortedByDescending { it.number } else chapters
}

/**
 * The chapters of a novel listed in pages, newest first. Asks only for the pages up to a [known] chapter, or for all of
 * them when there is none. A page without chapters of its own fails the update: the app deletes the chapters it doesn't get.
 */
suspend fun updatedChapters(
    known: List<SChapter>,
    firstPage: List<SChapter>,
    lastPage: Int,
    fetchPage: suspend (Int) -> List<SChapter>,
): List<SChapter> {
    val knownUrls = known.mapTo(HashSet()) { it.url }
    val fetched = LinkedHashMap<String, SChapter>()
    firstPage.forEach { fetched.putIfAbsent(it.url, it) }

    var page = 1
    while (page < lastPage && fetched.keys.none { it in knownUrls }) {
        page++
        val before = fetched.size
        fetchPage(page).forEach { fetched.putIfAbsent(it.url, it) }
        if (fetched.size == before) throw Exception("La página $page de la lista de capítulos ha llegado vacía o repetida")
    }

    if (fetched.keys.none { it in knownUrls }) return fetched.values.toList()

    val new = fetched.values.filter { it.url !in knownUrls }
    return new + known.distinctBy { it.url }.map { old ->
        // The pages have no dates
        fetched[old.url]?.apply { if (dateUpload == 0L) dateUpload = old.dateUpload } ?: old
    }
}

/** NaN lets the app look for a number in the name. */
fun chapterNumber(name: String): Double = chapterNumberRegex.find(name)?.groupValues?.get(1)?.toDouble() ?: Double.NaN

private val chapterNumberRegex = Regex("""(?<!\p{L})(?:cap[ií]tulo|chapter|cap|ch)[\s.:–—-]*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)

private val dateFormat = DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.forLanguageTag("es"))
