package com.ritik.musafir.data

import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.min

/** What the place page shows from Wikimedia. All free, no key; content is CC BY-SA and links back. */
data class WikiInfo(
    val title: String?,
    val extract: String?,
    val imageUrl: String?,
    val wikipediaUrl: String?,
    val wikivoyageUrl: String?,
)

/**
 * Finds a place's Wikipedia article, photo and Wikivoyage guide, in this order:
 * 1. OSM's `wikidata` tag → Wikidata gives the exact articles and a Commons photo.
 * 2. OSM's `wikipedia` tag → that article.
 * 3. Wikipedia articles within 1 km whose title closely matches the name (handles spellings
 *    like Hadimba / Hidimba without pulling in unrelated pages).
 */
class WikiApi {

    @Serializable
    private data class Summary(
        val type: String? = null,
        val title: String,
        val extract: String = "",
        val thumbnail: Image? = null,
        val content_urls: ContentUrls? = null,
    )

    @Serializable private data class Image(val source: String)
    @Serializable private data class ContentUrls(val mobile: Page? = null, val desktop: Page? = null)
    @Serializable private data class Page(val page: String)
    @Serializable private data class GeoResult(val query: GeoQuery? = null)
    @Serializable private data class GeoQuery(val geosearch: List<GeoPage> = emptyList())
    @Serializable private data class GeoPage(val title: String, val dist: Double)

    suspend fun info(wikidata: String?, wikipediaTag: String?, name: String, lat: Double, lng: Double): WikiInfo? = try {
        var wikiLang = "en"
        var wikiTitle: String? = null
        var voyageTitle: String? = null
        var image: String? = null

        if (wikidata != null && wikidata.matches(Regex("Q\\d+"))) {
            val entity = fetchEntity(wikidata)
            if (entity != null) {
                val links = entity["sitelinks"]?.jsonObject
                wikiTitle = links?.get("enwiki")?.jsonObject?.get("title")?.jsonPrimitive?.content
                voyageTitle = links?.get("enwikivoyage")?.jsonObject?.get("title")?.jsonPrimitive?.content
                val file = entity["claims"]?.jsonObject?.get("P18")?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("mainsnak")?.jsonObject?.get("datavalue")?.jsonObject?.get("value")?.jsonPrimitive?.content
                image = file?.let { "https://commons.wikimedia.org/wiki/Special:FilePath/${it.replace(' ', '_').encodeURLPathPart()}?width=800" }
            }
        }
        if (wikiTitle == null && wikipediaTag != null) {
            val parts = wikipediaTag.split(":", limit = 2)
            if (parts.size == 2 && parts[0].length in 2..3) { wikiLang = parts[0]; wikiTitle = parts[1] }
        }
        if (wikiTitle == null) wikiTitle = nearbyMatch(name, lat, lng)

        val summary = wikiTitle?.let { fetchSummary(wikiLang, it) }
        if (summary == null && image == null && voyageTitle == null) null
        else WikiInfo(
            title = summary?.title,
            extract = summary?.extract,
            imageUrl = image ?: summary?.thumbnail?.source,
            wikipediaUrl = summary?.let { it.content_urls?.mobile?.page ?: it.content_urls?.desktop?.page },
            wikivoyageUrl = voyageTitle?.let { "https://en.wikivoyage.org/wiki/${it.replace(' ', '_').encodeURLPathPart()}" },
        )
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        null
    }

    private suspend fun fetchEntity(qid: String): JsonObject? {
        val r = SharedHttp.get(
            "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=$qid&props=sitelinks%7Cclaims" +
                "&sitefilter=enwiki%7Cenwikivoyage&format=json",
        )
        if (!r.status.isSuccess()) return null
        return r.body<JsonObject>()["entities"]?.jsonObject?.get(qid)?.jsonObject
    }

    private suspend fun nearbyMatch(name: String, lat: Double, lng: Double): String? {
        val r = SharedHttp.get(
            "https://en.wikipedia.org/w/api.php?action=query&list=geosearch&gscoord=$lat%7C$lng" +
                "&gsradius=1000&gslimit=20&format=json",
        )
        if (!r.status.isSuccess()) return null
        val pages = r.body<GeoResult>().query?.geosearch.orEmpty()
        return pages.filter { titlesMatch(name, it.title) }.minByOrNull { it.dist }?.title
    }

    private suspend fun fetchSummary(lang: String, title: String): Summary? {
        val path = title.replace(' ', '_').encodeURLPathPart()
        val r = SharedHttp.get("https://$lang.wikipedia.org/api/rest_v1/page/summary/$path")
        if (!r.status.isSuccess()) return null
        val s = r.body<Summary>()
        return if (s.type == "disambiguation" || s.extract.isBlank()) null else s
    }

    companion object {
        /** Words that say what kind of place it is, not which one; they never decide a match. */
        private val GENERIC = setOf(
            "the", "of", "and", "temple", "mandir", "devi", "mata", "shri", "sri", "lake", "tal", "falls",
            "waterfall", "fort", "palace", "museum", "park", "valley", "peak", "pass", "church", "mosque",
            "gurudwara", "monastery", "gompa", "national", "sanctuary", "hill", "station", "dam", "river",
        )

        private fun tokens(s: String) =
            s.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 && it !in GENERIC }

        /** True when every distinctive word of [name] is in [title], allowing small spelling differences. */
        fun titlesMatch(name: String, title: String): Boolean {
            val want = tokens(name)
            val have = tokens(title)
            if (want.isEmpty() || have.isEmpty()) return false
            val joinedW = want.joinToString("")
            val joinedH = have.joinToString("")
            // "Bhima Kali" vs "Bhimakali": compare with spaces removed too.
            if ((joinedW.length >= 6 && joinedH.contains(joinedW)) || editDistance(joinedW, joinedH) <= 2) return true
            return want.all { w -> have.any { h -> editDistance(w, h) <= (if (w.length >= 6) 2 else 1) } }
        }

        fun editDistance(a: String, b: String): Int {
            var prev = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                val cur = IntArray(b.length + 1)
                cur[0] = i
                for (j in 1..b.length) {
                    cur[j] = min(min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                }
                prev = cur
            }
            return prev[b.length]
        }
    }
}
