package app.podiumpodcasts.podium.ui.route.discover

import android.content.Context

private const val KEY_RECENT = "recent_queries_v1"

private fun prefs(context: Context) =
    context.getSharedPreferences("cadence_search_history", Context.MODE_PRIVATE)

/** Newest first. Never keeps anything that looks like a link: feed links can contain private access tokens. */
internal fun cleanSearchHistory(terms: List<String>): List<String> = terms
    .map { it.trim() }
    .filter { it.isNotEmpty() && '/' !in it && '?' !in it }
    .distinctBy { it.lowercase() }
    .take(5)

internal fun loadSearchHistory(context: Context): List<String> =
    cleanSearchHistory(prefs(context).getString(KEY_RECENT, "").orEmpty().split("\n"))

internal fun saveSearchHistory(context: Context, terms: List<String>) =
    prefs(context).edit().putString(KEY_RECENT, terms.joinToString("\n")).apply()
