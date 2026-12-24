# Task 012 — GeckoView Technical Spike

Branch: `experiment/geckoview-spike` (dari baseline main
`ee92e41257a7eb2ee1910379e8a77e42919bb46f`). Tidak digabung ke main.
Aplikasi utama `:app` (Dashboard, database, WebView) tidak diubah;
spike adalah modul terpisah `:spike` (`com.multimuse.geckospike`)
yang hanya hidup di branch ini.

## Yang dibuktikan

- Satu `GeckoRuntime`, dua `GeckoSession` dengan `contextId`
  berbeda: `multimuse-spike-account-a` dan
  `multimuse-spike-account-b` (satu akun = satu contextId = satu sesi).
- Browser internal terlihat di dalam aplikasi; tombol Akun A/B
  berpindah sesi tanpa mencampur cookie/storage.
- Popup (`window.open`, mis. login Meta/FB/IG) tampil sebagai overlay
  `GeckoView` dengan contextId akun yang sama, bisa ditutup.
- Tombol uji isolasi cookie (httpbin): set cookie pada akun aktif,
  cek cookie — cookie akun lain tidak boleh terlihat. Ini alat
  bukti spike, bukan fitur produk.
- Login resmi muse.ai dilakukan pemilik sendiri di UI resmi.
  Aplikasi tidak membaca/menyimpan cookie, token, atau password.
  Tidak ada endpoint privat, reverse engineering, atau Multi Chat
  palsu.

## Engine

GeckoView 140.0.20250707120347 dari maven.mozilla.org, varian
`geckoview-arm64-v8a` (Redmi Note 9 Pro) dan `geckoview-x86_64`
(emulator), APK split per ABI tanpa universal APK.

## Batasan jujur

- Login Muse.ai/Meta nyata dan chat ketik/kirim/baca hanya bisa
  dibuktikan di Redmi pemilik dengan login sendiri; emulator tidak
  punya akun pemilik dan tidak boleh diisi kredensial siapa pun.
- Multi Chat agregasi percakapan: tidak ada mekanisme resmi yang
  ditemukan (sama seperti Task 006/011); tidak diimplementasikan.
