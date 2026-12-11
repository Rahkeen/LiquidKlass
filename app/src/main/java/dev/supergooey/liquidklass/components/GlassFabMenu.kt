package dev.supergooey.liquidklass.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import dev.supergooey.liquidklass.glass.GlassAppearance
import dev.supergooey.liquidklass.glass.GlassCorners
import dev.supergooey.liquidklass.glass.GlassGroup
import dev.supergooey.liquidklass.glass.GlassScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The FAB's closed size. Whatever the size, it morphs into the same 56dp
 * [GlassFabMenuDefaults.CloseButtonSize] circle, anchored to its top-end
 * corner, which is where the items come out of.
 */
enum class GlassFabSize(val containerSize: Dp, val corner: Dp, val iconSize: Dp) {
    Baseline(56.dp, 16.dp, 24.dp),
    Medium(80.dp, 20.dp, 28.dp),
    Large(96.dp, 28.dp, 36.dp),
}

/**
 * Container colors tint the glass; content colors go on top. The FAB's
 * container deepens to [closeContainerColor] as it turns into the close
 * button, like M3's FAB menu.
 */
@Immutable
data class GlassFabMenuColors(
    val fabContainerColor: Color,
    val fabContentColor: Color,
    val closeContainerColor: Color,
    val closeContentColor: Color,
    val itemContainerColor: Color,
    val itemContentColor: Color,
)

object GlassFabMenuDefaults {
    // M3 FAB menu metrics (FabMenuBaselineTokens).
    val CloseButtonSize = 56.dp
    val CloseButtonCorner = CloseButtonSize / 2
    val CloseIconSize = 20.dp
    val ItemHeight = 56.dp
    val ItemCorner = ItemHeight / 2
    val ItemLeadingPadding = 24.dp
    val ItemTrailingPadding = 24.dp
    val ItemIconSize = 24.dp
    val ItemIconLabelSpacing = 8.dp

    /** Close button to the bottom item. */
    val CloseButtonGap = 8.dp

    /** Between items. Tight: anything past 2 * 4dp of merge radius fuses them. */
    val ItemGap = 4.dp

    /** Every pressed piece squishes into the same small-cornered rect, as in the media controls. */
    val PressedCorner = 16.dp

    /** How far a pressed item widens, toward the leading edge (the trailing edge stays put). */
    val ItemPressGrowth = 12.dp

    /** How far the pressed FAB / close button grows, about its center. */
    val FabPressGrowth = 8.dp

    /**
     * How far a pressed piece reaches for its neighbors while the press is
     * leading. Two shapes `gap` apart bridge past 2 * gap: comfortably past
     * the 4dp item gap, and just past the close button's 8dp gap, so a press
     * blobs into the pieces next to it and then pinches off once held.
     */
    val PressMergeRadius = 20.dp

    /**
     * Scales how strongly `press - shove` (how far the press leads its lagging
     * twin) turns into reach. That difference peaks around 0.5, so 2 lets the
     * reach hit [PressMergeRadius] at the peak.
     */
    const val PressReachGain = 2f

    /**
     * How far a traveling item reaches to blob, at the midpoint of its trip.
     * Smaller than the media controls' 40dp: the stack's gaps are only
     * 4dp, so a big radius would keep everything fused long after it's
     * landed.
     */
    val TravelMergeRadius = 24.dp

    /**
     * The fraction of an item's collapse spent sliding before it starts to
     * shrink, so it's still full-size when it blobs into the close button.
     * Opening, the same remap means it's full-size by 65% of the way out.
     */
    const val ShrinkDelay = 0.35f

    /**
     * The fraction of an item's expansion it travels as a circle before it
     * widens into a pill, the opening counterpart of [ShrinkDelay]. By then
     * the bead has (mostly) pinched off from its neighbors, so the pill
     * unrolls as its own shape instead of smearing the goo sideways.
     */
    const val WidenDelay = 0.6f

    /**
     * The fraction of an item's collapse over which its icon and label fade
     * out: gone before it starts blobbing. Opening, they fade in only over the
     * last 20%, after it's pinched off and widened.
     */
    const val ContentFadeEnd = 0.2f

    /** Delay between consecutive items launching: bottom first out, top first in. */
    const val StaggerDelayMillis = 40L

