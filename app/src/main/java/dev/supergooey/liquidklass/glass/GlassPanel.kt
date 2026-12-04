package dev.supergooey.liquidklass.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Renders [state]'s glass shapes: reads the captured background, blurs and
 * refracts it through the glass shader, masked to the shapes' merged outline.
 * Draws nothing else, so it must sit between the background and any glass
 * content in z-order for that content to render on top of (not under) the
 * glass.
 *
 * @param mergeRadius how far apart shapes can be and still blob together.
 * Animate it to make shapes reach for each other as they approach.
 */
@Composable
fun GlassPanel(
    state: GlassState,
    modifier: Modifier = Modifier,
    appearance: GlassAppearance = GlassAppearance(),
    mergeRadius: Dp = 24.dp,
) {
    val glassLayer = rememberGraphicsLayer()
    var panelOrigin by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { panelOrigin = it.positionInRoot() }
            .drawWithContent {
                with(state.shader) {
                    setGlassAppearanceUniforms(this@drawWithContent, appearance, mergeRadius)
                    setGlassGeometryUniforms(state.shapes, panelOrigin)
                }
                glassLayer.record {
                    drawLayer(state.backgroundLayer)
                }
                glassLayer.renderEffect = glassRenderEffect(state.shader, 2.dp.toPx())
                drawLayer(glassLayer)
            }
    )
}
