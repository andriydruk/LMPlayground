import Testing
@testable import LMPlayground

struct GenerationHapticsTests {
    @Test func beatsOnlyInsideTheThinkingBlock() {
        #expect(GenerationHaptics.isThinking("<think>"))
        #expect(GenerationHaptics.isThinking("<think>Let me see"))
        #expect(!GenerationHaptics.isThinking("<think>Let me see</think>"))
        #expect(!GenerationHaptics.isThinking("<think>Let me see</think>Hello"))
        #expect(!GenerationHaptics.isThinking("Hello"))
        #expect(!GenerationHaptics.isThinking(""))
    }
}
