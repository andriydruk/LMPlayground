import Testing
@testable import LMPlayground

struct ModelSearchTests {
    private let fields = ["Gemma 4 E2B", "Google · QAT on-device vision model", "gemma-4-E2B-it-Q4_0.gguf"]

    @Test(arguments: ["", "  ", "gemma", "GOOGLE", "q4_0", "vision  gemma", "gémma"])
    func finds(_ query: String) {
        #expect(ModelSearch.matches(query, in: fields))
    }

    @Test(arguments: ["qwen", "gemma qwen"])
    func skips(_ query: String) {
        #expect(!ModelSearch.matches(query, in: fields))
    }
}
