package com.example.core

import android.util.Xml
import com.example.data.db.ProviderConfigEntity
import com.example.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.util.concurrent.TimeUnit

data class DiscoverItem(
    val externalId: String,
    val title: String,
    val altTitle: String = "",
    val description: String = "",
    val mediaType: MediaType = MediaType.MANGA,
    val coverUrl: String = "",
    val backdropUrl: String = "",
    val genres: List<String> = emptyList(),
    val rating: Float = 0f,
    val year: Int = 0,
    val totalUnits: Int = 0,
    val provider: String = "ANILIST",
    val creator: String = "",
    val studio: String = "",
)

data class DiscoverPage(
    val items: List<DiscoverItem>,
    val hasNextPage: Boolean,
    val page: Int,
)

class MediaCatalogClient {
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Queries the official public AniList GraphQL API (no API key required).
     */
    suspend fun searchAniList(
        query: String,
        mediaFilter: String = "ALL", // ALL, MANGA, NOVEL, ANIME
        page: Int = 1,
        perPage: Int = 20,
    ): Result<DiscoverPage> = withContext(Dispatchers.IO) {
        runCatching {
            val isTrending = query.isBlank()
            val gql = """
                query (${'$'}page: Int, ${'$'}perPage: Int, ${'$'}search: String, ${'$'}type: MediaType, ${'$'}format: MediaFormat) {
                  Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                    pageInfo { hasNextPage }
                    media(
                      search: ${'$'}search,
                      type: ${'$'}type,
                      format: ${'$'}format,
                      sort: [${if (isTrending) "TRENDING_DESC" else "SEARCH_MATCH, POPULARITY_DESC"}],
                      isAdult: false
                    ) {
                      id
                      type
                      format
                      title { romaji english native }
                      description(asHtml: false)
                      genres
                      averageScore
                      seasonYear
                      startDate { year }
                      chapters
                      episodes
                      volumes
                      coverImage { large extraLarge }
                      bannerImage
                      studios(isMain: true) { nodes { name } }
                      staff(perPage: 1) { nodes { name { full } } }
                    }
                  }
                }
            """.trimIndent()

            val vars = JSONObject().apply {
                put("page", page)
                put("perPage", perPage)
                if (query.isNotBlank()) put("search", query.trim())
                when (mediaFilter) {
                    "ANIME" -> put("type", "ANIME")
                    "MANGA" -> put("type", "MANGA")
                    "NOVEL" -> {
                        put("type", "MANGA")
                        put("format", "NOVEL")
                    }
                }
            }
            val payload = JSONObject().apply {
                put("query", gql)
                put("variables", vars)
            }
            val request = Request.Builder()
                .url("https://graphql.anilist.co")
                .header("Accept", "application/json")
                .header("User-Agent", "SoraAndroid/1.0.0")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            http.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("AniList returned HTTP ${resp.code}. ${if (resp.code == 429) "Rate limited — retry shortly." else ""}")
                }
                val body = resp.body?.string().orEmpty()
                val root = JSONObject(body)
                if (root.has("errors")) {
                    val msg = root.getJSONArray("errors").optJSONObject(0)?.optString("message") ?: "GraphQL error"
                    error(msg)
                }
                val pageObj = root.getJSONObject("data").getJSONObject("Page")
                val hasNext = pageObj.getJSONObject("pageInfo").optBoolean("hasNextPage", false)
                val arr = pageObj.optJSONArray("media") ?: JSONArray()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val m = arr.getJSONObject(i)
                        val titleObj = m.optJSONObject("title")
                        val english = titleObj?.optString("english").orEmpty().takeIf { it != "null" }.orEmpty()
                        val romaji = titleObj?.optString("romaji").orEmpty().takeIf { it != "null" }.orEmpty()
                        val nativeTitle = titleObj?.optString("native").orEmpty().takeIf { it != "null" }.orEmpty()
                        val displayTitle = english.ifBlank { romaji }.ifBlank { nativeTitle }.ifBlank { "Untitled" }
                        val alt = listOf(romaji, nativeTitle).firstOrNull { it.isNotBlank() && it != displayTitle }.orEmpty()

                        val typeStr = m.optString("type")
                        val formatStr = m.optString("format")
                        val mappedType = when {
                            formatStr == "NOVEL" -> MediaType.NOVEL
                            typeStr == "ANIME" -> MediaType.ANIME
                            formatStr == "ONE_SHOT" -> MediaType.MANGA
                            else -> MediaType.MANGA
                        }
                        val genresArr = m.optJSONArray("genres") ?: JSONArray()
                        val genres = (0 until genresArr.length()).map { genresArr.optString(it) }.filter { it.isNotBlank() }
                        val rawDesc = m.optString("description").takeIf { it != "null" }.orEmpty()
                        val score = m.optInt("averageScore", 0)
                        val year = m.optInt("seasonYear", 0).takeIf { it > 0 }
                            ?: m.optJSONObject("startDate")?.optInt("year", 0) ?: 0
                        val total = when {
                            mappedType == MediaType.ANIME -> m.optInt("episodes", 0)
                            mappedType == MediaType.NOVEL -> m.optInt("volumes", 0).takeIf { it > 0 } ?: m.optInt("chapters", 0)
                            else -> m.optInt("chapters", 0)
                        }
                        val cover = m.optJSONObject("coverImage")?.let {
                            it.optString("extraLarge").takeIf { s -> s.isNotBlank() && s != "null" }
                                ?: it.optString("large").takeIf { s -> s.isNotBlank() && s != "null" }
                        }.orEmpty()
                        val banner = m.optString("bannerImage").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
                        val studio = m.optJSONObject("studios")?.optJSONArray("nodes")?.optJSONObject(0)?.optString("name").orEmpty()
                        val creator = m.optJSONObject("staff")?.optJSONArray("nodes")?.optJSONObject(0)
                            ?.optJSONObject("name")?.optString("full").orEmpty()

                        add(
                            DiscoverItem(
                                externalId = m.optInt("id").toString(),
                                title = displayTitle,
                                altTitle = alt,
                                description = FormatUtils.stripHtml(rawDesc),
                                mediaType = mappedType,
                                coverUrl = cover,
                                backdropUrl = banner,
                                genres = genres,
                                rating = if (score > 0) score / 10f else 0f,
                                year = year,
                                totalUnits = total,
                                provider = "ANILIST",
                                creator = creator,
                                studio = studio,
                            ),
                        )
                    }
                }
                DiscoverPage(items = list, hasNextPage = hasNext, page = page)
            }
        }
    }

    /**
     * Tests an authorized user-configured server (OPDS, Komga, Kavita, or Jellyfin).
     * Never fakes a successful response.
     */
    suspend fun testProviderConnection(config: ProviderConfigEntity): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = config.baseUrl.trim().trimEnd('/')
                if (base.isBlank() || (!base.startsWith("http://") && !base.startsWith("https://"))) {
                    error("Enter a valid http:// or https:// server URL.")
                }
                val builder = Request.Builder()
                    .header("User-Agent", "SoraAndroid/1.0.0")
                val endpoint = when (config.type) {
                    "KOMGA" -> "$base/api/v1/series?size=1"
                    "KAVITA" -> "$base/api/Server/server-info"
                    "JELLYFIN" -> "$base/System/Info/Public"
                    else -> base // OPDS Atom XML feed
                }
                builder.url(endpoint)
                if (config.secretToken.isNotBlank()) {
                    when (config.type) {
                        "KOMGA" -> builder.header("X-API-Key", config.secretToken)
                        "JELLYFIN" -> builder.header("X-Emby-Token", config.secretToken)
                        "KAVITA" -> builder.header("Authorization", "Bearer ${config.secretToken}")
                        else -> builder.header("Authorization", "Bearer ${config.secretToken}")
                    }
                } else if (config.username.isNotBlank()) {
                    builder.header("Authorization", Credentials.basic(config.username, ""))
                }
                http.newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code} ${resp.message.ifBlank { "Error" }}")
                    }
                    val len = resp.body?.contentLength() ?: -1L
                    "Connected (HTTP ${resp.code}${if (len > 0) ", $len B" else ""})"
                }
            }
        }

    /**
     * Fetches entries from an OPDS Atom XML catalog feed.
     */
    suspend fun fetchOpdsFeed(config: ProviderConfigEntity): Result<List<DiscoverItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = config.baseUrl.trim()
                val reqBuilder = Request.Builder().url(base).header("User-Agent", "SoraAndroid/1.0.0")
                if (config.secretToken.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer ${config.secretToken}")
                }
                http.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) error("OPDS returned HTTP ${resp.code}")
                    val xmlBytes = resp.body?.bytes() ?: error("Empty OPDS response")
                    val parser = Xml.newPullParser()
                    parser.setInput(xmlBytes.inputStream(), "UTF-8")
                    val items = mutableListOf<DiscoverItem>()
                    var inEntry = false
                    var id = ""
                    var title = ""
                    var summary = ""
                    var author = ""
                    var cover = ""
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        when (event) {
                            XmlPullParser.START_TAG -> {
                                val tag = parser.name.substringAfter(':')
                                if (tag == "entry") {
                                    inEntry = true
                                    id = ""; title = ""; summary = ""; author = ""; cover = ""
                                } else if (inEntry) {
                                    when (tag) {
                                        "id" -> id = parser.nextText().trim()
                                        "title" -> title = parser.nextText().trim()
                                        "summary", "content" -> summary = FormatUtils.stripHtml(parser.nextText())
                                        "name" -> author = parser.nextText().trim()
                                        "link" -> {
                                            val rel = parser.getAttributeValue(null, "rel").orEmpty()
                                            val href = parser.getAttributeValue(null, "href").orEmpty()
                                            if (rel.contains("image") || rel.contains("thumbnail")) {
                                                cover = if (href.startsWith("http")) href else "$base/$href"
                                            }
                                        }
                                    }
                                }
                            }
                            XmlPullParser.END_TAG -> {
                                if (parser.name.substringAfter(':') == "entry" && inEntry) {
                                    inEntry = false
                                    if (title.isNotBlank()) {
                                        items.add(
                                            DiscoverItem(
                                                externalId = id.ifBlank { title },
                                                title = title,
                                                description = summary,
                                                creator = author,
                                                coverUrl = cover,
                                                mediaType = MediaType.NOVEL,
                                                provider = "OPDS",
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                        event = parser.next()
                    }
                    items
                }
            }
        }
}
