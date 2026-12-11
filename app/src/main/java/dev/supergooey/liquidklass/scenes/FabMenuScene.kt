package dev.supergooey.liquidklass.scenes

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.supergooey.liquidklass.components.GlassFabMenu
import dev.supergooey.liquidklass.components.GlassFabMenuColors
import dev.supergooey.liquidklass.components.GlassFabMenuDefaults
import dev.supergooey.liquidklass.components.GlassFabMenuItem
import dev.supergooey.liquidklass.components.GlassFabSize
import dev.supergooey.liquidklass.glass.GlassScope
import dev.supergooey.liquidklass.ui.theme.LiquidKlassTheme
import kotlin.math.roundToInt

private enum class ColorSet(val label: String) { Primary("Primary"), Secondary("Secondary"), Tertiary("Tertiary") }

private data class MenuEntry(val label: String, val icon: ImageVector)

private val MenuEntries = listOf(
    // A photo-board app's "create" actions, most common nearest the FAB.
    MenuEntry("Pin", Icons.Filled.PushPin),
    MenuEntry("Collage", Icons.Filled.AutoAwesomeMosaic),
    MenuEntry("Collection", Icons.Filled.LibraryAdd),
    // Only shown with a bigger item count from the tweaks sheet.
    MenuEntry("Photo", Icons.Filled.PhotoCamera),
    MenuEntry("Link", Icons.Filled.Link),
    MenuEntry("Note", Icons.AutoMirrored.Filled.StickyNote2),
)

/** The tweaks sheet is hidden for now; flip this to bring it back. */
private const val ShowTweaks = false

/** The green from the seed swatches. */
private val SeedGreen = Color(0xFF4CAF50)

/** M3's FAB menu margin from the screen edges on compact windows. */
private val ScreenMargin = 16.dp

/**
 * The glass FAB menu at the bottom-end of the scrolling image grid, with a
 * tweaks sheet for theme, color set, FAB size, item count, direction, and the
 * motion knobs worth tuning by hand.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FabMenuScene() {
    var expanded by remember { mutableStateOf(false) }
    var seed by remember { mutableStateOf<Color?>(SeedGreen) }
    var dark by remember { mutableStateOf(false) }
    var colorSet by remember { mutableStateOf(ColorSet.Primary) }
    var fabSize by remember { mutableStateOf(GlassFabSize.Large) }
    var itemCount by remember { mutableIntStateOf(3) }
    var rtl by remember { mutableStateOf(false) }
    var travelMerge by remember { mutableFloatStateOf(GlassFabMenuDefaults.TravelMergeRadius.value) }
    var stagger by remember { mutableFloatStateOf(GlassFabMenuDefaults.StaggerDelayMillis.toFloat()) }

    val navBarHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Room for the sheet's peeking drag handle, when it's there.
    val sheetPeek = if (ShowTweaks) DragHandleHeight else 0.dp
    val content: @Composable () -> Unit = {
        FabMenuContent(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            colorSet = colorSet,
            fabSize = fabSize,
            itemCount = itemCount,
            rtl = rtl,
            travelMerge = travelMerge,
            stagger = stagger,
            bottomPadding = ScreenMargin + sheetPeek + navBarHeight,
        )
    }
    LiquidKlassTheme(darkTheme = dark, seedColor = seed) {
        if (!ShowTweaks) {
            content()
            return@LiquidKlassTheme
        }
        BottomSheetScaffold(
            sheetPeekHeight = DragHandleHeight + navBarHeight,
            sheetContent = {
                Spacer(Modifier.height(navBarHeight))
                TweaksSheet(
                    dark = dark,
                    onDarkChange = { dark = it },
                    seed = seed,
                    onSeedChange = { seed = it },
                    colorSet = colorSet,
                    onColorSetChange = { colorSet = it },
                    fabSize = fabSize,
                    onFabSizeChange = { fabSize = it },
                    itemCount = itemCount,
                    onItemCountChange = { itemCount = it },
                    rtl = rtl,
                    onRtlChange = { rtl = it },
                    travelMerge = travelMerge,
                    onTravelMergeChange = { travelMerge = it },
                    stagger = stagger,
                    onStaggerChange = { stagger = it },
                )
            },
        ) {
            content()
        }
    }
}

@Composable
private fun FabMenuContent(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    colorSet: ColorSet,
    fabSize: GlassFabSize,
    itemCount: Int,
    rtl: Boolean,
    travelMerge: Float,
    stagger: Float,
    bottomPadding: Dp,
) {
    val colors: GlassFabMenuColors = when (colorSet) {
        ColorSet.Primary -> GlassFabMenuDefaults.primaryColors()
        ColorSet.Secondary -> GlassFabMenuDefaults.secondaryColors()
        ColorSet.Tertiary -> GlassFabMenuDefaults.tertiaryColors()
    }
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        GlassScope(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                ImageGrid()

                GlassFabMenu(
                    expanded = expanded,
                    onExpandedChange = onExpandedChange,
                    colors = colors,
                    fabSize = fabSize,
                    travelMergeRadius = travelMerge.dp,
                    staggerDelayMillis = stagger.roundToInt().toLong(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = ScreenMargin, bottom = bottomPadding),
                ) {
                    MenuEntries.take(itemCount).forEach { entry ->
                        GlassFabMenuItem(
                            // Only the FAB opens and closes the menu for now.
                            onClick = {},
                            icon = { Icon(entry.icon, contentDescription = null) },
                            text = { Text(entry.label) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TweaksSheet(
    dark: Boolean,
    onDarkChange: (Boolean) -> Unit,
    seed: Color?,
    onSeedChange: (Color?) -> Unit,
    colorSet: ColorSet,
    onColorSetChange: (ColorSet) -> Unit,
    fabSize: GlassFabSize,
    onFabSizeChange: (GlassFabSize) -> Unit,
    itemCount: Int,
    onItemCountChange: (Int) -> Unit,
    rtl: Boolean,
    onRtlChange: (Boolean) -> Unit,
    travelMerge: Float,
    onTravelMergeChange: (Float) -> Unit,
    stagger: Float,
    onStaggerChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SwitchRow("Dark theme", dark, onDarkChange)
        SeedSelector(seed = seed, dark = dark, onSeedChange = onSeedChange)
        ChipRow(ColorSet.entries, colorSet, { it.label }, onColorSetChange)
        ChipRow(GlassFabSize.entries, fabSize, { it.name }, onFabSizeChange)
        ChipRow((2..6).toList(), itemCount, { "$it items" }, onItemCountChange)
        SwitchRow("Right-to-left", rtl, onRtlChange)
        LabeledSlider("Travel merge", "${travelMerge.roundToInt()}dp", travelMerge, onTravelMergeChange, 0f..48f)
        LabeledSlider("Stagger", "${stagger.roundToInt()}ms", stagger, onStaggerChange, 0f..120f)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach {
            FilterChip(selected = it == selected, onClick = { onSelect(it) }, label = { Text(label(it)) })
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    range: ClosedFloatingPointRange<Float>,
) {
    Column {
        Row {
            Text(text = label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(text = valueLabel, style = MaterialTheme.typography.bodyMedium)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}
