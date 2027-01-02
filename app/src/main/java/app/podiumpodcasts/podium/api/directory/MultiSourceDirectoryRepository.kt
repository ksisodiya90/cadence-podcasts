package app.podiumpodcasts.podium.api.directory

import app.podiumpodcasts.podium.api.apple.ApplePodcastClient
import app.podiumpodcasts.podium.api.model.PodcastPreviewModel
import app.podiumpodcasts.podium.api.rss.EpisodeExtrasRepository
import app.podiumpodcasts.podium.ui.vm.discover.Topics
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI

enum class DiscoverSource(
    val shortLabel: String,
    val attribution: String
) {
    APPLE_CHARTS("Top charts", "Regional charts via Apple Podcasts"),
    CHAPTERS_AND_CC("Chapters & transcripts", "Podcasting 2.0 · Chapters & Transcripts via Podverse"),
    PODVERSE_TOP("Podverse", "Open Podcasting 2.0 charts via Podverse"),
    FYYD("fyyd", "Open independent directory via fyyd.de")
}

enum class P20SubFilter(val label: String) {
    ALL("All"),
    HAS_CHAPTERS("Chapters"),
    HAS_TRANSCRIPTS("Transcripts")
}

/**
 * Multi-source zero-API-key podcast directory repository:
 * - Podverse API v1 (`https://api.podverse.fm/api/v1/podcast`, tuple JSON response `[ [items], count ]`)
 * - fyyd.de API v0.2 (`https://api.fyyd.de/0.2/...`, polymorphic `data` array/object)
 * - Apple Podcasts Charts & iTunes Search
 * - Verified Chapters & Transcripts Spotlight (real open RSS feeds with live P2.0 chapters, ID3 chapters & synced transcripts)
 */
object MultiSourceDirectoryRepository {

    private val json by lazy { Json { ignoreUnknownKeys = true; isLenient = true } }
    private val client get() = EpisodeExtrasRepository.sharedHttpClient

    private val podverseCategoryIds: Map<Topics, String> = mapOf(
        Topics.TECHNOLOGY to "tdD6OwIvM7v",
        Topics.NEWS to "4EO8feINB",
        Topics.SCIENCE to "CnqVUL2VHA",
        Topics.COMEDY to "gFYkKhBCkf",
        Topics.BUSINESS to "L4nG_KBOsb",
        Topics.HISTORY to "x-FToP_dj",
        Topics.TRUE_CRIME to "lviPeZ4Ll",
        Topics.EDUCATION to "ZHe2WX7xnd",
        Topics.CULTURE to "ma-58GUXvyK",
        Topics.ARTS to "_XTWzUqMx",
        Topics.HEALTH_AND_FITNESS to "kWiPMx16Q2",
        Topics.SPORTS to "A49IZYPga",
        Topics.MUSIC to "lgloo-VSPxe",
        Topics.TV_AND_FILM to "OKUQqJrWc",
        Topics.RELIGION_AND_SPIRITUALITY to "YyfO54xkmKx",
        Topics.KIDS_AND_FAMILY to "1Cte1HVXw_"
    )

    private val fyydCategoryIds: Map<Topics, Int> = mapOf(
        Topics.TECHNOLOGY to 203,
        Topics.NEWS to 155,
        Topics.SCIENCE to 171,
        Topics.COMEDY to 115,
        Topics.BUSINESS to 108,
        Topics.HISTORY to 129,
        Topics.TRUE_CRIME to 204,
        Topics.EDUCATION to 119,
        Topics.CULTURE to 181,
        Topics.ARTS to 100,
        Topics.HEALTH_AND_FITNESS to 130,
        Topics.SPORTS to 187,
        Topics.MUSIC to 151,
        Topics.TV_AND_FILM to 205,
        Topics.RELIGION_AND_SPIRITUALITY to 163,
        Topics.KIDS_AND_FAMILY to 137
    )

