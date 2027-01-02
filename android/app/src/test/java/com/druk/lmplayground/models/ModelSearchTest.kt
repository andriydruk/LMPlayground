package com.druk.lmplayground.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSearchTest {

    private val model = ModelInfo(
        name = "Gemma 4 E2B",
        filename = "gemma-4-E2B-it-Q4_0.gguf",
        description = "Google · QAT on-device vision model",
    )

    @Test
    fun `blank query finds everything`() {
        assertTrue(model.matchesQuery(""))
        assertTrue(model.matchesQuery("  "))
    }

    @Test
    fun `finds by name, maker and file name, ignoring case`() {
        assertTrue(model.matchesQuery("gemma"))
        assertTrue(model.matchesQuery("GOOGLE"))
        assertTrue(model.matchesQuery("q4_0"))
    }

    @Test
    fun `every word has to match, in any order`() {
        assertTrue(model.matchesQuery("vision  gemma"))
        assertFalse(model.matchesQuery("gemma qwen"))
    }

    @Test
    fun `capabilities follow the badges`() {
        assertEquals(emptySet<ModelCapability>(), model.capabilities())
        val vision = model.copy(mmprojFilename = "mmproj.gguf", supportsTools = true, supportsThinking = true)
        assertEquals(ModelCapability.entries.toSet(), vision.capabilities())
        // Downloaded without its image module, it is text-only for now.
        assertEquals(
            setOf(ModelCapability.TOOLS, ModelCapability.THINKING),
            vision.capabilities(vision = false),
        )
    }

    @Test
    fun `ignores accents`() {
        assertTrue(model.matchesQuery("gémma"))
    }
}
