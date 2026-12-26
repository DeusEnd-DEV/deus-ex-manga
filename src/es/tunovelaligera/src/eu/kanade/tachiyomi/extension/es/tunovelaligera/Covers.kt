package eu.kanade.tachiyomi.extension.es.tunovelaligera

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import java.text.Normalizer

/**
 * Some covers are stored with decomposed accents (NFD) but linked with composed ones, which answer 404. The linked address
 * goes first, since others may be stored as linked.
 */
fun retryWithDecomposedAccents(chain: Interceptor.Chain): Response {
    val request = chain.request()
    val response = chain.proceed(request)
    if (response.code != 404 || !request.url.isUpload) return response

    val decomposed = request.url.withDecomposedAccents()
    if (decomposed == request.url) return response
    response.close()
    return chain.proceed(request.newBuilder().url(decomposed).build())
}

val HttpUrl.isUpload get() = encodedPath.startsWith("/wp-content/")

private fun HttpUrl.withDecomposedAccents(): HttpUrl = newBuilder().apply {
    pathSegments.forEachIndexed { index, segment -> setPathSegment(index, Normalizer.normalize(segment, Normalizer.Form.NFD)) }
}.build()
