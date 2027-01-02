package app.podiumpodcasts.podium.stabilization

import app.podiumpodcasts.podium.api.download.HttpDownloadClient
import app.podiumpodcasts.podium.api.download.HttpDownloadClientResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DownloadStabilizationTest {
    @get:Rule val folder = TemporaryFolder()

    private fun client(body: ByteArray, status: HttpStatusCode = HttpStatusCode.OK, length: Long = body.size.toLong(), type: String = "audio/mpeg") =
        HttpDownloadClient(HttpClient(MockEngine { respond(
            content = ByteReadChannel(body), status = status,
            headers = headersOf(HttpHeaders.ContentLength to listOf(length.toString()), HttpHeaders.ContentType to listOf(type))
        ) }))

    private fun output() = File(folder.root, "episode.mp3")
    private fun assertNoParts() = assertFalse(folder.root.listFiles().orEmpty().any { it.name.endsWith(".part") })

    @Test fun completeResponseBecomesFinalFile() = runBlocking {
        val body = byteArrayOf(1, 2, 3, 4)
        val file = output()
        assertTrue(client(body).download("https://example.com/episode", file) { _, _ -> } is HttpDownloadClientResult.Success)
        assertArrayEquals(body, file.readBytes())
        assertNoParts()
    }

    @Test fun httpErrorNeverReplacesExistingFile() = runBlocking {
        val file = output().apply { writeText("previous audio") }
        val result = client("not found".toByteArray(), HttpStatusCode.NotFound).download("https://example.com/episode", file) { _, _ -> }
        assertTrue(result is HttpDownloadClientResult.Failure)
        assertEquals("previous audio", file.readText())
        assertNoParts()
    }

    @Test fun truncatedResponseIsRejected() = runBlocking {
        val file = output()
        val result = client(byteArrayOf(1, 2), length = 500).download("https://example.com/episode", file) { _, _ -> }
        assertTrue(result is HttpDownloadClientResult.Failure)
        assertFalse(file.exists())
        assertNoParts()
    }

    @Test fun emptyResponseIsRejected() = runBlocking {
        val file = output()
        assertTrue(client(ByteArray(0)).download("https://example.com/episode", file) { _, _ -> } is HttpDownloadClientResult.Failure)
        assertFalse(file.exists())
        assertNoParts()
    }

    @Test fun htmlResponseIsRejectedEvenWithSuccessStatus() = runBlocking {
        val file = output()
        assertTrue(client("<html>error</html>".toByteArray(), type = "text/html").download("https://example.com/episode", file) { _, _ -> } is HttpDownloadClientResult.Failure)
        assertFalse(file.exists())
        assertNoParts()
    }

    @Test fun cancellationPropagatesAndKeepsPreviousFile() = runBlocking {
        val file = output().apply { writeText("previous audio") }
        try {
            client(byteArrayOf(1, 2, 3)).download("https://example.com/episode", file) { _, _ -> throw CancellationException("test") }
            fail("Cancellation must propagate")
        } catch (_: CancellationException) {
            assertEquals("previous audio", file.readText())
            assertNoParts()
        }
    }
}
