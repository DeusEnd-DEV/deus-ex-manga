// Adapted from https://github.com/LNReader/lnreader-plugins
// Copyright 2021 Rajarshee Chatterjee, MIT
package eu.kanade.tachiyomi.extension.es.tunovelaligera

import deusyomi.novel.source.NovelSource
import eu.kanade.tachiyomi.source.model.FilterList
import keiyoushi.annotation.Source
import keiyoushi.network.Fetch
import keiyoushi.network.get
import keiyoushi.network.post
import keiyoushi.network.rateLimit
import keiyoushi.source.KeiSource
import keiyoushi.source.model.MangasPage
import keiyoushi.source.model.Page
import keiyoushi.source.model.SChapter
import keiyoushi.source.model.SManga
import keiyoushi.source.model.SMangaUpdate
import keiyoushi.utils.asJsoup
import keiyoushi.utils.firstInstanceOrNull
import kotlinx.serialization.json.JsonElement
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import org.jsoup.nodes.Document
import kotlin.time.Duration.Companion.seconds
import eu.kanade.tachiyomi.source.model.SChapter as LibSChapter

@Source
abstract class TuNovelaLigera :
    KeiSource(),
    NovelSource {
    // Cloudflare answers 429 with a challenge when the chapter list pages are asked for every 2 seconds, but not every 4.
    override fun OkHttpClient.Builder.configureClient() = rateLimit(1, 4.seconds) { it.encodedPath.startsWith("/novelas/") }
        .rateLimit(1, 2.seconds) { !it.isUpload }
        .addInterceptor(::retryWithDecomposedAccents)

    override suspend fun getPopularMangaList(page: Int): MangasPage = getNovels(page, sort = SortOrder.VIEWS)

    override suspend fun getLatestMangaList(page: Int): MangasPage = getNovels(page, sort = SortOrder.UPDATED)

    override suspend fun getSearchMangaList(page: Int, query: String, filters: FilterList): MangasPage = getNovels(
        page = page,
        query = searchTerms(query),
        sort = filters.firstInstanceOrNull<SortFilter>()?.selected,
        genre = filters.firstInstanceOrNull<GenreFilter>()?.selected,
    )

    private suspend fun getNovels(page: Int, query: String = "", sort: SortOrder? = null, genre: String? = null): MangasPage {
        val body = FormBody.Builder().apply {
            add("action", "madara_load_more")
            add("template", "madara-core/content/content-archive")
            add("page", (page - 1).toString())
            add("vars[paged]", "1")
            add("vars[post_type]", "wp-manga")
            add("vars[post_status]", "publish")
            add("vars[posts_per_page]", PAGE_SIZE.toString())
            if (query.isNotEmpty()) add("vars[s]", query)
            if (genre != null) add("vars[wp-manga-genre]", genre)
            if (sort != null) {
                add("vars[orderby]", sort.orderBy)
                add("vars[order]", sort.direction)
                sort.metaKey?.let { add("vars[meta_key]", it) }
            }
        }.build()
        val novels = client.post("$baseUrl/wp-admin/admin-ajax.php", Fetch.XHR, body).asJsoup().parseNovels()

        return MangasPage(novels, hasNextPage = novels.size == PAGE_SIZE)
    }

    override suspend fun getMangaByUrl(url: HttpUrl): SManga? {
        val slug = url.pathSegments.getOrNull(1)?.takeIf { it.isNotEmpty() && url.pathSegments[0] == "novelas" } ?: return null
        val response = client.get("$baseUrl/novelas/$slug/", Fetch.DOCUMENT)
        // Follows the site's redirect to the current slug.
        val path = pathOf(response.request.url.toString())
        return response.asJsoup().parseDetails(path).apply { initialized = true }
    }

    override suspend fun getMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        // It has the details and the first page of chapters.
        val document = client.get(baseUrl + manga.url, Fetch.DOCUMENT).asJsoup()
        return SMangaUpdate(
            manga = { if (fetchDetails) document.parseDetails(manga.url) else manga },
            chapters = { if (fetchChapters) getChapters(manga, chapters, document) else chapters },
        )
    }

    private suspend fun getChapters(manga: SManga, known: List<SChapter>, document: Document): List<SChapter> {
        val firstPage = document.parsePagedChapters()
        if (firstPage.isNotEmpty()) {
            return updatedChapters(known, firstPage, document.lastChapterPage()) { page ->
                client.get("$baseUrl${manga.url}?lcp_page0=$page", Fetch.DOCUMENT).asJsoup().parsePagedChapters()
            }
        }

        // The other novels load the whole list apart.
        return client.post("$baseUrl${manga.url}ajax/chapters/", Fetch.XHR, FormBody.Builder().build()).asJsoup()
            .parseWholeChapterList()
            .ifEmpty { throw Exception("No se han encontrado los capítulos de la novela") }
    }

    override suspend fun getChapterText(chapter: LibSChapter): String = client.get(baseUrl + chapter.url, Fetch.DOCUMENT)
        .use { it.body.string() }
        .parseChapterText(baseUrl)

    override suspend fun getPageList(chapter: SChapter): List<Page> = throw UnsupportedOperationException("Las novelas se leen con el lector de texto de DeusYomi")

    override fun getFilterList(data: JsonElement?): FilterList = FilterList(
        SortFilter(),
        GenreFilter(),
    )
}

private const val PAGE_SIZE = 20
