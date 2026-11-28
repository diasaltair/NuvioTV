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
    private fun res(dir: String) = listOf(File("src/main/res/$dir/strings_sports.xml"), File("app/src/main/res/$dir/strings_sports.xml"))
        .firstOrNull { it.exists() } ?: error("strings_sports.xml not found for $dir")

    /** key -> text; plurals as "key#quantity". */
    private fun load(dir: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(res(dir))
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
    private fun args(s: String) = Regex("""%(\d+\$)?[sdf]""").findAll(s).map { it.value }.sorted().toList()

    /**
     * Longer in Portuguese on purpose, each checked on screen to have room (a page title, not a
     * button or a card line). Keep this list short.
     */
    private val roomy = setOf("sports_title", "sports_all", "sports_h_results_day", "sports_h_finished")

    @Test fun portugueseHasEveryTextSamePlaceholdersAndIsNeverLonger() {
        val en = load("values"); val pt = load("values-pt-rBR")
        val problems = mutableListOf<String>()
        for ((k, e) in en) {
            val base = k.substringBefore('#')
            val p = pt[k] ?: if ('#' in k) pt["$base#other"] else null
            if (p == null) { problems += "missing in pt-BR: $k"; continue }
            if (args(e) != args(p) && '#' !in k) problems += "placeholders differ: $k"
            if (base !in roomy && shown(p).length > shown(e).length) problems += "pt-BR longer (${shown(p).length} > ${shown(e).length}): $k = \"${shown(p)}\""
        }
        for (k in pt.keys) if (k !in en && k.substringBefore('#') + "#other" !in en) problems += "only in pt-BR: $k"
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
