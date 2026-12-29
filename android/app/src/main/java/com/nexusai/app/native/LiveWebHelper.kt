package com.nexusai.app.native

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class LiveWebResult(
    val contextBlock: String,
    val sourceCount: Int,
    val summaryLabel: String
)

/**
 * Fetches real-time public web grounding (current date, Google News RSS,
 * DuckDuckGo Instant Answer, Wikipedia Search, and live CoinGecko crypto prices)
 * with zero API keys required.
 */
object LiveWebHelper {
    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val recencyRegex = Regex(
        "\\b(latest|recent|newest|today|yesterday|tonight|tomorrow|currently|current|now|breaking|live|update|updates|news|trending|viral|" +
            "aaj|kal|abhi|naya|nayi|naye|taza|taaza|hal\\s+hi|haali|score|match|ipl|cricket|football|price|rate|stock|bitcoin|btc|eth|ethereum|solana|crypto|gold|silver|" +
            "weather|mausam|temperature|youtube|video|channel|release|released|launch|launched|trailer|episode|season|winner|result|election|ceo|president|pm\\s+of|prime\\s+minister|" +
            "2025|2026|2027|who\\s+is|who\\s+won|what\\s+happened)\\b|" +
            "(लेटेस्ट|ताजा|ताज़ा|नया|नई|नए|आज|अभी|वीडियो|यूट्यूब|युटुब|खबर|खबरें|न्यूज़|न्यूज|अपडेट|मौसम|प्राइस|भाव|कीमत|स्कोर|मैच|रिलीज़|रिलीज|लॉन्च|ट्रेंडिंग|वायरल)",
        RegexOption.IGNORE_CASE
    )

    private val videoCueRegex = Regex(
        "\\b(youtube|video|channel|trailer|upload|vlog|stream|shorts)\\b|(यूट्यूब|युटुब|वीडियो|चैनल|ट्रेलर|शॉर्ट्स)",
        RegexOption.IGNORE_CASE
    )
    private val cryptoCueRegex = Regex("\\b(bitcoin|btc|ethereum|eth|solana|sol|dogecoin|doge|crypto|xrp|bnb)\\b", RegexOption.IGNORE_CASE)

    fun currentDateString(): String {
        val fmt = SimpleDateFormat("EEEE, d MMMM yyyy, h:mm a z", Locale.ENGLISH)
        fmt.timeZone = TimeZone.getDefault()
        return fmt.format(Date())
    }

    fun shouldSearchWeb(prompt: String): Boolean = recencyRegex.containsMatchIn(prompt)

    suspend fun fetchLiveContext(prompt: String): LiveWebResult = withContext(Dispatchers.IO) {
        val q = prompt.trim().take(180)
        val year = SimpleDateFormat("yyyy", Locale.ENGLISH).format(Date())
        val isVideo = videoCueRegex.containsMatchIn(q)
        val isCrypto = cryptoCueRegex.containsMatchIn(q)

        val (newsPrimary, newsExtra, ddg, wiki, crypto) = coroutineScope {
            val n1 = async { fetchGoogleNewsRss(q, 6) }
            val n2 = async {
                if (isVideo) fetchGoogleNewsRss("$q $year", 4) else emptyList()
            }
            val d = async { fetchDuckDuckGoInstant(q) }
            val w = async { fetchWikipediaSearch(q) }
            val c = async { if (isCrypto) fetchCryptoPrices() else null }
            Tuple5(n1.await(), n2.await(), d.await(), w.await(), c.await())
        }

        val combinedNews = (newsPrimary + newsExtra)
            .distinctBy { it.first.lowercase(Locale.ROOT) }
            .take(8)

        val labels = mutableListOf<String>()
        val sb = StringBuilder()
        sb.appendLine("[LIVE REAL-TIME WEB CONTEXT — FETCHED NOW]")
        sb.appendLine("Current date & time: ${currentDateString()}")

        if (!crypto.isNullOrBlank()) {
            labels.add("CoinGecko")
            sb.appendLine("\nLive Crypto Prices (INR & USD):")
            sb.appendLine(crypto)
        }
        if (combinedNews.isNotEmpty()) {
            labels.add("Google News")
            sb.appendLine("\nRecent Web & News Results (use these dates & facts):")
            combinedNews.forEachIndexed { idx, (title, date, link) ->
                val datePart = if (date.isNotBlank()) " [$date]" else ""
                sb.appendLine("${idx + 1}. $title$datePart")
                if (link.isNotBlank()) sb.appendLine("   Source: $link")
            }
        }
        if (!ddg.isNullOrBlank()) {
            labels.add("DDG")
            sb.appendLine("\nInstant Answer Summary:")
            sb.appendLine(ddg)
        }
        if (wiki.isNotEmpty()) {
            labels.add("Wikipedia")
            sb.appendLine("\nWikipedia Facts:")
            wiki.forEach { sb.appendLine("- $it") }
        }

        val count = combinedNews.size + wiki.size + (if (!ddg.isNullOrBlank()) 1 else 0) + (if (!crypto.isNullOrBlank()) 1 else 0)
        sb.appendLine("\nInstructions:")
        sb.appendLine("- Base your answer on the live results above and ALWAYS cite the latest dates/sources clearly.")
        sb.appendLine("- Do NOT claim your knowledge ends in 2024 or quote old 2024 answers as 'latest' when live results exist above.")
        if (isVideo) {
            sb.appendLine("- Note: Live YouTube channel RSS feeds aren't directly accessible in this query; summarize the most recent confirmed video/channel news from the results above with dates, and include a direct clickable YouTube link (e.g. https://www.youtube.com/results?search_query=${URLEncoder.encode(q, "UTF-8")}) to watch the very newest upload.")
        }

        LiveWebResult(
            contextBlock = sb.toString().trim(),
            sourceCount = count,
            summaryLabel = if (labels.isEmpty()) "Date" else labels.joinToString(", ")
        )
    }

