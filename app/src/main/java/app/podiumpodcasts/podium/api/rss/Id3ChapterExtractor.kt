package app.podiumpodcasts.podium.api.rss

import androidx.annotation.OptIn
import androidx.media3.common.Metadata
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.ChapterFrame
import androidx.media3.extractor.metadata.id3.ChapterTocFrame
import androidx.media3.extractor.metadata.id3.Id3Decoder
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.id3.UrlLinkFrame
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import java.io.File
import java.io.RandomAccessFile

/**
 * Extracts embedded MP3 ID3v2 CHAP / CTOC chapters using Media3's bundled Id3Decoder:
 * 1. Live in-player path: from ExoPlayer's active [Tracks] metadata (zero extra bandwidth).
 * 2. Local file path: reads directly from downloaded MP3 header.
 * 3. Streaming path: lightweight HTTP Range request (`bytes=0-131071`) that skips multi-MB APIC frames.
 */
object Id3ChapterExtractor {

    private const val INITIAL_RANGE_BYTES = 131_072 // 128 KB — covers ATP, Upgrade, Relay FM, etc.
    private const val MAX_SCAN_BYTES = 2_097_152L   // Safety cap 2 MB when hopping past APIC frames

    @OptIn(UnstableApi::class)
    fun extractFromTracks(tracks: Tracks): List<PodcastChapter> {
        for (group in tracks.groups) {
            for (trackIndex in 0 until group.length) {
                val metadata = group.getTrackFormat(trackIndex).metadata ?: continue
                val chapters = parseMedia3Metadata(metadata)
                if (chapters.isNotEmpty()) return chapters
            }
        }
        return emptyList()
    }

