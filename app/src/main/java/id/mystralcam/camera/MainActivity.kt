package id.mystralcam.camera

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import id.mystralcam.camera.ui.navigation.MystralNavHost
import id.mystralcam.camera.ui.theme.MystralTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MystralTheme {
                MystralNavHost()
            }
        }
    }
}
