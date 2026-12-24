# TASK 007 — Final QC, UI Polish & Release Preparation

Baseline: 774da484a3b68e1d5c0f9129ad576dcc43219db3 (main)

## UI polish Dashboard
- Kantor virtual pixel 16-bit dibuat sebagai ruangan utuh: dinding panel,
  jendela malam (bintang, bulan, siluet kota), jam dinding, lampu gantung
  bercahaya statis, rak buku, tanaman, lis emas, lantai papan perspektif,
  karpet tengah.
- Meja per akun: kursi, karakter chibi (palet + aksesori beda per akun),
  monitor berlayar kode, keyboard, mug, tanaman kecil, laci, bayangan lantai.
- Sel akun di kantor tidak lagi kotak gelap pekat; ruangan terlihat.
- Daftar akun berulang di bawah kantor DIHAPUS: pilih akun di kantor,
  Buka Sesi/Ganti Nama/Hapus tetap di panel detail akun terpilih,
  Tambah Akun tetap. Tidak ada fungsi yang hilang.
- Tiga tab tetap: Dashboard, Multi Chat, Private Chat. Tidak ada status
  login/online/token palsu. Alur Multi Chat/Private Chat tidak diubah.

## Release preparation
- buildTypes.release: isMinifyEnabled + isShrinkResources aktif,
  proguard-rules.pro ditambahkan.
- Signing key resmi belum tersedia dan tidak dimasukkan ke repository.
  assembleRelease menghasilkan app-release-unsigned.apk; berhenti sebelum
  signing, APK tidak didistribusikan sebelum persetujuan Lead.

## QC
- assembleDebug, lintDebug, compileDebugUnitTestKotlin, assembleRelease:
  BUILD SUCCESSFUL, lint "No issues found."
- Unit suite 33/33 (JUnitCore atas kelas compile Gradle; Gradle test
  worker tetap keterbatasan sandbox lama, tidak diklaim).
- Regresi tercakup unit: akun/rename/pilihan, sesi/cleanup, popup,
  bookmark enkripsi/validasi URL, migrasi Room v1->v2 data utuh.
- Perangkat target Redmi Note 9 Pro tidak tersedia; login/isolasi sesi
  nyata (MULTI_PROFILE) belum teruji dan tidak diklaim.
