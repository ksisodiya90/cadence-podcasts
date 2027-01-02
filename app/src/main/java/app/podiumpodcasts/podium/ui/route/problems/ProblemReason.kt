package app.podiumpodcasts.podium.ui.route.problems

import androidx.annotation.StringRes
import app.podiumpodcasts.podium.R
import app.podiumpodcasts.podium.api.db.model.ProblemKind

// The feed and download clients write the status in different ways, see problemMessage().
private val httpStatus = Regex("""(?:HTTP|STATUS CODE) (\d{3})""")

/** A plain explanation for the technical [message] of a problem. */
@StringRes
internal fun problemReason(kind: ProblemKind, message: String): Int {
    val status = httpStatus.find(message)?.groupValues?.get(1)?.toInt() ?: 0
    fun mentions(vararg words: String) = words.any { message.contains(it, ignoreCase = true) }

    return when {
        status == 401 || status == 403 -> when(kind) {
            ProblemKind.SYNC -> R.string.problems_reason_sign_in
            else -> R.string.problems_reason_refused
        }

        status == 404 || status == 410 -> when(kind) {
            ProblemKind.FEED -> R.string.problems_reason_not_found_feed
            ProblemKind.DOWNLOAD -> R.string.problems_reason_not_found_download
            ProblemKind.SYNC -> R.string.problems_reason_not_found_sync
        }

        status == 408 || mentions("timeout", "timed out") -> R.string.problems_reason_timeout
        status == 429 || status >= 500 -> R.string.problems_reason_server
        mentions("ENOSPC", "No space left") -> R.string.problems_reason_space
        mentions("not audio") -> R.string.problems_reason_not_audio
        kind == ProblemKind.FEED && mentions("XmlPull", "parsing") -> R.string.problems_reason_not_a_feed
        mentions("UnknownHost", "ConnectException", "NoRouteToHost", "SocketException", "SSL", "EOFException") ->
            R.string.problems_reason_unreachable

        else -> R.string.problems_reason_unknown
    }
}