    /**
     * Live-verified open RSS podcasts that actively publish Podcasting 2.0 JSON chapters,
     * embedded MP3 ID3v2 chapters, and/or real synced WebVTT/SRT/JSON transcripts.
     */
    private val verifiedP20Spotlight: List<PodcastPreviewModel> = listOf(
        PodcastPreviewModel(
            fetchUrl = "https://feeds.podcastindex.org/pc20.xml",
            link = "https://podcastindex.org",
            title = "Podcasting 2.0",
            description = "Adam Curry and Dave Jones build the open Podcasting 2.0 ecosystem with live chapters, transcripts, and value-for-value.",
            author = "Adam Curry & Dave Jones",
            imageUrl = "https://noagendaassets.com/enc/1600965213.719_pciavatar.jpg",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = true,
            hasFundingBadge = true
        ),
        PodcastPreviewModel(
            fetchUrl = "https://podnews.net/rss",
            link = "https://podnews.net",
            title = "Podnews Daily",
            description = "Daily podcasting news with full Podcasting 2.0 chapters, synced WebVTT transcripts, and host metadata.",
            author = "James Cridland",
            imageUrl = "https://podnews.net/static/podnews-2000x2000.png",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = true,
            hasFundingBadge = true
        ),
        PodcastPreviewModel(
            fetchUrl = "https://atp.fm/rss",
            link = "https://atp.fm",
            title = "Accidental Tech Podcast",
            description = "Three nerds discussing tech, Apple, programming, and loosely related matters — with full embedded ID3 chapters.",
            author = "Marco Arment, Casey Liss, John Siracusa",
            imageUrl = "https://cdn.atp.fm/artwork",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = false,
            hasFundingBadge = true
        ),
        PodcastPreviewModel(
            fetchUrl = "https://www.relay.fm/upgrade/feed",
            link = "https://www.relay.fm/upgrade",
            title = "Upgrade",
            description = "Jason Snell and Myke Hurley look at how technology shapes our lives — complete with rich MP3 chapters.",
            author = "Relay FM",
            imageUrl = "https://relayfm.s3.amazonaws.com/uploads/broadcast/image/6/upgrade_artwork.png",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = false,
            hasFundingBadge = true
        ),
        PodcastPreviewModel(
            fetchUrl = "https://podcast.darknetdiaries.com/",
            link = "https://darknetdiaries.com",
            title = "Darknet Diaries",
            description = "True stories from the dark side of the Internet by Jack Rhysider, with chapters and synced WebVTT transcripts.",
            author = "Jack Rhysider",
            imageUrl = "https://megaphone.imgix.net/podcasts/e3f5b17e-f98c-11eb-b7e5-7b3879c84621/image/Darknet_Diaries_Cover.jpg",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = true,
            hasFundingBadge = true
        ),
        PodcastPreviewModel(
            fetchUrl = "https://feeds.jupiterbroadcasting.com/lup",
            link = "https://linuxunplugged.com",
            title = "LINUX Unplugged",
            description = "An open show powered by community LINUX banter — native Podcasting 2.0 chapters, transcripts, and funding.",
            author = "Jupiter Broadcasting",
            imageUrl = "https://assets.fireside.fm/file/fireside-images/podcasts/images/f/f31a453c-fa15-491f-8618-3f71f1d565e5/cover.jpg",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = true,
            hasFundingBadge = true
        ),
        PodcastPreviewModel(
            fetchUrl = "https://feed.syntax.fm/rss",
            link = "https://syntax.fm",
            title = "Syntax - Tasty Web Development Treats",
            description = "Full-stack web development podcast by Wes Bos and Scott Tolinski with timestamps and show notes.",
            author = "Wes Bos & Scott Tolinski",
            imageUrl = "https://ssl-static.libsyn.com/p/assets/7/9/0/7/790703531a3c8eca/Syntax_-_3000px.jpg",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = true,
            hasFundingBadge = false
        ),
        PodcastPreviewModel(
            fetchUrl = "https://lexfridman.com/feed/podcast/",
            link = "https://lexfridman.com/podcast",
            title = "Lex Fridman Podcast",
            description = "Conversations about science, technology, history, philosophy, and the nature of intelligence — with full episode chapters.",
            author = "Lex Fridman",
            imageUrl = "https://lexfridman.com/wordpress/wp-content/uploads/powerpress/artwork_3000-230.png",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = false,
            hasFundingBadge = false
        ),
        PodcastPreviewModel(
            fetchUrl = "https://feeds.transistor.fm/acquired",
            link = "https://www.acquired.fm",
            title = "Acquired",
            description = "Every company has a story. Deep dives into the greatest companies and playbooks with chapters and transcripts.",
            author = "Ben Gilbert & David Rosenthal",
            imageUrl = "https://images.transistor.fm/file/transistor/images/show/23841/full_1628890792-artwork.jpg",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = true,
            hasFundingBadge = false
        ),
        PodcastPreviewModel(
            fetchUrl = "https://www.relay.fm/connected/feed",
            link = "https://www.relay.fm/connected",
            title = "Connected",
            description = "Federico Viticci, Myke Hurley, and Stephen Hackett discuss Apple and personal technology with full ID3 chapters.",
            author = "Relay FM",
            imageUrl = "https://relayfm.s3.amazonaws.com/uploads/broadcast/image/2/connected_artwork.png",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = false,
            hasFundingBadge = true
        ),
        PodcastPreviewModel(
            fetchUrl = "https://feeds.simplecast.com/l2i9YnTd",
            link = "https://www.nytimes.com/column/hard-fork",
            title = "Hard Fork",
            description = "Kevin Roose and Casey Newton explore the rapidly changing world of tech, AI, and culture.",
            author = "The New York Times",
            imageUrl = "https://image.simplecastcdn.com/images/7f2f4c05-9c20-4f4c-8d95-21c56d9bb51e/1f0d9e38-2d5d-4a57-b3a8-634873e29a8a/3000x3000/hard-fork-cover-art.jpg",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = true,
            hasFundingBadge = false
        ),
        PodcastPreviewModel(
            fetchUrl = "https://feeds.simplecast.com/BqbsxVfO",
            link = "https://99percentinvisible.org",
            title = "99% Invisible",
            description = "Design is everywhere in our lives, perhaps most importantly in the places where we've just stopped noticing.",
            author = "Roman Mars",
            imageUrl = "https://image.simplecastcdn.com/images/30857845-23d3-4121-9843-2b9187166418/55806843-c43f-432e-a868-7356e1835163/3000x3000/99pi-cover.jpg",
            languageCode = "en",
            sourceLabel = "P2.0",
            hasChaptersBadge = true,
            hasTranscriptsBadge = true,
            hasFundingBadge = true
        )
    )

