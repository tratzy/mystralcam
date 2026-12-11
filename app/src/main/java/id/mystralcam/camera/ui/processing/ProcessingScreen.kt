package id.mystralcam.camera.ui.processing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import id.mystralcam.camera.domain.model.PhotoStatus
import id.mystralcam.camera.gallery.displayModel
import id.mystralcam.camera.gallery.photoStatus
import id.mystralcam.camera.ui.components.GlassChip
import id.mystralcam.camera.ui.components.GlassIconButton

@Composable
fun ProcessingScreen(
    onBack: () -> Unit,
    onOpen: (Long) -> Unit,
    viewModel: ProcessingViewModel = hiltViewModel(),
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val paused by viewModel.paused.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", onBack)
                Text("Antrean pemrosesan", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                GlassChip(
                    text = if (paused) "Lanjutkan" else "Jeda",
                    onClick = viewModel::togglePause,
                    selected = paused,
                )
            }

            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Tidak ada foto dalam antrean.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items, key = { it.id }) { photo ->
                        val status = photo.photoStatus
                        val p = progress[photo.id]
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onOpen(photo.id) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            AsyncImage(
                                model = photo.displayModel(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    when {
                                        status == PhotoStatus.QUEUED && paused -> "Menunggu (dijeda)"
                                        else -> status.label
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                p?.let {
                                    Text(
                                        it.detail + (it.engine?.let { e -> " ($e)" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                photo.errorMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                            }
                            GlassIconButton(Icons.Default.Close, "Batalkan", { viewModel.cancel(photo.id) })
                        }
                    }
                }
            }
        }
    }
}
