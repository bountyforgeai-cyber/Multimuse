# Task 004A — Session Cleanup Fix

Baseline: `69cc62bf88f8fcbb90b69bd86529077c03025f5c`
Executor: Muse.ai — Muse Spark

## Perbaikan

- `clearWebProfileSession()` kini memakai callback async
  `removeAllCookies { … }`: storage + izin lokasi profil terpilih dibersihkan
  setelah cookie selesai, dan status sukses/gagal hanya ditampilkan dari
  callback. Dialog tetap terbuka (tombol nonaktif "Menghapus…") sampai
  callback datang, jadi logout tidak diklaim berhasil sebelum selesai.
  Kegagalan sinkron juga dilaporkan sebagai belum terkonfirmasi.
- `deleteWebProfile()` mengembalikan `ProfileDeleteOutcome`
  (DELETED/FAILED/UNSUPPORTED) dan tidak lagi mengabaikan hasil
  `deleteProfile()`. Profil yang memang tidak ada = DELETED (tidak ada yang
  yatim). Bila FAILED, akun lokal TIDAK dihapus dan pesan kegagalan tampil
  di dialog; tanpa multi-profile = UNSUPPORTED (sesi tidak pernah dibuka).
- Target cleanup selalu `SessionRules.cleanupTargetProfile(akun terpilih)`;
  cookie/storage/izin lokasi hanya profil itu, profil akun lain tidak
  disentuh. Cookie tidak dibaca/diekstrak.

## Tes (unit, logika murni SessionRules)

1. Cleanup hanya profil terpilih.
2. Kegagalan ditangani: pesan belum terkonfirmasi + akun lokal dipertahankan.
3. Akun lain tetap punya profilnya, bukan target cleanup.
4. Hapus profil tanpa yatim: terhapus/tidak-ada = DELETED, gagal = FAILED.
5. Tanpa multi-profile tetap aman: sesi diblokir, pesan jujur.

Isolasi login nyata tetap belum teruji (butuh perangkat multi-profile +
login pemilik sendiri). Dashboard/tab/Account Manager/Multi Chat tidak diubah.
