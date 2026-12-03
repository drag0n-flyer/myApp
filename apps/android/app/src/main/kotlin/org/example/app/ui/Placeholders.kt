package org.example.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import org.example.app.ui.theme.rememberReduceMotion

/**
 * A soft highlight that drifts across a placeholder shape. The moving value is read while drawing, so nothing
 * recomposes per frame. With "remove animations" the shape stays plain.
 */
@Composable
fun Modifier.shimmer(): Modifier {
    val base = MaterialTheme.colorScheme.surfaceVariant
    if (rememberReduceMotion()) return this.background(base)
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f)
    val phase = rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "shimmerPhase",
    )
    return this.background(base).drawWithContent {
        drawContent()
        val w = size.width
        val start = -w + 2f * w * phase.value
        drawRect(Brush.linearGradient(listOf(base.copy(alpha = 0f), highlight, base.copy(alpha = 0f)), start = Offset(start, 0f), end = Offset(start + w, 0f)))
    }
}

/** One chat-row shaped placeholder: a circle for the photo and two bars. */
@Composable
fun PlaceholderRow(modifier: Modifier = Modifier, titleFraction: Float = 0.45f, bodyFraction: Float = 0.75f) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.size(52.dp).clip(CircleShape).shimmer())
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.fillMaxWidth(titleFraction).height(14.dp).clip(RoundedCornerShape(7.dp)).shimmer())
            Spacer(Modifier.fillMaxWidth(bodyFraction).height(12.dp).clip(RoundedCornerShape(6.dp)).shimmer())
        }
    }
}

/** A screenful of [PlaceholderRow]s for a list that is still loading. Hidden from screen readers: there is nothing to read. */
@Composable
fun PlaceholderRows(modifier: Modifier = Modifier, count: Int = 8) {
    Column(modifier.clearAndSetSemantics { }) {
        repeat(count) { i -> PlaceholderRow(titleFraction = if (i % 2 == 0) 0.45f else 0.35f, bodyFraction = if (i % 3 == 0) 0.8f else 0.65f) }
    }
}
