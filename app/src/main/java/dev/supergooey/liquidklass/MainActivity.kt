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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LiquidKlassTheme {
                var current by rememberSaveable { mutableStateOf<Scene?>(null) }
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