    suspend fun loadChaptersAndCcSpotlight(subFilter: P20SubFilter): List<PodcastPreviewModel> {
        val spotlight = when (subFilter) {
            P20SubFilter.ALL -> verifiedP20Spotlight
            P20SubFilter.HAS_CHAPTERS -> verifiedP20Spotlight.filter { it.hasChaptersBadge }
            P20SubFilter.HAS_TRANSCRIPTS -> verifiedP20Spotlight.filter { it.hasTranscriptsBadge }
        }

        // Strict trust contract: NEVER dilute filtered Chapters / Transcripts views with unverified shows!
        if (subFilter != P20SubFilter.ALL) {
            return spotlight
        }

        // For the unfiltered All view, append live Podverse top open-index shows below verified spotlight picks
        val livePodverse = runCatching { loadPodverseCharts(Topics.ALL) }.getOrDefault(emptyList())
        return deduplicatePreviews(spotlight + livePodverse)
    }

    suspend fun loadPodverseCharts(topic: Topics): List<PodcastPreviewModel> {
        val categoryId = podverseCategoryIds[topic]
        val body = client.get("https://api.podverse.fm/api/v1/podcast") {
            header(HttpHeaders.UserAgent, EpisodeExtrasRepository.USER_AGENT)
            parameter("sort", "top-past-week")
            parameter("page", 1)
            if (categoryId != null) {
                parameter("categories", categoryId)
            }
        }.bodyAsText()
        return parsePodverseTupleResponse(body)
    }

    suspend fun searchPodverse(query: String): List<PodcastPreviewModel> {
        val body = client.get("https://api.podverse.fm/api/v1/podcast") {
            header(HttpHeaders.UserAgent, EpisodeExtrasRepository.USER_AGENT)
            parameter("searchTitle", query)
            parameter("page", 1)
        }.bodyAsText()
        return parsePodverseTupleResponse(body)
    }

    suspend fun loadFyydCharts(topic: Topics): List<PodcastPreviewModel> {
        val catId = fyydCategoryIds[topic]
        val body = if (catId != null) {
            client.get("https://api.fyyd.de/0.2/category") {
                header(HttpHeaders.UserAgent, EpisodeExtrasRepository.USER_AGENT)
                parameter("category_id", catId)
                parameter("count", 30)
            }.bodyAsText()
        } else {
            client.get("https://api.fyyd.de/0.2/feature/podcast/hot") {
                header(HttpHeaders.UserAgent, EpisodeExtrasRepository.USER_AGENT)
                parameter("count", 30)
                parameter("language", "en")
            }.bodyAsText()
        }
        return parseFyydResponse(body)
    }

