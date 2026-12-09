package dev.supergooey.liquidklass.scenes

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import dev.supergooey.liquidklass.components.GlassMediaControlsDefaults
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import dev.supergooey.liquidklass.components.GlassMediaControls
import dev.supergooey.liquidklass.glass.GlassScope

/** 1080p scenery clips from Mixkit's free stock video library. */
private enum class Video(val label: String, val url: String) {
    Waterfall("Waterfall", "https://assets.mixkit.co/videos/2213/2213-1080.mp4"),
    Stream("Forest stream", "https://assets.mixkit.co/videos/529/529-1080.mp4"),
    Waves("Waves", "https://assets.mixkit.co/videos/1164/1164-1080.mp4"),
    Beach("Beach", "https://assets.mixkit.co/videos/1564/1564-1080.mp4"),
    Flowers("Yellow flowers", "https://assets.mixkit.co/videos/1173/1173-1080.mp4"),
}

private const val SeekIncrementMs = 10_000L

/** M3's default drag handle: 4dp tall with 22dp above and below. */
private val DragHandleHeight = 48.dp

/** This scene's starting glass: sharper than the default. */
private val SceneAppearance = GlassMediaControlsDefaults.Appearance.copy(blurRadius = 1.dp)

/**
 * A looping video on black, cropped (aspect ratio kept) into a full-width
 * box half the screen's height at its center, with the glass media controls
 * centered on it. The video renders into a TextureView, not a
 * SurfaceView, so it draws into the GlassScope's backdrop and the glass
 * refracts it. A SurfaceView would sit in its own window layer the glass
 * can't see.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaPlayerScene() {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context)
            .setSeekBackIncrementMs(SeekIncrementMs)
            .setSeekForwardIncrementMs(SeekIncrementMs)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(Video.Flowers.url))
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = true
                prepare()
            }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    val playPause = rememberPlayPauseButtonState(player)

    var video by remember { mutableStateOf(Video.Flowers) }
    var pressMerge by remember { mutableFloatStateOf(GlassMediaControlsDefaults.PressMergeRadius.value) }
    var travelMerge by remember { mutableFloatStateOf(GlassMediaControlsDefaults.TravelMergeRadius.value) }
    var glassStrength by remember { mutableFloatStateOf(SceneAppearance.strength) }
    var blur by remember { mutableFloatStateOf(SceneAppearance.blurRadius.value) }
    var tint by remember { mutableFloatStateOf(GlassMediaControlsDefaults.TintAlpha) }

    // Collapsed, only the drag handle peeks above the navigation bar. The
    // sheet's content starts with a nav-bar-tall spacer, so what shows behind
    // the bar is empty sheet, not the top of the content.
    val navBarHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BottomSheetScaffold(
        sheetPeekHeight = DragHandleHeight + navBarHeight,
        containerColor = Color.Black,
        sheetContent = {
            Spacer(Modifier.height(navBarHeight))
            TweaksSheet(
                video = video,
                onVideoChange = {
                    video = it
                    player.setMediaItem(MediaItem.fromUri(it.url))
                    player.prepare()
                },
                pressMerge = pressMerge,
                onPressMergeChange = { pressMerge = it },
                travelMerge = travelMerge,
                onTravelMergeChange = { travelMerge = it },
                glassStrength = glassStrength,
                onGlassStrengthChange = { glassStrength = it },
                blur = blur,
                onBlurChange = { blur = it },
                tint = tint,
                onTintChange = { tint = it },
                onReset = {
                    pressMerge = GlassMediaControlsDefaults.PressMergeRadius.value
                    travelMerge = GlassMediaControlsDefaults.TravelMergeRadius.value
                    glassStrength = SceneAppearance.strength
                    blur = SceneAppearance.blurRadius.value
                    tint = GlassMediaControlsDefaults.TintAlpha
                },
            )
        },
    ) {
        GlassScope(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // The player: full width, half the screen's height, centered,
                // with the controls centered on it.
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .fillMaxHeight(0.5f),
                ) {
                    ContentFrame(
                        player = player,
                        modifier = Modifier.fillMaxSize(),
                        surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                        contentScale = ContentScale.Crop,
                    )

                    GlassMediaControls(
                        playing = !playPause.showPlay,
                        onPlayingChange = { playPause.onClick() },
                        onReplay = { player.seekBack() },
                        onForward = { player.seekForward() },
                        appearance = SceneAppearance.copy(
                            strength = glassStrength,
                            blurRadius = blur.dp,
                        ),
                        pressMergeRadius = pressMerge.dp,
                        travelMergeRadius = travelMerge.dp,
                        tintAlpha = tint,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
    }
}

@Composable
private fun TweaksSheet(
    video: Video,
    onVideoChange: (Video) -> Unit,
    pressMerge: Float,
    onPressMergeChange: (Float) -> Unit,
    travelMerge: Float,
    onTravelMergeChange: (Float) -> Unit,
    glassStrength: Float,
    onGlassStrengthChange: (Float) -> Unit,
    blur: Float,
    onBlurChange: (Float) -> Unit,
    tint: Float,
    onTintChange: (Float) -> Unit,
    onReset: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 24.dp, end = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Tweaks",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onReset) { Text("Reset") }
        }
        Row(
            modifier = Modifier
                .padding(end = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Video.entries.forEach {
                FilterChip(
                    selected = it == video,
                    onClick = { onVideoChange(it) },
                    label = { Text(it.label) },
                )
            }
        }
        Column(modifier = Modifier.padding(end = 12.dp)) {
            TweakSlider(
                label = "Press merge",
                value = pressMerge,
                valueRange = 0f..48f,
                readout = "${pressMerge.roundToInt()} dp",
                onValueChange = onPressMergeChange,
            )
            TweakSlider(
                label = "Collapse merge",
                value = travelMerge,
                valueRange = 0f..64f,
                readout = "${travelMerge.roundToInt()} dp",
                onValueChange = onTravelMergeChange,
            )
            TweakSlider(
                label = "Glass strength",
                value = glassStrength,
                valueRange = 0f..200f,
                readout = "${glassStrength.roundToInt()}",
                onValueChange = onGlassStrengthChange,
            )
            TweakSlider(
                label = "Blur",
                value = blur,
                valueRange = 0f..24f,
                readout = "${"%.1f".format(blur)} dp",
                onValueChange = onBlurChange,
            )
            TweakSlider(
                label = "Tint",
                value = tint,
                valueRange = 0f..1f,
                readout = "${"%.2f".format(tint)}",
                onValueChange = onTintChange,
            )
        }
    }
}

@Composable
private fun TweakSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    readout: String,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(
                readout,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = valueRange)
    }
}
