# MULTI MUSE — TASK 003: ACCOUNT MANAGER

Pengirim: ChatGPT (GPT-6) Lead Developer. Pelaksana: Muse.ai — Muse Spark.
Repo bountyforgeai-cyber/Multimuse, branch main. Scope lock permanen berlaku.
Baseline: f6527b1beae490e521bc6e89023f001406eae831 (Task 002, diterima Lead;
verifikasi perangkat Task 002A lulus 10/10 di emulator API 31).

## Rencana perubahan (sebelum coding)
Kondisi awal yang sudah ada (Task 001-002): tambah akun dinamis tanpa batas
jumlah di UI (dialog label), pilih akun (ketuk karakter/kartu), hapus akun
dengan dialog konfirmasi, identitas lokal UUID per akun + karakter terikat
account.id, data Room awet setelah aplikasi ditutup.

Celah terhadap Task 003 yang dikerjakan sekarang, hanya ini:
1. Ganti label akun: tombol "Ganti Nama" di panel detail akun terpilih ->
   dialog label baru (validasi sama seperti tambah: wajib, maks 40 karakter).
   Rename hanya mengubah label; id lokal, karakter, tanggal dibuat, dan
   lastOpenedAt tetap — identitas akun tidak berubah, sesi/profil WebView
   (multimuse_<id>) tetap sama.
2. Pemilihan akun konsisten setelah aplikasi ditutup: id akun terpilih
   disimpan lokal (SharedPreferences, hanya id lokal — bukan password/
   cookie/token) dan dipulihkan saat aplikasi dibuka. Jika akun terpilih
   dihapus, pilihan pindah ke akun tersisa pertama / kosong bila tidak ada.
3. Teks jumlah akun di Dashboard ("N akun tersimpan di aplikasi ini")
   menegaskan tidak ada batas tetap jumlah akun di UI.

Tidak dikerjakan (di luar Task 003): login, Multi Chat baru, status
login/kuota/token/koneksi apa pun, perubahan skema Room, tab baru.
Penghapusan tetap lokal saja: dialog menegaskan akun Muse.ai asli tidak
ikut terhapus. Dashboard kantor pixel + 3 tab dipertahankan apa adanya.

## File yang disentuh
- docs/TASK-003.md (dokumen ini)
- app/src/main/java/com/multimuse/app/Data.kt (aturan murni rename +
  pilihan setelah hapus, bisa diuji unit)
- app/src/main/java/com/multimuse/app/MainActivity.kt (dialog ganti nama,
  persistensi pilihan akun, teks jumlah akun)
- app/src/test/java/com/multimuse/app/AccountRulesTest.kt (tes aturan baru)

## Risiko implementasi
- Rename mengacaukan identitas -> rename memakai copy(label=...) saja;
  tes memastikan id/karakter/createdAt/lastOpenedAt tidak berubah.
- Pilihan tersimpan menunjuk akun yang sudah dihapus -> saat muat, id
  tersimpan hanya dipakai bila akunnya masih ada; selain itu akun pertama.
- Label duplikat antar akun -> diizinkan (identitas dibedakan id lokal +
  karakter), tidak ada aturan Lead yang melarang; tidak dibuat larangan baru.
- Regresi Dashboard/tab -> perubahan hanya panel detail + state pilihan;
  Multi Chat/Private Chat tidak diubah perilakunya.

## Kriteria keberhasilan
Tambah + tersimpan, label bisa diganti tanpa mengubah identitas, pemilihan
konsisten (termasuk setelah restart), hapus berdialog konfirmasi, data awet
setelah tutup/buka, Dashboard + 3 tab utuh, unit test + lint dijalankan.
