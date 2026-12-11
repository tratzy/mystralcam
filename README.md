# MystralCam — Phase 6 (Antrean pemrosesan persisten)

Aplikasi kamera Android native (`id.mystralcam.camera`, minSdk 26). Prinsip: **Capture First. Enhance Intelligently. Preserve Originals. Deliver Quality.**

## Status

**Phase 1** — Gradle, Compose, Hilt, izin kamera, preview CameraX, `CameraCapabilityManager`.

**Phase 2** (baru) — semuanya nyata dan dipakai oleh UI:
- Shutter + ambil foto (ImageCapture) yang disimpan langsung ke `Pictures/MystralCam` lewat MediaStore, dengan haptic dan animasi tekan.
  Shutter tidak diblokir saat penyimpanan sebelumnya masih berjalan.
- Tap-to-focus + tap-to-expose (indikator lingkaran beranimasi), tekan lama = kunci AE/AF.
- Kompensasi exposure (EV −/+), hanya tampil jika perangkat mendukung.
- Zoom dial bundar: ketuk untuk preset (0.5x hanya jika rentang zoom mulai di bawah 1x, lalu 1x/2x/3x/5x/10x sesuai batas perangkat),
  geser vertikal untuk zoom halus, ring skala logaritmik, transisi halus. Pergantian lensa ultra-wide/tele dilakukan sistem kamera logis perangkat.
  Catatan di dial menjelaskan bahwa zoom di atas 1x adalah digital jika tidak ada lensa tele terdeteksi.
- Flash Auto/On/Off (hanya jika ada flash). Rasio 4:3 / 16:9.
- HD/UHD memakai resolusi JPEG yang benar-benar dilaporkan hardware dan menampilkan ukuran aslinya. Jika hardware tidak punya
  resolusi yang lebih besar dari HD, tombol UHD dinonaktifkan.
- Rotasi foto mengikuti orientasi fisik perangkat (layar dikunci portrait).
- Pemilih mode: **hanya FOTO yang aktif**. Mode lain tampil redup dan belum bisa dipilih (belum diimplementasikan).

**Phase 3** (baru):
- Room (`images`): satu baris per foto; original dan versi AI terhubung lewat ID yang sama.
- Dua mode simpan (Pengaturan, ikon ⚙ di kamera):
  - **Immediate Save**: original langsung ke MediaStore (`Pictures/MystralCam`) dan muncul di galeri MystralCam. Versi AI ditambahkan belakangan; original tetap.
  - **Process First**: foto disimpan sementara di penyimpanan **internal aplikasi** (`files/pending`, tidak terlihat di galeri sistem
    dan tidak tampil di galeri MystralCam) sampai hasil AI lolos validasi, baru disimpan ke MediaStore. Jika gagal, pengguna memilih
    *Simpan original* atau *Coba lagi*. File sementara baru dihapus setelah hasil final tervalidasi.
- Thumbnail rounded-square di samping shutter (foto terakhir, indikator proses / gagal). Ketuk untuk membuka viewer.
- Galeri internal: filter Semua / AI Enhanced / Original / Favorit, grid thumbnail.
- Viewer: swipe antar foto, pinch-to-zoom + double tap, slider Before/After (jika ada versi AI), info foto, favorit, bagikan, hapus (dengan konfirmasi).
- `ImageValidator` memeriksa file sebelum dicatat / dipromosikan ke galeri.

**Phase 4** (baru) — AI lokal yang berjalan **offline**:
- ONNX Runtime Android 1.19.2, execution provider CPU. Model **Real-ESRGAN x4plus** (`assets/models/RealESRGAN_x4plus.onnx`, file dari zip Anda,
  sudah termasuk di project ini) disalin sekali ke penyimpanan internal lalu dimuat. Hanya satu model dimuat pada satu waktu.
- Alur: decode (+rotasi EXIF) → klasifikasi → pilih model lewat `ModelRegistry` → inferensi **per tile** (RAM terkendali) → validasi
  (ukuran = 4x input, kecerahan wajar, tanpa NaN) → simpan JPEG. Hasil yang gagal validasi tidak pernah disimpan sebagai hasil akhir.
- Satu foto diproses pada satu waktu (antrean), timeout 30 menit, retry sekali dengan profil terkecil jika memori habis, lalu fallback ke model berikutnya.
- Profil perangkat otomatis (LOW/BALANCED/HIGH) dari RAM, jumlah core, memori tersedia, dan status thermal. Profil menentukan batas piksel input
  (0.25 / 0.5 / 1 MP), ukuran tile, dan jumlah thread.
- Progres **nyata** (jumlah bagian yang selesai), tampil di kamera: "Sedang memproses HD... · Meningkatkan detail, bagian 12/46 (Real-ESRGAN x4plus)".
- Jalur Immediate Save: original tersimpan dulu, lalu versi AI ditambahkan otomatis di latar belakang (status AI Enhanced, Before/After aktif).
  Jalur Process First: hasil AI divalidasi, disimpan ke galeri; jika gagal, pilihan Simpan original / Coba lagi.

