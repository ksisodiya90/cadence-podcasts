package app.podiumpodcasts.podium.stabilization

import app.podiumpodcasts.podium.api.download.DownloadStatusException
import app.podiumpodcasts.podium.api.download.shouldRetryDownload
import org.junit.Assert.*
import org.junit.Test
import java.io.EOFException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class DownloadRetryTest {
    @Test fun transientFailuresHaveThreeRetries() {
        for (error in listOf(SocketTimeoutException(), UnknownHostException(), EOFException(),
            DownloadStatusException(429), DownloadStatusException(503))) {
            for (attempt in 0..2) assertTrue(error.shouldRetryDownload(attempt))
            assertFalse(error.shouldRetryDownload(3))
        }
    }

    @Test fun permanentFailuresDoNotRetry() {
        for (status in listOf(401, 403, 404, 410, 501)) {
            assertFalse(DownloadStatusException(status).shouldRetryDownload(0))
        }
        assertFalse(IOException("disk full").shouldRetryDownload(0))
        assertFalse(java.util.concurrent.CancellationException().shouldRetryDownload(0))
    }
}