    const val TintAlpha = 0.75f

    val Appearance = GlassAppearance()

    /** Bouncy out, calm in, as in the media controls. */
    fun expansionSpec(expanding: Boolean): AnimationSpec<Float> = spring(
        dampingRatio = if (expanding) Spring.DampingRatioLowBouncy else Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessLow,
        visibilityThreshold = 0.0001f,
    )

    /** Drives the lagging twin of a press. Same soft reactor spring as the media controls. */
    val ShoveStiffness = 60f
    const val ShoveDamping = 0.45f

    /**
     * An Add icon that turns 45° into an X as the FAB becomes the close
     * button. The bounce in [progress] makes it wiggle past the X and settle.
     * Fills whatever size the menu gives it (24dp → 20dp for the baseline FAB).
     */
    val AddToCloseIcon: @Composable (progress: () -> Float) -> Unit = { progress ->
        Icon(
            Icons.Filled.Add,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { rotationZ = 45f * progress() },
        )
    }

    @Composable
    fun primaryColors() = with(MaterialTheme.colorScheme) {
        GlassFabMenuColors(
            fabContainerColor = primaryContainer,
            fabContentColor = onPrimaryContainer,
            closeContainerColor = primary,
            closeContentColor = onPrimary,
            itemContainerColor = primaryContainer,
            itemContentColor = onPrimaryContainer,
        )
    }

    @Composable
    fun secondaryColors() = with(MaterialTheme.colorScheme) {
        GlassFabMenuColors(
            fabContainerColor = secondaryContainer,
            fabContentColor = onSecondaryContainer,
            closeContainerColor = secondary,
            closeContentColor = onSecondary,
            itemContainerColor = secondaryContainer,
            itemContentColor = onSecondaryContainer,
        )
    }

    @Composable
    fun tertiaryColors() = with(MaterialTheme.colorScheme) {
        GlassFabMenuColors(
            fabContainerColor = tertiaryContainer,
            fabContentColor = onTertiaryContainer,
            closeContainerColor = tertiary,
            closeContentColor = onTertiary,
            itemContainerColor = tertiaryContainer,
            itemContentColor = onTertiaryContainer,
        )
    }
}

/** M3 allows 2–6 items. One per expansion driver. */
private const val MaxItems = 6

/**
 * Receiver of [GlassFabMenu]'s content: what a [GlassFabMenuItem] needs from
 * its menu (the shared glass group, its expansion driver, colors).
 */
@Stable
class GlassFabMenuScope internal constructor(
    internal val glassScope: GlassScope,
    internal val group: GlassGroup,
    internal val state: GlassFabMenuState,
    internal val expanded: Boolean,
    internal val onExpandedChange: (Boolean) -> Unit,
    internal val colors: GlassFabMenuColors,
    internal val appearance: GlassAppearance,
    internal val tintAlpha: Float,
    internal val travelMergeRadius: Dp,
    internal val pressMergeRadius: Dp,
)

/** The menu's animation drivers, shared by the menu's layout and its items. */
@Stable
internal class GlassFabMenuState {
    /** 0 = FAB, 1 = close button. Bouncy, so it overshoots past 1 opening. */
    val checkedProgress = Animatable(0f)

    /** Per item, bottom (0) to top: 0 = tucked behind the close button, 1 = in its slot. */
    val expansions = List(MaxItems) { Animatable(0f) }

    /** How many items the layout last measured, for the top-first closing order. */
    var itemCount by mutableIntStateOf(0)

    fun expansionOf(index: Int): Float = expansions.getOrNull(index)?.value ?: 0f
}

/**
 * Tags an item for the menu's layout. The layout writes the item's [index]
 * (its position in the stack, which the item can't know on its own) and
 * reads its [press] to widen it.
 */
private class GlassFabMenuItemSlot {
    var index by mutableIntStateOf(-1)
    val press = Animatable(0f)
    val shove = Animatable(0f)
}