    suspend fun searchFyyd(query: String): List<PodcastPreviewModel> {
        val body = client.get("https://api.fyyd.de/0.2/search/podcast") {
            header(HttpHeaders.UserAgent, EpisodeExtrasRepository.USER_AGENT)
            parameter("title", query)
            parameter("count", 25)
        }.bodyAsText()
        return parseFyydResponse(body)
    }

    /**
     * Unified concurrent multi-source search across Apple Podcasts (if enabled), Podverse, and fyyd.de.
     * Deduplicates by normalized RSS URL / title and merges Podcasting 2.0 capability badges!
     */
    suspend fun searchAllSources(
        query: String,
        countryCode: String,
        includeApple: Boolean,
        appleClient: ApplePodcastClient
    ): List<PodcastPreviewModel> = coroutineScope {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@coroutineScope emptyList()

        // Direct RSS URL quick-open support right from Discover search!
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return@coroutineScope listOf(
                PodcastPreviewModel(
                    fetchUrl = trimmed,
                    link = trimmed,
                    title = "Open RSS Feed",
                    description = "Tap to preview and subscribe to $trimmed",
                    author = extractHost(trimmed),
                    imageUrl = "",
                    languageCode = "en",
                    sourceLabel = "RSS"
                )
            )
        }

        val appleDeferred = if (includeApple) {
            async {
                withTimeoutOrNull(7_000L) {
                    directoryResult {
                        appleClient.search.search(query = trimmed, countryCode = countryCode)
                            .map { it.copy(sourceLabel = "Apple") }
                    }
                }.orEmpty()
            }
        } else null

        val podverseDeferred = async {
            withTimeoutOrNull(7_000L) {
                directoryResult { searchPodverse(trimmed) }
            }.orEmpty()
        }

        val fyydDeferred = async {
            withTimeoutOrNull(7_000L) {
                directoryResult { searchFyyd(trimmed) }
            }.orEmpty()
        }