    @OptIn(UnstableApi::class)
    fun extractFromLocalFile(file: File): List<PodcastChapter> {
        if (!file.exists() || !file.canRead() || file.length() < 32) return emptyList()
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val header = ByteArray(10)
                if (raf.read(header) != 10 || !isId3v2Header(header)) return emptyList()
                val majorVersion = header[3].toInt() and 0xFF
                val tagSize = decodeSynchsafe(header, 6)
                val totalTagEnd = 10L + tagSize.toLong()
                val fileLen = raf.length()

                // Fast path: read up to INITIAL_RANGE_BYTES first and decode any complete frames cleanly
                val firstReadLen = totalTagEnd.coerceAtMost(INITIAL_RANGE_BYTES.toLong()).coerceAtMost(fileLen).toInt()
                if (firstReadLen <= 16) return emptyList()
                val firstChunk = ByteArray(firstReadLen)
                raf.seek(0)
                val actualRead = raf.read(firstChunk)
                if (actualRead <= 16) return emptyList()

                val scan = scanCompleteFrames(firstChunk, actualRead, majorVersion, totalTagEnd)
                if (scan.lastCompleteFrameEnd > 10) {
                    val immediate = decodeClampedChunk(firstChunk, scan.lastCompleteFrameEnd, majorVersion)
                    if (immediate.isNotEmpty()) return immediate
                }

                // If a giant APIC frame preceded CHAP, seek directly past APIC in the local file!
                val suffixStart = scan.afterOversizedApicOffset ?: return emptyList()
                if (suffixStart >= fileLen || suffixStart >= totalTagEnd) return emptyList()
                val suffixLen = (totalTagEnd - suffixStart)
                    .coerceAtMost(MAX_SCAN_BYTES)
                    .coerceAtMost(fileLen - suffixStart)
                    .toInt()
                if (suffixLen < 16) return emptyList()

                val suffixBytes = ByteArray(suffixLen)
                raf.seek(suffixStart)
                val suffixRead = raf.read(suffixBytes)
                if (suffixRead < 16) return emptyList()
                decodeRawFramesSuffix(suffixBytes, suffixRead, majorVersion)
            }
        }.getOrDefault(emptyList())
    }

    @OptIn(UnstableApi::class)
    suspend fun extractFromRemoteUrl(
        client: HttpClient,
        audioUrl: String
    ): List<PodcastChapter> {
        if (!audioUrl.startsWith("http", ignoreCase = true)) return emptyList()
        return runCatching {
            val firstResp = client.get(audioUrl) {
                header(HttpHeaders.Range, "bytes=0-${INITIAL_RANGE_BYTES - 1}")
            }
            if (firstResp.status != HttpStatusCode.PartialContent && firstResp.status != HttpStatusCode.OK) {
                return emptyList()
            }
            val firstChunk = firstResp.bodyAsBytes()
            if (firstChunk.size < 16 || !isId3v2Header(firstChunk)) return emptyList()

            val majorVersion = firstChunk[3].toInt() and 0xFF
            val tagSize = decodeSynchsafe(firstChunk, 6)
            val totalTagEnd = 10L + tagSize.toLong()

            // Walk complete frame boundaries first so Media3 Id3Decoder never hits Assertions.checkArgument
            // on truncated multi-hundred-KB tags (e.g. Upgrade / Relay FM with 500 KB APIC after CHAP)!
            val scan = scanCompleteFrames(firstChunk, firstChunk.size, majorVersion, totalTagEnd)
            if (scan.lastCompleteFrameEnd > 10) {
                val immediate = decodeClampedChunk(firstChunk, scan.lastCompleteFrameEnd, majorVersion)
                if (immediate.isNotEmpty()) return immediate
            }

            if (totalTagEnd <= firstChunk.size || majorVersion < 3 || majorVersion > 4) {
                return emptyList()
            }

            // Giant APIC preceded CHAP: fetch only the post-APIC suffix via a second Range request
            val suffixStart = scan.afterOversizedApicOffset ?: return emptyList()
            val suffixEnd = (totalTagEnd - 1).coerceAtMost(suffixStart + INITIAL_RANGE_BYTES - 1)
            if (suffixEnd <= suffixStart) return emptyList()

            val secondResp = client.get(audioUrl) {
                header(HttpHeaders.Range, "bytes=$suffixStart-$suffixEnd")
            }
            if (secondResp.status != HttpStatusCode.PartialContent && secondResp.status != HttpStatusCode.OK) {
                return emptyList()
            }
            val suffixBytes = secondResp.bodyAsBytes()
            if (suffixBytes.size < 16) return emptyList()
            decodeRawFramesSuffix(suffixBytes, suffixBytes.size, majorVersion)
        }.getOrDefault(emptyList())
    }

    private data class FrameScanResult(
        val lastCompleteFrameEnd: Int,
        val afterOversizedApicOffset: Long?
    )

    private fun scanCompleteFrames(
        chunk: ByteArray,
        validLength: Int,
        majorVersion: Int,
        totalTagEnd: Long
    ): FrameScanResult {
        if (majorVersion < 3 || majorVersion > 4) {
            return FrameScanResult(
                lastCompleteFrameEnd = if (totalTagEnd <= validLength) totalTagEnd.toInt() else 10,
                afterOversizedApicOffset = null
            )
        }
        var offset = 10
        val flags = chunk[5].toInt() and 0xFF
        if ((flags and 0x40) != 0 && offset + 4 <= validLength) {
            val extSize = if (majorVersion == 4) {
                decodeSynchsafe(chunk, offset)
            } else {
                decodeBigEndianInt(chunk, offset)
            }
            offset += extSize.coerceAtLeast(4)
        }

        var lastCompleteEnd = offset.coerceAtMost(validLength)
        var afterApic: Long? = null
        val maxFrameEnd = totalTagEnd.coerceAtMost(validLength.toLong()).toInt()

        while (offset + 10 <= maxFrameEnd) {
            val b0 = chunk[offset].toInt() and 0xFF
            if (b0 == 0) break // padding
            val frameId = String(chunk, offset, 4, Charsets.ISO_8859_1)
            val frameSize = if (majorVersion == 4) {
                decodeSynchsafe(chunk, offset + 4)
            } else {
                decodeBigEndianInt(chunk, offset + 4)
            }
            if (frameSize <= 0) break
            val frameEnd = offset.toLong() + 10L + frameSize.toLong()
            if (frameEnd > validLength) {
                if (frameId == "APIC" && frameEnd < totalTagEnd && (totalTagEnd - frameEnd) <= MAX_SCAN_BYTES) {
                    afterApic = frameEnd
                }
                break
            }
            offset = frameEnd.toInt()
            lastCompleteEnd = offset
        }
        return FrameScanResult(lastCompleteEnd, afterApic)
    }

    @OptIn(UnstableApi::class)
    private fun decodeClampedChunk(
        chunk: ByteArray,
        completeLength: Int,
        majorVersion: Int
    ): List<PodcastChapter> {
        if (completeLength <= 10 || completeLength > chunk.size) return emptyList()
        val patched = chunk.copyOf(completeLength)
        // Rewrite ID3v2 synchsafe tag size to match exact completeLength so Media3 Id3Decoder never throws
        encodeSynchsafe(completeLength - 10, patched, 6)
        if (majorVersion in 3..4) {
            // Preserve extended header bit (0x40) if present, clear footer bit (0x10)
            patched[5] = (patched[5].toInt() and 0xEF).toByte()
        }
        return decodeChaptersFromId3Bytes(patched, patched.size)
    }

    @OptIn(UnstableApi::class)
    private fun decodeRawFramesSuffix(
        suffixBytes: ByteArray,
        validLength: Int,
        majorVersion: Int
    ): List<PodcastChapter> {
        // Walk complete frames inside the suffix so a trailing truncated frame cannot throw
        var offset = 0
        var lastComplete = 0
        while (offset + 10 <= validLength) {
            val b0 = suffixBytes[offset].toInt() and 0xFF
            if (b0 == 0) break
            val frameSize = if (majorVersion == 4) {
                decodeSynchsafe(suffixBytes, offset + 4)
            } else {
                decodeBigEndianInt(suffixBytes, offset + 4)
            }
            if (frameSize <= 0) break
            val frameEnd = offset.toLong() + 10L + frameSize.toLong()
            if (frameEnd > validLength) break
            offset = frameEnd.toInt()
            lastComplete = offset
        }
        if (lastComplete < 10) return emptyList()

        val synthetic = ByteArray(10 + lastComplete)
        synthetic[0] = 'I'.code.toByte()
        synthetic[1] = 'D'.code.toByte()
        synthetic[2] = '3'.code.toByte()
        synthetic[3] = majorVersion.toByte()
        synthetic[4] = 0
        synthetic[5] = 0
        encodeSynchsafe(lastComplete, synthetic, 6)
        System.arraycopy(suffixBytes, 0, synthetic, 10, lastComplete)
        return decodeChaptersFromId3Bytes(synthetic, synthetic.size)
    }

    @OptIn(UnstableApi::class)
    private fun decodeChaptersFromId3Bytes(bytes: ByteArray, length: Int): List<PodcastChapter> {
        return runCatching {
            val decoder = Id3Decoder { _, id0, id1, id2, id3 ->
                // Only decode CHAP and CTOC frames (skips heavy APIC bitmaps completely!)
                (id0 == 'C'.code && id1 == 'H'.code && id2 == 'A'.code && id3 == 'P'.code) ||
                    (id0 == 'C'.code && id1 == 'T'.code && id2 == 'O'.code && id3 == 'C'.code)
            }
            val metadata = decoder.decode(bytes, length) ?: return@runCatching emptyList()
            parseMedia3Metadata(metadata)
        }.getOrDefault(emptyList())
    }

    @OptIn(UnstableApi::class)
    private fun parseMedia3Metadata(metadata: Metadata): List<PodcastChapter> {
        val chapById = LinkedHashMap<String, PodcastChapter>()
        var tocOrder: List<String>? = null

        for (i in 0 until metadata.length()) {
            when (val entry = metadata.get(i)) {
                is ChapterTocFrame -> {
                    if (entry.isRoot && entry.isOrdered && entry.children.isNotEmpty()) {
                        tocOrder = entry.children.toList()
                    }
                }

                is ChapterFrame -> {
                    var title: String? = null
                    var link: String? = null
                    for (subIdx in 0 until entry.subFrameCount) {
                        when (val sub = entry.getSubFrame(subIdx)) {
                            is TextInformationFrame -> {
                                if (sub.id == "TIT2" && title.isNullOrBlank()) {
                                    title = sub.values.firstOrNull()?.trim()
                                }
                            }
                            is UrlLinkFrame -> {
                                if (link.isNullOrBlank()) {
                                    link = sub.url.takeIf { it.isNotBlank() }
                                }
                            }
                        }
                    }
                    val resolvedTitle = title?.takeIf { it.isNotBlank() } ?: "Chapter ${chapById.size + 1}"
                    val startMs = entry.startTimeMs.toLong().coerceAtLeast(0L)
                    chapById[entry.chapterId] = PodcastChapter(
                        startMs = startMs,
                        title = resolvedTitle,
                        linkUrl = link
                    )
                }
            }
        }

        if (chapById.isEmpty()) return emptyList()

        val ordered = if (!tocOrder.isNullOrEmpty()) {
            tocOrder.mapNotNull { chapById[it] }
        } else {
            chapById.values.toList()
        }
        return ordered.distinctBy { it.startMs }.sortedBy { it.startMs }
    }

    private fun isId3v2Header(bytes: ByteArray): Boolean =
        bytes.size >= 10 &&
            bytes[0] == 'I'.code.toByte() &&
            bytes[1] == 'D'.code.toByte() &&
            bytes[2] == '3'.code.toByte()

    private fun decodeSynchsafe(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)
    }

    private fun encodeSynchsafe(value: Int, out: ByteArray, offset: Int) {
        out[offset] = ((value ushr 21) and 0x7F).toByte()
        out[offset + 1] = ((value ushr 14) and 0x7F).toByte()
        out[offset + 2] = ((value ushr 7) and 0x7F).toByte()
        out[offset + 3] = (value and 0x7F).toByte()
    }

    private fun decodeBigEndianInt(bytes: ByteArray, offset: Int): Int {
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
    }
}