/**
 * A liquid-glass M3 Expressive FAB menu. A tinted glass FAB morphs into a 56dp
 * circular close button, and the [GlassFabMenuItem]s goo out of its top:
 * each one grows out of the button as a bead, travels up still bridged to
 * the button and the item below it, pinches off, then unrolls toward the
 * leading edge into a labeled pill. Out bottom first on a bouncy spring, in
 * top first on a calm one, where they blob back into the button and shrink
 * away. Every piece shares one [GlassGroup].
 *
 * The menu's size is the fully expanded stack's, so place it with a
 * bottom-end alignment: the FAB stays put and the items grow upward. Items
 * are trailing-aligned and mirror in RTL.
 */
@Composable
fun GlassScope.GlassFabMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    colors: GlassFabMenuColors = GlassFabMenuDefaults.primaryColors(),
    fabSize: GlassFabSize = GlassFabSize.Baseline,
    appearance: GlassAppearance = GlassFabMenuDefaults.Appearance,
    travelMergeRadius: Dp = GlassFabMenuDefaults.TravelMergeRadius,
    pressMergeRadius: Dp = GlassFabMenuDefaults.PressMergeRadius,
    tintAlpha: Float = GlassFabMenuDefaults.TintAlpha,
    staggerDelayMillis: Long = GlassFabMenuDefaults.StaggerDelayMillis,
    fabIcon: @Composable (progress: () -> Float) -> Unit = GlassFabMenuDefaults.AddToCloseIcon,
    content: @Composable GlassFabMenuScope.() -> Unit,
) {
    val group = remember { GlassGroup(mergeRadius = 0.dp) }
    val state = remember { GlassFabMenuState() }
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val stableOnExpandedChange = remember { { value: Boolean -> currentOnExpandedChange(value) } }

    BackHandler(enabled = expanded) { stableOnExpandedChange(false) }

    LaunchedEffect(expanded) {
        val target = if (expanded) 1f else 0f
        val spec = GlassFabMenuDefaults.expansionSpec(expanded)
        launch { state.checkedProgress.animateTo(target, spec) }
        val count = state.itemCount
        state.expansions.forEachIndexed { i, expansion ->
            // Bottom first out, top first in.
            val order = if (expanded) i else (count - 1 - i).coerceAtLeast(0)
            // Only items still sitting at their start wait their turn. One a
            // re-tap catches mid-flight turns around right away, keeping its
            // velocity, instead of freezing for its stagger.
            val waiting = abs(expansion.value - (1f - target)) < 0.05f
            launch {
                if (waiting) delay(order * staggerDelayMillis)
                expansion.animateTo(target, spec)
            }
        }
    }

    val scope = remember(
        this, group, state, expanded, colors, appearance, tintAlpha, travelMergeRadius, pressMergeRadius,
    ) {
        GlassFabMenuScope(
            glassScope = this,
            group = group,
            state = state,
            expanded = expanded,
            onExpandedChange = stableOnExpandedChange,
            colors = colors,
            appearance = appearance,
            tintAlpha = tintAlpha,
            travelMergeRadius = travelMergeRadius,
            pressMergeRadius = pressMergeRadius,
        )
    }

    Layout(
        modifier = modifier,
        content = {
            scope.content()
            // Last, so its content draws over the tucked items'.
            GlassToggleFab(
                expanded = expanded,
                onClick = { stableOnExpandedChange(!expanded) },
                progress = state.checkedProgress,
                fabSize = fabSize,
                colors = colors,
                tintAlpha = tintAlpha,
                group = group,
                appearance = appearance,
                pressMergeRadius = pressMergeRadius,
                icon = fabIcon,
            )
        },
    ) { measurables, _ ->
        val fab = measurables.last()
        val items = measurables.dropLast(1).take(MaxItems)
        if (state.itemCount != items.size) state.itemCount = items.size

        val itemHeight = GlassFabMenuDefaults.ItemHeight.roundToPx()
        val itemStep = itemHeight + GlassFabMenuDefaults.ItemGap.roundToPx()
        val closeGap = GlassFabMenuDefaults.CloseButtonGap.roundToPx()
        val pressGrowth = GlassFabMenuDefaults.ItemPressGrowth.toPx()
        val fabSlot = fabSize.containerSize.roundToPx()

        val fabPlaceable = fab.measure(Constraints.fixed(fabSlot, fabSlot))

        // Each item's resting width hugs its content.
        val fullWidths = items.map { it.maxIntrinsicWidth(itemHeight).coerceAtLeast(itemHeight) }
        // Sized to the fully expanded stack, so it doesn't resize as items
        // move. Overshoot and press growth just place outside it.
        val width = maxOf(fabSlot, fullWidths.maxOrNull() ?: 0)
        val stackHeight = if (items.isEmpty()) 0 else closeGap + itemHeight + (items.size - 1) * itemStep
        // The close button sits at the top-end of the FAB's slot, so this is
        // also its top: where tucked items sit, and the stack's floor.
        val fabTop = stackHeight

        val itemPlaceables = items.mapIndexed { i, measurable ->
            val slot = measurable.layoutId as? GlassFabMenuItemSlot
            if (slot != null && slot.index != i) slot.index = i
            val e = state.expansions[i].value
            // Travels as a circle, then unrolls into a pill. Clamped: the
            // bounce overshoots vertically, never wider than the content.
            val widen = ((e - GlassFabMenuDefaults.WidenDelay) / (1f - GlassFabMenuDefaults.WidenDelay))
                .coerceIn(0f, 1f)
            val press = slot?.press?.value?.coerceAtLeast(0f) ?: 0f
            val w = (lerp(itemHeight.toFloat(), fullWidths[i].toFloat(), widen) + press * pressGrowth).roundToInt()
            measurable.measure(Constraints.fixed(w, itemHeight))
        }

        layout(width, fabTop + fabSlot) {
            itemPlaceables.forEachIndexed { i, placeable ->
                // Tucked (e = 0): exactly behind the close button. Out
                // (e = 1): its slot in the stack. e past 1 flings it higher.
                val e = state.expansions[i].value.coerceAtLeast(0f)
                val rise = closeGap + itemHeight + i * itemStep
                placeable.placeRelative(width - placeable.width, fabTop - (e * rise).roundToInt())
            }
            // Last, so it's on top for touches while items are tucked behind it.
            fabPlaceable.placeRelative(width - fabSlot, fabTop)
        }
    }
}

