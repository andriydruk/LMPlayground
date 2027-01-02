import Foundation
import SwiftSoup
import Testing
@testable import LMPlayground

/// Ports of the Android tool tests.
struct HtmlToMarkdownTests {

    private func markdown(_ html: String, base: String = "https://example.com/page") throws -> String {
        try HtmlToMarkdown.convert(SwiftSoup.parse(html, base))
    }

    @Test func keepsStructureAndDropsNoise() throws {
        let md = try markdown("""
            <html><body><nav>menu</nav><article>
            <h1>Title</h1><p>Hello <b>bold</b> and <a href="/x">link</a>.</p>
            <ul><li>one</li><li>two</li></ul>
            <pre><code>let a = 1
              indented</code></pre>
            </article><footer>legal</footer></body></html>
            """)
        #expect(md.contains("# Title"))
        #expect(md.contains("Hello **bold** and [link](https://example.com/x)."))
        #expect(md.contains("- one\n- two"))
        #expect(md.contains("```\nlet a = 1\n  indented\n```"))
        #expect(!md.contains("menu"))
        #expect(!md.contains("legal"))
    }

    @Test func blankLinesAreCapped() {
        #expect(HtmlToMarkdown.collapse("a  \n\n\n\nb") == "a\n\nb")
    }
}

struct WebToolTests {

    @Test func duckDuckGoRedirectsAreUnwrapped() {
        #expect(WebSearchTool.extractURL("//duckduckgo.com/l/?uddg=https%3A%2F%2Fswift.org%2Fdocs&rut=x") == "https://swift.org/docs")
        #expect(WebSearchTool.extractURL("//example.com/a") == "https://example.com/a")
        #expect(WebSearchTool.extractURL("https://example.com") == "https://example.com")
    }

    private func search(_ status: Int, _ html: String, query: String = "swift", maxResults: Int = 5) throws -> [String: Any] {
        let reply = try WebSearchTool(links: WebLinkStore())
            .parseResponse(status: status, html: html, query: query, maxResults: maxResults)
        return try #require(JSONSerialization.jsonObject(with: Data(reply.utf8)) as? [String: Any])
    }

    @Test func searchResultsCarryTitleReferenceAndSnippet() throws {
        let html = (1...3).map { """
            <div class="result results_links">
            <h2 class="result__title"><a href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.com%2F\($0)&rut=x">Title \($0)</a></h2>
            <a class="result__snippet">Snippet \($0)</a></div>
            """ }.joined()
        let reply = try search(200, html, maxResults: 2)
        #expect(reply["error"] == nil)
        let results = try #require(reply["results"] as? [[String: String]])
        #expect(results.count == 2)
        #expect(results.first == ["title": "Title 1", "ref": "ddg:1", "snippet": "Snippet 1"])
    }

    @Test(arguments: [200, 202]) func challengePageIsReportedAsBlocked(status: Int) throws {
        let reply = try search(status, #"<form id="challenge-form"><div class="anomaly-modal__title">Unfortunately, bots use DuckDuckGo too.</div></form>"#)
        #expect(reply["error"] as? String == WebSearchTool.blockedMessage)
        #expect(reply["results"] == nil)
    }

    @Test func emptySearchRepliesSayWhy() throws {
        #expect(try search(202, "")["error"] as? String == WebSearchTool.blockedMessage)
        #expect(try search(503, "")["error"] as? String == "Search failed: HTTP 503")

        let none = try search(200, "<html></html>", query: #"say "hi""#)
        #expect(none["error"] == nil)
        #expect(none["message"] as? String == "No results found")
        #expect(none["query"] as? String == #"say "hi""#)
    }

    @Test func linkStoreHandsOutAndRestoresReferences() {
        let store = WebLinkStore()
        let a = store.reference("https://a.example")
        let b = store.reference("https://b.example")
        #expect(a == "ddg:1")
        #expect(store.resolve(" \(b) ") == "https://b.example")
        #expect(store.isReference("ddg:42"))

        let restored = WebLinkStore()
        restored.restore(store.snapshot())
        #expect(restored.resolve("ddg:1") == "https://a.example")
        // New references continue past the restored ones.
        #expect(restored.reference("https://c.example") == "ddg:3")
    }

    @Test func linkStoreEvictsTheOldest() {
        let store = WebLinkStore(maxEntries: 2)
        _ = store.reference("1")
        _ = store.reference("2")
        _ = store.reference("3")
        #expect(store.resolve("ddg:1") == nil)
        #expect(store.resolve("ddg:3") == "3")
    }
}
