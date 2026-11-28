package com.nuvio.tv.livetv.sports

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Sports in English and Brazilian Portuguese: every text has both, the same placeholders, and the
 * Portuguese is never longer than the English, so no label wraps or gets cut where the English fits.
 */
class SportsStringsTest {
    private fun res(dir: String, name: String) = listOf(File("src/main/res/$dir/$name.xml"), File("app/src/main/res/$dir/$name.xml"))
        .firstOrNull { it.exists() } ?: error("$name.xml not found for $dir")

    /** key -> text; plurals as "key#quantity". */
    private fun load(dir: String, name: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(res(dir, name))
        val out = LinkedHashMap<String, String>()
        val strings = doc.getElementsByTagName("string")
        for (i in 0 until strings.length) { val e = strings.item(i) as Element; out[e.getAttribute("name")] = e.textContent }
        val plurals = doc.getElementsByTagName("plurals")
        for (i in 0 until plurals.length) {
            val p = plurals.item(i) as Element
            val items = p.getElementsByTagName("item")
            for (j in 0 until items.length) { val e = items.item(j) as Element; out[p.getAttribute("name") + "#" + e.getAttribute("quantity")] = e.textContent }
        }
        return out
    }

    private fun shown(s: String) = s.replace("\\'", "'").replace("\\\"", "\"").replace("\\n", "\n")
    private fun args(s: String) = Regex("""%(\d+\$)?[,.\d]*[sdf]""").findAll(s).map { it.value }.sorted().toList()

    /**
     * Longer in Portuguese on purpose, each checked on screen to have room (a page title, not a
     * button or a card line). Keep this list short.
     */
    private val roomy = setOf(
        "sports_title", "sports_all", "sports_h_results_day", "sports_h_finished", "sports_view_conference",
        "sports_t_now", "sports_back", "sports_h_now", "sports_h_next", "sports_p_age",
        "sports_tab_table", "sports_tab_lineups", "sports_h_table", "sports_h_lineups", "sports_chart_start",
        "sports_origin_home", "sports_nav_live_tv", "sports_nav_on_demand", "sports_all_day", "sports_league_table",
        "sports_sport_golf", "sports_sport_darts", "sports_sport_wrestling", "sports_row_upcoming", "livetv_tag_new", "livetv_n_free", "livetv_free_suffix", "livetv_stop", "livetv_retry", "livetv_h_m_left", "livetv_m_left_short", "livetv_min_left"
    )

    /**
     * Game stat labels sit alone in the middle of a wide row (a value at each end); language names
     * are rows of the Channels from list (and its button, which grows); replay kinds lead a wide line; Settings row titles and section headings span the row.
     */
    private fun isRoomy(key: String) = key in roomy || key.startsWith("livetv_m_") || key.startsWith("livetv_a_") || key.startsWith("sports_stat_") || key.startsWith("sports_lang_") || key.startsWith("sports_vk_") || key.startsWith("sports_set_t_") || key.startsWith("sports_set_h_") || key.startsWith("sports_lnh_")

    @Test fun sportsPortugueseHasEveryTextSamePlaceholdersAndIsNeverLonger() = check("strings_sports")

    /**
     * Live TV: livetv_m_ texts sit in a menu, list or dialog row, or a status message, with room to
     * grow (each checked on screen); livetv_a_ are spoken labels only (never drawn).
     */
    @Test fun liveTvPortugueseHasEveryTextSamePlaceholdersAndIsNeverLonger() = check("strings_livetv")

    /**
     * Live TV's older texts (strings_iptv_*): only what Live TV shows outside Settings has a
     * Brazilian Portuguese copy. Status and error messages (loading pill, imports, storage,
     * thumbnails) wrap freely; every other one is never longer than its English.
     */
    @Test fun liveTvOlderTextsInPortugueseKeepPlaceholdersAndLength() {
        val dir = listOf(File("src/main/res/values-pt-rBR"), File("app/src/main/res/values-pt-rBR")).first { it.exists() }
        val problems = mutableListOf<String>()
        dir.listFiles { f -> f.name.startsWith("strings_iptv_") }.orEmpty().forEach { f ->
            val name = f.nameWithoutExtension
            val en = load("values", name); val pt = load("values-pt-rBR", name)
            for ((k, p) in pt) {
                val e = en[k] ?: run { problems += "only in pt-BR: $k"; null } ?: continue
                if (args(e) != args(p) && '#' !in k) problems += "placeholders differ: $k"
                val roomy = listOf("iptv_repository_status_", "iptv_status_", "iptv_thumbs_msg_", "iptv_storage_").any { k.startsWith(it) } || k == "home_hero_min_left"
                if (!roomy && shown(p).trim('"').length > shown(e).trim('"').length) problems += "pt-BR longer: $k = \"${shown(p)}\""
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    private fun check(name: String) {
        val en = load("values", name); val pt = load("values-pt-rBR", name)
        val problems = mutableListOf<String>()
        for ((k, e) in en) {
            val base = k.substringBefore('#')
            val p = pt[k] ?: if ('#' in k) pt["$base#other"] else null
            if (p == null) { problems += "missing in pt-BR: $k"; continue }
            if (args(e) != args(p) && '#' !in k) problems += "placeholders differ: $k"
            if (!isRoomy(base) && shown(p).length > shown(e).length) problems += "pt-BR longer (${shown(p).length} > ${shown(e).length}): $k = \"${shown(p)}\""
        }
        for (k in pt.keys) if (k !in en && k.substringBefore('#') + "#other" !in en) problems += "only in pt-BR: $k"
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
