package com.druk.lmplayground.conversation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationHapticsTest {

    @Test
    fun `beats only inside the thinking block`() {
        assertTrue(GenerationHaptics.isThinking("<think>Let me see"))
        assertFalse(GenerationHaptics.isThinking("<think>Let me see</think>"))
        assertFalse(GenerationHaptics.isThinking("<think>Let me see</think>Hello"))
        assertFalse(GenerationHaptics.isThinking("Hello"))
        assertFalse(GenerationHaptics.isThinking(""))
    }
}
