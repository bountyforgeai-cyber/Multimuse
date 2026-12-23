# Task 004 — Isolated Login Sessions

Baseline: `049d9bcdadec9d85c0420dcb987631d967caaee5` (main)

## Audit implementasi lama
- Nama profil stabil dari ID akun (`multimuse_<id>`), bukan label. Rename tidak mengubah profil. Benar.
- `MULTI_PROFILE` dicek runtime, profil dibuat + `WebViewCompat.setProfile` sebelum `loadUrl`. Benar.
- CELAH: bila multi-profile TIDAK didukung, WebView tetap dibuka dengan profil default bersama,
  sehingga sesi antar akun bisa tercampur. Harus diblokir, bukan hanya diberi label.
- CELAH: WebView tidak dihancurkan saat pindah akun/keluar layar; cookie tidak di-flush eksplisit.
- CELAH: hapus akun lokal tidak menghapus profil WebView-nya (sesi yatim tertinggal).
- Belum ada cara logout/hapus sesi satu akun tanpa menyentuh akun lain.

## Rencana (minimal, scope Task 004 saja)
1. Aturan murni `SessionRules`: sesi terisolasi hanya boleh dibuka bila multi-profile didukung.
2. Tidak didukung -> tombol Buka Sesi nonaktif + penjelasan jujur; fallback browser resmi
   tetap ada dengan peringatan sesi browser tidak terpisah antar akun.
3. Didukung -> profil per ID akun, cookie pihak ketiga hanya di profil itu (redirect login resmi),
   DOM storage per profil, akses file/konten mati, mixed content dilarang.
4. WebView dihancurkan + cookie profil di-flush saat pindah akun/keluar.
5. Hapus akun lokal ikut menghapus profil WebView akun itu saja (bila didukung).
6. Tombol hapus sesi akun terpilih: bersihkan cookie/storage profil itu saja (logout lokal),
   akun lain tidak disentuh. Tanpa membaca/mengekstrak cookie, tanpa password/token di log.
7. Dashboard, 3 tab, Private Chat (catatan), Multi Chat tidak diubah.

## Batas bukti
- Login nyata A/B butuh kredensial pengguna di perangkat yang mendukung multi-profile;
  executor tidak meminta/menerima password, jadi klaim login A/B TIDAK dibuat.
- Emulator API 31 sebelumnya: multi-profile tidak didukung -> yang dibuktikan di sana adalah
  pemblokiran sesi bersama + fallback jujur. Isolasi nyata menunggu perangkat target (Redmi).
