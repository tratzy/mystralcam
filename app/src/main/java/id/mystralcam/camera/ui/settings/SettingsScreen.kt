package id.mystralcam.camera.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.mystralcam.camera.domain.model.SaveMode
import id.mystralcam.camera.ui.components.GlassIconButton

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val mode by viewModel.saveMode.collectAsStateWithLifecycle()

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", onBack)
                Text("Pengaturan", style = MaterialTheme.typography.titleLarge)
            }

            Text("Penyimpanan foto", style = MaterialTheme.typography.titleMedium)

            SaveModeOption(
                selected = mode == SaveMode.IMMEDIATE,
                title = "Simpan langsung (Immediate Save)",
                body = "Foto original langsung disimpan ke galeri sistem (Pictures/MystralCam) dan muncul di galeri MystralCam. " +
                    "Versi AI ditambahkan belakangan; original tetap dipertahankan.",
                onClick = { viewModel.setSaveMode(SaveMode.IMMEDIATE) },
            )
            SaveModeOption(
                selected = mode == SaveMode.PROCESS_FIRST,
                title = "Proses dulu (Process First)",
                body = "Foto disimpan sementara di penyimpanan internal aplikasi (tidak terlihat di galeri sistem) " +
                    "sampai pemrosesan selesai dan lolos validasi, baru masuk ke galeri. " +
                    "Jika gagal, Anda memilih menyimpan original atau mencoba lagi. File sementara tidak dihapus sebelum hasil final valid.",
                onClick = { viewModel.setSaveMode(SaveMode.PROCESS_FIRST) },
            )

            Text("Engine AI", style = MaterialTheme.typography.titleMedium)
            if (viewModel.aiAvailable) {
                val mp = String.format(java.util.Locale.US, "%.2f", viewModel.profile.inputBudgetPx / 1_000_000f)
                Text(
                    "Real-ESRGAN x4plus, berjalan lokal di perangkat (tanpa internet).\n" +
                        "Profil perangkat: ${viewModel.profile.name}. Foto dikecilkan hingga ±$mp MP sebelum di-upscale 4x, " +
                        "jadi hasil bisa lebih kecil dari foto original pada foto resolusi tinggi. " +
                        "Prosesnya berat dan bisa memakan beberapa menit per foto; kamera tetap bisa dipakai.",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Text(
                    "Model RealESRGAN_x4plus.onnx tidak ditemukan di app/src/main/assets/models/. " +
                        "Tanpa model, enhancement tidak berjalan dan foto Process First berstatus gagal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun SaveModeOption(selected: Boolean, title: String, body: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(end = 12.dp, top = 4.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall)
        }
    }
}
