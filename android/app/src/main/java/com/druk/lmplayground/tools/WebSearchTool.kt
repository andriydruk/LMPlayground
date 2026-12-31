package com.druk.lmplayground.tools

import com.druk.llamacpp.tools.Tool
import com.druk.llamacpp.tools.WebLinkStore
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.util.concurrent.TimeUnit

class WebSearchTool(private val linkStore: WebLinkStore? = null) : Tool {
    override val name = "web_search"
    override val description = "Search the web and return results with titles, snippets, and a compact reference for each result. Pass a result's \"ref\" to web_fetch to read that page."
    override val parametersSchema = """{"type":"object","properties":{"query":{"type":"string","description":"The search query"},"max_results":{"type":"integer","description":"Maximum number of results to return (default 5, max 10)"}},"required":["query"]}"""

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    override fun cancelInFlight() {
        client.dispatcher.cancelAll()
    }

    override fun execute(arguments: String): String {
        return try {
            val args = JSONObject(arguments)
            val query = args.getString("query")
            val maxResults = args.optInt("max_results", 5).coerceIn(1, 10)

            val url = "https://html.duckduckgo.com/html/"
                .toHttpUrlOrNull()!!
                .newBuilder()
                .addQueryParameter("q", query)
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                parseResponse(response.code, response.body.string(), query, maxResults)
            }
        } catch (e: Exception) {
            errorJson(e.message ?: "Search failed")
        }
    }

    /** Turns DuckDuckGo's reply into the JSON handed to the model. */
    internal fun parseResponse(code: Int, html: String, query: String, maxResults: Int): String {
        val doc = Jsoup.parse(html)
        val results = JSONArray()

        for (element in doc.select(".result.results_links")) {
            if (results.length() >= maxResults) break
            val titleEl = element.selectFirst(".result__title a") ?: continue
            val snippetEl = element.selectFirst(".result__snippet")
            val title = titleEl.text().trim()
            val href = titleEl.attr("href")
            val snippet = snippetEl?.text()?.trim() ?: ""

            // DuckDuckGo wraps URLs in a redirect — extract the actual URL
            val actualUrl = extractDdgUrl(href)
            if (title.isEmpty() || actualUrl.isEmpty()) continue

            val obj = JSONObject()
            obj.put("title", title)
            if (linkStore != null) {
                // Hand the model a compact reference instead of the full
                // URL to save context tokens; web_fetch resolves it back.
                obj.put("ref", linkStore.reference(actualUrl))
            } else {
                obj.put("url", actualUrl)
            }
            obj.put("snippet", snippet)
            results.put(obj)
        }

        if (results.length() == 0) {
            // An empty list would tell the model that nothing exists on the
            // topic, so say when the search did not run at all.
            if (code == HTTP_CHALLENGE || doc.selectFirst("#challenge-form") != null) {
                return errorJson(BLOCKED_MESSAGE)
            }
            if (code !in 200..299) return errorJson("Search failed: HTTP $code")
        }

        val wrapper = JSONObject()
        wrapper.put("results", results)
        wrapper.put("query", query)
        if (results.length() == 0) wrapper.put("message", "No results found")
        return wrapper.toString()
    }

    private fun extractDdgUrl(href: String): String {
        // DuckDuckGo links look like //duckduckgo.com/l/?uddg=<encoded_url>&...
        if (href.contains("uddg=")) {
            val encoded = href.substringAfter("uddg=").substringBefore("&")
            return java.net.URLDecoder.decode(encoded, "UTF-8")
        }
        // Direct link
        if (href.startsWith("http")) return href
        if (href.startsWith("//")) return "https:$href"
        return href
    }

    private fun errorJson(message: String): String {
        return """{"error":"${message.replace("\"", "'")}"}"""
    }

    companion object {
        /** DuckDuckGo answers 202 when it wants a human to solve a challenge. */
        private const val HTTP_CHALLENGE = 202

        internal const val BLOCKED_MESSAGE =
            "The search engine blocked this search as automated traffic, so it did not run. " +
                "This does not mean there are no results. Web search may work again later."

        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    }
}
