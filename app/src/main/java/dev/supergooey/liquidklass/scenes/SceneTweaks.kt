package dev.supergooey.liquidklass.scenes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

// Shared bits of the scenes' tweaks sheets.

/** Theme seed colors. Null uses the wallpaper's dynamic colors. */
internal val Seeds: List<Color?> = listOf(
    null,
    Color(0xFF4285F4), // blue
    Color(0xFF009688), // teal
    Color(0xFF4CAF50), // green
    Color(0xFFFFC107), // amber
    Color(0xFFFF7043), // coral
    Color(0xFFE91E63), // pink
    Color(0xFF7E57C2), // purple
)

/** M3's default drag handle: 4dp tall with 22dp above and below. */
internal val DragHandleHeight = 48.dp

private val SwatchSize = 40.dp

/**
 * A row of color swatches. The first is the wallpaper's dynamic primary,
 * marked with a wallpaper icon. The selected swatch gets an outline ring.
 */
@Composable
internal fun SeedSelector(
    seed: Color?,
    dark: Boolean,
    onSeedChange: (Color?) -> Unit,
) {
    val context = LocalContext.current
    val wallpaper = remember(dark) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Seeds.forEach { color ->
            val selected = color == seed
            Box(
                modifier = Modifier
                    .size(SwatchSize)
                    .clip(CircleShape)
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSeedChange(color) },
                    )
                    .semantics {
                        contentDescription = if (color == null) "Wallpaper colors" else "Seed color"
                    }
                    .then(
                        if (selected) {
                            Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .padding(if (selected) 6.dp else 0.dp)
                    .background(color ?: wallpaper.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (color == null) {
                    Icon(
                        Icons.Filled.Wallpaper,
                        contentDescription = null,
                        tint = wallpaper.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
