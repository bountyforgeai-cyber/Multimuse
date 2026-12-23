# Task 006H — Last Chat per Account (Approved Implementation)

Baseline: 482cc650fc84da09360c072f130d798a3c284d42. Lead: ChatGPT (GPT-6).
Executor: Muse.ai — Muse Spark.

## Yang diimplementasikan
- Capture HANYA tombol "Tandai Chat Ini" di Private Chat (tanpa capture
  otomatis). Judul via WebView.title, URL aktif via WebView.url (API resmi);
  DOM/isi pesan tidak dibaca, cookie/password/token tidak disentuh.
- URL divalidasi HTTPS + host muse.ai/subdomain resminya, tanpa
  userinfo/port aneh, halaman login/auth ditolak; query+fragment dibuang
  (ID percakapan di query tidak dicari jalan pintasnya).
- URL/path dienkripsi AES-256-GCM kunci Android Keystore; hanya
  Base64(IV+ciphertext) yang disimpan. Enkripsi gagal = bookmark tidak
  disimpan, tidak ada fallback URL mentah, URL tidak dicatat log.
- Multi Chat: maks 1 bookmark per akun (PK accountId), karakter pixel,
  nama akun, judul halaman, waktu Terakhir Ditandai (bukan waktu pesan),
  tombol Lanjutkan Chat membuka URL tersimpan di profil akun pemilik,
  tombol hapus bookmark. URL tidak terpulihkan = pesan jujur, sesi akun
  lain tidak dibuka. Tanpa MULTI_PROFILE bookmark tidak dibuka lewat
  browser bersama.
- Balasan tetap diketik pengguna di UI resmi Private Chat; tidak ada
  kotak chat palsu/kirim otomatis.
- Catatan untuk semua akun tetap; Dashboard/Account Manager/tiga tab/
  isolasi sesi Task 004/004A/005 tidak diubah di luar kebutuhan ini.
- Room v1->v2 migration aditif tabel bookmarks; data lama dipertahankan.
  Metadata bookmark dihapus saat akun dihapus dan saat cleanup sesi
  berhasil penuh.

## Batasan jujur
- Resume percakapan yang sama BELUM dijanjikan/teruji: butuh perangkat
  MULTI_PROFILE + login pengguna sendiri (URL berubah per chat? reload
  membuka chat sama? judul dokumen = judul chat?).
- Emulator API 31 WebView 91 tidak mendukung MULTI_PROFILE; jalur
  capture/lanjutkan nyata belum teruji di perangkat.