        val spotlightMatches = verifiedP20Spotlight.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.author.contains(trimmed, ignoreCase = true)
        }

        val podverseResults = podverseDeferred.await()
        val appleResults = appleDeferred?.await().orEmpty()
        val fyydResults = fyydDeferred.await()

        deduplicatePreviews(spotlightMatches + podverseResults + appleResults + fyydResults)
    }

    private suspend fun directoryResult(request: suspend () -> List<PodcastPreviewModel>): List<PodcastPreviewModel> =
        try {
            request()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }

    /**
     * Podverse API v1 returns a 2-element JSON array tuple: `[ [ {podcast}, ... ], totalCount ]`.
     */
    private fun parsePodverseTupleResponse(raw: String): List<PodcastPreviewModel> {
        val rootArray = runCatching { json.parseToJsonElement(raw).jsonArray }.getOrNull()
            ?: return emptyList()
        val podcastsArray = rootArray.firstOrNull()?.let { runCatching { it.jsonArray }.getOrNull() }
            ?: return emptyList()

        return podcastsArray.mapNotNull { elem ->
            val obj = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (title.isBlank()) return@mapNotNull null

            val feedUrl = obj["feedUrls"]?.let { runCatching { it.jsonArray }.getOrNull() }
                ?.firstOrNull()?.let { runCatching { it.jsonObject["url"]?.jsonPrimitive?.contentOrNull }.getOrNull() }
                ?.trim().orEmpty()
            if (!feedUrl.startsWith("http", ignoreCase = true)) return@mapNotNull null

            val imageUrl = obj["shrunkImageUrl"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: obj["imageUrl"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: ""
            val linkUrl = obj["linkUrl"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: feedUrl
            val subtitle = obj["subtitle"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val description = obj["description"]?.jsonPrimitive?.contentOrNull?.trim()
                ?.ifBlank { subtitle } ?: subtitle
            val fundingArr = obj["funding"]?.let { runCatching { it.jsonArray }.getOrNull() }
            val valueArr = obj["value"]?.let { runCatching { it.jsonArray }.getOrNull() }
            val hasFunding = (fundingArr != null && fundingArr.isNotEmpty()) || (valueArr != null && valueArr.isNotEmpty())

            PodcastPreviewModel(
                fetchUrl = feedUrl,
                link = linkUrl,
                title = title,
                description = description,
                author = subtitle.takeIf { it.isNotBlank() && it.length <= 48 } ?: extractHost(linkUrl),
                imageUrl = imageUrl,
                languageCode = "en",
                sourceLabel = "Podverse",
                hasChaptersBadge = false,
                hasTranscriptsBadge = false,
                hasFundingBadge = hasFunding
            )
        }
    }

    /**
     * fyyd.de returns `"data": [...]` on `/feature/podcast/hot` and `/search/podcast`,
     * and `"data": { "podcasts": [...] }` on `/category`. Also handles empty `imgURL`.
     */
    private fun parseFyydResponse(raw: String): List<PodcastPreviewModel> {
        val rootObj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
            ?: return emptyList()
        val dataElem = rootObj["data"] ?: return emptyList()
        val podcastsArray: JsonArray = when (dataElem) {
            is JsonArray -> dataElem
            is JsonObject -> dataElem["podcasts"]?.let { runCatching { it.jsonArray }.getOrNull() }
                ?: return emptyList()
            else -> return emptyList()
        }

        return podcastsArray.mapNotNull { elem ->
            val obj = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val feedUrl = obj["xmlURL"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (title.isBlank() || !feedUrl.startsWith("http", ignoreCase = true)) return@mapNotNull null

            val imageUrl = listOf("imgURL", "layoutImageURL", "thumbImageURL", "smallImageURL")
                .firstNotNullOfOrNull { key ->
                    obj[key]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.startsWith("http") }
                } ?: ""

            val linkUrl = obj["htmlURL"]?.jsonPrimitive?.contentOrNull?.trim()
                ?.takeIf { it.startsWith("http") } ?: feedUrl
            val author = obj["author"]?.jsonPrimitive?.contentOrNull?.trim()
                ?.takeIf { it.isNotBlank() } ?: extractHost(linkUrl)
            val description = obj["description"]?.jsonPrimitive?.contentOrNull?.trim()
                ?.ifBlank { obj["subtitle"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty() }
                ?: ""
            val lang = obj["language"]?.jsonPrimitive?.contentOrNull?.trim()
                ?.takeIf { it.isNotBlank() } ?: "en"
            val hasFunding = !obj["paymentURL"]?.jsonPrimitive?.contentOrNull.isNullOrBlank()

            PodcastPreviewModel(
                fetchUrl = feedUrl,
                link = linkUrl,
                title = title,
                description = description,
                author = author,
                imageUrl = imageUrl,
                languageCode = lang,
                sourceLabel = "fyyd",
                hasChaptersBadge = false,
                hasTranscriptsBadge = false,
                hasFundingBadge = hasFunding
            )
        }
    }

    private fun deduplicatePreviews(items: List<PodcastPreviewModel>): List<PodcastPreviewModel> {
        val byKey = LinkedHashMap<String, PodcastPreviewModel>()
        for (item in items) {
            val urlKey = normalizeFeedKey(item.fetchUrl)
            val titleKey = item.title.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
            val key = if (urlKey.isNotBlank() && !urlKey.startsWith("itunes-lookup:")) {
                urlKey
            } else {
                "title:$titleKey"
            }

            val existing = byKey[key]
            if (existing == null) {
                byKey[key] = item
            } else {
                // Merge richest metadata (keep best image + P2.0 capability badges)
                byKey[key] = existing.copy(
                    imageUrl = existing.imageUrl.ifBlank { item.imageUrl },
                    description = if (item.description.length > existing.description.length) item.description else existing.description,
                    hasChaptersBadge = existing.hasChaptersBadge || item.hasChaptersBadge,
                    hasTranscriptsBadge = existing.hasTranscriptsBadge || item.hasTranscriptsBadge,
                    hasFundingBadge = existing.hasFundingBadge || item.hasFundingBadge
                )
            }
        }
        return byKey.values.toList()
    }

    private fun normalizeFeedKey(url: String): String {
        return url.trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .trimEnd('/')
    }

    private fun extractHost(url: String): String {
        return runCatching {
            URI(url).host?.removePrefix("www.").orEmpty()
        }.getOrDefault("")
    }
}
