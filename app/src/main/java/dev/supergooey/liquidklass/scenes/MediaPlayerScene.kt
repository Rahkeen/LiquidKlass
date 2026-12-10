package dev.supergooey.liquidklass.scenes

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import dev.supergooey.liquidklass.components.GlassMediaControls
import dev.supergooey.liquidklass.components.GlassMediaControlsDefaults
import dev.supergooey.liquidklass.glass.GlassScope
import dev.supergooey.liquidklass.ui.theme.LiquidKlassTheme

/** 1080p scenery clips from Mixkit's free stock video library. */
private enum class Video(val label: String, val url: String) {
    Waterfall("Waterfall", "https://assets.mixkit.co/videos/2213/2213-1080.mp4"),
    Stream("Forest stream", "https://assets.mixkit.co/videos/529/529-1080.mp4"),
    Waves("Waves", "https://assets.mixkit.co/videos/1164/1164-1080.mp4"),
    Beach("Beach", "https://assets.mixkit.co/videos/1564/1564-1080.mp4"),
    Flowers("Yellow flowers", "https://assets.mixkit.co/videos/1173/1173-1080.mp4"),
}

/** Theme seed colors. Null uses the wallpaper's dynamic colors. */
private val Seeds: List<Color?> = listOf(
    null,
    Color(0xFF4285F4), // blue
    Color(0xFF009688), // teal
    Color(0xFF4CAF50), // green
    Color(0xFFFFC107), // amber
    Color(0xFFFF7043), // coral
    Color(0xFFE91E63), // pink
    Color(0xFF7E57C2), // purple
)

private const val SeekIncrementMs = 10_000L

/** M3's default drag handle: 4dp tall with 22dp above and below. */
private val DragHandleHeight = 48.dp

/** This scene's glass: sharper than the default. */
private val SceneAppearance = GlassMediaControlsDefaults.Appearance.copy(blurRadius = 1.dp)

private val SwatchSize = 40.dp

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
    var seed by remember { mutableStateOf<Color?>(null) }
    val systemDark = isSystemInDarkTheme()
    var dark by remember { mutableStateOf(systemDark) }

    // Collapsed, only the drag handle peeks above the navigation bar. The
    // sheet's content starts with a nav-bar-tall spacer, so what shows behind
    // the bar is empty sheet, not the top of the content.
    val navBarHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // The whole scene, sheet included, re-themes from the chosen seed.
    LiquidKlassTheme(darkTheme = dark, seedColor = seed) {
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
                    seed = seed,
                    onSeedChange = { seed = it },
                    dark = dark,
                    onDarkChange = { dark = it },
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
                            // No-ops for now, so pressing doesn't jump the video.
                            onReplay = {},
                            onForward = {},
                            appearance = SceneAppearance,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TweaksSheet(
    video: Video,
    onVideoChange: (Video) -> Unit,
    seed: Color?,
    onSeedChange: (Color?) -> Unit,
    dark: Boolean,
    onDarkChange: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Dark theme",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = dark, onCheckedChange = onDarkChange)
        }
        SeedSelector(seed = seed, dark = dark, onSeedChange = onSeedChange)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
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
    }
}

/**
 * A row of color swatches. The first is the wallpaper's dynamic primary,
 * marked with a wallpaper icon. The selected swatch gets an outline ring.
 */
@Composable
private fun SeedSelector(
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