/**
 * A menu item: a 56dp glass pill with an icon and a label, hugging its
 * content. It comes out of the close button as a circle and unrolls into
 * the pill; pressed, it squishes toward [GlassFabMenuDefaults.PressedCorner],
 * widens toward the leading edge, and reaches for its neighbors.
 */
@Composable
fun GlassFabMenuScope.GlassFabMenuItem(
    onClick: () -> Unit,
    text: @Composable () -> Unit,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slot = remember { GlassFabMenuItemSlot() }
    val index = slot.index
    val e = state.expansionOf(index)
    val collapse = 1f - e
    val shrink = ((collapse - GlassFabMenuDefaults.ShrinkDelay) / (1f - GlassFabMenuDefaults.ShrinkDelay))
        .coerceIn(0f, 1f)
    val contentAlpha = (1f - collapse / GlassFabMenuDefaults.ContentFadeEnd).coerceIn(0f, 1f)
    // Swells mid-trip only, so the bead stays bridged to the button and the
    // item below while it travels, and pinches off before it lands.
    val travel = (4f * e * collapse).coerceIn(0f, 1f)
    val out = expanded && contentAlpha > 0f

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    PressSpring(
        interactionSource = interactionSource,
        press = slot.press,
        spatialSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        shove = slot.shove,
        shoveSpec = spring(GlassFabMenuDefaults.ShoveDamping, GlassFabMenuDefaults.ShoveStiffness),
    )
    val squish by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    )
    val reach = pressMergeRadius *
        ((slot.press.value - slot.shove.value) * GlassFabMenuDefaults.PressReachGain).coerceIn(0f, 1f)

    val count = state.itemCount
    val isTop = index == count - 1
    val semantics = when {
        !out -> Modifier.clearAndSetSemantics {}
        // Lets screen reader users close the menu from its far end, as in
        // the M3 sample.
        isTop -> Modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction("Close menu") {
                    onExpandedChange(false)
                    true
                },
            )
        }
        else -> Modifier
    }

    with(glassScope) {
        Box(
            modifier = modifier
                .layoutId(slot)
                .glass(
                    corners = GlassCorners(lerp(GlassFabMenuDefaults.ItemCorner, GlassFabMenuDefaults.PressedCorner, squish)),
                    tint = colors.itemContainerColor.copy(alpha = tintAlpha),
                    group = group,
                    scale = 1f - shrink,
                    appearance = appearance,
                    mergeRadius = maxOf(travelMergeRadius * travel, reach),
                )
                // After .glass, so it fades the content drawn on the glass.
                .graphicsLayer { alpha = contentAlpha }
                .then(semantics)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = out,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.CenterEnd,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colors.itemContentColor,
                LocalTextStyle provides MaterialTheme.typography.titleMedium,
            ) {
                // Measured unbounded and kept trailing: while the glass is
                // still a circle, the content spills past its leading edge
                // (faded out) instead of getting squashed.
                Row(
                    modifier = Modifier
                        .wrapContentWidth(Alignment.End, unbounded = true)
                        .padding(
                            start = GlassFabMenuDefaults.ItemLeadingPadding,
                            end = GlassFabMenuDefaults.ItemTrailingPadding,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(GlassFabMenuDefaults.ItemIconLabelSpacing),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(GlassFabMenuDefaults.ItemIconSize), contentAlignment = Alignment.Center) {
                        icon()
                    }
                    text()
                }
            }
        }
    }
}

