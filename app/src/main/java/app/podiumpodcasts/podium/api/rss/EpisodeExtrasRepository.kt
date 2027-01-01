package app.podiumpodcasts.podium.api.rss

import android.text.Html
import android.util.Xml
import androidx.compose.runtime.Immutable
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.StringReader
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Immutable
data class PodcastChapter(
    val startMs: Long,
    val title: String,
    val imageUrl: String? = null,
    val linkUrl: String? = null
)

@Immutable
data class TranscriptWord(
    val word: String,
    val startMs: Long,
    val endMs: Long,
    val confidence: Float = 1f
)

@Immutable
data class TranscriptCue(
    val startMs: Long,
    val endMs: Long,
    val speaker: String? = null,
    val text: String,
    val words: List<TranscriptWord> = emptyList()
)

@Immutable
data class PodcastPerson(
    val name: String,
    val role: String = "Host",
    val imageUrl: String? = null,
    val linkUrl: String? = null
)

@Immutable
data class PodcastFunding(
    val label: String,
    val url: String
)

@Immutable
data class EpisodeExtras(
    val chapters: List<PodcastChapter> = emptyList(),
    val transcriptCues: List<TranscriptCue> = emptyList(),
    val isTranscriptSynced: Boolean = false,
    val isLocalTranscript: Boolean = false,
    val isLocalChapters: Boolean = false,
    val webTranscriptUrl: String? = null,
    val chaptersSource: String? = null,
    val transcriptSource: String? = null,
    val people: List<PodcastPerson> = emptyList(),
    val funding: List<PodcastFunding> = emptyList(),
    val plainShowNotes: String = ""
)

private data class RssItemExtrasMeta(
    val chaptersUrl: String? = null,
    val podloveChapters: List<PodcastChapter> = emptyList(),
    val transcriptUrl: String? = null,
    val transcriptType: String? = null,
    val contentEncoded: String? = null,
    val itemDescription: String? = null,
    val itunesSummary: String? = null,
    val people: List<PodcastPerson> = emptyList(),
    val funding: List<PodcastFunding> = emptyList()
)

private data class CachedFeedXml(
    val fetchedAtMs: Long,
    val xml: String
)

object EpisodeExtrasRepository {

    const val USER_AGENT = "Cadence/2.5 (Android; Podcasting 2.0)"

