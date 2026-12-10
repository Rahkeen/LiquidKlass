package dev.supergooey.liquidklass

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.supergooey.liquidklass.scenes.LandingScreen
import dev.supergooey.liquidklass.scenes.Scene
import dev.supergooey.liquidklass.ui.theme.LiquidKlassTheme

private const val EXTRA_SCENE = "scene"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LiquidKlassTheme {
                // `adb shell am start ... --es scene MediaPlayer` opens straight
                // into a scene (by its enum name), skipping the landing screen.
                var current by rememberSaveable {
                    mutableStateOf(
                        intent.getStringExtra(EXTRA_SCENE)
                            ?.let { name -> Scene.entries.firstOrNull { it.name == name } }
                    )
                }
                val scene = current
                if (scene == null) {
                    LandingScreen(onSceneClick = { current = it })
                } else {
                    BackHandler { current = null }
                    scene.content()
                }
            }
        }
    }
}
