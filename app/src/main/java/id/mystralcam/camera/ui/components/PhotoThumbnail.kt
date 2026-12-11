package id.mystralcam.camera.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import id.mystralcam.camera.domain.model.PhotoStatus
import id.mystralcam.camera.gallery.ImageEntity
import id.mystralcam.camera.gallery.displayModel
import id.mystralcam.camera.gallery.photoStatus

/** Kartu rounded-square di samping shutter: foto terakhir + indikator pemrosesan / gagal. */
@Composable
fun PhotoThumbnail(photo: ImageEntity?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    val status = photo?.photoStatus
    Box(
        modifier = modifier
            .size(56.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.12f))
            .border(1.5.dp, Color.White.copy(alpha = 0.6f), shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            AsyncImage(
                model = photo.displayModel(),
                contentDescription = "Foto terakhir",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(Icons.Default.PhotoLibrary, contentDescription = "Galeri", tint = Color.White)
        }
        if (status != null && (status.isBusy || status == PhotoStatus.QUEUED)) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)))
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
        if (status != null && status.isFailed) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFF6B6B)),
            )
        }
    }
}
