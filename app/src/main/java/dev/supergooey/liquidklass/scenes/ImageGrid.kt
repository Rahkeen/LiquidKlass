package dev.supergooey.liquidklass.scenes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/** Scrolling two-column photo grid, a busy backdrop for judging the glass. */
@Composable
fun ImageGrid(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(color = MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items(SampleImageUrls.chunked(2)) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                row.forEach { url ->
                    AsyncImage(
                        modifier = Modifier
                            .weight(1f)
                            .height(300.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
    }
}

private val SampleImageUrls = listOf(
    "https://i.pinimg.com/1200x/9a/64/ab/9a64ab424a35edb29f1d3900d0f9099f.jpg",
    "https://i.pinimg.com/1200x/1e/eb/76/1eeb76231956c8cd5e5ed50ab5bfdaa4.jpg",
    "https://i.pinimg.com/1200x/62/d1/57/62d15763cd96004fe6d1739ca14ee546.jpg",
    "https://i.pinimg.com/736x/36/c1/3c/36c13c651ea0fe43e95de0fa949812ad.jpg",
    "https://i.pinimg.com/1200x/0e/74/d2/0e74d2d2d58dee4ddf85301d2ed42eea.jpg",
    "https://i.pinimg.com/1200x/ad/9b/dd/ad9bddb40bedc29a350d538b03b4937e.jpg",
    "https://i.pinimg.com/1200x/c2/cc/20/c2cc2073b694380faa101ac94618c387.jpg",
    "https://i.pinimg.com/736x/59/04/4d/59044dd991c0de0f6142a80e342a884d.jpg",
).let { it + it }
