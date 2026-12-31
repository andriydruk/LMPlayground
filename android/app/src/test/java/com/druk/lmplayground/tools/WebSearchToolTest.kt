package com.druk.lmplayground.tools

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WebSearchToolTest {

    private val tool = WebSearchTool()

    private fun parse(code: Int, html: String, query: String = "kotlin", maxResults: Int = 5) =
        JSONObject(tool.parseResponse(code, html, query, maxResults))

    private fun result(n: Int) = """
        <div class="result results_links">
          <h2 class="result__title"><a href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.com%2F$n&rut=x">Title $n</a></h2>
          <a class="result__snippet">Snippet $n</a>
        </div>"""

    private val challenge = """
        <form id="challenge-form" action="//duckduckgo.com/anomaly.js" method="POST">
          <div class="anomaly-modal__title">Unfortunately, bots use DuckDuckGo too.</div>
        </form>"""

    @Test
    fun `results carry title, url and snippet up to the limit`() {
        val json = parse(200, result(1) + result(2) + result(3), maxResults = 2)

        assertFalse(json.has("error"))
        val results = json.getJSONArray("results")
        assertEquals(2, results.length())
        val first = results.getJSONObject(0)
        assertEquals("Title 1", first.getString("title"))
        assertEquals("https://example.com/1", first.getString("url"))
        assertEquals("Snippet 1", first.getString("snippet"))
    }

    @Test
    fun `challenge page is reported as blocked, not as no results`() {
        for (code in listOf(200, 202)) {
            val json = parse(code, challenge)
            assertEquals(WebSearchTool.BLOCKED_MESSAGE, json.getString("error"))
            assertFalse(json.has("results"))
        }
    }

    @Test
    fun `empty 202 reply is reported as blocked`() {
        assertEquals(WebSearchTool.BLOCKED_MESSAGE, parse(202, "").getString("error"))
    }

    @Test
    fun `http failure is reported with its status`() {
        assertEquals("Search failed: HTTP 503", parse(503, "").getString("error"))
    }

    @Test
    fun `no results keeps a query with quotes intact`() {
        val json = parse(200, "<html></html>", query = "say \"hi\"")

        assertFalse(json.has("error"))
        assertEquals("say \"hi\"", json.getString("query"))
        assertEquals(0, json.getJSONArray("results").length())
        assertEquals("No results found", json.getString("message"))
    }
}
