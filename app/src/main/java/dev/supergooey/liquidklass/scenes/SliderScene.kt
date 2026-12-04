package dev.supergooey.liquidklass.scenes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.supergooey.liquidklass.components.GlassControlPanel
import dev.supergooey.liquidklass.components.GlassSlider
import dev.supergooey.liquidklass.components.GlassSliderDefaults
import dev.supergooey.liquidklass.glass.GlassScope
import dev.supergooey.liquidklass.ui.theme.LiquidKlassTheme

/**
 * Glass sliders over the scrolling image grid: one on a translucent card (the
 * thumb refracts track + card + images) and one directly over the images.
 */
@Composable
fun SliderScene() {
    var cardValue by remember { mutableFloatStateOf(0.35f) }
    var bareValue by remember { mutableFloatStateOf(0.7f) }
    // Tunes the sliders' own appearance, not the scope's.
    var appearance by remember { mutableStateOf(GlassSliderDefaults.Appearance) }

    GlassScope(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            ImageGrid()

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(32.dp),
            ) {
                GlassSlider(
                    value = cardValue,
                    onValueChange = { cardValue = it },
                    appearance = appearance,
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(28.dp),
                        )
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                )

                GlassSlider(
                    value = bareValue,
                    onValueChange = { bareValue = it },
                    appearance = appearance,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
            }

            GlassControlPanel(
                appearance = appearance,
                onAppearanceChange = { appearance = it },
                defaults = GlassSliderDefaults.Appearance,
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
private fun SliderScenePreview() {
    LiquidKlassTheme {
        SliderScene()
    }
}
