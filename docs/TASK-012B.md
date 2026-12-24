# Task 012B — Fix GeckoView black screen

Branch: experiment/geckoview-spike (tidak merge ke main).
Modul utama :app dan Dashboard tidak diubah.

## Penyebab layar hitam (versi 012)
1. Sesi dibuka (`session.open`) dan `loadUri(muse.ai)` dipanggil
   sebelum GeckoView terpasang/terlayout (surface belum ada),
   halaman pertama langsung muse.ai yang berat + redirect.
2. Tidak ada `NavigationDelegate.onLoadError`: gagal muat
   (jaringan/VPN/403) tampil sebagai layar kosong gelap.
3. Tidak ada indikator loading; latar window gelap (#0B1026)
   membuat halaman kosong terlihat hitam total.

## Perbaikan (spike/src/main/java/com/multimuse/geckospike/SpikeActivity.kt)
- GeckoView MATCH_PARENT di FrameLayout berlatar putih.
- Sesi dipasang ke view (`setSession`) dulu, `open` + `loadUri`
  setelah layout (`geckoView.post`), ukuran view dilog.
- Overlay loading (ProgressBar + persen) sampai
  `onFirstContentfulPaint` / `onPageStop(success)`.
- Overlay error jelas dari `onLoadError` (URI, kategori, kode)
  + tombol Coba Lagi / Tes HTTPS Sederhana; crash/kill juga
  menampilkan pesan, bukan layar hitam.
- Halaman awal HTTPS sederhana https://example.com/ (bukti
  engine), tombol Muse.ai terpisah untuk login resmi.
- Popup: view dipasang dulu baru `open`, contextId sama.
- Log tag `SpikeGecko`: runtime, layout, setSession, open,
  loadUri, pageStart/Stop, firstContentfulPaint, loadError.

Satu akun = satu contextId tetap. Tidak membaca/menyimpan
cookie, token, atau password.
