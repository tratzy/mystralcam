package id.mystralcam.camera

import android.util.Size
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun GalleryScreen(onBack: () -> Unit, onPhotoSelected: (PhotoEntity) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember(context) { GalleryRepository(context) }
    val photos by repository.observePhotos().collectAsStateWithLifecycle(initialValue = emptyList())
    var isRefreshing by remember { mutableStateOf(true) }
    LaunchedEffect(repository) {
        withContext(Dispatchers.IO) { repository.synchronizeOwnAlbum() }
        isRefreshing = false
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF080A0D))) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text("Galeri MystralCam", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text("${photos.size} foto", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (photos.isEmpty() && isRefreshing) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFFEACB82)) }
        } else if (photos.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(42.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Belum ada foto MystralCam", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text("Foto yang diambil akan tersimpan di sini dan di galeri sistem.", color = Color.LightGray, style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(photos, key = { it.originalUri }) { photo ->
                    GalleryThumbnail(
                        photo = photo,
                        requestSize = Size(320, 320),
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clickable { onPhotoSelected(photo) }
                    )
                }
            }
        }
    }
}

@Composable
fun PhotoDetailScreen(photo: PhotoEntity, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Color(0xFF080A0D))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White) }
            Text("Detail foto", color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
        GalleryThumbnail(
            photo = photo,
            requestSize = Size(1600, 1600),
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp).background(Color.Black, RoundedCornerShape(12.dp))
        )
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text(photo.displayName, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Text("${photo.width} × ${photo.height} px  ·  ${formatSize(photo.sizeBytes)}", color = Color.LightGray, style = MaterialTheme.typography.bodyMedium)
            Text(DateFormat.getDateTimeInstance().format(Date(photo.dateTakenMillis)), color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(14.dp))
            Text(
                if (photo.enhancedUri == null) "Versi enhanced belum tersedia. Foto original tetap tersimpan."
                else "Enhanced oleh ${photo.aiEngine ?: "engine yang tercatat"}. Original tetap tersimpan.",
                color = Color(0xFFEACB82),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}
