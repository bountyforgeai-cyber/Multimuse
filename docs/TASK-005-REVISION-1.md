# Task 005 Revision 1 — Popup profile + WebView cleanup

Baseline: `27ee75b7ed37c2a81468e259c19786b655d1a3c0` (main).
Executor: Muse.ai — Muse Spark.

## Masalah dari review Lead

1. `WebChromeClient.onCreateWindow` membuat popup `WebView(ctx)` tanpa
   `WebViewCompat.setProfile()`, jadi klaim popup memakai sesi akun yang
   sama tidak terpenuhi (popup bisa memakai profil default/bersama).
2. `DisposableEffect`/`onDispose` Private Chat harus memakai referensi
   WebView terbaru, bukan nilai null yang tertangkap saat effect dibuat.

## Perbaikan

### Popup login

- Aturan murni di `PrivateChatRules`: `popupProfileName(account)` =
  profil WebView akun terpilih (berbasis ID akun, bukan label),
  `canCreatePopup(multiProfileSupported, profileName)`, dan
  `popupBlockedMessage()`.
- `onCreateWindow`: popup hanya dibuat bila multi-profile didukung dan
  nama profil akun ada. Profil akun yang sama dipasang dengan
  `WebViewCompat.setProfile(popup, profileName)` sebelum transport/load
  apa pun; cookie pihak ketiga hanya di profil itu (redirect login resmi).
- Gagal memasang profil = popup dihancurkan, `onCreateWindow`
  mengembalikan `false`, pesan jujur ditampilkan. Popup tidak pernah
  diteruskan dengan profil default/bersama.
- Popup memakai pembatasan yang sama dengan WebView utama (file/content
  access mati, mixed content dilarang, skema non-web diblokir/diserahkan
  ke aplikasi resmi) dan tidak bisa membuka popup bersarang.
- Navigasi popup dialihkan ke WebView utama sesi yang sama seperti
  sebelumnya. Popup dilacak dalam set: popup lama dihancurkan saat popup
  baru dibuat, `onCloseWindow` menghancurkan popup itu, dan cleanup sesi
  menghancurkan semua popup yang masih hidup.

### Lifecycle dan cleanup WebView

- Referensi WebView utama disimpan sebagai State holder eksplisit
  (`webViewState`); observer lifecycle dan `onDispose` membaca
  `webViewState.value` terbaru.
- `onDispose` (layar ditutup / pindah akun): flush cookie profil akun
  yang bersangkutan saja, lalu popup + WebView utama dihentikan
  (`stopLoading`), dilepas dari parent, dan dihancurkan (`destroy`).
  Tiap langkah dijaga `runCatching` sendiri agar satu kegagalan tidak
  melewatkan langkah lain atau menyebabkan crash.
- Guard `AtomicBoolean` memastikan cleanup hanya berjalan sekali.
  Profil akun lain tidak disentuh.

## Batasan dan kejujuran bukti

Dashboard pixel, tiga tab, Account Manager, dan Multi Chat tidak diubah.
Task 006 tidak dimulai. Tidak ada endpoint tidak resmi, scraping,
ekstraksi cookie, bypass keamanan, atau distribusi APK debug.
Popup login dan isolasi login nyata TIDAK diklaim berhasil: emulator
yang tersedia (API 31, WebView 91) tidak mendukung MULTI_PROFILE,
sehingga sesi dalam aplikasi tetap diblokir di sana dan jalur popup
tidak bisa diuji nyata. Pembuktian butuh perangkat yang mendukung
MULTI_PROFILE (target Redmi Note 9 Pro) + login pengguna sendiri.
