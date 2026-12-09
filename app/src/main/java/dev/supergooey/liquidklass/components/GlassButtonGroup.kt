package dev.supergooey.liquidklass.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButtonColors
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.supergooey.liquidklass.glass.GlassAppearance
import dev.supergooey.liquidklass.glass.GlassCorners
import dev.supergooey.liquidklass.glass.GlassGroup
import dev.supergooey.liquidklass.glass.GlassScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The two M3 Expressive button group types.
 *
 * - [Standard]: separate round buttons 12dp apart. A pressed button widens and
 *   squeezes its neighbors, and flattens its corners.
 * - [Connected]: segmented-style buttons 2dp apart, with fully rounded outer
 *   corners and small inner ones. Pressing tightens the inner corners and
 *   selecting rounds the button off completely. The width stays fixed.
 */
enum class GlassButtonGroupType { Standard, Connected }

/**
 * Metrics copied from M3's small (40dp) button group tokens, except the press
 * stretch, which is pushed further than M3's for a more liquid feel.
 */
object GlassButtonGroupDefaults {
    val Height = 40.dp
    val StandardSpacing = 12.dp
    val ConnectedSpacing = 2.dp

    /** ToggleButton's small padding, for text-only buttons. */
    val ContentPadding = PaddingValues(horizontal = 16.dp)

    /** What M3's toggleableItem uses for a button with a leading icon. */
    val ButtonWithIconContentPadding = PaddingValues(start = 16.dp, end = 24.dp)

    /**
     * How far a pressed standard button grows, as a fraction of its width.
     * M3 uses 0.15.
     */
    const val ExpandedRatio = 0.35f

    /**
     * The most a pressed button can take from each neighbor. M3 uses the
     * neighbor's end padding (24dp for an icon button), which caps the
     * stretch well before [ExpandedRatio] does.
     */
    val CompressionLimit = 40.dp

    // Standard group: ToggleButtonDefaults' small shapes (round at rest).
    val PressedCorner = 8.dp
    val CheckedCorner = 12.dp

    // Connected group: inner corners between neighboring buttons.
    val InnerCorner = 8.dp
    val PressedInnerCorner = 4.dp

    // Tint strength of the container colors over the glass.
    const val TintAlpha = 0.35f
    const val CheckedTintAlpha = 0.85f

    /**
     * How far a fully pressed standard button reaches to blob with its
     * neighbors. Two shapes `gap` apart only bridge once the radius passes
     * 2 * gap, so this is a bit past twice [StandardSpacing]: enough for a
     * pinched bridge without fusing the row into one bar.
     */
    val PressMergeRadius = 26.dp

    /** A gentler bend than the toolbar default, sized for 40dp-tall buttons. */
    val Appearance = GlassAppearance(
        bevelWidth = 14.dp,
        extrusion = 6.dp,
        strength = 40f,
        aberration = 12f,
        blurRadius = 6.dp
    )
}

/**
 * Glass remake of M3 Expressive's button group: a row of toggle buttons whose
 * glass shapes share one [GlassGroup], so the whole row renders in one pass
 * and can blob together at the seams: always, via [mergeRadius], or only
 * around a pressed button, via [pressMergeRadius].
 *
 * Selection works like M3: each button is a toggle, and the caller decides
 * whether it's single-select (pass [Role.RadioButton] and check exactly one)
 * or multi-select.
 *
 * Without a fixed width the buttons take their content width. With one (e.g.
 * `fillMaxWidth`), they share it equally.
 *
 * @param checked one entry per button.
 * @param expandedRatio how far a pressed button grows, as a fraction of its
 * width, squeezing its neighbors to make room.
 * @param compressionLimit the most a pressed button can take from each
 * neighbor.
 * @param colors container colors tint the glass (at
 * [GlassButtonGroupDefaults.TintAlpha] / [GlassButtonGroupDefaults.CheckedTintAlpha]);
 * content colors go to the content on top.
 * @param mergeRadius how far apart neighboring buttons blob together. 0 keeps
 * the seams crisp.
 * @param pressMergeRadius how far a pressed button reaches to blob with its
 * neighbors. It follows the press spring, so bridges grow toward the
 * neighbors on press, then thin out and snap on release.
 * @param item the content of the button at `index`, usually an icon and a label.
 */
