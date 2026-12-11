package id.mystralcam.camera.ui.viewer

import android.content.Context
import android.content.Intent
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.mystralcam.camera.domain.model.PhotoStatus
import id.mystralcam.camera.gallery.ImageEntity
import id.mystralcam.camera.gallery.displayModel
import id.mystralcam.camera.gallery.enhancedModel
import id.mystralcam.camera.gallery.originalModel
import id.mystralcam.camera.gallery.photoStatus
import id.mystralcam.camera.gallery.shareUri
import id.mystralcam.camera.ui.components.GlassIconButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ViewerScreen(
    onBack: () -> Unit,
    onOpenGallery: () -> Unit,
    viewModel: ViewerViewModel = hiltViewModel(),
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val list = items

    if (list == null) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color.White)
        }
    } else if (list.isEmpty()) {
        LaunchedEffect(Unit) { onBack() }
    } else {
        ViewerContent(list, message, viewModel, onBack, onOpenGallery)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ViewerContent(
    list: List<ImageEntity>,
    message: String?,
    viewModel: ViewerViewModel,
    onBack: () -> Unit,
    onOpenGallery: () -> Unit,
) {
    val context = LocalContext.current
    val initial = remember { list.indexOfFirst { it.id == viewModel.startId }.coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initial) { list.size }
    var zoomed by remember { mutableStateOf(false) }
    var compare by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage) {
        zoomed = false
        compare = false
    }

    val current = list[pagerState.currentPage.coerceIn(0, list.lastIndex)]
    val status = current.photoStatus
    val canCompare = current.enhancedUri != null && current.originalModel() != null

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !zoomed && !compare,
            key = { index -> list.getOrNull(index)?.id ?: index },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val item = list[page]
            if (compare && page == pagerState.currentPage && item.enhancedUri != null) {
                BeforeAfterSlider(item.originalModel(), item.enhancedModel())
            } else {
                ZoomableImage(item.displayModel(), onZoomedChange = { zoomed = it })
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", onBack)
            Text("${pagerState.currentPage + 1} / ${list.size}", color = Color.White)
            GlassIconButton(Icons.Default.GridView, "Galeri", onOpenGallery)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            message?.let { Text(it, color = Color.White, style = MaterialTheme.typography.labelLarge) }

            // Kartu status untuk foto yang belum final (Process First).
            if (status.isBusy || status == PhotoStatus.QUEUED) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.padding(2.dp))
                    Text(status.label, color = Color.White)
                }
                OutlinedButton(onClick = { viewModel.cancel(current.id) }) { Text("Batalkan") }
            }
            if (status == PhotoStatus.PROCESS_FAILED) {
                Text(
                    "Pemrosesan gagal" + (current.errorMessage?.let { ": $it" } ?: ""),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.retry(current.id) }, enabled = viewModel.aiAvailable) { Text("Coba lagi") }
                    OutlinedButton(onClick = { viewModel.saveOriginal(current.id) }) { Text("Simpan original") }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(
                    icon = if (current.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Favorit",
                    onClick = { viewModel.toggleFavorite(current.id) },
                )
                if (canCompare) {
                    GlassIconButton(Icons.Default.Compare, "Bandingkan original dan AI", { compare = !compare })
                }
                if (status == PhotoStatus.SAVED_ORIGINAL || status == PhotoStatus.ENHANCE_FAILED || status == PhotoStatus.ENHANCED) {
                    GlassIconButton(
                        icon = Icons.Default.AutoFixHigh,
                        contentDescription = "Ulangi enhancement",
                        onClick = { viewModel.retry(current.id) },
                        enabled = viewModel.aiAvailable,
                    )
                }
                GlassIconButton(Icons.Default.Info, "Info foto", { showInfo = true })
                GlassIconButton(
                    icon = Icons.Default.Share,
                    contentDescription = "Bagikan",
                    onClick = { share(context, current) },
                    enabled = current.shareUri() != null,
                )
                GlassIconButton(Icons.Default.Delete, "Hapus", { confirmDelete = true })
            }
        }
    }

    if (showInfo) {
        ModalBottomSheet(onDismissRequest = { showInfo = false }) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Info foto", style = MaterialTheme.typography.titleMedium)
                Text("Resolusi: ${current.width}×${current.height}")
                Text("Ukuran original: ${Formatter.formatShortFileSize(context, current.originalSize)}")
                current.enhancedSize?.let { Text("Ukuran versi AI: ${Formatter.formatShortFileSize(context, it)}") }
                Text("Status: ${status.label}")
                Text("Engine AI: ${current.engine ?: if (viewModel.aiAvailable) "-" else "belum terpasang"}")
                current.errorMessage?.let { Text("Catatan: $it") }
                Text("Diambil: " + SimpleDateFormat("d MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(Date(current.createdAt)))
                Text(
                    if (current.tempPath != null && current.originalUri == null) "Lokasi: penyimpanan internal aplikasi (belum di galeri)"
                    else "Lokasi: Pictures/MystralCam",
                )
                Text("ID database: ${current.id}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus foto?") },
            text = { Text("Original dan versi AI (jika ada) akan dihapus dari perangkat.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete(current.id)
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Batal") } },
        )
    }
}

private fun share(context: Context, photo: ImageEntity) {
    val uri = photo.shareUri() ?: return
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Bagikan foto"))
}
