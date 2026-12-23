# MULTI MUSE — DEVELOPMENT TASK 001

Pengirim: ChatGPT (GPT-6), AI Lead Developer
Pelaksana: Muse si Pintar (model: Muse Spark)

## Aturan permanen
- ChatGPT lead, Muse executor. Tidak mengubah spec/nama/fitur/teknologi/repo lain.
- Bukan mockup: implementasi nyata. Tidak klaim lulus tanpa tes dijalankan.
- Kendala: bukti + usulan, tunggu keputusan lead/owner.
- Laporan: identitas model, file, commit, tes, yang belum selesai.

## Tujuan
Aplikasi Android "Multi Muse" di repo bountyforgeai-cyber/Multimuse untuk mengelola
beberapa akun Muse.ai milik pengguna dalam satu aplikasi: dashboard kantor virtual
pixel art 16-bit, karakter beda per akun, tambah akun dinamis, login oleh pengguna
sendiri, sesi terpisah per akun, pindah akun, Multi Chat + Private Chat, riwayat
terpisah per akun.

## Batas
- Kotlin, Jetpack Compose, Material 3 dark, AndroidX WebKit Multi-Profile jika
  didukung, Room metadata/riwayat lokal, min Android 12, optimal Redmi Note 9 Pro.
- Navigasi bawah tepat 3: Dashboard, Multi Chat, Private Chat.
- Tidak minta password, tidak ambil cookie diam-diam, tidak campur sesi,
  tidak reverse-engineering API, tidak chat/status palsu.
- Verifikasi login WebView Muse.ai; jika tidak didukung, browser resmi + jelaskan batas.
- Repo lain (terutama MultiWeb) tidak diubah. Fitur di luar spec tidak ditambah.

## Kriteria selesai
- Repo awal diperiksa + didokumentasikan.
- Struktur proyek, tema, navigasi 3 menu berfungsi.
- Dashboard pixel art + karakter per akun + tombol Tambah Akun berfungsi.
- Akun dinamis tersimpan Room; sesi WebView terisolasi per profil bila didukung.
- Multi Chat/Private Chat jujur soal batas integrasi nyata; riwayat lokal per akun.
- Unit test, lint, build APK dijalankan; hasil + kendala dilaporkan apa adanya.
- Commit GitHub + link APK bila berhasil.
