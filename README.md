# MystralCam — Phase 3 Storage and Gallery

Aplikasi kamera Android native berbasis Kotlin, Jetpack Compose, dan CameraX. Phase 3 menambahkan Room sebagai indeks persisten foto, galeri internal, kartu foto terakhir, dan layar detail metadata. File gambar asli tetap disimpan melalui MediaStore di `Pictures/MystralCam`.

## Arsitektur penyimpanan

MediaStore menyimpan file JPEG di galeri sistem. Room menyimpan metadata dan hubungan asset: `originalUri` menjadi kunci utama, sementara `enhancedUri` dan `aiEngine` tetap null sampai pipeline enhanced yang nyata tersedia. Dengan demikian, record enhanced kelak dapat ditautkan ke original tanpa mengganti atau menghapusnya.

Galeri hanya melakukan sinkronisasi pada album yang dibuat aplikasi (`Pictures/MystralCam`), bukan meminta akses ke seluruh pustaka foto. Room menyediakan daftar yang dapat diamati dengan Flow. Thumbnail diambil menggunakan API thumbnail MediaStore agar grid tidak mendekode gambar resolusi penuh. Detail foto memperlihatkan ukuran, tanggal, dan status enhanced. Status “belum tersedia” ditampilkan sampai engine AI sungguhan menghasilkan file.

MediaStore dapat dipakai untuk mengakses media milik aplikasi tanpa meminta izin pustaka media pada Android baru. Di Android lama, akses album publik dapat memerlukan izin storage. Capture API 26–28 telah meminta izin tulis saat dibutuhkan; sinkronisasi album tetap menangani penolakan izin tanpa menghapus data Room yang sudah tersimpan. [MediaStore dan izin media](https://developer.android.com/training/data-storage/shared/media)

## Dependency utama

- Android Gradle Plugin `8.13.2`, Kotlin `2.2.21`, JVM target 17.
- Compose BOM `2026.12.00` dan CameraX `1.7.0`.
- Room `2.8.5` dengan KSP `2.3.15`. Room memakai Entity, DAO, database singleton, dan Flow untuk perubahan daftar foto. [Room releases](https://developer.android.com/jetpack/androidx/releases/room) [Room guide](https://developer.android.com/training/data-storage/room)

## Build melalui GitHub Actions

Workflow `.github/workflows/android.yml` berjalan pada push dan pull request ke branch `main` atau `master`, serta dapat dijalankan manual dari **Actions → Android build → Run workflow**. Workflow menyiapkan JDK 17 dan Android SDK Platform 36, menjalankan unit test, kemudian membangun APK debug. Artifact bernama `mystralcam-debug-apk` tersedia selama 14 hari.

Buat repository GitHub, push isi folder proyek ke branch `main`, lalu buka workflow run terbaru pada tab **Actions** dan unduh APK dari bagian **Artifacts**. Build lokal menggunakan `./gradlew --no-daemon clean testDebugUnitTest assembleDebug` dengan Android SDK Platform 36 dan JDK 17.

## Fitur yang tersedia

- Preview CameraX, pergantian kamera depan/belakang, capture JPEG, fokus sentuh, exposure compensation, flash dan zoom berdasarkan kemampuan yang dilaporkan perangkat.
- Pilihan target HD/UHD. Status kamera menampilkan resolusi aktual yang dilaporkan CameraX.
- JPEG original masuk ke `Pictures/MystralCam` lewat MediaStore.
- Room mengindeks URI original dan metadata foto. Flow memperbarui thumbnail kamera dan grid galeri setelah capture.
- Grid galeri internal, detail foto, ukuran, dimensi, tanggal capture, dan status pemrosesan.
- Foto yang dihapus di luar aplikasi dapat membuat record Room lama tetap ada sampai sinkronisasi/validasi lanjutan ditambahkan; aplikasi tidak menghapus file foto secara diam-diam.

## Belum tersedia

Belum ada file enhanced, jadi before/after comparison, filter AI Enhanced, retry enhancement, dan riwayat engine belum aktif. Detail saat ini menampilkan original serta status enhanced yang sebenarnya. Video, Live Photo, album yang dapat dibuat pengguna, favorit, pencarian, delete/share internal, Pro mode, enumerasi pemilihan kamera fisik, ONNX, FFmpeg, dan remote endpoint juga belum diimplementasikan.
# MystralCam
