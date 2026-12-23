package com.ritik.musafir.data

import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.encodeURLPathPart
import io.ktor.http.encodeURLParameter
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable

/** A short Wikipedia summary for the place page. */
data class WikiSummary(val title: String, val extract: String, val imageUrl: String?, val pageUrl: String)

/** Wikipedia REST API: free, no key. Content is CC BY-SA; the place page links back to the article. */
class WikiApi {

    @Serializable
    private data class Summary(
        val type: String? = null,
        val title: String,
        val extract: String = "",
        val thumbnail: Image? = null,
        val originalimage: Image? = null,
        val content_urls: ContentUrls? = null,
    )

    @Serializable private data class Image(val source: String)
    @Serializable private data class ContentUrls(val mobile: Page? = null, val desktop: Page? = null)
    @Serializable private data class Page(val page: String)
    @Serializable private data class SearchResult(val pages: List<SearchPage> = emptyList())
    @Serializable private data class SearchPage(val key: String, val title: String)

    /**
     * [wikipediaTag] is OSM's `wikipedia` tag, e.g. "en:Hadimba Devi Temple".
     * Without it, searches by name and accepts only a page whose title contains the name,
     * so a common name doesn't pull in an unrelated article.
     */
    suspend fun summary(wikipediaTag: String?, name: String): WikiSummary? = try {
        val (lang, title) = wikipediaTag?.split(":", limit = 2)?.takeIf { it.size == 2 && it[0].length in 2..3 }
            ?.let { it[0] to it[1] }
            ?: ("en" to searchTitle(name))
        if (title == null) null else fetchSummary(lang, title)
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        null
    }

    private suspend fun searchTitle(name: String): String? {
        val r = SharedHttp.get("https://en.wikipedia.org/w/rest.php/v1/search/title?q=${name.encodeURLParameter()}&limit=3")
        if (!r.status.isSuccess()) return null
        val pages = r.body<SearchResult>().pages
        return pages.firstOrNull { it.title.contains(name, ignoreCase = true) }?.key
    }

    private suspend fun fetchSummary(lang: String, title: String): WikiSummary? {
        val path = title.replace(' ', '_').encodeURLPathPart()
        val r = SharedHttp.get("https://$lang.wikipedia.org/api/rest_v1/page/summary/$path")
        if (!r.status.isSuccess()) return null
        val s = r.body<Summary>()
        if (s.type == "disambiguation" || s.extract.isBlank()) return null
        val page = s.content_urls?.mobile?.page ?: s.content_urls?.desktop?.page
            ?: "https://$lang.wikipedia.org/wiki/$path"
        return WikiSummary(s.title, s.extract, s.thumbnail?.source ?: s.originalimage?.source, page)
    }
}
