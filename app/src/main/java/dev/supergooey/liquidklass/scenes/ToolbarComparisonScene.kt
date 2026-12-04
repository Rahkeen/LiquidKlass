package dev.supergooey.liquidklass.scenes

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.supergooey.liquidklass.R
import dev.supergooey.liquidklass.components.GlassControlPanel
import dev.supergooey.liquidklass.components.GlassHorizontalFloatingToolbar
import dev.supergooey.liquidklass.glass.GlassAppearance
import dev.supergooey.liquidklass.glass.GlassScope
import dev.supergooey.liquidklass.ui.theme.LiquidKlassTheme

/**
 * Stacked comparison of Material3's built-in HorizontalFloatingToolbar-with-FAB
 * (top) against the glass remake (bottom), centered on screen over the same
 * scrolling image grid so the two can be sized and styled against each other
 * directly.
 */
@Composable
fun ToolbarComparisonScene() {
    var showFab by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(
        targetValue = if (showFab) 0f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessVeryLow,
            visibilityThreshold = 0.0001f,
        )
    )
    var appearance by remember { mutableStateOf(GlassAppearance()) }
    var m3Expanded by remember { mutableStateOf(true) }
    // Vibrant colors put the toolbar pill on primaryContainer and the FAB on
    // tertiaryContainer. Shared by both toolbars so they stay matched in
    // light and dark theme.
    val vibrantColors = FloatingToolbarDefaults.vibrantFloatingToolbarColors()

    GlassScope(modifier = Modifier.fillMaxSize(), appearance = appearance) {
        Box(modifier = Modifier.fillMaxSize()) {
            ImageGrid()

            // Both toolbars anchored as one stack in the middle of the screen.
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // M3's own floating toolbar.
                HorizontalFloatingToolbar(
                    expanded = m3Expanded,
                    floatingActionButton = {
                        FloatingToolbarDefaults.VibrantFloatingActionButton(
                            onClick = { m3Expanded = !m3Expanded },
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add")
                        }
                    },
                    colors = vibrantColors,
                ) {
                    IconButton(onClick = {}) {
                        Icon(painter = painterResource(R.drawable.ic_home), contentDescription = "Home")
                    }
                    IconButton(onClick = {}) {
                        Icon(painter = painterResource(R.drawable.ic_person), contentDescription = "Profile")
                    }
                    IconButton(onClick = {}) {
                        Icon(painter = painterResource(R.drawable.ic_search), contentDescription = "Search")
                    }
                    IconButton(onClick = {}) {
                        Icon(painter = painterResource(R.drawable.ic_chat), contentDescription = "Chat")
                    }
                }

                // Glass remake.
                GlassHorizontalFloatingToolbar(
                    progress = progress,
                    onToggleFab = { showFab = !showFab },
                    colors = vibrantColors,
                )
            }

            GlassControlPanel(
                appearance = appearance,
                onAppearanceChange = { appearance = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp),
            )
        }
    }
}

@Preview
@Composable
private fun ToolbarComparisonScenePreview() {
    LiquidKlassTheme {
        ToolbarComparisonScene()
    }
}
