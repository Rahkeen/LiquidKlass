package dev.supergooey.liquidklass.scenes

import androidx.compose.runtime.Composable

/** Every prototype scene reachable from the landing screen. Add new ones here. */
enum class Scene(
    val title: String,
    val description: String,
    val content: @Composable () -> Unit,
) {
    ToolbarComparison(
        title = "Floating Toolbar",
        description = "Material3 floating toolbar vs. the glass remake, stacked over the image grid.",
        content = { ToolbarComparisonScene() },
    ),
    Slider(
        title = "Slider",
        description = "Glass slider on a translucent card over the image grid.",
        content = { SliderScene() },
    ),
}
