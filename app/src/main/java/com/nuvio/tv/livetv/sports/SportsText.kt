package com.nuvio.tv.livetv.sports

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.nuvio.tv.LocaleCache
import com.nuvio.tv.R
import com.nuvio.tv.core.util.withAppLocale

/**
 * Sports texts outside a composable (notices, view model and repository lines), in the app's own
 * language: English, or Brazilian Portuguese when the app is set to it (other languages show
 * English; see res/values*-/strings_sports.xml). Inside a composable, stringResource works too.
 */
internal object SportsText {
    @Volatile private var app: Context? = null
    @Volatile private var cached: Pair<String, Context>? = null

    fun init(context: Context) { app = context.applicationContext }

    private fun local(): Context? {
        val base = app ?: return null
        val tag = LocaleCache.localeTag
        cached?.let { (t, c) -> if (t == tag) return c }
        return base.withAppLocale().also { cached = tag to it }
    }

    fun get(@StringRes id: Int, vararg args: Any): String =
        local()?.let { c -> if (args.isEmpty()) c.getString(id) else c.getString(id, *args) } ?: ""

    /**
     * A channel or video line's "how" ("Replay · HighFly", "Guide: …") in the app's language. These
     * stay English where they're made: they're saved, and compared by their first words.
     */
    fun how(text: String): String {
        if (text.isEmpty()) return text
        for ((english, id) in HOW_PREFIXES) {
            if (text.startsWith(english)) return get(id) + text.substring(english.length)
        }
        return text
    }

    private val HOW_PREFIXES = listOf(
        "Condensed game" to R.string.sports_vk_condensed_game, "Full game" to R.string.sports_vk_full_game,
        "Condensed" to R.string.sports_vk_condensed, "Replay" to R.string.sports_vk_replay, "Recap" to R.string.sports_vk_recap,
        "Highlights" to R.string.sports_vk_highlights, "Play" to R.string.sports_vk_play, "From " to R.string.sports_vk_from,
        "Guide: " to R.string.sports_vk_guide, "Your pick" to R.string.sports_vk_your_pick, "League network" to R.string.sports_vk_league_network
    )

    fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String =
        local()?.resources?.getQuantityString(id, count, *(if (args.isEmpty()) arrayOf<Any>(count) else args)) ?: ""
}
