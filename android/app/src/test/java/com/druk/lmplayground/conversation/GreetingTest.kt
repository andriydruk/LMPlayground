package com.druk.lmplayground.conversation

import com.druk.lmplayground.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class GreetingTest {

    @Test
    fun `greets by the hour`() {
        val byHour = (0..23).groupBy { Greeting.at(it) }
        assertEquals((5..11).toList(), byHour[Greeting.Morning])
        assertEquals((12..17).toList(), byHour[Greeting.Afternoon])
        assertEquals((0..4) + (18..23), byHour[Greeting.Evening])
    }

    @Test
    fun `each new chat gets another line`() {
        Greeting.entries.forEach { greeting ->
            (0..12).forEach { assertNotEquals(greeting.line(it), greeting.line(it + 1)) }
        }
    }

    @Test
    fun `tonight is only for the evening`() {
        assertEquals(R.string.greeting_mind_tonight, Greeting.Evening.line(0))
        assertEquals(R.string.greeting_mind_today, Greeting.Morning.line(0))
        assertEquals(R.string.greeting_mind_today, Greeting.Afternoon.line(0))
    }
}
