package dev.supergooey.liquidklass.scenes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.supergooey.liquidklass.components.GlassSlider
import dev.supergooey.liquidklass.glass.GlassScope
import dev.supergooey.liquidklass.ui.theme.LiquidKlassTheme

/**
 * A glass slider on a translucent card over the scrolling image grid; the thumb
 * refracts the track, the card, and the images behind it.
 */
@Composable
fun SliderScene() {
    var value by remember { mutableFloatStateOf(0.35f) }

    GlassScope(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            ImageGrid()

            GlassSlider(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(28.dp),
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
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
