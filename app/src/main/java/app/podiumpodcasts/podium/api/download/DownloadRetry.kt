package app.podiumpodcasts.podium.api.download

import java.io.EOFException
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

internal class DownloadStatusException(val status: Int) : IOException("Download failed (HTTP $status)")

internal fun Exception.shouldRetryDownload(attempt: Int): Boolean {
    if (attempt !in 0..2) return false
    return when (this) {
        is DownloadStatusException -> status in setOf(408, 429, 500, 502, 503, 504)
        is EOFException, is SocketException, is SocketTimeoutException, is UnknownHostException -> true
        else -> false
    }
}
