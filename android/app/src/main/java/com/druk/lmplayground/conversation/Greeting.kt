package com.druk.lmplayground.conversation

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.druk.lmplayground.R
import java.time.LocalTime

/** What an empty chat says, by the hour of the day. */
enum class Greeting(@param:StringRes val hello: Int, @param:StringRes private val opener: Int) {
    Morning(R.string.greeting_morning, R.string.greeting_mind_today),
    Afternoon(R.string.greeting_afternoon, R.string.greeting_mind_today),
    Evening(R.string.greeting_evening, R.string.greeting_mind_tonight);

    /** The line under the greeting; each next [index] gives another one. */
    @StringRes
    fun line(index: Int): Int {
        val lines = listOf(opener) + Lines
        return lines[index.mod(lines.size)]
    }

    companion object {
        private val Lines = listOf(
            R.string.greeting_help,
            R.string.greeting_start,
            R.string.greeting_ask,
            R.string.greeting_working,
            R.string.greeting_idea,
        )

        /** [hour] of 0 to 23. The small hours still belong to the evening. */
        fun at(hour: Int): Greeting = when (hour) {
            in 5..11 -> Morning
            in 12..17 -> Afternoon
            else -> Evening
        }
    }
}

/** Centered in an empty chat. Read as the app comes back, so it follows the clock. */
@Composable
fun GreetingText(lineIndex: Int, modifier: Modifier = Modifier) {
    var greeting by remember { mutableStateOf(Greeting.at(LocalTime.now().hour)) }
    LifecycleResumeEffect(lineIndex) {
        greeting = Greeting.at(LocalTime.now().hour)
        onPauseOrDispose { }
    }
    // Waits a moment: a saved chat is empty too until its messages are read.
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, tween(durationMillis = 300, delayMillis = 150)) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
            .graphicsLayer { this.alpha = alpha.value },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(greeting.hello),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(greeting.line(lineIndex)),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
