package eu.kanade.tachiyomi.extension.es.tunovelaligera

import keiyoushi.source.model.SChapter
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class ChapterBatchesTest {
    private val all = (250 downTo 1).map { SChapter(url = "/novela/capitulo-$it/", name = "Capítulo $it") }
    private val firstPage = all.take(70)
    private val requested = mutableListOf<Int>()
    private val batches = ChapterBatches()

    private fun load(total: Int = 250, fail: Int? = null, list: List<SChapter> = all) = runBlocking {
        batches.load("/novelas/novela/", total, firstPage) { number ->
            requested.add(number)
            if (number == fail) throw IOException("timeout")
            list.chunked(BATCH_SIZE)[number - 1]
        }
    }

    @Test
    fun `joins the batches in order`() {
        assertEquals(all.map { it.url }, load()?.map { it.url })
        assertEquals(listOf(1, 2, 3), requested)
    }

    @Test
    fun `goes on from the batch that failed`() {
        assertThrows(IOException::class.java) { load(fail = 3) }
        assertEquals(250, load()?.size)
        assertEquals(listOf(1, 2, 3, 3), requested)
    }

    @Test
    fun `starts again if the novel has changed or is complete`() {
        assertThrows(IOException::class.java) { load(fail = 2) }
        load(total = 251)
        assertEquals(listOf(1, 2, 1, 2, 3), requested)
        requested.clear()
        load()
        assertEquals(listOf(1, 2, 3), requested)
    }

    @Test
    fun `doesn't trust another order, another novel or a missing chapter`() {
        assertNull(load(list = all.reversed()))
        assertEquals(listOf(1), requested)
        assertNull(load(list = all - all[180] + all[0]))
        assertNull(load(total = 249))
    }

    @Test
    fun `asks again after a timeout, but not after other failures`() {
        var calls = 0
        assertEquals("ok", runBlocking { retryTimeouts { if (++calls < 3) throw IOException("timeout", SocketTimeoutException()) else "ok" } })

        calls = 0
        assertThrows(IOException::class.java) {
            runBlocking {
                retryTimeouts {
                    calls++
                    throw IOException("sin conexión")
                }
            }
        }
        assertEquals(1, calls)
    }

    @Test
    fun `reads a post`() {
        val json = """[{"link":"https://tunovelaligera.com/super-gene/capitulo-3405-%e2%80%8bmujeres/","title":{"rendered":"Super Gene &#8211; Cap\u00edtulo 3405: \u200bA &amp; B"},"date_gmt":"2021-10-25T16:03:56"}]"""
        val chapter = Json.decodeFromString<List<PostDto>>(json).single().toChapter()
        assertEquals("/super-gene/capitulo-3405-\u200bmujeres/", chapter.url)
        assertEquals("Super Gene – Capítulo 3405: A & B", chapter.name)
        assertEquals(3405.0, chapter.number!!, 0.0)
        assertEquals(1635177836000, chapter.dateUpload)
    }
}
