# Task 005 — Private Chat

Baseline: `313bf057839bbdb0de8c8caa9d4679ae5b784da1` (main).
Executor: Muse.ai — Muse Spark.

## Audit baseline

Sudah benar dari Task 004/004A dan dipertahankan: profil WebView per ID akun
dipasang sebelum load, tanpa MULTI_PROFILE sesi dalam aplikasi diblokir
(bukan profil bersama), fallback browser resmi berperingatan sesi browser
tidak terpisah, login oleh pengguna di https://muse.ai/, tanpa
password/cookie manual/endpoint tidak resmi, catatan lokal per akun,
cleanup sesi per profil.

Celah yang diperbaiki task ini:

1. WebView tanpa indikator loading, tanpa pesan error, tanpa tombol
   kembali/muat ulang/tutup sesi, dan tombol Back sistem tidak menavigasi
   riwayat WebView.
2. Lifecycle WebView tidak di-pause/resume mengikuti Activity.
3. Draft catatan lokal tidak di-reset saat pindah akun (bisa tersimpan ke
   akun yang salah).
4. Pemilih akun hanya ikon tanpa label dan tidak bisa di-scroll bila akun
   banyak.
5. Judul catatan masih berbunyi "Riwayat lokal"; ditegaskan sebagai
   catatan lokal, bukan riwayat percakapan Muse.
6. Skema URL non-web (mis. intent/file/javascript) belum ditangani
   eksplisit; popup login (window.open) dan unduhan belum ditangani.

## Batasan

Dashboard pixel, tiga tab, Account Manager, dan Multi Chat tidak diubah.
Tidak ada chat palsu, scraping, bypass CAPTCHA/MFA, atau distribusi APK
debug. Login berhasil dan isolasi nyata tidak diklaim tanpa perangkat
yang mendukung MULTI_PROFILE dan login pengguna sendiri.
