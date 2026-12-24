# Task 007D — Implement Approved Multi Chat & Private Chat UI

Baseline: c6e9101941e9141cbd364d4fef06ddfbdb65511f (main).
Referensi: dua gambar mockup yang disetujui pemilik (Multi Chat, Private Chat).
Dashboard UI Revision 2 dikunci: desain, tab akun horizontal, kantor virtual,
karakter, panel detail, dan navigasi bawah tidak diubah (dibuktikan diff
Dashboard + Scaffold identik baseline).

## Multi Chat
- Kepala halaman ikon + judul dua warna; strip angka hanya data lokal nyata
  (akun tersimpan, bookmark ditandai, status profil sesi). Label online /
  chat-baru / DEMO / cuplikan pesan / unread di mockup tidak disalin (palsu).
- Seksi "Terakhir Ditandai": empty state panel ungu + emblem bookmark pixel
  bila belum ada bookmark.
- Bubble bookmark beridentitas karakter akun pemilik: avatar berbingkai
  aksen, nama + karakter jelas, warna bubble konsisten dengan karakter,
  judul halaman bookmark di bubble aksen, label Terakhir Ditandai + waktu
  ditandai (bukan waktu pesan), tombol Lanjutkan Chat membuka bookmark di
  akun/profil pemiliknya, Hapus bookmark.
- Sumber hanya bookmark nyata Task 006H; tidak ada pesan/cuplikan palsu,
  tidak ada fixture di build produksi.
- Catatan bersama dipertahankan, jujur bukan pesan terkirim.
- Daftar Akun: avatar, nama + karakter, status bookmark nyata, tombol Buka.

## Private Chat
- Kepala halaman gembok + judul dua warna; pemilih akun "PILIH AKUN"
  (avatar + nama + karakter, terpilih berbingkai emas + centang).
- Panel identitas akun terpilih; status profil dari kemampuan nyata
  perangkat, bukan indikator online/login palsu.
- Area percakapan, input, dan tombol kirim tetap WebView Muse.ai asli
  akun terpilih; tidak ada fake chat UI.
- Toolbar sesi: Kembali / Muat Ulang / Tutup; Tandai Chat Ini tetap.
- Loading: teks "Memuat muse.ai… N%" + progress emas.
- Error: panel merah + Coba Lagi.
- Fallback Multi-Profile tidak didukung: panel penjelasan + Browser resmi,
  sesi dalam aplikasi tetap diblokir (tidak ada WebView bersama).

## Keamanan (tidak diubah)
Account Manager, Room + migrasi, Keystore bookmark encryption, URL
validation, isolasi sesi, session cleanup, popup berprofil akun, login oleh
pemilik sendiri. Tidak mengambil password/cookie/token, tidak memakai
endpoint tidak resmi. Version code/name tidak diubah, tidak signing resmi,
APK tidak didistribusikan.
