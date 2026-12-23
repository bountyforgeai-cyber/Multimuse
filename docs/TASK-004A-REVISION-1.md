# Task 004A Revision 1 — Storage Cleanup Result

Baseline: `ddbb483a87b59a7be99cf2bafd639d07a03cc8de`
Executor: Muse.ai — Muse Spark

## Perbaikan

- `clearWebProfileSession()` tidak lagi menelan kegagalan
  `webStorage.deleteAllData()` / `geolocationPermissions.clearAll()` dalam
  satu `runCatching`. Tiap operasi profil terpilih dicatat hasilnya
  sendiri-sendiri: cookie (callback `removeAllCookies` + `flush()`),
  Web Storage, dan izin lokasi.
- `SessionRules.clearSessionSucceeded(...)` / `clearSessionMessage(...)`
  menggabungkan ketiga hasil: status sukses hanya bila semuanya berhasil.
  Satu saja gagal/tidak terkonfirmasi, pesan menyebut bagian yang gagal
  (cookie / storage web / izin lokasi) dan menyatakan logout lokal belum
  tentu berhasil.
- Guard `AtomicBoolean` memastikan callback async dan kegagalan sinkron
  hanya menghasilkan satu hasil akhir.
- Cookie tidak dibaca/diekstrak; profil akun lain tidak disentuh.
  Dashboard/tab/Account Manager tidak diubah; Task 005/006 tidak dimulai.

## Unit test baru (SessionRules)

1. Cookie berhasil tetapi storage gagal = bukan sukses, pesan menyebut
   storage web.
2. Cookie berhasil tetapi izin lokasi gagal = bukan sukses, pesan
   menyebut izin lokasi.
3. Seluruh operasi berhasil = sukses; cookie gagal walau lainnya
   berhasil = bukan sukses.

Isolasi login nyata tetap belum teruji (butuh perangkat multi-profile +
login pemilik sendiri).
