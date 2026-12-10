package id.mystralcam.camera.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9CC9FF),
    onPrimary = Color(0xFF00315A),
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF111418),
    onSurface = Color.White,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B5FA5),
    background = Color(0xFFF7F9FC),
    surface = Color.White,
)

/** Dark adalah tema utama sesuai spesifikasi. Light tersedia sebagai alternatif (pengaturan di Phase berikutnya). */
@Composable
fun MystralTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
