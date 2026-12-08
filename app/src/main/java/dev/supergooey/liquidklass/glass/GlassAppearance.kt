package dev.supergooey.liquidklass.glass

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The appearance knobs worth tuning by hand: how wide the beveled edge is, how
 * far the glass is extruded off the background, how hard that bevel bends
 * the light passing through it, and how far the color channels split apart
 * (chromatic aberration, in px at full refraction). Shared by every glass
 * shape in a [GlassScope], not per-shape.
 */
data class GlassAppearance(
    val bevelWidth: Dp = 20.dp,
    val extrusion: Dp = 6.dp,
    val strength: Float = 100f,
    val aberration: Float = 32f,
)
