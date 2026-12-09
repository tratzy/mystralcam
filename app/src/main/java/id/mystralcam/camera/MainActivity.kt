package id.mystralcam.camera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        setContent {
            MystralCamApp(
                hasCameraPermission = granted,
                requestPermission = { requestCameraPermission.launch(Manifest.permission.CAMERA) }
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        setContent {
            MystralCamApp(hasCameraPermission = granted, requestPermission = {
                requestCameraPermission.launch(Manifest.permission.CAMERA)
            })
        }
    }
}

@Composable
private fun MystralCamApp(hasCameraPermission: Boolean, requestPermission: () -> Unit = {}) {
    var showGallery by remember { mutableStateOf(false) }
    var selectedPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF080A0D)) {
            if (hasCameraPermission) {
                when {
                    selectedPhoto != null -> PhotoDetailScreen(photo = selectedPhoto!!, onBack = { selectedPhoto = null })
                    showGallery -> GalleryScreen(
                        onBack = { showGallery = false },
                        onPhotoSelected = { selectedPhoto = it }
                    )
                    else -> CameraScreen(onOpenGallery = { showGallery = true })
                }
            }
            else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Kamera diperlukan untuk memulai", color = Color.White)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = requestPermission) { Text("Izinkan kamera") }
                }
            }
        }
    }
}
