package app.podiumpodcasts.podium.background

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import app.podiumpodcasts.podium.api.db.AppDatabase
import app.podiumpodcasts.podium.api.db.model.ProblemKind
import app.podiumpodcasts.podium.api.db.model.ProblemModel
import app.podiumpodcasts.podium.api.sync.model.result.SyncResult
import kotlinx.coroutines.CancellationException

/*
Keeps the list behind the Problems page. Nothing here throws, so it can't break the work it observes.
 */

suspend fun AppDatabase.reportProblem(
    kind: ProblemKind,
    subject: String,
    title: String,
    error: Exception
) = quietly {
    problems().report(
        ProblemModel(kind = kind, subject = subject, title = title, message = problemMessage(error))
    )
}

suspend fun AppDatabase.problemSolved(kind: ProblemKind, subject: String) = quietly {
    problems().solved(kind, subject)
}

private suspend fun quietly(block: suspend () -> Unit) {
    try {
        block()
    } catch(cancelled: CancellationException) {
        throw cancelled
    } catch(e: Exception) {
        Log.w("ProblemRecorder", "Could not update the problem list", e)
    }
}

/** The error and its causes; the Problems page picks its explanation from this text. */
internal fun problemMessage(error: Exception): String =
    generateSequence<Throwable>(error) { it.cause }.take(3).joinToString("\n") {
        if(it is SyncResult.Failure) "HTTP ${it.response.status.value}" else it.toString()
    }

/** Whether Android has confirmed that the active network reaches the internet. */
fun Context.isOnline(): Boolean = try {
    val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    manager.getNetworkCapabilities(manager.activeNetwork)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
} catch(e: Exception) {
    Log.w("ProblemRecorder", "Could not read the network state", e)
    true
}