Catatan jujur:
- Foto dikecilkan sampai batas piksel profil sebelum di-upscale 4x (output = 16x batas itu), jadi pada foto resolusi tinggi hasil AI bisa **lebih kecil** dari original.
- Real-ESRGAN adalah model umum: bisa menghaluskan tekstur dan mengubah detail wajah. Karena itu original selalu dipertahankan dan Before/After tersedia.
- Klasifikasi masih sederhana (gelap = NIGHT, ada wajah = PORTRAIT, lainnya GENERAL). Portrait/Night belum punya model khusus (GFPGAN/CodeFormer/Zero-DCE belum ada
  file ONNX-nya), jadi keduanya memakai Real-ESRGAN sebagai fallback umum. Tidak ada "fallback native" palsu: jika semua model gagal, hasilnya gagal.
- Kecepatan di HP belum terukur. Di CPU 1 core server saya ±0,6 ms/piksel input; perkiraan kasar di HP modern: puluhan detik sampai beberapa menit per foto.
- Sejak Phase 6, pemrosesan berjalan lewat WorkManager sehingga tahan aplikasi ditutup (lihat bagian Phase 6).
- Ukuran: model 64 MB ada di APK dan disalin sekali ke penyimpanan internal (total ±130 MB). APK hanya berisi arm64-v8a dan armeabi-v7a (tidak untuk emulator x86).
- File model 64 MB masih di bawah batas 100 MB per file GitHub (akan muncul peringatan >50 MB saat push). Git LFS tidak wajib.

**Phase 6** (baru) — pemrosesan AI lewat WorkManager (Hilt `@HiltWorker`):
- Satu pekerjaan unik per foto (`enhance_<id>`), dipersistenkan oleh WorkManager: tetap ada setelah aplikasi ditutup / perangkat restart.
  Saat aplikasi dibuka, setiap foto yang masih aktif dijadwalkan ulang (tanpa duplikasi).
- Status baru **Menunggu pemrosesan** (QUEUED). Thumbnail dan kamera menampilkan "Menunggu pemrosesan · antrean N" / "Sedang memproses HD..." + progres nyata.
- Mode **Foreground** (notifikasi progres + tombol Batalkan, default) atau **Background**. Foreground bisa ditolak sistem jika aplikasi di latar belakang
  (Android 12+); worker lalu tetap berjalan sebagai pekerjaan biasa.
- Pengaturan: Process After Capture, Process When Charging (constraint WorkManager), **Jeda pemrosesan**, serta layar **Antrean pemrosesan**
  (lihat item, batalkan satu, jeda / lanjutkan semua).
- Retry: kegagalan sementara (memori, waktu habis, panas) dicoba lagi hingga 4 kali dengan backoff eksponensial; kegagalan permanen langsung gagal.
  Pembatalan (jeda / batal / sistem menghentikan) mengembalikan foto ke antrean tanpa menyentuh original.
- Sadar thermal dan memori: pekerjaan ditunda (retry) jika perangkat panas (Android 10+) atau memori bebas < 500 MB; baterai rendah ditunda lewat constraint.
- Satu foto diproses pada satu waktu (mutex di engine); kamera tidak diblokir.

Keterbatasan yang perlu diuji di perangkat nyata:
- Mode Background dibatasi Android (±10 menit per job). Karena pemrosesan belum punya checkpoint, foto yang butuh >10 menit akan terus diulang dari awal; gunakan Foreground.
- Setelan "Wi-Fi only" baru relevan untuk endpoint eksternal (Phase 9), jadi belum ditampilkan. Concurrency tetap 1.
- Notifikasi foreground di Android 13+ perlu izin notifikasi (diminta saat memilih mode Foreground); tanpa izin proses tetap jalan tetapi notifikasi tidak terlihat.

**Belum ada**: Live Photo, galeri Video/Live/Album/Pencarian/Pengurutan, model AI lain (portrait/night) (Phase 4-5), FFmpeg, endpoint, video, mode lain.
Jenis lensa adalah perkiraan dari panjang fokus ekuivalen 35 mm.

## Build lewat GitHub Actions

1. Buat repo GitHub, unggah isi folder ini ke root repo, lalu push.
2. Tab **Actions** → workflow **Build APK** berjalan otomatis (atau jalankan manual lewat *Run workflow*).
3. Unduh artifact **MystralCam-apk** (berisi `app-debug.apk` dan `app-release.apk`).

Workflow memakai Gradle 8.9 langsung (tanpa `gradlew`), JDK 17, menjalankan unit test, lalu build debug + release.

Penandatanganan release:
- Tanpa secret: release APK ditandatangani dengan **debug key**. Bisa dipasang di HP, tetapi tidak untuk Play Store.
- Dengan keystore sendiri, isi GitHub Secrets: `KEYSTORE_BASE64` (hasil `base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

R8/minify untuk release dimatikan dulu supaya build stabil; diaktifkan di Phase 10.

## Arah arsitektur (rencana fase berikutnya)

- Single module `:app` dulu; paket mengikuti spesifikasi (`camera/`, `ai/`, `processing/`, `background/`, `remote/`, `gallery/`).
- AI lokal utama: **Real-ESRGAN x4plus ONNX** lewat ONNX Runtime, diproses per tile (RAM aman), **berjalan offline**.
  File model (~64 MB) tidak ada di repo; akan diletakkan di storage app/assets pada Phase 4.
- Endpoint eksternal (opsional, atas persetujuan pengguna) sebagai alternatif; API key lewat Android Keystore, tidak di source code.
- FFmpeg untuk resize/encode/video; bukan pengganti AI upscaling.
