package eu.kanade.tachiyomi.extension.es.tunovelaligera

import keiyoushi.source.model.SChapter
import keiyoushi.utils.tryParseDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jsoup.Jsoup
import java.io.IOException
import java.io.InterruptedIOException
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap

const val BATCH_SIZE = 100

/** The chapters of a novel are the posts of a category. */
@Serializable
class CategoryDto(val id: Int, val count: Int)

@Serializable
class PostDto(
    private val link: String,
    private val title: RenderedDto,
    @SerialName("date_gmt") private val date: String?,
) {
    fun toChapter(): SChapter {
        val name = Jsoup.parse(title.rendered).body().text()
        return SChapter(
            url = pathOf(link),
            name = name,
            number = chapterNumber(name),
            dateUpload = DateTimeFormatter.ISO_LOCAL_DATE_TIME.tryParseDateTime(date, ZoneOffset.UTC),
        )
    }
}

@Serializable
class RenderedDto(val rendered: String)

/**
 * Loads long lists in batches and keeps the ones it has until the list is complete, so that trying again after a failure
 * goes on from there.
 */
class ChapterBatches {
    private class Partial(val total: Int) {
        val batches: MutableMap<Int, List<SChapter>> = ConcurrentHashMap()
    }

    private val partials = ConcurrentHashMap<String, Partial>()

    /**
     * The [total] chapters of [novel]. Null if they aren't the ones that the site lists, which begin with [firstPage].
     */
    suspend fun load(
        novel: String,
        total: Int,
        firstPage: List<SChapter>,
        fetchBatch: suspend (Int) -> List<SChapter>,
    ): List<SChapter>? {
        val partial = partials[novel]?.takeIf { it.total == total } ?: Partial(total).also { partials[novel] = it }
        val batches = partial.batches
        for (number in 1..(total + BATCH_SIZE - 1) / BATCH_SIZE) {
            if (number !in batches) batches[number] = fetchBatch(number)
            if (number == 1 && !batches.getValue(1).startsLike(firstPage)) {
                partials.remove(novel)
                return null
            }
        }
        partials.remove(novel)
        return batches.toSortedMap().values.flatten().distinctBy { it.url }.takeIf { it.size == total }
    }

    private fun List<SChapter>.startsLike(other: List<SChapter>): Boolean {
        val length = minOf(size, other.size)
        return length > 0 && take(length).map { it.url } == other.take(length).map { it.url }
    }
}

/** The site stops answering now and then. Asking again usually works. */
suspend fun <T> retryTimeouts(block: suspend () -> T): T {
    repeat(2) {
        try {
            return block()
        } catch (e: IOException) {
            if (generateSequence<Throwable>(e) { it.cause }.none { it is InterruptedIOException }) throw e
        }
    }
    return block()
}
