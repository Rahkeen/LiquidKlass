package dev.supergooey.liquidklass.glass

import android.graphics.RuntimeShader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.unit.Dp

/**
 * One glass shape as the shader sees it: a rounded rect in root coordinates.
 * Root coordinates let shapes nested arbitrarily deep in the tree all report
 * into the same shader space. `tint`'s alpha is the tint's strength (0 = clear
 * glass), its rgb the color mixed into the refracted background.
 */
data class GlassBounds(
    val center: Offset,
    val halfSize: Size,
    val cornerRadius: Float,
    val tint: Color = Color.Transparent,
)

/**
 * Shared state for one glass surface: the captured background, the shader,
 * and the set of shapes currently rendered as glass.
 *
 * Wiring, in z-order:
 * 1. Mark the content behind the glass with [Modifier.glassBackground].
 * 2. Place a [GlassPanel] above it; it renders every registered shape.
 * 3. Above that, give each glass element [Modifier.glassShape]. Its content
 *    draws on top of the glass.
 *
 * Shapes are rendered in registration order, capped at [MAX_GLASS_SHAPES].
 * Shapes in the same state blob together when within the panel's merge radius.
 */
@Stable
class GlassState internal constructor(
    internal val backgroundLayer: GraphicsLayer,
) {
    internal val shader = RuntimeShader(GlassShaderSource)

    private val entries = mutableStateListOf<Entry>()

    internal val shapes: List<GlassBounds>
        get() = entries.map { it.bounds }

    internal fun update(key: Any, bounds: GlassBounds) {
        val index = entries.indexOfFirst { it.key === key }
        when {
            index < 0 -> entries.add(Entry(key, bounds))
            // Skip no-op writes so an unchanged shape doesn't invalidate the panel.
            entries[index].bounds != bounds -> entries[index] = Entry(key, bounds)
        }
    }

    internal fun remove(key: Any) {
        entries.removeAll { it.key === key }
    }

    private class Entry(val key: Any, val bounds: GlassBounds)
}

@Composable
fun rememberGlassState(): GlassState {
    val backgroundLayer = rememberGraphicsLayer()
    return remember(backgroundLayer) { GlassState(backgroundLayer) }
}

/**
 * Captures this node's content as the backdrop that [state]'s glass refracts.
 * The content still draws normally.
 */
fun Modifier.glassBackground(state: GlassState): Modifier = drawWithContent {
    state.backgroundLayer.record { this@drawWithContent.drawContent() }
    drawContent()
}

/**
 * Registers this node's bounds as a glass shape in [state] for as long as the
 * node is attached. Works from anywhere in the tree, regardless of nesting
 * relative to the [GlassPanel] that renders it.
 *
 * @param cornerRadius corner radius of the rounded-rect shape; values past half
 * the shortest side clamp to a stadium.
 * @param tint color mixed into the refracted background; alpha is strength.
 * @param scale scales the reported shape about its center, independent of
 * layout, e.g. to shrink the glass away while the node keeps its size.
 */
fun Modifier.glassShape(
    state: GlassState,
    cornerRadius: Dp,
    tint: Color = Color.Transparent,
    scale: Float = 1f,
): Modifier = this then GlassShapeElement(state, cornerRadius, tint, scale)

private data class GlassShapeElement(
    val state: GlassState,
    val cornerRadius: Dp,
    val tint: Color,
    val scale: Float,
) : ModifierNodeElement<GlassShapeNode>() {
    override fun create() = GlassShapeNode(state, cornerRadius, tint, scale)

    override fun update(node: GlassShapeNode) = node.update(state, cornerRadius, tint, scale)
}

private class GlassShapeNode(
    private var state: GlassState,
    private var cornerRadius: Dp,
    private var tint: Color,
    private var scale: Float,
) : Modifier.Node(), GlobalPositionAwareModifierNode {
    private var coordinates: LayoutCoordinates? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        report()
    }

    fun update(state: GlassState, cornerRadius: Dp, tint: Color, scale: Float) {
        if (state !== this.state) this.state.remove(this)
        this.state = state
        this.cornerRadius = cornerRadius
        this.tint = tint
        this.scale = scale
        // Appearance-only changes (e.g. an animated scale) don't move the node,
        // so onGloballyPositioned won't fire for them.
        report()
    }

    override fun onDetach() {
        state.remove(this)
        coordinates = null
    }

    private fun report() {
        val coords = coordinates?.takeIf { it.isAttached } ?: return
        val size = coords.size
        val radiusPx = with(requireDensity()) { cornerRadius.toPx() }
        state.update(
            key = this,
            bounds = GlassBounds(
                center = coords.positionInRoot() + Offset(size.width / 2f, size.height / 2f),
                halfSize = Size(size.width / 2f * scale, size.height / 2f * scale),
                cornerRadius = radiusPx * scale,
                tint = tint,
            ),
        )
    }
}
