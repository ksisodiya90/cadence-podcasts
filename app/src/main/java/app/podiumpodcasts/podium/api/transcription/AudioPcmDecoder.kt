package app.podiumpodcasts.podium.api.transcription

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.nio.ByteOrder

/**
 * Pure Android [MediaExtractor] + [MediaCodec] streaming audio decoder that converts any downloaded
 * podcast file (MP3, M4A/AAC, OGG, Opus, WAV) into exact 16,000 Hz mono 16-bit PCM chunks.
 *
 * Key guarantees:
 * - Reads actual output sample rate & channel count from [MediaCodec.INFO_OUTPUT_FORMAT_CHANGED]
 *   so HE-AAC/SBR containers never suffer 2x timestamp drift.
 * - Uses drift-free fractional-phase linear resampling with 1-sample carry-over across buffers.
 * - Constant < 5 MB memory footprint even on 3-hour episodes.
 */
object AudioPcmDecoder {

    const val TARGET_SAMPLE_RATE = 16_000
    private const val CHUNK_SAMPLES = 4_096
    private const val CODEC_TIMEOUT_US = 10_000L

    suspend fun decodeTo16kMonoPcm(
        audioFile: File,
        fallbackDurationMs: Long = 0L,
        onPcmChunk: (samples: ShortArray, count: Int, progress: Float) -> Unit
    ) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(audioFile.absolutePath)
            var audioTrackIndex = -1
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    trackFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || trackFormat == null) {
                throw IllegalStateException("No audio track found in downloaded file")
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Missing audio MIME type")

            val durationUs = when {
                trackFormat.containsKey(MediaFormat.KEY_DURATION) ->
                    trackFormat.getLong(MediaFormat.KEY_DURATION)
                fallbackDurationMs > 0L -> fallbackDurationMs * 1_000L
                else -> 0L
            }

            var srcSampleRate = if (trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
            } else {
                44_100
            }
            var srcChannelCount = if (trackFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
            } else {
                1
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(trackFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false

            val outChunk = ShortArray(CHUNK_SAMPLES)
            var outCount = 0

            // Persistent fractional-phase resampler state across decoded buffers
            var hasPrevSample = false
            var prevSample = 0f
            var srcCursor = 0.0
            var totalOutputSamples = 0L

            while (!outputDone) {
                currentCoroutineContext().ensureActive()

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inIdx, 0, 0, 0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                            codec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 8)
                        }
                    }

                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val totalShorts = shortBuf.remaining()
                            val frames = totalShorts / srcChannelCount

                            if (frames > 0) {
                                // Downmix multi-channel PCM to mono using Int sum to avoid Short overflow
                                val mono = FloatArray(frames)
                                if (srcChannelCount == 1) {
                                    for (f in 0 until frames) {
                                        mono[f] = shortBuf.get().toFloat()
                                    }
                                } else {
                                    for (f in 0 until frames) {
                                        var sum = 0
                                        for (c in 0 until srcChannelCount) {
                                            sum += shortBuf.get().toInt()
                                        }
                                        mono[f] = (sum / srcChannelCount).toFloat()
                                    }
                                }

                                val step = srcSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()
                                if (srcSampleRate == TARGET_SAMPLE_RATE) {
                                    for (f in 0 until frames) {
                                        outChunk[outCount++] = mono[f].toInt()
                                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                            .toShort()
                                        totalOutputSamples++
                                        if (outCount == CHUNK_SAMPLES) {
                                            val prog = computeProgress(bufferInfo.presentationTimeUs, durationUs, totalOutputSamples)
                                            onPcmChunk(outChunk, outCount, prog)
                                            outCount = 0
                                        }
                                    }
                                } else {
                                    // Fractional-phase linear interpolation with 1-sample carry-over
                                    while (srcCursor < frames - 1.0) {
                                        val sampleValue = if (srcCursor < 0.0 && hasPrevSample) {
                                            val frac = (srcCursor + 1.0).toFloat()
                                            prevSample + (mono[0] - prevSample) * frac
                                        } else {
                                            val idx = srcCursor.toInt().coerceIn(0, frames - 2)
                                            val frac = (srcCursor - idx).toFloat()
                                            mono[idx] + (mono[idx + 1] - mono[idx]) * frac
                                        }
                                        outChunk[outCount++] = sampleValue.toInt()
                                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                            .toShort()
                                        totalOutputSamples++
                                        if (outCount == CHUNK_SAMPLES) {
                                            val prog = computeProgress(bufferInfo.presentationTimeUs, durationUs, totalOutputSamples)
                                            onPcmChunk(outChunk, outCount, prog)
                                            outCount = 0
                                        }
                                        srcCursor += step
                                    }
                                    prevSample = mono[frames - 1]
                                    hasPrevSample = true
                                    srcCursor -= frames.toDouble()
                                }
                            }
                        }

                        val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        codec.releaseOutputBuffer(outIdx, false)
                        if (isEos) {
                            outputDone = true
                        }
                    }
                }
            }

            if (outCount > 0) {
                onPcmChunk(outChunk, outCount, 1f)
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun computeProgress(ptsUs: Long, durationUs: Long, totalOutputSamples: Long): Float {
        if (durationUs <= 0L) return 0f
        val effectiveUs = if (ptsUs > 0L) ptsUs else (totalOutputSamples * 1_000_000L / TARGET_SAMPLE_RATE)
        return (effectiveUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 0.995f)
    }
}
