package eu.kanade.tachiyomi.extension.es.tunovelaligera

import keiyoushi.source.model.SManga
import keiyoushi.utils.attrOrNull
import keiyoushi.utils.textOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.text.Normalizer

/** The listings add `?lcp_page0=1` to the links, which would make another entry of the same novel. */
fun pathOf(url: String): String = url.toHttpUrl().pathSegments.filter { it.isNotEmpty() }.joinToString("/", "/", "/")

fun Document.parseNovels(): List<SManga> = select(".page-item-detail").map { item ->
    val link = item.selectFirst(".post-title a[href*=/novelas/]")!!
    SManga(
        url = pathOf(link.absUrl("href")),
        title = link.text(),
        thumbnailUrl = item.selectFirst("img")?.coverUrl(),
    )
}

fun Document.parseDetails(url: String): SManga {
    val fields = select(".post-content_item").associateBy { it.selectFirst(".summary-heading")?.text().orEmpty() }
    fun field(label: String) = fields[label]?.selectFirst(".summary-content")

    return SManga(
        url = url,
        title = selectFirst(".post-title h1")!!.text(),
        altTitles = listOfNotNull(field("Nombre alternativo")?.textOrNull()),
        thumbnailUrl = selectFirst(".summary_image img")?.coverUrl(),
        author = field("Autor(es)")?.textOrNull(),
        status = when (field("Estado")?.text()?.lowercase()) {
            "ongoing", "updating" -> SManga.Status.ONGOING
            "completed" -> SManga.Status.COMPLETED
            "on hold" -> SManga.Status.ON_HIATUS
            "canceled" -> SManga.Status.CANCELLED
            else -> SManga.Status.UNKNOWN
        },
        description = select("div.summary__content > p:not(:has(button))").mapNotNull { it.textOrNull() }.joinToString("\n\n").ifEmpty { null },
        genres = field("Género(s)")?.select("a")?.map { it.text() }.orEmpty(),
    )
}

/** The files are stored with decomposed accents (NFD) but linked with composed ones, which answer 404. */
private fun Element.coverUrl(): String? {
    val url = attrOrNull("abs:data-src") ?: attrOrNull("abs:data-cfsrc") ?: attrOrNull("abs:src")
    return url?.replaceFirst("http://", "https://")?.let { Normalizer.normalize(it, Normalizer.Form.NFD) }
}
