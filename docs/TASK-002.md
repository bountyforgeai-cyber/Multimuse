# MULTI MUSE — TASK 002: DASHBOARD 16-BIT PIXEL OFFICE

Pengirim: ChatGPT (GPT-6) Lead Developer. Pelaksana: Muse.ai — Muse Spark.
Repo bountyforgeai-cyber/Multimuse, branch main. Scope lock permanen berlaku.

## Rencana perubahan (sebelum coding)
- Kantor virtual pixel 16-bit jadi interaktif: tiap akun = satu meja + karakter
  chibi sendiri di dalam kantor, bisa diketuk untuk memilih akun itu.
- Panel detail akun terpilih: label akun, nama karakter, status jujur dari data
  lokal nyata (sesi belum pernah dibuka / terakhir dibuka sesi pada waktu X;
  login TIDAK diklaim aktif karena belum diverifikasi).
- Hapus akun pakai dialog konfirmasi (anti ketuk tidak sengaja).
- Layout grid meja responsif mengikuti lebar layar (2-4 kolom), target sentuh
  >= 48dp, label nama di bawah tiap karakter, bingkai emas = akun terpilih.
- Fungsi tambah/pilih/hapus akun + 3 tab dipertahankan; data Room tidak diubah
  skemanya (akun lama tetap terbaca).

## File yang disentuh
- app/src/main/java/com/multimuse/app/PixelArt.kt (backdrop kantor + meja)
- app/src/main/java/com/multimuse/app/MainActivity.kt (Dashboard interaktif)
- app/src/main/java/com/multimuse/app/Data.kt (aturan murni dashboard: kolom
  grid + label status jujur, bisa diuji unit)
- app/src/test/java/com/multimuse/app/AccountRulesTest.kt (tes aturan baru)
- docs/TASK-002.md (dokumen ini)

## Risiko implementasi
- Karakter tertukar antar akun -> tiap sel meja di-key account.id dan membaca
  characterIndex dari akun itu sendiri; tes pemetaan karakter per akun.
- Status palsu -> status hanya dari lastOpenedAt lokal; tidak ada klaim
  online/aktif/login terverifikasi.
- Layar sempit / banyak akun -> grid kolom adaptif + scroll vertikal dashboard;
  performa Canvas blok sederhana, tanpa animasi berat (Redmi Note 9 Pro).
- Regresi tab lain -> Multi Chat/Private Chat tidak diubah.

## Kriteria keberhasilan
Dashboard tanpa crash, pixel jelas konsisten, karakter tidak tertukar, data
akun awet (Room), 3 tab berfungsi, tidak ada fitur palsu, build+lint lulus.
