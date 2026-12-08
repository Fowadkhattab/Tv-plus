package com.abualkhair.iptv

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object Repo {
    data class Ch(val cat: String, val name: String, val url: String, val logo: String)

    private const val B = "https://iptv-org.github.io/iptv/"
    val SOURCES = listOf(
        "عربي" to B + "languages/ara.m3u",
        "عربي" to B + "countries/sy.m3u",
        "أفلام" to B + "categories/movies.m3u",
        "مسلسلات" to B + "categories/series.m3u",
        "عالمي" to B + "categories/news.m3u",
        "عالمي" to B + "categories/entertainment.m3u",
        "عالمي" to B + "categories/sports.m3u",
        "عالمي" to B + "categories/documentary.m3u",
        "عالمي" to B + "categories/music.m3u",
        "عالمي" to B + "categories/kids.m3u"
    )

    // فلتر المحتوى الإيراني والكردي (بالاسم أو الرابط أو المعرّف)
    private val BLOCK = Regex(
        "kurd|كورد|كردي|rudaw|kurdsat|iran|persian|farsi|ایران|فارسی|\\.ir\\b|press ?tv|irib|ifilm|manoto|gem tv|payam",
        RegexOption.IGNORE_CASE
    )

    private fun fetch(u: String): String? = try {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "Mozilla/5.0")
        c.inputStream.bufferedReader().use { it.readText() }
    } catch (e: Exception) { null }

    fun parse(text: String, cat: String): List<Ch> {
        val out = ArrayList<Ch>()
        var info: String? = null
        for (raw in text.lineSequence()) {
            val l = raw.trim()
            if (l.startsWith("#EXTINF")) info = l
            else if (l.isNotEmpty() && !l.startsWith("#") && info != null) {
                if (!BLOCK.containsMatchIn(info + " " + l)) {
                    val name = info.substringAfterLast(",").trim().replace("\t", " ")
                    val logo = Regex("tvg-logo=\"([^\"]*)\"").find(info)?.groupValues?.get(1) ?: ""
                    if (name.isNotEmpty()) out.add(Ch(cat, name, l, logo))
                }
                info = null
            }
        }
        return out
    }

    private fun file(c: Context) = File(c.filesDir, "ch.tsv")

    fun load(c: Context): List<Ch> {
        val f = file(c)
        if (!f.exists()) return emptyList()
        return f.readLines().mapNotNull {
            val p = it.split("\t")
            if (p.size >= 4) Ch(p[0], p[1], p[2], p[3]) else null
        }
    }

    fun customUrls(c: Context): MutableSet<String> =
        c.getSharedPreferences("p", 0).getStringSet("custom", emptySet())!!.toMutableSet()

    fun addCustom(c: Context, u: String) {
        c.getSharedPreferences("p", 0).edit().putStringSet("custom", customUrls(c).apply { add(u) }).apply()
    }

    /** يحدّث القوائم ويرجّع أسماء الأفلام/المسلسلات الجديدة */
    fun refresh(c: Context): List<String> {
        val old = load(c).map { it.url }.toSet()
        val all = LinkedHashMap<String, Ch>()
        val src = SOURCES + customUrls(c).map { "إضافتي" to it }
        for ((cat, u) in src) {
            val t = fetch(u) ?: continue
            for (ch in parse(t, cat)) all.putIfAbsent(ch.url, ch)
        }
        if (all.isEmpty()) return emptyList()
        file(c).writeText(all.values.joinToString("\n") { "${it.cat}\t${it.name}\t${it.url}\t${it.logo}" })
        if (old.isEmpty()) return emptyList()
        return all.values.filter { it.url !in old && (it.cat == "مسلسلات" || it.cat == "أفلام") }.map { it.name }
    }

    fun favs(c: Context): MutableSet<String> =
        c.getSharedPreferences("p", 0).getStringSet("fav", emptySet())!!.toMutableSet()

    fun toggleFav(c: Context, url: String): Boolean {
        val s = favs(c)
        val added = if (s.contains(url)) { s.remove(url); false } else { s.add(url); true }
        c.getSharedPreferences("p", 0).edit().putStringSet("fav", s).apply()
        return added
    }
}
