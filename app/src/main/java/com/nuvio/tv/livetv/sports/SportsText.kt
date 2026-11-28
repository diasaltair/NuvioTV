package com.nuvio.tv.livetv.sports

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import com.nuvio.tv.LocaleCache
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

    fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String =
        local()?.resources?.getQuantityString(id, count, *(if (args.isEmpty()) arrayOf<Any>(count) else args)) ?: ""
}