    private fun fetchGoogleNewsRss(query: String, limit: Int): List<Triple<String, String, String>> = runCatching {
        val enc = URLEncoder.encode(query, "UTF-8")
        val url = "https://news.google.com/rss/search?q=$enc&hl=en-IN&gl=IN&ceid=IN:en"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "NEXUS-AI/3.7")
            .get()
            .build()
        val xml = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList()
            resp.body?.string().orEmpty()
        }
        if (xml.isBlank()) return@runCatching emptyList()

        val items = mutableListOf<Triple<String, String, String>>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var inItem = false
        var tag = ""
        var title = ""
        var pubDate = ""
        var link = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && items.size < limit) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name
                    if (tag == "item") {
                        inItem = true
                        title = ""
                        pubDate = ""
                        link = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inItem) {
                        val txt = parser.text?.trim().orEmpty()
                        if (txt.isNotEmpty()) {
                            when (tag) {
                                "title" -> title += txt
                                "pubDate" -> pubDate += txt
                                "link" -> link += txt
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item" && inItem) {
                        if (title.isNotBlank()) {
                            items.add(Triple(title.take(200), pubDate.take(32), link.take(220)))
                        }
                        inItem = false
                    }
                    tag = ""
                }
            }
            event = parser.next()
        }
        items
    }.getOrDefault(emptyList())

    private fun fetchDuckDuckGoInstant(query: String): String? = runCatching {
        val enc = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.duckduckgo.com/?q=$enc&format=json&no_html=1&skip_disambig=1"
        val req = Request.Builder().url(url).header("User-Agent", "NEXUS-AI/3.7").get().build()
        val raw = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.string().orEmpty()
        }
        val json = JSONObject(raw)
        val abs = json.optString("AbstractText").ifBlank { json.optString("Abstract") }.trim()
        val answer = json.optString("Answer").trim()
        listOf(answer, abs).filter { it.isNotBlank() }.joinToString("\n").take(700).ifBlank { null }
    }.getOrNull()

    private fun fetchWikipediaSearch(query: String): List<String> = runCatching {
        val enc = URLEncoder.encode(query, "UTF-8")
        val url = "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$enc&format=json&srlimit=3"
        val req = Request.Builder().url(url).header("User-Agent", "NEXUS-AI/3.7 (Android)").get().build()
        val raw = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching emptyList()
            resp.body?.string().orEmpty()
        }
        val arr = JSONObject(raw).optJSONObject("query")?.optJSONArray("search") ?: return@runCatching emptyList()
        val out = mutableListOf<String>()
        val htmlTag = Regex("<[^>]+>")
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val t = item.optString("title")
            val snip = item.optString("snippet").replace(htmlTag, "").replace("&quot;", "\"").replace("&#039;", "'").trim()
            if (t.isNotBlank()) out.add("$t: ${snip.take(220)}")
        }
        out
    }.getOrDefault(emptyList())

    private fun fetchCryptoPrices(): String? = runCatching {
        val url = "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum,solana,dogecoin&vs_currencies=usd,inr&include_24hr_change=true"
        val req = Request.Builder().url(url).header("User-Agent", "NEXUS-AI/3.7").get().build()
        val raw = client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.string().orEmpty()
        }
        val j = JSONObject(raw)
        val lines = mutableListOf<String>()
        listOf("bitcoin" to "BTC", "ethereum" to "ETH", "solana" to "SOL", "dogecoin" to "DOGE").forEach { (id, sym) ->
            val obj = j.optJSONObject(id) ?: return@forEach
            val usd = obj.optDouble("usd", Double.NaN)
            val inr = obj.optDouble("inr", Double.NaN)
            val chg = obj.optDouble("usd_24h_change", 0.0)
            if (!usd.isNaN()) {
                lines.add("$sym: $${String.format(Locale.US, "%,.2f", usd)} | ₹${String.format(Locale.US, "%,.0f", inr)} (24h: ${String.format(Locale.US, "%+.2f", chg)}%)")
            }
        }
        lines.joinToString("\n").ifBlank { null }
    }.getOrNull()

    private data class Tuple5<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)
}
