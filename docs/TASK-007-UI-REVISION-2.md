# Task 007 UI Revision 2 — Implement Approved Design

Baseline: 43e168639673d4dca71819a079644ce65a8759c2 (main, terverifikasi head GitHub sebelum kerja)
Lead: ChatGPT (GPT-6). Executor: Muse.ai — Muse Spark.
Referensi: Multi_Muse_UI_Reference_Pack.pdf (visual/struktural, bukan salin mentah).

## Rekonsiliasi Rev1 lokal

Perubahan lokal Task 007 Revision 1 yang belum di-push TIDAK dianggap baseline.
Diperiksa terhadap baseline GitHub: Data.kt dan app/build.gradle.kts identik
baseline; perbedaan lokal hanya UI di MainActivity.kt + PixelArt.kt (satu
ruangan menyatu, panel detail ringkas). Bagian itu searah desain Rev2 yang
disetujui ("kantor satu ruangan menyatu"), jadi dipertahankan sebagai fondasi
visual; struktur Dashboard diganti total mengikuti desain Rev2. Dokumen lokal
TASK-007-UI-REVISION-1.md yang belum pernah di-push dihapus, tidak ikut commit.

## Yang diimplementasikan (UI saja)

- Dashboard: tab akun horizontal di atas konten — satu tab per akun
  (avatar karakter + nama), bisa digeser horizontal, tab terpilih berpenanda
  emas (bingkai + latar + garis bawah), tombol Tambah Akun di ujung daftar.
  Tab akun bukan navigasi utama.
- Kantor virtual: satu ruangan pixel art 16-bit menyatu (dinding, dua jendela
  malam, jam, lampu gantung, rak buku, tanaman, lantai papan, karpet)
  menampilkan satu karakter + meja akun terpilih, papan nama kayu di lantai.
- Panel detail di bawah kantor: Buka Sesi, Ganti Nama, Hapus tetap tersedia.
- Multi Chat: bubble visual beridentitas karakter tiap akun (avatar berbingkai
  warna aksen karakter, nama pemilik jelas, bubble beraksen sama). Isi hanya
  bookmark nyata Task 006H, label "Terakhir Ditandai", tanpa pesan/cuplikan
  palsu. Catatan bersama dan daftar buka sesi akun dipertahankan.
- Private Chat: tidak diubah — Muse.ai asli akun terpilih, pemisahan profil
  dan aturan keamanan utuh, tanpa WebView bersama bila Multi-Profile tidak
  didukung.
- Navigasi hanya tiga di bagian bawah (Dashboard | Multi Chat | Private
  Chat). Navigasi tiga tab di atas tidak ada / tidak ditambahkan.

## Batasan dipatuhi

Autentikasi, database/migrasi, enkripsi bookmark, validasi URL, arsitektur
sesi tidak diubah. Tidak ada fungsi lama dihapus, tidak ada fitur dekoratif
baru, tidak ada status login palsu (status "Akun Aktif" hijau di gambar
referensi tidak disalin). Animasi statis, ringan untuk Redmi Note 9 Pro
Android 12. Tanpa signing, tanpa distribusi APK.

## Verifikasi

Lihat laporan bukti untuk hasil build/lint/unit test dan screenshot nyata
emulator (Dashboard 2 akun, 4 akun, ganti tab, Multi Chat, Private Chat)
beserta keterbatasan perangkat target.