@Composable
fun GlassScope.GlassButtonGroup(
    checked: List<Boolean>,
    onCheckedChange: (index: Int, checked: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    type: GlassButtonGroupType = GlassButtonGroupType.Standard,
    role: Role = Role.Checkbox,
    expandedRatio: Float =
        if (type == GlassButtonGroupType.Standard) GlassButtonGroupDefaults.ExpandedRatio else 0f,
    compressionLimit: Dp = GlassButtonGroupDefaults.CompressionLimit,
    colors: ToggleButtonColors = ToggleButtonDefaults.colors(),
    appearance: GlassAppearance = GlassButtonGroupDefaults.Appearance,
    mergeRadius: Dp = 0.dp,
    pressMergeRadius: Dp =
        if (type == GlassButtonGroupType.Standard) GlassButtonGroupDefaults.PressMergeRadius else 0.dp,
    contentPadding: PaddingValues = GlassButtonGroupDefaults.ContentPadding,
    item: @Composable RowScope.(index: Int) -> Unit,
) {
    val count = checked.size
    val spatialSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val group = remember { GlassGroup(mergeRadius) }
    SideEffect { group.mergeRadius = mergeRadius }

    // 0 = at rest, 1 = fully expanded. Read only during measure, so a press
    // re-lays out the row without recomposing it.
    val expansions = remember(count) { List(count) { Animatable(0f) } }
    val spacing = when (type) {
        GlassButtonGroupType.Standard -> GlassButtonGroupDefaults.StandardSpacing
        GlassButtonGroupType.Connected -> GlassButtonGroupDefaults.ConnectedSpacing
    }

    Layout(
        modifier = modifier,
        content = {
            for (index in 0 until count) {
                GlassGroupButton(
                    index = index,
                    count = count,
                    checked = checked[index],
                    onCheckedChange = { onCheckedChange(index, it) },
                    type = type,
                    role = role,
                    colors = colors,
                    appearance = appearance,
                    group = group,
                    expansion = expansions[index],
                    pressMergeRadius = pressMergeRadius,
                    spatialSpec = spatialSpec,
                    contentPadding = contentPadding,
                    content = { item(index) },
                )
            }
        },
    ) { measurables, constraints ->
        val spacingPx = spacing.roundToPx()
        val totalSpacing = spacingPx * (count - 1).coerceAtLeast(0)
        val height = GlassButtonGroupDefaults.Height.roundToPx()
        val intrinsic = IntArray(count) { measurables[it].maxIntrinsicWidth(height) }

        // A fixed group width wider than the content is shared equally.
        val fillWidth = constraints.minWidth - totalSpacing
        val base = if (count > 0 && fillWidth > intrinsic.sum()) {
            IntArray(count) { maxOf(fillWidth / count, intrinsic[it]) }
        } else {
            intrinsic
        }

        // Each expanding button takes its growth from its neighbors, at most
        // compressionLimit from each, so the group's width never changes.
        val widths = base.copyOf()
        val limit = compressionLimit.toPx()
        if (count > 1) {
            for (i in 0 until count) {
                val t = expansions[i].value
                if (t == 0f) continue
                val prev = i - 1
                val next = i + 1
                when (i) {
                    0, count - 1 -> {
                        val neighbor = if (i == 0) next else prev
                        val growth = (t * min(expandedRatio * base[i], limit)).roundToInt()
                        widths[neighbor] -= growth
                        widths[i] += growth
                    }
                    else -> {
                        val growth = (t * min(expandedRatio * base[i] / 2f, limit)).roundToInt()
                        widths[prev] -= growth
                        widths[next] -= growth
                        widths[i] += growth * 2
                    }
                }
            }
        }

        val placeables = measurables.mapIndexed { i, measurable ->
            val w = widths[i].coerceAtLeast(0)
            measurable.measure(constraints.copy(minWidth = w, maxWidth = w, minHeight = height, maxHeight = height))
        }
        val width = (placeables.sumOf { it.width } + totalSpacing)
            .coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(width, height) {
            var x = 0
            for (placeable in placeables) {
                placeable.placeRelative(x, 0)
                x += placeable.width + spacingPx
            }
        }
    }
}

@Composable
private fun GlassScope.GlassGroupButton(
    index: Int,
    count: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    type: GlassButtonGroupType,
    role: Role,
    colors: ToggleButtonColors,
    appearance: GlassAppearance,
    group: GlassGroup,
    expansion: Animatable<Float, *>,
    pressMergeRadius: Dp,
    spatialSpec: AnimationSpec<Float>,
    contentPadding: PaddingValues,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    LaunchedEffect(interactionSource, expansion) {
        interactionSource.interactions
            .scan(emptySet<PressInteraction.Press>()) { presses, interaction ->
                when (interaction) {
                    is PressInteraction.Press -> presses + interaction
                    is PressInteraction.Release -> presses - interaction.press
                    is PressInteraction.Cancel -> presses - interaction.press
                    else -> presses
                }
            }
            .map { it.isNotEmpty() }
            .distinctUntilChanged()
            .collectLatest { isPressed ->
                if (isPressed) {
                    // Launched in the effect's scope, not this collector's,
                    // so a release doesn't cancel it: the release below waits
                    // on its progress, then takes over the Animatable.
                    launch { expansion.animateTo(1f, spatialSpec) }
                } else {
                    // Like M3: let a quick tap get most of the way out before
                    // springing back, so even a short press shows the bump.
                    snapshotFlow { expansion.value }.first { it > 0.75f }
                    expansion.animateTo(0f, spatialSpec)
                }
            }
    }

    val full = GlassButtonGroupDefaults.Height / 2
    val target = targetCorners(type, index, count, pressed, checked, full)
    val dpSpec = MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
    // The spring can overshoot below 0; the shader clamps each radius.
    val topStart by animateDpAsState(target.topStart, dpSpec)
    val topEnd by animateDpAsState(target.topEnd, dpSpec)
    val bottomEnd by animateDpAsState(target.bottomEnd, dpSpec)
    val bottomStart by animateDpAsState(target.bottomStart, dpSpec)
    val corners = GlassCorners(topStart, topEnd, bottomEnd, bottomStart)

    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val tint by animateColorAsState(
        targetValue = if (checked) {
            colors.checkedContainerColor.copy(alpha = GlassButtonGroupDefaults.CheckedTintAlpha)
        } else {
            colors.containerColor.copy(alpha = GlassButtonGroupDefaults.TintAlpha)
        },
        animationSpec = effectsSpec,
    )
    val contentColor by animateColorAsState(
        targetValue = if (checked) colors.checkedContentColor else colors.contentColor,
        animationSpec = effectsSpec,
    )

    Box(
        modifier = Modifier
            .height(GlassButtonGroupDefaults.Height)
            .glass(
                corners = corners,
                tint = tint,
                group = group,
                appearance = appearance,
                // Rides the same spring as the widening, undershoot clamped.
                mergeRadius = pressMergeRadius * expansion.value.coerceAtLeast(0f),
            )
            // No ripple: the glass's own press response (shape morph,
            // widening, blobbing) is the indication.
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = null,
                role = role,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Always measured at its natural width and centered, so a squeezed
        // button's content spills evenly past both edges instead of being
        // crushed against one side.
        Row(
            modifier = Modifier
                .wrapContentWidth(unbounded = true)
                .padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // No Surface sits under the content (the glass draws separately),
            // so provide the content color and button text style ourselves.
            CompositionLocalProvider(
                LocalContentColor provides contentColor,
                LocalTextStyle provides MaterialTheme.typography.labelLarge,
            ) {
                content()
            }
        }
    }
}

/**
 * M3's shape for each state. Pressed wins over checked. [full] is half the
 * height, the stadium radius.
 */
private fun targetCorners(
    type: GlassButtonGroupType,
    index: Int,
    count: Int,
    pressed: Boolean,
    checked: Boolean,
    full: Dp,
): GlassCorners = when (type) {
    GlassButtonGroupType.Standard -> GlassCorners(
        when {
            pressed -> GlassButtonGroupDefaults.PressedCorner
            checked -> GlassButtonGroupDefaults.CheckedCorner
            else -> full
        }
    )
    GlassButtonGroupType.Connected -> {
        val inner = when {
            pressed -> GlassButtonGroupDefaults.PressedInnerCorner
            checked -> full
            else -> GlassButtonGroupDefaults.InnerCorner
        }
        val leading = index == 0
        val trailing = index == count - 1
        GlassCorners(
            topStart = if (leading) full else inner,
            topEnd = if (trailing) full else inner,
            bottomEnd = if (trailing) full else inner,
            bottomStart = if (leading) full else inner,
        )
    }
}
