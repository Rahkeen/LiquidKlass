package dev.supergooey.liquidklass.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.supergooey.liquidklass.glass.GlassAppearance
import dev.supergooey.liquidklass.glass.GlassScope
import kotlin.math.roundToInt

private val SliderHeight = 44.dp
private val TrackHeight = 6.dp
private val ThumbWidth = 38.dp
private val ThumbHeight = 24.dp
private val ThumbRestElevation = 4.dp

// How much the thumb's glass grows while pressed.
private const val ThumbPressedScale = 1.6f

// Duration of the solid <-> glass transition. A tween rather than a spring, so
// it never overshoots: overshoot shrank the glass below its shadow on release.
private const val ThumbPressDurationMillis = 250

object GlassSliderDefaults {
    /**
     * Tuned for the small thumb: a much gentler bend than the toolbar-sized
     * [GlassAppearance] default.
     */
    val Appearance = GlassAppearance(
        bevelWidth = 14.dp,
        extrusion = 6.dp,
        strength = 10f,
        aberration = 4f,
    )
}

/**
 * iOS-style slider whose thumb turns to glass while held. At rest the thumb is
 * a solid white capsule (glass fully tinted white, plus a shadow); pressing
 * clears the tint and grows the glass, so it refracts the track and whatever
 * is behind the slider. Both are ordinary content in the [GlassScope], so the
 * one backdrop capture covers them.
 *
 * Dragging anywhere on the slider moves the thumb relative to where the drag
 * started, rather than jumping to the touch point.
 *
 * @param appearance the thumb's glass, independent of the scope's.
 */
@Composable
fun GlassScope.GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    activeTrackColor: Color = MaterialTheme.colorScheme.primary,
    inactiveTrackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    appearance: GlassAppearance = GlassSliderDefaults.Appearance,
) {
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(ThumbPressDurationMillis, easing = FastOutSlowInEasing),
    )
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var widthPx by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(SliderHeight)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pressed = true
                    try {
                        var dragged = currentValue
                        drag(down.id) { change ->
                            val span = widthPx - ThumbWidth.toPx()
                            if (span > 0f) {
                                dragged = (dragged + change.positionChange().x / span).coerceIn(0f, 1f)
                                currentOnValueChange(dragged)
                            }
                            change.consume()
                        }
                    } finally {
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Track, drawn in place: part of the backdrop the thumb refracts.
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(TrackHeight),
        ) {
            val radius = CornerRadius(size.height / 2f)
            drawRoundRect(color = inactiveTrackColor, cornerRadius = radius)
            val thumbWidth = ThumbWidth.toPx()
            val activeEnd = thumbWidth / 2f + value * (size.width - thumbWidth)
            drawRoundRect(
                color = activeTrackColor,
                size = Size(activeEnd, size.height),
                cornerRadius = radius,
            )
        }

        // Thumb.
        Box(
            modifier = Modifier
                .offset { IntOffset(((widthPx - ThumbWidth.roundToPx()) * value).roundToInt(), 0) }
                .size(ThumbWidth, ThumbHeight)
                // Before .glass, so the shadow draws in place (under the glass)
                // and fades out as the thumb turns clear.
                .graphicsLayer {
                    shape = CircleShape
                    shadowElevation = (1f - press) * ThumbRestElevation.toPx()
                }
                .glass(
                    cornerRadius = ThumbHeight / 2,
                    tint = Color.White.copy(alpha = 1f - press),
                    scale = 1f + (ThumbPressedScale - 1f) * press,
                    appearance = appearance,
                ),
        )
    }
}
