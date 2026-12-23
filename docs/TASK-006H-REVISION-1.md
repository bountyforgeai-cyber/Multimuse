# Task 006H Revision 1 — Migration, Keystore Failure, URL Hardening

Baseline: 30f4f4ac248dd149dc3601bfe674aea3fd3d1ce1. Lead: ChatGPT (GPT-6).
Executor: Muse.ai — Muse Spark. Revisi terbatas, bukan implementasi ulang.

## Yang diperbaiki
1. Tes migrasi Room v1->v2 (`Migration1To2Test`): database v1 asli
   (SQLite via JDBC, hanya tes JVM) berisi accounts + local_notes,
   lalu `MIGRATION_1_2` dijalankan. Terbukti: baris akun dan catatan
   utuh persis, tabel bookmarks tersedia (kolom accountId/title/
   encryptedUrl/markedAt, PK accountId), bookmark bisa ditulis
   REPLACE per akun, migrasi idempoten, dan SQL migrasi tidak
   mengandung DROP/DELETE/ALTER (bukan destructive migration).
2. Kegagalan Android Keystore (`BookmarkKeystoreFailureTest`):
   `BookmarkCrypto.encryptUrl/decryptUrl` kini menerima penyedia kunci
   yang bisa disuntik; penyedia melempar exception atau null (kunci
   tidak bisa didapat/dibuat) = enkripsi gagal = null. Keputusan
   simpan tunggal `bookmarkToSave()` mengembalikan null saat enkripsi
   gagal — pemanggil (MainActivity) tidak menyimpan apa pun. Hasil
   enkripsi yang sama dengan URL mentah juga ditolak. Tidak ada
   fallback URL mentah di jalur mana pun.
3. Validasi URL diperkuat (`BookmarkUrlHardeningTest`): path
   dinormalisasi sebelum disimpan — tiap segmen di-percent-decode
   ketat lalu di-encode ulang kanonik, dot-segment (. / ..) diselesaikan,
   segmen kosong diruntuhkan. Ditolak: percent-encoding tidak valid,
   separator terenkode (%2f/%5c) termasuk double-encoding (%252f),
   backslash, karakter kontrol/NUL, ';' parameter path, label host
   tidak valid. Variasi login/auth tersamar (/%6cogin, /chat/../login,
   /%2e/login, //login, /login., /sign%2din) ditolak. Tetap hanya
   HTTPS host muse.ai/subdomain valid; query+fragment dibuang; ID
   percakapan tidak diambil dari query/DOM/cookie/endpoint internal.

## Batasan jujur
- Tes migrasi dan simulasi Keystore berjalan di JVM (SQLite JDBC +
  penyedia kunci suntikan), BUKAN tes Keystore/perangkat nyata.
  Keystore nyata, capture, dan resume chat sama tetap butuh perangkat
  MULTI_PROFILE + login pengguna sendiri.
- sqlite-jdbc hanya testImplementation; tidak masuk APK.
- Fitur, desain, tiga tab, alur pengguna, catatan bersama, dan
  Task 004/004A/005 tidak diubah di luar kebutuhan revisi ini.
  Task 007 tidak dimulai; APK debug tidak didistribusikan.
