package dev.supergooey.liquidklass.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingToolbarColors
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.supergooey.liquidklass.R
import dev.supergooey.liquidklass.glass.GlassGroup
import dev.supergooey.liquidklass.glass.GlassScope
import kotlin.math.roundToInt

// Mirror M3's FloatingToolbar metrics so the glass toolbar lines up 1:1 with
// HorizontalFloatingToolbar. Both are internal to material3, hence the copies:
// the component box is as tall as a medium fab (FabSizeRange.endInclusive) so
// the pill sits centered in it, and ToolbarToFabGap separates pill from fab.
private val ToolbarWithFabSize = 80.dp
private val ToolbarToFabGap = 8.dp

// Material3's regular FAB corner radius, not a full circle.
private val FabCornerRadius = 16.dp

// How strongly the container colors tint the glass (0 = clear glass).
private const val GlassTintAlpha = 0.75f

// The pill+fab group's merge radius at rest, and how much it swells mid-flight.
private val RestingMergeRadius = 22.dp
private val BlobMergeBoost = 8.dp

/**
 * Glass remake of M3 Expressive's HorizontalFloatingToolbar with a trailing
 * FAB. The pill and FAB are one [GlassGroup], so they blob together as the FAB
 * retracts into the pill.
 *
 * @param progress 0 = FAB fully out beside the pill, 1 = FAB fully tucked
 * into the pill. Drive it with a spring; the group's merge radius swells
 * mid-flight from it for the blob effect.
 * @param onToggleFab invoked by the first (Home) button.
 * @param colors same as M3's toolbar: container colors become the glass
 * tints (at [GlassTintAlpha]), content colors the icons on top. Both come
 * from the color scheme, so they follow light/dark theme.
 */
@Composable
fun GlassScope.GlassHorizontalFloatingToolbar(
    progress: Float,
    onToggleFab: () -> Unit,
    modifier: Modifier = Modifier,
    colors: FloatingToolbarColors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
) {
    // Shrinking (and fading) lags behind the slide so the fab's glass shape
    // stays full-size while sliding toward the pill, giving mergeRadius time
    // to blob the two shapes together before the fab shape shrinks away.
    val shrinkDelay = 0.35f
    val shrinkProgress = ((progress - shrinkDelay) / (1f - shrinkDelay)).coerceIn(0f, 1f)

    // The pill and fab blob together via mergeRadius while they're approaching
    // each other, settling back to a tighter radius once fully joined or apart.
    val group = remember { GlassGroup(mergeRadius = RestingMergeRadius) }
    val blobBoost = (4f * progress * (1f - progress)).coerceIn(0f, 1f)
    SideEffect { group.mergeRadius = RestingMergeRadius + BlobMergeBoost * blobBoost }

    Row(
        modifier = modifier.height(ToolbarWithFabSize),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Main Content. Sized to match M3's HorizontalFloatingToolbar: a
        // ContainerSize-tall pill carrying 8dp of content padding. The
        // ToolbarToFabGap separating it from the fab belongs to the fab's slot
        // below, so it collapses along with the fab.
        Row(
            modifier = Modifier
                .height(FloatingToolbarDefaults.ContainerSize)
                .glass(
                    cornerRadius = 999.dp,
                    tint = colors.toolbarContainerColor.copy(alpha = GlassTintAlpha),
                    group = group,
                )
                // After .glass so it's recorded with the content the glass
                // overlay draws (clipping the ripples), not applied in place.
                .clip(CircleShape)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Nothing above provides a content color (there's no Surface; the
            // glass is drawn separately), so without this the icons fall back
            // to black and vanish against the dark-theme tint.
            CompositionLocalProvider(LocalContentColor provides colors.toolbarContentColor) {
                IconButton(onClick = onToggleFab) {
                    Icon(
                        painter = painterResource(R.drawable.ic_home),
                        contentDescription = "Home",
                    )
                }
                IconButton(onClick = {}) {
                    Icon(
                        painter = painterResource(R.drawable.ic_person),
                        contentDescription = "Profile",
                    )
                }
                IconButton(onClick = {}) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = "Search",
                    )
                }
                IconButton(onClick = {}) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chat),
                        contentDescription = "Chat",
                    )
                }
            }
        }

        // Fab
        FloatingActionButton(
            modifier = Modifier
                // The fab slides left into the pill as it retracts, and its
                // layout slot (gap included) collapses by the same amount. The
                // Row's width shrinks with it, so whoever centers the toolbar
                // keeps the whole thing centered through the animation instead
                // of leaving a fab-shaped hole on the right.
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val gap = ToolbarToFabGap.toPx()
                    val travel = placeable.width + gap
                    val slotWidth = ((1f - progress) * travel).roundToInt().coerceAtLeast(0)
                    // Ends at -placeable.width: tucked behind the pill's right
                    // edge, where mergeRadius can swallow it.
                    val fabX = (gap - progress * travel).roundToInt()
                    layout(slotWidth, placeable.height) {
                        placeable.placeRelative(fabX, 0)
                    }
                }
                // Shrinks the glass shape with `shrinkProgress`, delayed
                // relative to the slide, while the fab itself just fades.
                .glass(
                    cornerRadius = FabCornerRadius,
                    tint = colors.fabContainerColor.copy(alpha = GlassTintAlpha),
                    group = group,
                    scale = 1f - shrinkProgress,
                )
                .graphicsLayer {
                    alpha = 1f - shrinkProgress
                },
            onClick = {},
            containerColor = Color.Transparent,
            contentColor = colors.fabContentColor,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp,
            ),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = "Add"
            )
        }
    }
}
