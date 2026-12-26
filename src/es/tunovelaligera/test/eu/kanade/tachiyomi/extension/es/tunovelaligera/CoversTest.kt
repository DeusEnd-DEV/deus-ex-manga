package eu.kanade.tachiyomi.extension.es.tunovelaligera

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

class CoversTest {
    private val uploads = "https://tunovelaligera.com/wp-content/uploads"
    private val composed = "$uploads/espa%C3%B1ol.jpg"
    private val decomposed = "$uploads/espan%CC%83ol.jpg"
    private val requested = mutableListOf<String>()

    private fun request(url: String, stored: Set<String>, missingCode: Int = 404): Int {
        val client = OkHttpClient.Builder()
            .addInterceptor(::retryWithDecomposedAccents)
            .addInterceptor { chain ->
                val address = chain.request().url.toString()
                requested.add(address)
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).message("")
                    .code(if (address in stored) 200 else missingCode).body("".toResponseBody()).build()
            }
            .build()
        return client.newCall(Request.Builder().url(url).build()).execute().use { it.code }
    }

    @Test
    fun `retries a missing cover with decomposed accents`() {
        assertEquals(200, request(composed, setOf(decomposed)))
        assertEquals(listOf(composed, decomposed), requested)
    }

    @Test
    fun `a cover stored as linked is asked for once`() {
        assertEquals(200, request(composed, setOf(composed)))
        assertEquals(listOf(composed), requested)
    }

    @Test
    fun `an address without accents isn't retried`() {
        val apostrophe = "$uploads/The-Novel%E2%80%99s-Extra.jpg"
        assertEquals(404, request(apostrophe, emptySet()))
        assertEquals(listOf(apostrophe), requested)
    }

    @Test
    fun `a cover missing in both forms stays a 404`() {
        assertEquals(404, request(composed, emptySet()))
        assertEquals(listOf(composed, decomposed), requested)
    }

    @Test
    fun `other errors and pages aren't retried`() {
        assertEquals(429, request(composed, emptySet(), missingCode = 429))
        assertEquals(404, request("https://tunovelaligera.com/novelas/coraz%C3%B3n/", emptySet()))
        assertEquals(2, requested.size)
    }
}
