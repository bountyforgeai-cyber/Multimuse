# Multi Muse

Aplikasi Android (Kotlin, Jetpack Compose, Material 3 dark, min Android 12)
untuk mengelola beberapa akun Muse.ai milik pengguna dalam satu aplikasi.

- Dashboard kantor virtual pixel art 16-bit, karakter beda per akun.
- Tambah akun dinamis; login dilakukan pengguna sendiri.
- Sesi WebView terpisah per akun via AndroidX WebKit Multi-Profile bila didukung;
  fallback browser resmi (browser tidak memisahkan sesi antar akun).
- Navigasi: Dashboard, Multi Chat, Private Chat.
- Room untuk metadata akun + riwayat lokal per akun.
- Tidak menyimpan password/cookie; tidak ada chat/status palsu.

Lihat `docs/TASK-001.md` untuk tujuan, batas, dan kriteria.
