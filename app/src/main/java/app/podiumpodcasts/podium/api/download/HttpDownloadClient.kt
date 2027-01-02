package app.podiumpodcasts.podium.api.download

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

sealed interface HttpDownloadClientResult {
    class Success : HttpDownloadClientResult
    data class Failure(val e: Exception) : HttpDownloadClientResult
}

class HttpDownloadClient(
    val client: HttpClient = HttpClient { }
) {
    /** Only a complete, successful response becomes visible at the playback path. */
    suspend fun download(
        url: String,
        output: File,
        onProgress: (progress: Long, total: Long) -> Unit
    ): HttpDownloadClientResult {
        var temporaryFile: File? = null
        try {
            val parent = output.absoluteFile.parentFile ?: throw IOException("Missing download directory")
            if (!parent.isDirectory && !parent.mkdirs()) throw IOException("Cannot create download directory")
            // Hidden prefix: orphan-download cleanup must not touch in-flight temporary files.
            val staging = File.createTempFile(".download-", ".part", parent)
            temporaryFile = staging

            client.prepareGet(url) {
                header(HttpHeaders.AcceptEncoding, "identity")
            }.execute { response ->
                if (response.status != HttpStatusCode.OK) {
                    throw IOException("Download failed (HTTP ${response.status.value})")
                }
                val type = response.headers[HttpHeaders.ContentType].orEmpty().substringBefore(';').trim().lowercase()
                if (type == "text/html" || type == "application/json") {
                    throw IOException("Download response is not audio")
                }
                val length = response.contentLength()
                val contentEncoding = response.headers[HttpHeaders.ContentEncoding]
                val expectedSize = length?.takeIf { contentEncoding == null || contentEncoding.equals("identity", true) }
                val channel = response.bodyAsChannel()
                val buffer = ByteArray(32 * 1024)
                var received = 0L
                staging.outputStream().buffered().use { stream ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = channel.readAvailable(buffer, 0, buffer.size)
                        if (read == -1) break
                        if (read == 0) {
                            yield()
                            continue
                        }
                        stream.write(buffer, 0, read)
                        received += read
                        if (expectedSize != null && received > expectedSize) {
                            throw IOException("Download exceeded expected length")
                        }
                        onProgress(received, expectedSize ?: -1L)
                    }
                }
                if (received == 0L || (expectedSize != null && received != expectedSize)) {
                    throw IOException("Empty or incomplete audio download")
                }
            }
            currentCoroutineContext().ensureActive()
            Files.move(staging.toPath(), output.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            return HttpDownloadClientResult.Success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return HttpDownloadClientResult.Failure(e)
        } finally {
            temporaryFile?.delete()
            client.close()
        }
    }
}