    val sharedHttpClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            engine {
                config {
                    connectTimeout(10, TimeUnit.SECONDS)
                    readTimeout(15, TimeUnit.SECONDS)
                    followRedirects(true)
                }
            }
        }
    }

    private val json by lazy { Json { ignoreUnknownKeys = true; isLenient = true } }

    private val feedXmlCache = ConcurrentHashMap<String, CachedFeedXml>()
    private val episodeExtrasCache = ConcurrentHashMap<String, EpisodeExtras>()

    // Live in-process ID3 chapters discovered by ExoPlayer in PlaybackService.onTracksChanged
    private val _playerId3Chapters = MutableStateFlow<Map<String, List<PodcastChapter>>>(emptyMap())
    val playerId3Chapters: StateFlow<Map<String, List<PodcastChapter>>> = _playerId3Chapters.asStateFlow()

    private const val FEED_CACHE_TTL_MS = 15 * 60 * 1000L

    fun invalidateEpisodeCache(episodeId: String) {
        episodeExtrasCache.remove(episodeId)
    }

    fun clearCache() {
        episodeExtrasCache.clear()
    }

    fun registerPlayerId3Chapters(episodeId: String, chapters: List<PodcastChapter>) {
        if (episodeId.isBlank() || chapters.isEmpty()) return
        val current = _playerId3Chapters.value
        if (current[episodeId] == chapters) return
        _playerId3Chapters.value = current + (episodeId to chapters)

        // Upgrade cached extras immediately if cached entry had no creator RSS chapters
        episodeExtrasCache[episodeId]?.let { existing ->
            if (existing.chapters.isEmpty() || existing.chaptersSource == "Show notes" || existing.isLocalChapters) {
                episodeExtrasCache[episodeId] = existing.copy(
                    chapters = chapters,
                    chaptersSource = "Embedded audio chapters",
                    isLocalChapters = false
                )
            }
        }
    }

    /**
     * Instant offline extraction from stored episode description/show notes (< 5ms).
     */
    fun extractInstantFromDescription(
        episodeId: String? = null,
        description: String
    ): EpisodeExtras {
        val plain = htmlToPlainLines(description)
        val descChapters = parseDescriptionTimestamps(plain)
        val liveId3 = episodeId?.let { _playerId3Chapters.value[it] }.orEmpty()

        val chapters = if (liveId3.isNotEmpty()) liveId3 else descChapters
        val source = when {
            liveId3.isNotEmpty() -> "Embedded audio chapters"
            descChapters.isNotEmpty() -> "Show notes"
            else -> null
        }

        return EpisodeExtras(
            chapters = chapters,
            chaptersSource = source,
            webTranscriptUrl = extractWebTranscriptUrl(description),
            plainShowNotes = plain
        )
    }

    /**
     * Full 5-Tier Chapters + Real & On-Device Word-Synced Transcripts + Podcasting 2.0 People/Funding loader.
     * Tiers 1-4 (Creator): P2.0 JSON -> Podlove -> Embedded ID3v2 -> Show-note timestamps.
     * Tier 5 (Automatic gap-filler): Logical chapters derived from local on-device transcript.
     * Never poisons cache on network failure.
     */
    suspend fun loadEpisodeExtras(
        episodeId: String,
        originUrl: String,
        audioUrl: String?,
        episodeTitle: String?,
        description: String,
        localAudioFile: File? = null,
        appContext: android.content.Context? = null,
        forceRefresh: Boolean = false
    ): EpisodeExtras = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            episodeExtrasCache[episodeId]?.let { cached ->
                val liveId3 = _playerId3Chapters.value[episodeId].orEmpty()
                if ((cached.chapters.isEmpty() || cached.isLocalChapters) && liveId3.isNotEmpty()) {
                    val upgraded = cached.copy(
                        chapters = liveId3,
                        chaptersSource = "Embedded audio chapters",
                        isLocalChapters = false
                    )
                    episodeExtrasCache[episodeId] = upgraded
                    return@withContext upgraded
                }
                return@withContext cached
            }
        }

        val instant = extractInstantFromDescription(episodeId, description)
        var bestChapters = instant.chapters
        var chaptersSource = instant.chaptersSource
        var isLocalChapters = false
        var transcriptCues: List<TranscriptCue> = emptyList()
        var isTranscriptSynced = false
        var isLocalTranscript = false
        var transcriptSource: String? = null
        var webTranscriptUrl: String? = instant.webTranscriptUrl
        var people: List<PodcastPerson> = emptyList()
        var funding: List<PodcastFunding> = emptyList()
        var richestPlainNotes = instant.plainShowNotes
        var rssFetchedOk = false

        // Step 1: Parse RSS XML (<podcast:chapters>, <psc:chapter>, <podcast:transcript>, <content:encoded>, <podcast:person>, <podcast:funding>)
        if (originUrl.startsWith("http", ignoreCase = true)) {
            val xml = fetchFeedXml(originUrl, forceRefresh)
            if (!xml.isNullOrBlank()) {
                rssFetchedOk = true
                val meta = parseItemExtrasFromRss(
                    xml = xml,
                    audioUrl = audioUrl,
                    episodeTitle = episodeTitle
                )
                people = meta.people
                funding = meta.funding

                // Build richest show notes from <content:encoded> / <description> / <itunes:summary>
                val combinedRichHtml = listOfNotNull(
                    meta.contentEncoded,
                    meta.itemDescription,
                    meta.itunesSummary,
                    description.takeIf { it.isNotBlank() }
                ).maxByOrNull { it.length }.orEmpty()

                val richPlain = htmlToPlainLines(combinedRichHtml)
                if (richPlain.length > richestPlainNotes.length) {
                    richestPlainNotes = richPlain
                }

                if (webTranscriptUrl.isNullOrBlank()) {
                    webTranscriptUrl = extractWebTranscriptUrl(combinedRichHtml)
                }

                // Tier 1: Podcasting 2.0 JSON chapters
                if (!meta.chaptersUrl.isNullOrBlank()) {
                    val fetched = fetchAndParseJsonChapters(meta.chaptersUrl)
                    if (fetched.isNotEmpty()) {
                        bestChapters = fetched
                        chaptersSource = "Podcast chapters"
                    }
                }

                // Tier 2: Inline Podlove Simple Chapters
                if (chaptersSource != "Podcast chapters" && meta.podloveChapters.isNotEmpty()) {
                    bestChapters = meta.podloveChapters
                    chaptersSource = "Podlove chapters"
                }

                // Tier 4 preview: Rich <content:encoded> timestamps (if no Tier 1/2/ID3 yet)
                if (chaptersSource == null || chaptersSource == "Show notes") {
                    val encodedChapters = parseDescriptionTimestamps(richPlain)
                    if (encodedChapters.size > bestChapters.size) {
                        bestChapters = encodedChapters
                        chaptersSource = "Show notes"
                    }
                }

                // Real Podcasting 2.0 Transcripts
                if (!meta.transcriptUrl.isNullOrBlank()) {
                    val parsed = fetchAndParseTranscript(meta.transcriptUrl, meta.transcriptType)
                    if (parsed.cues.isNotEmpty()) {
                        transcriptCues = parsed.cues
                        isTranscriptSynced = parsed.isSynced
                        transcriptSource = parsed.sourceLabel
                    }
                }
            }
        }

        // Tier 3: Embedded MP3 ID3v2 CHAP / CTOC (local file, ExoPlayer live tracks, or smart HTTP Range!)
        if (chaptersSource != "Podcast chapters" && chaptersSource != "Podlove chapters") {
            val id3Chapters = _playerId3Chapters.value[episodeId]?.takeIf { it.isNotEmpty() }
                ?: localAudioFile?.takeIf { it.exists() }?.let { Id3ChapterExtractor.extractFromLocalFile(it) }
                    ?.takeIf { it.isNotEmpty() }
                ?: audioUrl?.takeIf { it.startsWith("http", ignoreCase = true) }
                    ?.let { Id3ChapterExtractor.extractFromRemoteUrl(sharedHttpClient, it) }
                    .orEmpty()

            if (id3Chapters.isNotEmpty()) {
                bestChapters = id3Chapters
                chaptersSource = "Embedded audio chapters"
            }
        }

        // Step 2: Merge locally transcribed word-synced transcript & Tier 5 logical chapters (if generated on-device)
        val localStored = appContext?.let {
            app.podiumpodcasts.podium.api.transcription.LocalTranscriptStore.loadLocalTranscript(it, episodeId)
        }
        if (localStored != null) {
            val localCues = localStored.toTranscriptCues()
            if (localCues.isNotEmpty() && (transcriptCues.isEmpty() || !isTranscriptSynced)) {
                transcriptCues = localCues
                isTranscriptSynced = true
                isLocalTranscript = true
                transcriptSource = "On-device word sync"
            }

            if (bestChapters.isEmpty()) {
                val localChapters = localStored.toPodcastChapters()
                if (localChapters.isNotEmpty()) {
                    bestChapters = localChapters
                    chaptersSource = "Generated from transcript"
                    isLocalChapters = true
                }
            }
        }

        val result = EpisodeExtras(
            chapters = bestChapters,
            transcriptCues = transcriptCues,
            isTranscriptSynced = isTranscriptSynced,
            isLocalTranscript = isLocalTranscript,
            isLocalChapters = isLocalChapters,
            webTranscriptUrl = webTranscriptUrl,
            chaptersSource = chaptersSource,
            transcriptSource = transcriptSource,
            people = people,
            funding = funding,
            plainShowNotes = richestPlainNotes
        )

        // Only cache when RSS succeeded or we actually found rich chapters/transcripts (prevents poisoning on offline/timeout)
        if (rssFetchedOk || bestChapters.isNotEmpty() || transcriptCues.isNotEmpty()) {
            episodeExtrasCache[episodeId] = result
        }
        result
    }

    private suspend fun fetchFeedXml(originUrl: String, forceRefresh: Boolean): String? {
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            feedXmlCache[originUrl]?.let { cached ->
                if (now - cached.fetchedAtMs < FEED_CACHE_TTL_MS) {
                    return cached.xml
                }
            }
        }
        return runCatching {
            val text = sharedHttpClient.get(originUrl) {
                header(HttpHeaders.UserAgent, USER_AGENT)
            }.bodyAsText()
            if (text.isBlank()) return null
            if (feedXmlCache.size > 12) feedXmlCache.clear()
            feedXmlCache[originUrl] = CachedFeedXml(now, text)
            text
        }.getOrNull()
    }

    private fun parseItemExtrasFromRss(
        xml: String,
        audioUrl: String?,
        episodeTitle: String?
    ): RssItemExtrasMeta {
        val normalizedAudio = audioUrl?.substringBefore("?")?.trim()?.lowercase()
        val normalizedTitle = episodeTitle?.trim()?.lowercase()
        val deviceLang = Locale.getDefault().language.lowercase()

        var inItem = false
        val channelPeople = mutableListOf<PodcastPerson>()
        val channelFunding = mutableListOf<PodcastFunding>()

        var itemTitle: String? = null
        var itemEnclosureUrl: String? = null
        var itemChaptersUrl: String? = null
        var itemContentEncoded: String? = null
        var itemDescription: String? = null
        var itemItunesSummary: String? = null
        val itemPodlove = mutableListOf<PodcastChapter>()
        val itemPeople = mutableListOf<PodcastPerson>()
        val itemFunding = mutableListOf<PodcastFunding>()
        var itemTranscriptUrl: String? = null
        var itemTranscriptType: String? = null
        var bestTranscriptScore = -1

        fun transcriptScore(type: String?, url: String?, lang: String?): Int {
            val t = (type ?: "").lowercase()
            val u = (url ?: "").lowercase()
            val formatScore = when {
                t.contains("vtt") || u.endsWith(".vtt") -> 50
                t.contains("srt") || t.contains("subrip") || u.endsWith(".srt") -> 40
                t.contains("json") || u.endsWith(".json") -> 30
                t.contains("html") || u.endsWith(".html") -> 20
                t.contains("plain") || u.endsWith(".txt") -> 10
                else -> 5
            }
            val l = (lang ?: "").lowercase()
            val langBonus = when {
                l.isBlank() -> 3
                l.startsWith(deviceLang) -> 6
                l.startsWith("en") -> 4
                else -> 0
            }
            return formatScore + langBonus
        }

        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(xml))

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val rawName = parser.name.orEmpty().lowercase()
                        val localName = rawName.substringAfter(':')

                        when {
                            rawName == "item" -> {
                                inItem = true
                                itemTitle = null
                                itemEnclosureUrl = null
                                itemChaptersUrl = null
                                itemContentEncoded = null
                                itemDescription = null
                                itemItunesSummary = null
                                itemPodlove.clear()
                                itemPeople.clear()
                                itemFunding.clear()
                                itemTranscriptUrl = null
                                itemTranscriptType = null
                                bestTranscriptScore = -1
                            }

                            rawName == "podcast:person" -> {
                                val role = parser.getAttributeValue(null, "role")
                                    ?.takeIf { it.isNotBlank() }
                                    ?.replaceFirstChar { it.uppercase() } ?: "Host"
                                val img = parser.getAttributeValue(null, "img")?.takeIf { it.isNotBlank() }
                                val href = parser.getAttributeValue(null, "href")?.takeIf { it.isNotBlank() }
                                val name = runCatching { parser.nextText() }.getOrNull()?.trim().orEmpty()
                                if (name.isNotBlank()) {
                                    val person = PodcastPerson(name = name, role = role, imageUrl = img, linkUrl = href)
                                    if (inItem) itemPeople.add(person) else channelPeople.add(person)
                                }
                            }

                            rawName == "podcast:funding" -> {
                                val url = parser.getAttributeValue(null, "url")?.trim().orEmpty()
                                val label = runCatching { parser.nextText() }.getOrNull()?.trim().orEmpty()
                                if (url.startsWith("http")) {
                                    val fund = PodcastFunding(
                                        label = label.ifBlank { "Support this show" },
                                        url = url
                                    )
                                    if (inItem) itemFunding.add(fund) else channelFunding.add(fund)
                                }
                            }

                            inItem && rawName == "title" -> {
                                itemTitle = runCatching { parser.nextText() }.getOrNull()
                            }

                            inItem && rawName == "description" -> {
                                itemDescription = runCatching { parser.nextText() }.getOrNull()
                            }

                            inItem && (rawName == "content:encoded" || localName == "encoded") -> {
                                itemContentEncoded = runCatching { parser.nextText() }.getOrNull()
                            }

                            inItem && rawName == "itunes:summary" -> {
                                itemItunesSummary = runCatching { parser.nextText() }.getOrNull()
                            }

                            inItem && rawName == "enclosure" -> {
                                itemEnclosureUrl = parser.getAttributeValue(null, "url")
                            }

                            inItem && (rawName == "podcast:chapters" || localName == "chapters") -> {
                                val url = parser.getAttributeValue(null, "url")
                                if (!url.isNullOrBlank()) {
                                    itemChaptersUrl = url
                                }
                            }

                            inItem && (rawName == "psc:chapter" || localName == "chapter") -> {
                                val startStr = parser.getAttributeValue(null, "start")
                                val title = parser.getAttributeValue(null, "title")
                                val img = parser.getAttributeValue(null, "image")
                                val href = parser.getAttributeValue(null, "href")
                                val startMs = parseTimestampToMs(startStr)
                                if (startMs != null && !title.isNullOrBlank()) {
                                    itemPodlove.add(
                                        PodcastChapter(
                                            startMs = startMs,
                                            title = title.trim(),
                                            imageUrl = img?.takeIf { it.isNotBlank() },
                                            linkUrl = href?.takeIf { it.isNotBlank() }
                                        )
                                    )
                                }
                            }

                            inItem && (rawName == "podcast:transcript" || localName == "transcript") -> {
                                val url = parser.getAttributeValue(null, "url")
                                val type = parser.getAttributeValue(null, "type")
                                val lang = parser.getAttributeValue(null, "language")
                                if (!url.isNullOrBlank()) {
                                    val score = transcriptScore(type, url, lang)
                                    if (score > bestTranscriptScore) {
                                        bestTranscriptScore = score
                                        itemTranscriptUrl = url
                                        itemTranscriptType = type
                                    }
                                }
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        if (parser.name.equals("item", ignoreCase = true) && inItem) {
                            val encNorm = itemEnclosureUrl?.substringBefore("?")?.trim()?.lowercase()
                            val titleNorm = itemTitle?.trim()?.lowercase()
                            val audioMatches = !normalizedAudio.isNullOrBlank() &&
                                !encNorm.isNullOrBlank() &&
                                (encNorm == normalizedAudio || encNorm.endsWith(normalizedAudio.takeLast(36)))
                            val titleMatches = !normalizedTitle.isNullOrBlank() &&
                                !titleNorm.isNullOrBlank() &&
                                titleNorm == normalizedTitle

                            if (audioMatches || titleMatches) {
                                val mergedPeople = (itemPeople + channelPeople)
                                    .distinctBy { it.name.lowercase() }
                                val mergedFunding = (itemFunding + channelFunding)
                                    .distinctBy { it.url.lowercase() }
                                return RssItemExtrasMeta(
                                    chaptersUrl = itemChaptersUrl,
                                    podloveChapters = itemPodlove.sortedBy { it.startMs },
                                    transcriptUrl = itemTranscriptUrl,
                                    transcriptType = itemTranscriptType,
                                    contentEncoded = itemContentEncoded,
                                    itemDescription = itemDescription,
                                    itunesSummary = itemItunesSummary,
                                    people = mergedPeople,
                                    funding = mergedFunding
                                )
                            }
                            inItem = false
                        }
                    }
                }
                eventType = parser.next()
            }
        }

        return RssItemExtrasMeta(
            people = channelPeople.distinctBy { it.name.lowercase() },
            funding = channelFunding.distinctBy { it.url.lowercase() }
        )
    }

    private suspend fun fetchAndParseJsonChapters(url: String): List<PodcastChapter> {
        return runCatching {
            val raw = sharedHttpClient.get(url) {
                header(HttpHeaders.UserAgent, USER_AGENT)
            }.bodyAsText()
            val root = json.parseToJsonElement(raw).jsonObject
            val arr: JsonArray = root["chapters"]?.jsonArray ?: return@runCatching emptyList()
            arr.mapNotNull { elem ->
                val obj: JsonObject = elem.jsonObject
                val startSec = obj["startTime"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                val title = obj["title"]?.jsonPrimitive?.contentOrNull?.trim()
                    ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val img = obj["img"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                val link = obj["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                PodcastChapter(
                    startMs = (startSec * 1000.0).toLong().coerceAtLeast(0L),
                    title = title,
                    imageUrl = img,
                    linkUrl = link
                )
            }.sortedBy { it.startMs }
        }.getOrDefault(emptyList())
    }

    private data class ParsedTranscriptResult(
        val cues: List<TranscriptCue>,
        val isSynced: Boolean,
        val sourceLabel: String?
    )

    private suspend fun fetchAndParseTranscript(url: String, mimeType: String?): ParsedTranscriptResult {
        return runCatching {
            val raw = sharedHttpClient.get(url) {
                header(HttpHeaders.UserAgent, USER_AGENT)
            }.bodyAsText()
            if (raw.isBlank()) return@runCatching ParsedTranscriptResult(emptyList(), false, null)

            val lowerType = (mimeType ?: "").lowercase()
            val lowerUrl = url.lowercase()

            when {
                lowerType.contains("json") || lowerUrl.endsWith(".json") || raw.trimStart().startsWith("{") -> {
                    val cues = parseJsonTranscript(raw)
                    ParsedTranscriptResult(cues, cues.isNotEmpty(), "Synced JSON transcript")
                }
                lowerType.contains("vtt") || lowerUrl.endsWith(".vtt") || raw.trimStart().startsWith("WEBVTT") -> {
                    val cues = parseVttOrSrt(raw)
                    ParsedTranscriptResult(cues, cues.isNotEmpty(), "Synced WebVTT")
                }
                lowerType.contains("srt") || lowerType.contains("subrip") || lowerUrl.endsWith(".srt") || raw.contains("-->") -> {
                    val cues = parseVttOrSrt(raw)
                    ParsedTranscriptResult(cues, cues.isNotEmpty(), "Synced SRT")
                }
                else -> {
                    parsePlainOrHtmlTranscript(raw)
                }
            }
        }.getOrDefault(ParsedTranscriptResult(emptyList(), false, null))
    }

    private fun parseJsonTranscript(raw: String): List<TranscriptCue> {
        val root = json.parseToJsonElement(raw).jsonObject
        val segments = root["segments"]?.jsonArray ?: return emptyList()
        return segments.mapNotNull { elem ->
            val obj = elem.jsonObject
            val startSec = obj["startTime"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val endSec = obj["endTime"]?.jsonPrimitive?.doubleOrNull ?: (startSec + 4.0)
            val speaker = obj["speaker"]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
            val body = obj["body"]?.jsonPrimitive?.contentOrNull?.trim()
                ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            TranscriptCue(
                startMs = (startSec * 1000.0).toLong().coerceAtLeast(0L),
                endMs = (endSec * 1000.0).toLong().coerceAtLeast(0L),
                speaker = speaker,
                text = body
            )
        }.sortedBy { it.startMs }
    }

    private fun parseVttOrSrt(raw: String): List<TranscriptCue> {
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val blocks = normalized.split(Regex("\n{2,}"))
        val cues = mutableListOf<TranscriptCue>()
        val voiceTagRegex = Regex("^<v\\s+([^>]+)>(.*)$")
        val htmlTagRegex = Regex("<[^>]+>")

        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            if (lines[0].startsWith("WEBVTT", ignoreCase = true) ||
                lines[0].startsWith("NOTE", ignoreCase = true) ||
                lines[0].startsWith("STYLE", ignoreCase = true)
            ) continue

            val timingIndex = lines.indexOfFirst { it.contains("-->") }
            if (timingIndex < 0) continue

            val timingParts = lines[timingIndex].split("-->")
            if (timingParts.size < 2) continue

            val startMs = parseTimestampToMs(timingParts[0].trim()) ?: continue
            val endToken = timingParts[1].trim().substringBefore(" ")
            val endMs = parseTimestampToMs(endToken) ?: (startMs + 4000L)

            val rawBody = lines.drop(timingIndex + 1).joinToString(" ").trim()
            if (rawBody.isBlank()) continue

            var speaker: String? = null
            var cleanText = rawBody
            val voiceMatch = voiceTagRegex.find(rawBody)
            if (voiceMatch != null) {
                speaker = voiceMatch.groupValues[1].trim()
                cleanText = voiceMatch.groupValues[2].trim()
            }
            cleanText = cleanText.replace(htmlTagRegex, "").trim()
            if (cleanText.isBlank()) continue

            cues.add(
                TranscriptCue(
                    startMs = startMs,
                    endMs = endMs.coerceAtLeast(startMs + 500L),
                    speaker = speaker,
                    text = cleanText
                )
            )
        }
        return cues.sortedBy { it.startMs }
    }

    private fun parsePlainOrHtmlTranscript(raw: String): ParsedTranscriptResult {
        val plain = if (raw.contains("<p", ignoreCase = true) || raw.contains("<br", ignoreCase = true)) {
            htmlToPlainLines(raw)
        } else {
            raw.replace("\r\n", "\n").replace("\r", "\n")
        }
        val paragraphs = plain.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (paragraphs.isEmpty()) return ParsedTranscriptResult(emptyList(), false, null)

        var timedCount = 0
        val speakerPrefix = Regex("^([A-Z][\\w\\s.'-]{1,28}):\\s+(.+)$")
        val cues = paragraphs.map { line ->
            val tsMatch = TIMESTAMP_IN_LINE.find(line)
            val parsedMs = tsMatch?.let { parseTimestampToMs(it.groupValues[1]) }
            if (parsedMs != null) timedCount++
            val cleanedLine = if (tsMatch != null) {
                line.removeRange(tsMatch.range).trim().trimStart('-', '–', '—', ':', ')', ']')
                    .trim()
            } else {
                line
            }
            val spMatch = speakerPrefix.find(cleanedLine)
            TranscriptCue(
                startMs = parsedMs ?: -1L,
                endMs = if (parsedMs != null) parsedMs + 5000L else -1L,
                speaker = spMatch?.groupValues?.get(1)?.trim(),
                text = spMatch?.groupValues?.get(2)?.trim() ?: cleanedLine.ifBlank { line }
            )
        }

        val isSynced = timedCount >= (cues.size / 3).coerceAtLeast(2)
        val finalCues = if (isSynced) {
            cues.filter { it.startMs >= 0L }.sortedBy { it.startMs }
        } else {
            cues
        }
        return ParsedTranscriptResult(
            cues = finalCues,
            isSynced = isSynced,
            sourceLabel = if (isSynced) "Timed transcript" else "Full text transcript"
        )
    }

    private val WEB_TRANSCRIPT_LINK = Regex(
        """<a[^>]+href=["'](https?://[^"']+)["'][^>]*>[^<]*transcript[^<]*</a>""",
        RegexOption.IGNORE_CASE
    )
    private val PLAIN_TRANSCRIPT_URL = Regex(
        """(https?://[^\s<>"']*transcript[^\s<>"']*)""",
        RegexOption.IGNORE_CASE
    )

    private fun extractWebTranscriptUrl(htmlOrText: String): String? {
        if (htmlOrText.isBlank()) return null
        WEB_TRANSCRIPT_LINK.find(htmlOrText)?.groupValues?.getOrNull(1)?.let { return it }
        PLAIN_TRANSCRIPT_URL.find(htmlOrText)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    // Hardened chapter regexes: handles bullets, numbered lists, brackets, no-space hyphens, and range timestamps!
    private val LEADING_TIMESTAMP = Regex(
        """^\s*(?:[\*\u2022\-–—]+\s*)?(?:\d{1,2}\.\s*)?[\(\[\{]?\s*(\d{1,2}:\d{2}(?::\d{2})?)\s*[\)\]\}]?(?:\s*[-–—]+\s*\d{1,2}:\d{2}(?::\d{2})?)?\s*[\-–—:\|]*\s+(.+)$"""
    )
    private val COMPACT_LEADING_TIMESTAMP = Regex(
        """^\s*[\(\[]?(\d{1,2}:\d{2}(?::\d{2})?)[\)\]]?[-–—:]([^\d\s].+)$"""
    )
    private val TRAILING_TIMESTAMP = Regex(
        """^(.+?)\s*[\(\[\-–—]+\s*(\d{1,2}:\d{2}(?::\d{2})?)\s*[\)\]]*\s*$"""
    )
    private val TIMESTAMP_IN_LINE = Regex("""(\d{1,2}:\d{2}(?::\d{2})?)""")

    private fun parseDescriptionTimestamps(plainText: String): List<PodcastChapter> {
        val seenTimes = HashSet<Long>()
        val chapters = mutableListOf<PodcastChapter>()

        for (rawLine in plainText.lines()) {
            val line = rawLine.trim()
            if (line.length < 5) continue

            val leading = LEADING_TIMESTAMP.find(line)
            val compact = if (leading == null) COMPACT_LEADING_TIMESTAMP.find(line) else null
            val trailing = if (leading == null && compact == null) TRAILING_TIMESTAMP.find(line) else null

            val timeToken: String
            val rawTitle: String
            when {
                leading != null -> {
                    timeToken = leading.groupValues[1]
                    rawTitle = leading.groupValues[2]
                }
                compact != null -> {
                    timeToken = compact.groupValues[1]
                    rawTitle = compact.groupValues[2]
                }
                trailing != null -> {
                    rawTitle = trailing.groupValues[1]
                    timeToken = trailing.groupValues[2]
                }
                else -> continue
            }

            val startMs = parseTimestampToMs(timeToken) ?: continue
            val cleanTitle = rawTitle
                .trim()
                .trimStart('-', '–', '—', ':', '|', '•', '*')
                .trim()
                .take(120)

            if (cleanTitle.length < 2) continue
            if (seenTimes.add(startMs)) {
                chapters.add(PodcastChapter(startMs = startMs, title = cleanTitle))
            }
        }

        return if (chapters.size >= 2) chapters.sortedBy { it.startMs } else emptyList()
    }

    private fun htmlToPlainLines(input: String): String {
        if (input.isBlank()) return ""
        val withLineBreaks = input
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|li|h[1-6])>"), "\n")
        val decoded = runCatching {
            Html.fromHtml(withLineBreaks, Html.FROM_HTML_MODE_COMPACT).toString()
        }.getOrElse {
            withLineBreaks.replace(Regex("<[^>]+>"), "")
        }
        return decoded
            .replace("\r\n", "\n")
            .replace("\u00A0", " ")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun parseTimestampToMs(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim().replace(',', '.')
        val parts = cleaned.split(':')
        return runCatching {
            when (parts.size) {
                2 -> {
                    val mins = parts[0].toLong()
                    val secs = parts[1].toDouble()
                    ((mins * 60.0 + secs) * 1000.0).toLong()
                }
                3 -> {
                    val hours = parts[0].toLong()
                    val mins = parts[1].toLong()
                    val secs = parts[2].toDouble()
                    ((hours * 3600.0 + mins * 60.0 + secs) * 1000.0).toLong()
                }
                else -> null
            }
        }.getOrNull()?.takeIf { it >= 0L }
    }
}