/**
 * The FAB that turns into the close button. Its layout size stays the FAB
 * slot; the glass inside shrinks to the 56dp circle anchored top-end, deepens
 * its tint, and turns its icon.
 */
@Composable
private fun GlassScope.GlassToggleFab(
    expanded: Boolean,
    onClick: () -> Unit,
    progress: Animatable<Float, *>,
    fabSize: GlassFabSize,
    colors: GlassFabMenuColors,
    tintAlpha: Float,
    group: GlassGroup,
    appearance: GlassAppearance,
    pressMergeRadius: Dp,
    icon: @Composable (progress: () -> Float) -> Unit,
) {
    val press = remember { Animatable(0f) }
    val shove = remember { Animatable(0f) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    PressSpring(
        interactionSource = interactionSource,
        press = press,
        spatialSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        shove = shove,
        shoveSpec = spring(GlassFabMenuDefaults.ShoveDamping, GlassFabMenuDefaults.ShoveStiffness),
    )
    val squish by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    )

    val p = progress.value
    val pc = p.coerceIn(0f, 1f)
    // Unclamped: the opening bounce carries the corner (and size) a little
    // past the circle and back. The shader clamps radii to a stadium.
    val restCorner = lerp(fabSize.corner, GlassFabMenuDefaults.CloseButtonCorner, p)
    val corner = lerp(restCorner, GlassFabMenuDefaults.PressedCorner, squish)
    val tint = lerp(colors.fabContainerColor, colors.closeContainerColor, pc).copy(alpha = tintAlpha)
    val contentColor = lerp(colors.fabContentColor, colors.closeContentColor, pc)
    val reach = pressMergeRadius *
        ((press.value - shove.value) * GlassFabMenuDefaults.PressReachGain).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .layout { measurable, constraints ->
                val slot = fabSize.containerSize.roundToPx()
                val size = lerp(fabSize.containerSize.toPx(), GlassFabMenuDefaults.CloseButtonSize.toPx(), progress.value)
                    .coerceAtLeast(0f)
                val grow = press.value.coerceAtLeast(0f) * GlassFabMenuDefaults.FabPressGrowth.toPx()
                val outer = (size + grow).roundToInt()
                val placeable = measurable.measure(Constraints.fixed(outer, outer))
                layout(slot, slot) {
                    // Anchored top-end; press growth spreads about the center.
                    placeable.placeRelative(
                        x = (slot - size - grow / 2f).roundToInt(),
                        y = (-grow / 2f).roundToInt(),
                    )
                }
            }
            .glass(
                corners = GlassCorners(corner),
                tint = tint,
                group = group,
                appearance = appearance,
                mergeRadius = reach,
            )
            .semantics {
                contentDescription = "Toggle menu"
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Box(
                Modifier.layout { measurable, _ ->
                    val s = lerp(fabSize.iconSize, GlassFabMenuDefaults.CloseIconSize, progress.value.coerceIn(0f, 1f))
                        .roundToPx()
                    val placeable = measurable.measure(Constraints.fixed(s, s))
                    layout(s, s) { placeable.place(0, 0) }
                },
            ) {
                icon { progress.value }
            }
        }
    }
}
