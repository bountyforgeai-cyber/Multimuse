package com.multimuse.app

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.launch

private const val MUSE_URL = PrivateChatRules.MUSE_URL

private val Gold = Color(0xFFF5C542)
private val Navy = Color(0xFF10141F)
private val Panel = Color(0xFF1B2340)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = MultiMuseDb.get(this).dao()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Gold, background = Navy, surface = Panel,
                onBackground = Color(0xFFF5EFE0), onSurface = Color(0xFFF5EFE0)
            )) { MultiMuseApp(dao) }
        }
    }
}

@Composable
private fun MultiMuseApp(dao: MultiMuseDao) {
    val accounts by dao.observeAccounts().collectAsState(initial = emptyList())
    var tab by remember { mutableIntStateOf(0) }
    // Pilihan akun konsisten setelah aplikasi ditutup (Task 003): yang
    // disimpan hanya id lokal akun, bukan password/cookie/token.
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("multimuse_ui", android.content.Context.MODE_PRIVATE)
    }
    var selectedId by remember {
        mutableStateOf(prefs.getString("selected_account_id", null))
    }
    fun selectAccount(id: String?) {
        selectedId = id
        prefs.edit().apply {
            if (id == null) remove("selected_account_id")
            else putString("selected_account_id", id)
        }.apply()
    }
    // Id tersimpan hanya dipakai bila akunnya masih ada.
    val selected = accounts.firstOrNull { it.id == selectedId } ?: accounts.firstOrNull()
    // URL bookmark "Lanjutkan Chat" (Task 006H) hanya untuk akun pemiliknya;
    // dibersihkan begitu pengguna memilih akun lain secara manual.
    var pendingBookmarkUrl by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = Navy,
        bottomBar = {
            NavigationBar(containerColor = Panel) {
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Filled.Home, null) }, label = { Text("Dashboard") })
                NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Filled.Groups, null) }, label = { Text("Multi Chat") })
                NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Filled.Chat, null) }, label = { Text("Private Chat") })
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                0 -> Dashboard(dao, accounts, selected?.id,
                    onSelect = { selectAccount(it.ifEmpty { null }) },
                    onOpen = { selectAccount(it); tab = 2 })
                1 -> MultiChat(dao, accounts,
                    onOpen = { selectAccount(it); pendingBookmarkUrl = null; tab = 2 },
                    onContinue = { id, url ->
                        selectAccount(id); pendingBookmarkUrl = url; tab = 2
                    })
                else -> PrivateChat(dao, accounts, selected, pendingBookmarkUrl) {
                    selectAccount(it); pendingBookmarkUrl = null
                }
            }
        }
    }
}

@Composable
private fun Dashboard(
    dao: MultiMuseDao, accounts: List<AccountEntity>, selectedId: String?,
    onSelect: (String) -> Unit, onOpen: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }
    var label by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<AccountEntity?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var pendingRename by remember { mutableStateOf<AccountEntity?>(null) }
    var renameLabel by remember { mutableStateOf("") }
    var renameError by remember { mutableStateOf<String?>(null) }
    val selected = accounts.firstOrNull { it.id == selectedId } ?: accounts.firstOrNull()

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("MULTI MUSE", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Gold)
                Text("  kantor virtual akun Muse kamu",
                    fontSize = 12.sp, color = Color(0xFFCBD5E1), maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
            // Rev2: tab akun horizontal (bukan navigasi utama). Satu tab per
            // akun: avatar karakter + nama, bisa digeser, terpilih berpenanda
            // emas, tombol Tambah Akun di ujung daftar.
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                accounts.forEach { account ->
                    val isSelected = account.id == selected?.id
                    Column(
                        Modifier.size(width = 76.dp, height = 84.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) Color(0xFF3A2E12) else Panel)
                            .border(if (isSelected) 2.dp else 1.dp,
                                if (isSelected) Gold else Color(0xFF334155),
                                RoundedCornerShape(10.dp))
                            .clickable { onSelect(account.id) }
                            .semantics {
                                contentDescription = "Tab akun ${account.label}, karakter " +
                                    PIXEL_CHARACTERS[account.characterIndex
                                        .mod(PIXEL_CHARACTERS.size)].name +
                                    if (isSelected) ", terpilih" else ""
                            }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PixelCharacterView(account.characterIndex, Modifier.size(48.dp))
                        Text(account.label, fontSize = 11.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Gold else Color(0xFFF5EFE0))
                        Box(Modifier.size(width = 36.dp, height = 3.dp)
                            .background(if (isSelected) Gold else Color.Transparent))
                    }
                }
                Column(
                    Modifier.size(width = 76.dp, height = 84.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Transparent)
                        .border(1.dp, Gold, RoundedCornerShape(10.dp))
                        .clickable { showAdd = true }
                        .semantics { contentDescription = "Tambah Akun Muse" }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Filled.Add, null, tint = Gold, modifier = Modifier.size(28.dp))
                    Text("Tambah Akun", fontSize = 10.sp, color = Gold,
                        textAlign = TextAlign.Center, maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            // Rev2: SATU ruangan pixel 16-bit menyatu menampilkan karakter +
            // meja akun TERPILIH saja (bukan kumpulan kartu/meja semua akun).
            Box(Modifier.fillMaxWidth().height(300.dp)
                .border(1.dp, Color(0xFF54381F)).background(Panel)) {
                PixelOfficeBackdrop(Modifier.matchParentSize())
                if (selected == null) {
                    Column(Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        PixelDesk(0, Modifier.size(110.dp))
                        Text("Kantor masih kosong. Tambah akun pertama kamu.",
                            color = Color(0xFFF5EFE0), textAlign = TextAlign.Center)
                    }
                } else {
                    Column(Modifier.fillMaxSize().padding(top = 58.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom) {
                        PixelDesk(selected.characterIndex,
                            Modifier.width(175.dp).aspectRatio(1.15f))
                        Spacer(Modifier.height(4.dp))
                        // Papan nama kayu akun terpilih di lantai depan meja.
                        Box(Modifier.background(Color(0xFF6B4A2B))
                            .border(1.dp, Gold)
                            .padding(horizontal = 14.dp, vertical = 3.dp)) {
                            Text(selected.label + "  •  " +
                                PIXEL_CHARACTERS[selected.characterIndex
                                    .mod(PIXEL_CHARACTERS.size)].name,
                                fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Gold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "${accounts.size} akun tersimpan • ketuk tab buat ganti akun • login sendiri " +
                    "di sesi akun, aplikasi tidak meminta password / mengambil cookie.",
                fontSize = 11.sp, color = Color(0xFF94A3B8)
            )
        }
        // Panel detail ringkas (Rev1): satu baris identitas + satu baris tombol,
        // tidak mendominasi layar. Status dari data lokal nyata saja.
        if (selected != null) item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel),
                modifier = Modifier.fillMaxWidth().border(1.dp, Color(0xFF334155))) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    PixelCharacterView(selected.characterIndex, Modifier.size(44.dp))
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(selected.label + "  •  " + PIXEL_CHARACTERS[selected.characterIndex
                            .mod(PIXEL_CHARACTERS.size)].name,
                            fontWeight = FontWeight.Bold, fontSize = 15.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(DashboardRules.statusLabel(selected.lastOpenedAt) +
                            " • dibuat " + DashboardRules.formatTime(selected.createdAt),
                            fontSize = 11.sp, color = Color(0xFF94A3B8),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(Modifier.padding(horizontal = 10.dp).padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onOpen(selected.id) }, Modifier.weight(1.2f)) {
                        Text("Buka Sesi", maxLines = 1)
                    }
                    OutlinedButton(onClick = {
                        pendingRename = selected; renameLabel = selected.label; renameError = null
                    }, Modifier.weight(1f)) {
                        Icon(Icons.Filled.Edit, null, Modifier.size(16.dp))
                        Text(" Ganti Nama", maxLines = 1, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { pendingDelete = selected; deleteError = null },
                        Modifier.weight(0.8f)) {
                        Icon(Icons.Filled.Delete, null, Modifier.size(16.dp),
                            tint = Color(0xFFF87171))
                        Text(" Hapus", color = Color(0xFFF87171), maxLines = 1, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    pendingDelete?.let { account ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus akun ${account.label}?") },
            text = {
                Column {
                    Text("Label akun dan catatan lokalnya dihapus dari aplikasi ini. " +
                        "Akun Muse.ai kamu sendiri tidak ikut terhapus.")
                    deleteError?.let { Text(it, color = Color(0xFFF87171)) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    // Profil sesi akun ini saja dihapus dulu; akun lain tidak
                    // disentuh. Bila deleteProfile gagal, akun lokal TIDAK
                    // dihapus dan kegagalan ditampilkan (Task 004A).
                    val outcome = deleteWebProfile(SessionRules.cleanupTargetProfile(account))
                    if (SessionRules.shouldDeleteLocalAccount(outcome)) {
                        scope.launch { dao.deleteNotesFor(account.id); dao.deleteBookmark(account.id); dao.deleteAccount(account.id) }
                        onSelect(AccountRules.selectionAfterDelete(accounts, account.id, selectedId) ?: "")
                        pendingDelete = null; deleteError = null
                    } else {
                        deleteError = SessionRules.profileDeleteFailureMessage(account.label)
                    }
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Batal") } }
        )
    }

    pendingRename?.let { account ->
        AlertDialog(
            onDismissRequest = { pendingRename = null },
            title = { Text("Ganti Nama Akun") },
            text = {
                Column {
                    Text("Label lokal saja yang berubah. Akun, karakter, dan sesinya tetap sama.")
                    OutlinedTextField(renameLabel, { renameLabel = it },
                        label = { Text("Nama akun") }, singleLine = true)
                    renameError?.let { Text(it, color = Color(0xFFF87171)) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val renamed = AccountRules.renamed(account, renameLabel)
                    if (renamed == null) renameError = "Nama wajib diisi, maksimal 40 karakter."
                    else scope.launch { dao.updateAccount(renamed); pendingRename = null }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { pendingRename = null }) { Text("Batal") } }
        )
    }

    if (showAdd) AlertDialog(
        onDismissRequest = { showAdd = false },
        title = { Text("Tambah Akun Muse") },
        text = {
            Column {
                Text("Kasih nama label buat akun ini. Jangan masukkan password di sini.")
                OutlinedTextField(label, { label = it }, label = { Text("Nama akun, mis. Muse Utama") },
                    singleLine = true)
                error?.let { Text(it, color = Color(0xFFF87171)) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val valid = AccountRules.validateLabel(label)
                if (valid == null) error = "Nama wajib diisi, maksimal 40 karakter."
                else scope.launch {
                    dao.insertAccount(AccountEntity(
                        label = valid,
                        characterIndex = AccountRules.nextCharacterIndex(accounts, PIXEL_CHARACTERS.size)))
                    label = ""; error = null; showAdd = false
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Batal") } }
    )
}

@Composable
private fun AccountPicker(accounts: List<AccountEntity>, selectedId: String?, onSelect: (String) -> Unit) {
    // Pemilih identitas ala mockup: label seksi + kartu avatar horizontal,
    // terpilih berbingkai emas + tanda centang. Bukan status online palsu.
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("✦ PILIH AKUN", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                color = Gold, modifier = Modifier.weight(1f))
            Text("${accounts.size} akun", fontSize = 12.sp, color = Color(0xFF94A3B8))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            accounts.forEach { account ->
                val isSelected = account.id == selectedId
                val character = PIXEL_CHARACTERS[account.characterIndex
                    .mod(PIXEL_CHARACTERS.size)]
                Box {
                    Column(Modifier.size(width = 72.dp, height = 100.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) Color(0xFF2A1B4D) else Panel)
                        .border(if (isSelected) 2.dp else 1.dp,
                            if (isSelected) Gold else Color(0xFF334155),
                            RoundedCornerShape(12.dp))
                        .clickable { onSelect(account.id) }
                        .semantics {
                            contentDescription = "Pilih akun ${account.label} untuk Private Chat" +
                                if (isSelected) ", terpilih" else ""
                        }
                        .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        PixelCharacterView(account.characterIndex, Modifier.size(44.dp))
                        Text(account.label, fontSize = 11.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Gold else Color(0xFFF5EFE0))
                        Text(character.name, fontSize = 10.sp, maxLines = 1,
                            color = character.accent, textAlign = TextAlign.Center)
                    }
                    if (isSelected) Box(Modifier.align(Alignment.TopEnd).size(20.dp)
                        .clip(RoundedCornerShape(6.dp)).background(Gold),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Check, null, tint = Color(0xFF10141F),
                            modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

/**
 * Hapus profil WebView satu akun (Task 004/004A). Hasil deleteProfile tidak
 * diabaikan: profil yang tidak ada = DELETED (tidak ada yang yatim), API
 * mengembalikan false / melempar = FAILED, tanpa multi-profile =
 * UNSUPPORTED (sesi tidak pernah dibuka, tidak ada profil).
 */
@SuppressLint("RequiresFeature")
private fun deleteWebProfile(profileName: String): SessionRules.ProfileDeleteOutcome {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
        return SessionRules.ProfileDeleteOutcome.UNSUPPORTED
    }
    return runCatching {
        val store = ProfileStore.getInstance()
        val exists = store.allProfileNames.contains(profileName)
        val deleted = if (exists) store.deleteProfile(profileName) else false
        SessionRules.profileDeleteOutcome(exists, deleted)
    }.getOrElse { SessionRules.ProfileDeleteOutcome.FAILED }
}

/**
 * Logout lokal satu akun (Task 004/004A Rev.1): bersihkan cookie + storage +
 * izin lokasi profil akun itu saja lewat API resmi AndroidX WebKit. Cookie
 * tidak dibaca/diekstrak, akun lain tidak disentuh. removeAllCookies itu
 * async: [onResult] hanya dipanggil dari callback-nya (atau kegagalan
 * sinkron), tepat satu hasil akhir, dan sukses hanya diklaim bila ketiga
 * operasi terkonfirmasi berhasil — kegagalan storage/izin lokasi tidak
 * ditelan runCatching jadi klaim sukses.
 */
@SuppressLint("RequiresFeature")
private fun clearWebProfileSession(profileName: String, onResult: (String, Boolean) -> Unit) {
    // Guard satu hasil akhir: callback async + kegagalan sinkron tidak
    // boleh sama-sama mengirim hasil.
    val delivered = java.util.concurrent.atomic.AtomicBoolean(false)
    fun deliver(message: String, succeeded: Boolean = false) {
        if (delivered.compareAndSet(false, true)) onResult(message, succeeded)
    }
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
        deliver(SessionRules.clearSessionUnsupportedMessage())
        return
    }
    runCatching {
        val profile = ProfileStore.getInstance().getOrCreateProfile(profileName)
        profile.cookieManager.removeAllCookies { cookiesRemoved ->
            // Tiap operasi profil ini saja, hasilnya dicatat sendiri-sendiri
            // setelah cookie selesai; flush gagal = cookie belum terkonfirmasi.
            val flushed = runCatching { profile.cookieManager.flush() }.isSuccess
            val webStorageCleared =
                runCatching { profile.webStorage.deleteAllData() }.isSuccess
            val geolocationCleared =
                runCatching { profile.geolocationPermissions.clearAll() }.isSuccess
            deliver(
                SessionRules.clearSessionMessage(
                    cookiesRemoved = cookiesRemoved && flushed,
                    webStorageCleared = webStorageCleared,
                    geolocationCleared = geolocationCleared
                ),
                SessionRules.clearSessionSucceeded(
                    cookiesRemoved && flushed, webStorageCleared, geolocationCleared)
            )
        }
    }.onFailure {
        deliver(SessionRules.clearSessionMessage(
            cookiesRemoved = false,
            webStorageCleared = false,
            geolocationCleared = false
        ))
    }
}

// MULTI_PROFILE dicek runtime via WebViewFeature sebelum dipakai; JavaScript
// wajib untuk muse.ai di WebView sesi pengguna sendiri.
@SuppressLint("RequiresFeature", "SetJavaScriptEnabled")
@Composable
private fun PrivateChat(
    dao: MultiMuseDao, accounts: List<AccountEntity>,
    selected: AccountEntity?, initialUrl: String? = null,
    onSelect: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showWeb by remember { mutableStateOf(false) }
    var confirmClearSession by remember { mutableStateOf(false) }
    var clearingSession by remember { mutableStateOf(false) }
    var clearSessionStatus by remember { mutableStateOf<String?>(null) }
    var note by remember(selected?.id) { mutableStateOf("") }
    var bookmarkStatus by remember(selected?.id) { mutableStateOf<String?>(null) }
    // URL awal sesi: bookmark akun ini bila datang dari Lanjutkan Chat,
    // selain itu halaman utama muse.ai. Pindah akun manual membersihkan
    // pendingBookmarkUrl di parent, jadi URL akun lain tidak pernah dipakai.
    var sessionUrl by remember(selected?.id) { mutableStateOf(initialUrl ?: MUSE_URL) }
    var browserError by remember { mutableStateOf<String?>(null) }
    // Pindah akun dari jalur mana pun: sesi akun lama ditutup, pemetaan
    // profil akun baru tidak pernah memakai WebView akun sebelumnya.
    LaunchedEffect(selected?.id) {
        showWeb = initialUrl != null; clearSessionStatus = null
    }
    val multiProfile = remember {
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
    }

    if (selected == null) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            Text("Tambah akun dulu di Dashboard.", color = Color(0xFFCBD5E1))
        }
        return
    }
    val notes by dao.observeNotes(selected.id).collectAsState(initial = emptyList())

    Column(Modifier.fillMaxSize()) {
        // Kepala halaman ala mockup: ikon gembok + judul dua warna.
        // Label DEMO/online di mockup tidak disalin; ini sesi asli.
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF2A1B4D))
                .border(1.dp, Gold, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Lock, null, tint = Gold, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.padding(start = 10.dp)) {
                Row {
                    Text("Private ", fontSize = 24.sp, fontWeight = FontWeight.Bold,
                        color = Color(0xFFF5EFE0))
                    Text("Chat", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Gold)
                }
                Text("Sesi Muse.ai asli, terpisah per akun",
                    fontSize = 12.sp, color = Color(0xFFCBD5E1))
            }
        }
        AccountPicker(accounts, selected.id) {
            onSelect(it); showWeb = false; clearSessionStatus = null
        }
        // Panel identitas akun terpilih; status profil dari kemampuan nyata
        // perangkat, bukan indikator online/login palsu.
        val selectedCharacter = PIXEL_CHARACTERS[selected.characterIndex
            .mod(PIXEL_CHARACTERS.size)]
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(14.dp)).background(Color(0xFF2A1B4D))
            .border(1.dp, selectedCharacter.accent, RoundedCornerShape(14.dp))
            .padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(RoundedCornerShape(12.dp))
                .background(selectedCharacter.shirt)
                .border(2.dp, Gold, RoundedCornerShape(12.dp)).padding(3.dp)) {
                PixelCharacterView(selected.characterIndex, Modifier.fillMaxSize())
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("Sesi untuk", fontSize = 11.sp, color = Color(0xFFC4B5FD))
                Text(selected.label, fontWeight = FontWeight.Bold, fontSize = 19.sp,
                    color = Color(0xFFF5EFE0), maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(selectedCharacter.name + "  •  " +
                    if (multiProfile) "Profil WebView terpisah aktif"
                    else "Multi-profile tidak didukung perangkat ini",
                    fontSize = 12.sp,
                    color = if (multiProfile) Color(0xFF4ADE80) else Color(0xFFF87171))
            }
        }
        if (!showWeb) {
            Row(Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Tanpa multi-profile, WebView akan memakai profil bersama dan
                // sesi bisa tercampur: tombol dinonaktifkan, bukan dibuka diam-diam.
                Button(onClick = {
                    sessionUrl = MUSE_URL
                    showWeb = true
                    scope.launch { dao.updateAccount(selected.copy(lastOpenedAt = System.currentTimeMillis())) }
                }, enabled = SessionRules.canOpenIsolatedSession(multiProfile),
                    modifier = Modifier.weight(1f)) { Text("Buka Sesi Muse") }
                OutlinedButton(onClick = {
                    browserError = runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(MUSE_URL)))
                    }.exceptionOrNull()?.let {
                        "Browser resmi tidak bisa dibuka di perangkat ini."
                    }
                }) { Icon(Icons.Filled.OpenInBrowser, null); Text(" Browser") }
            }
            Spacer(Modifier.height(8.dp))
            if (multiProfile) {
                Text(
                    "Login dilakukan kamu sendiri di halaman Muse.ai resmi, di profil " +
                        "terpisah akun ini. Area chat, input, dan tombol kirim adalah " +
                        "WebView Muse.ai asli — bukan simulasi. Jika Muse.ai menolak " +
                        "login di WebView, pakai tombol Browser, tapi browser tidak " +
                        "memisahkan sesi antar akun.",
                    Modifier.padding(horizontal = 16.dp), fontSize = 12.sp,
                    color = Color(0xFF94A3B8))
                OutlinedButton(
                    onClick = { confirmClearSession = true },
                    enabled = !clearingSession,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) { Text(if (clearingSession) "Menghapus sesi…" else "Hapus Sesi Akun Ini") }
            } else {
                // Fallback Multi-Profile ala mockup, isi jujur: sesi dalam
                // aplikasi diblokir, browser resmi tidak memisahkan sesi.
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp)).background(Color(0xFF241447))
                    .border(1.dp, Color(0xFF7C3AED), RoundedCornerShape(14.dp))
                    .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Lock, null, tint = Color(0xFFC084FC),
                        modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Multi-Profile Tidak Didukung", fontSize = 17.sp,
                        fontWeight = FontWeight.Bold, color = Color(0xFFF5EFE0),
                        textAlign = TextAlign.Center)
                    Text("WebView perangkat ini tidak bisa memisahkan profil per " +
                        "akun, jadi sesi di dalam aplikasi diblokir agar login " +
                        "antar akun tidak tercampur. Fallback: tombol Browser " +
                        "resmi di atas, tapi sesi browser tidak terpisah antar akun.",
                        fontSize = 12.sp, color = Color(0xFFC4B5FD),
                        textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        browserError?.let {
            Text(it, Modifier.padding(horizontal = 16.dp),
                fontSize = 12.sp, color = Color(0xFFF87171))
        }
        clearSessionStatus?.let {
            Text(it, Modifier.padding(horizontal = 16.dp),
                fontSize = 12.sp, color = Gold)
        }
        if (confirmClearSession) AlertDialog(
            onDismissRequest = { if (!clearingSession) confirmClearSession = false },
            title = { Text("Hapus sesi ${selected.label}?") },
            text = { Text("Cookie dan penyimpanan sesi akun ini saja yang dibersihkan " +
                "(logout lokal). Sesi akun lain tidak disentuh.") },
            confirmButton = {
                Button(onClick = {
                    // Dialog tetap terbuka sampai callback async selesai;
                    // status sukses/gagal baru ditampilkan dari callback.
                    showWeb = false
                    clearingSession = true
                    clearSessionStatus = null
                    clearWebProfileSession(SessionRules.cleanupTargetProfile(selected)) { msg, ok ->
                        clearingSession = false
                        clearSessionStatus = msg
                        confirmClearSession = false
                        // Metadata bookmark hanya dihapus bila cleanup sesi
                        // benar-benar berhasil penuh (Task 006H).
                        if (ok) scope.launch { dao.deleteBookmark(selected.id) }
                    }
                }, enabled = !clearingSession) {
                    Text(if (clearingSession) "Menghapus…" else "Hapus Sesi")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearSession = false },
                    enabled = !clearingSession) { Text("Batal") }
            }
        )
        if (showWeb && SessionRules.canOpenIsolatedSession(multiProfile)) {
            // key per akun: WebView baru tiap pindah akun, profil tidak tercampur.
            androidx.compose.runtime.key(selected.id) {
                // Referensi WebView disimpan sebagai State holder eksplisit
                // (Task 005 Revision 1): onDispose membaca .value terbaru,
                // bukan nilai null yang tertangkap saat effect dibuat.
                val webViewState = remember { mutableStateOf<WebView?>(null) }
                var webView by webViewState
                // Popup login yang masih hidup; semuanya berprofil akun ini
                // dan ikut dihancurkan saat sesi ditutup/pindah akun.
                val popupViews = remember { mutableSetOf<WebView>() }
                // Cleanup hanya boleh berjalan sekali, tidak berulang.
                val cleanedUp = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
                var progress by remember { mutableIntStateOf(0) }
                var pageError by remember { mutableStateOf<String?>(null) }
                var canGoBack by remember { mutableStateOf(false) }
                val lifecycleOwner = context as? LifecycleOwner
                // Hancurkan satu WebView: hentikan, lepas dari parent, lalu
                // destroy. Tiap langkah dijaga sendiri agar satu kegagalan
                // tidak melewatkan langkah lain / menyebabkan crash.
                fun destroyWebView(view: WebView) {
                    runCatching { view.stopLoading() }
                    runCatching {
                        (view.parent as? android.view.ViewGroup)?.removeView(view)
                    }
                    runCatching { view.destroy() }
                }
                // Lifecycle: pause/resume WebView mengikuti Activity;
                // keluar layar/pindah akun flush cookie profil ini lalu
                // WebView utama + popup dihancurkan agar tidak ada sesi
                // nyangkut. Profil akun lain tidak disentuh.
                DisposableEffect(selected.id, lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_PAUSE -> webViewState.value?.onPause()
                            Lifecycle.Event.ON_RESUME -> webViewState.value?.onResume()
                            else -> Unit
                        }
                    }
                    lifecycleOwner?.lifecycle?.addObserver(observer)
                    onDispose {
                        lifecycleOwner?.lifecycle?.removeObserver(observer)
                        if (cleanedUp.compareAndSet(false, true)) {
                            runCatching {
                                ProfileStore.getInstance()
                                    .getOrCreateProfile(selected.webProfileName)
                                    .cookieManager.flush()
                            }
                            // Salin dulu: destroy bisa memicu callback yang
                            // mengubah set popup.
                            popupViews.toList().forEach { destroyWebView(it) }
                            popupViews.clear()
                            webViewState.value?.let { destroyWebView(it) }
                            webViewState.value = null
                        }
                    }
                }
                BackHandler(enabled = canGoBack) { webView?.goBack() }
                // Toolbar sesi ala mockup: kembali / muat ulang / tutup,
                // semuanya mengendalikan WebView Muse.ai asli di bawah.
                Row(Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { webView?.goBack() }, enabled = canGoBack,
                        modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.ArrowBack, null, Modifier.size(16.dp))
                        Text(" Kembali", maxLines = 1, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { pageError = null; webView?.reload() },
                        modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Refresh, null, Modifier.size(16.dp))
                        Text(" Muat Ulang", maxLines = 1, fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { showWeb = false },
                        modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Close, null, Modifier.size(16.dp))
                        Text(" Tutup", maxLines = 1, fontSize = 12.sp)
                    }
                }
                // Tandai Chat Ini (Task 006H): satu-satunya jalur capture,
                // hanya saat pengguna menekan. Judul + URL aktif dari API
                // WebView resmi; DOM/isi pesan tidak dibaca.
                Button(onClick = {
                    val clean = BookmarkRules.sanitizedUrl(webView?.url)
                    if (clean == null) {
                        bookmarkStatus = BookmarkRules.invalidUrlMessage()
                    } else {
                        val title = BookmarkRules.sanitizedTitle(webView?.title)
                        // Enkripsi gagal (Keystore) = null = tidak
                        // menyimpan apa pun, bukan URL mentah.
                        val bookmark = BookmarkCrypto.bookmarkToSave(
                            accountId = selected.id, title = title, cleanUrl = clean)
                        if (bookmark == null) {
                            bookmarkStatus = BookmarkRules.encryptFailedMessage()
                        } else scope.launch {
                            dao.upsertBookmark(bookmark)
                            bookmarkStatus = BookmarkRules.markedMessage()
                        }
                    }
                }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Icon(Icons.Filled.Bookmark, null, Modifier.size(16.dp))
                    Text(" Tandai Chat Ini")
                }
                bookmarkStatus?.let {
                    Text(it, Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        fontSize = 12.sp, color = Gold)
                }
                Text(
                    "Sesi ${selected.label} di muse.ai resmi. Halaman terbuka " +
                        "bukan bukti login berhasil — aplikasi tidak memeriksa " +
                        "atau menyimpan kredensial kamu.",
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    fontSize = 12.sp, color = Color(0xFF94A3B8)
                )
                if (progress in 1..99) {
                    Text("Memuat muse.ai… $progress%",
                        Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                        fontSize = 12.sp, color = Color(0xFFC4B5FD))
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        color = Gold, trackColor = Color(0xFF2A1B4D)
                    )
                }
                pageError?.let { error ->
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(error, Modifier.weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF3B1220))
                            .border(1.dp, Color(0xFFF87171), RoundedCornerShape(10.dp))
                            .padding(8.dp),
                            fontSize = 12.sp, color = Color(0xFFFCA5A5))
                        TextButton(onClick = { pageError = null; webView?.reload() }) {
                            Text("Coba Lagi")
                        }
                    }
                }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            // Profil per ID akun dipasang sebelum load apa pun.
                            val profile = ProfileStore.getInstance()
                                .getOrCreateProfile(selected.webProfileName)
                            WebViewCompat.setProfile(this, selected.webProfileName)
                            // Cookie hanya di profil akun ini; pihak ketiga
                            // diizinkan di profil ini untuk redirect login resmi.
                            profile.cookieManager.setAcceptCookie(true)
                            profile.cookieManager.setAcceptThirdPartyCookies(this, true)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.mixedContentMode =
                                WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            // Popup login resmi (window.open): profil akun
                            // yang sama dipasang ke popup SEBELUM popup
                            // memuat konten apa pun (Task 005 Revision 1).
                            // Popup tidak pernah memakai profil
                            // default/bersama; bila profil tidak bisa
                            // dipasang, popup diblokir eksplisit.
                            settings.setSupportMultipleWindows(true)
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView, newProgress: Int) {
                                    progress = newProgress
                                    canGoBack = view.canGoBack()
                                }
                                override fun onCreateWindow(
                                    view: WebView, isDialog: Boolean,
                                    isUserGesture: Boolean, resultMsg: Message
                                ): Boolean {
                                    val profileName =
                                        PrivateChatRules.popupProfileName(selected)
                                    if (!PrivateChatRules.canCreatePopup(
                                            multiProfile, profileName)) {
                                        pageError = PrivateChatRules.popupBlockedMessage()
                                        return false
                                    }
                                    val popup = WebView(ctx)
                                    // Profil akun ini dipasang sebelum
                                    // transport/load apa pun. Gagal pasang =
                                    // popup dihancurkan + diblokir, bukan
                                    // diteruskan dengan profil bersama.
                                    val profileAttached = runCatching {
                                        val popupProfile = ProfileStore.getInstance()
                                            .getOrCreateProfile(profileName)
                                        WebViewCompat.setProfile(popup, profileName)
                                        popupProfile.cookieManager.setAcceptCookie(true)
                                        popupProfile.cookieManager
                                            .setAcceptThirdPartyCookies(popup, true)
                                    }.isSuccess
                                    if (!profileAttached) {
                                        destroyWebView(popup)
                                        pageError = PrivateChatRules.popupBlockedMessage()
                                        return false
                                    }
                                    popup.settings.javaScriptEnabled = true
                                    popup.settings.domStorageEnabled = true
                                    popup.settings.allowFileAccess = false
                                    popup.settings.allowContentAccess = false
                                    popup.settings.mixedContentMode =
                                        WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    // Popup tidak membuka popup bersarang
                                    // yang bisa lolos dari profil akun ini.
                                    popup.settings.setSupportMultipleWindows(false)
                                    popup.webChromeClient = object : WebChromeClient() {
                                        override fun onCloseWindow(window: WebView) {
                                            popupViews.remove(window)
                                            destroyWebView(window)
                                        }
                                    }
                                    popup.webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            v: WebView, request: WebResourceRequest
                                        ): Boolean {
                                            val url = request.url.toString()
                                            when (PrivateChatRules.navigationAction(url)) {
                                                PrivateChatRules.NavigationAction
                                                    .LOAD_IN_WEBVIEW -> view.loadUrl(url)
                                                PrivateChatRules.NavigationAction
                                                    .OPEN_EXTERNAL -> runCatching {
                                                        ctx.startActivity(Intent(
                                                            Intent.ACTION_VIEW, Uri.parse(url)))
                                                    }
                                                PrivateChatRules.NavigationAction.BLOCK ->
                                                    pageError = PrivateChatRules
                                                        .blockedNavigationMessage()
                                            }
                                            return true
                                        }
                                    }
                                    // Popup lama (isinya sudah dialihkan ke
                                    // WebView utama) dihancurkan agar tidak
                                    // menumpuk; yang baru dilacak untuk
                                    // cleanup saat sesi ditutup/pindah akun.
                                    popupViews.toList().forEach { destroyWebView(it) }
                                    popupViews.clear()
                                    popupViews.add(popup)
                                    val transport = resultMsg.obj as WebView.WebViewTransport
                                    transport.webView = popup
                                    resultMsg.sendToTarget()
                                    return true
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView, request: WebResourceRequest
                                ): Boolean {
                                    val url = request.url.toString()
                                    return when (PrivateChatRules.navigationAction(url)) {
                                        PrivateChatRules.NavigationAction.LOAD_IN_WEBVIEW -> false
                                        PrivateChatRules.NavigationAction.OPEN_EXTERNAL -> {
                                            runCatching {
                                                ctx.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            }
                                            true
                                        }
                                        PrivateChatRules.NavigationAction.BLOCK -> {
                                            pageError =
                                                PrivateChatRules.blockedNavigationMessage()
                                            true
                                        }
                                    }
                                }
                                override fun onPageStarted(
                                    view: WebView, url: String?, favicon: android.graphics.Bitmap?
                                ) { progress = 1; pageError = null }
                                override fun onPageFinished(view: WebView, url: String?) {
                                    progress = 100
                                    canGoBack = view.canGoBack()
                                }
                                override fun onReceivedError(
                                    view: WebView, request: WebResourceRequest,
                                    error: WebResourceError
                                ) {
                                    if (request.isForMainFrame) {
                                        progress = 100
                                        pageError = PrivateChatRules.pageErrorMessage()
                                    }
                                }
                                override fun onReceivedHttpError(
                                    view: WebView, request: WebResourceRequest,
                                    errorResponse: WebResourceResponse
                                ) {
                                    if (request.isForMainFrame &&
                                        errorResponse.statusCode >= 400) {
                                        pageError = PrivateChatRules.pageErrorMessage(
                                            errorResponse.statusCode)
                                    }
                                }
                            }
                            // Unduhan diserahkan ke browser resmi tanpa
                            // membawa cookie sesi dari aplikasi.
                            setDownloadListener { url, _, _, _, _ ->
                                if (PrivateChatRules.navigationAction(url) ==
                                    PrivateChatRules.NavigationAction.LOAD_IN_WEBVIEW) {
                                    runCatching {
                                        ctx.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                            }
                            loadUrl(sessionUrl)
                            webView = this
                        }
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(16.dp)
                        .border(2.dp, Gold)
                )
            }
        } else {
            LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(PrivateChatRules.NOTES_HEADING,
                        fontWeight = FontWeight.Bold, color = Gold)
                }
                if (notes.isEmpty()) item {
                    Text("Belum ada catatan lokal untuk akun ini.",
                        fontSize = 12.sp, color = Color(0xFF94A3B8))
                }
                items(notes, key = { it.id }) { n ->
                    Card(colors = CardDefaults.cardColors(containerColor = Panel),
                        modifier = Modifier.fillMaxWidth()) {
                        Text(n.text, Modifier.padding(12.dp))
                    }
                }
            }
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(note, { note = it }, Modifier.weight(1f),
                    label = { Text("Catatan lokal") }, singleLine = true)
                Button(onClick = {
                    if (note.isNotBlank()) scope.launch {
                        dao.insertNote(LocalNoteEntity(accountId = selected.id, text = note.trim()))
                        note = ""
                    }
                }) { Text("Simpan") }
            }
        }
    }
}

@Composable
private fun MultiChat(
    dao: MultiMuseDao, accounts: List<AccountEntity>,
    onOpen: (String) -> Unit, onContinue: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var broadcast by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf<String?>(null) }
    val bookmarks by dao.observeBookmarks().collectAsState(initial = emptyList())
    val multiProfile = remember {
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
    }
    val bookmarkedIds = bookmarks.map { it.accountId }.toSet()

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Kepala halaman ala mockup disetujui: ikon bubble + judul dua warna.
        // Angka di strip hanya data lokal nyata (akun tersimpan + bookmark);
        // label online/chat-baru di mockup DEMO tidak disalin karena palsu.
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF2A1B4D))
                    .border(1.dp, Gold, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Groups, null, tint = Color(0xFFC084FC),
                        modifier = Modifier.size(30.dp))
                }
                Column(Modifier.padding(start = 10.dp)) {
                    Row {
                        Text("Multi ", fontSize = 26.sp, fontWeight = FontWeight.Bold,
                            color = Color(0xFFF5EFE0))
                        Text("Chat", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Gold)
                    }
                    Text("Bookmark chat semua akun dalam satu tempat",
                        fontSize = 12.sp, color = Color(0xFFCBD5E1))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(Panel).border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("${accounts.size}", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        color = Color(0xFFC084FC))
                    Text("Akun Tersimpan", fontSize = 11.sp, color = Color(0xFF94A3B8))
                }
                Column {
                    Text("${bookmarks.size}", fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        color = Gold)
                    Text("Ditandai", fontSize = 11.sp, color = Color(0xFF94A3B8))
                }
                Column {
                    Text(if (multiProfile) "Terpisah" else "Terbatas",
                        fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        color = if (multiProfile) Color(0xFF4ADE80) else Color(0xFFF87171))
                    Text("Profil Sesi", fontSize = 11.sp, color = Color(0xFF94A3B8))
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Bookmark, null, tint = Gold, modifier = Modifier.size(20.dp))
                Text("  " + BookmarkRules.LABEL, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, color = Color(0xFFF5EFE0))
            }
            Box(Modifier.size(width = 52.dp, height = 3.dp).background(Gold))
            Spacer(Modifier.height(6.dp))
            Text(
                "Satu bookmark per akun dari tombol Tandai Chat Ini di Private Chat. " +
                    "Judulnya judul halaman saat ditandai, waktunya waktu ditandai — " +
                    "bukan waktu pesan. Balasan tetap kamu ketik sendiri di UI resmi " +
                    "Private Chat akun pemiliknya.",
                fontSize = 12.sp, color = Color(0xFF94A3B8))
            if (!multiProfile) Text(
                "Multi-profile tidak didukung perangkat ini, jadi bookmark tidak " +
                    "dibuka lewat browser bersama agar sesi tidak tercampur.",
                fontSize = 12.sp, color = Color(0xFFF87171))
            if (bookmarks.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                // Empty state ala mockup: panel ungu + emblem bookmark pixel.
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF241447))
                    .border(1.dp, Color(0xFF7C3AED), RoundedCornerShape(14.dp))
                    .padding(vertical = 22.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    PixelBookmarkEmblem(Modifier.size(72.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Belum ada bookmark", fontSize = 17.sp,
                        fontWeight = FontWeight.Bold, color = Color(0xFFF5EFE0))
                    Text("Belum ada chat yang ditandai.\n" +
                        "Buka Private Chat, masuk sesi akun, lalu tekan Tandai Chat Ini.",
                        fontSize = 12.sp, color = Color(0xFFC4B5FD),
                        textAlign = TextAlign.Center)
                }
            }
        }
        items(BookmarkRules.sorted(bookmarks), key = { it.accountId }) { bookmark ->
            val account = accounts.firstOrNull { it.id == bookmark.accountId }
            if (account != null) {
                val restoredUrl = remember(bookmark.encryptedUrl) {
                    BookmarkCrypto.decryptUrl(bookmark.encryptedUrl)
                }
                // Bubble beridentitas karakter akun pemilik: avatar berbingkai
                // aksen, nama jelas, warna bubble konsisten dengan karakter.
                // Isi hanya bookmark nyata Task 006H, bukan pesan palsu.
                val character = PIXEL_CHARACTERS[account.characterIndex
                    .mod(PIXEL_CHARACTERS.size)]
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(54.dp).clip(RoundedCornerShape(12.dp))
                            .background(character.shirt)
                            .border(2.dp, character.accent, RoundedCornerShape(12.dp))
                            .padding(3.dp)) {
                            PixelCharacterView(account.characterIndex, Modifier.fillMaxSize())
                        }
                        Text(account.label, fontSize = 10.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold, color = character.accent,
                            modifier = Modifier.width(62.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(
                            topStart = 2.dp, topEnd = 16.dp,
                            bottomEnd = 16.dp, bottomStart = 16.dp))
                        .background(character.shirt)
                        .border(1.dp, character.accent, RoundedCornerShape(
                            topStart = 2.dp, topEnd = 16.dp,
                            bottomEnd = 16.dp, bottomStart = 16.dp))
                        .padding(12.dp)) {
                        Text(account.label + "  •  " + character.name,
                            fontWeight = FontWeight.Bold, color = character.accent,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        // Judul halaman bookmark di bubble aksen karakter.
                        Box(Modifier.clip(RoundedCornerShape(12.dp))
                            .background(character.accent)
                            .padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(bookmark.title, fontSize = 14.sp,
                                fontWeight = FontWeight.Bold, color = Color(0xFF10141F),
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(BookmarkRules.LABEL + ": " +
                            DashboardRules.formatTime(bookmark.markedAt),
                            fontSize = 12.sp, color = Color(0xFFCBD5E1))
                        if (restoredUrl == null) Text(
                            BookmarkRules.decryptFailedMessage(),
                            fontSize = 12.sp, color = Color(0xFFF87171))
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { restoredUrl?.let { onContinue(account.id, it) } },
                                enabled = multiProfile && restoredUrl != null,
                                modifier = Modifier.weight(1f)
                            ) { Text("Lanjutkan Chat", maxLines = 1) }
                            OutlinedButton(onClick = {
                                scope.launch { dao.deleteBookmark(account.id) }
                            }) {
                                Icon(Icons.Filled.Delete, null, tint = Color(0xFFF87171),
                                    modifier = Modifier.size(16.dp))
                                Text(" Hapus", color = Color(0xFFF87171), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        // Catatan bersama dipertahankan (bukan pesan terkirim ke Muse).
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Chat, null, tint = Color(0xFFC084FC),
                    modifier = Modifier.size(20.dp))
                Text("  Catatan Bersama", fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, color = Color(0xFFF5EFE0))
            }
            Box(Modifier.size(width = 52.dp, height = 3.dp).background(Gold))
            Spacer(Modifier.height(6.dp))
            Text(
                "Jujur: belum ada API/integrasi resmi Muse.ai untuk mengirim satu " +
                    "pesan ke banyak akun sekaligus, jadi ini catatan lokal yang " +
                    "disimpan ke tiap akun — bukan pesan terkirim.",
                fontSize = 12.sp, color = Color(0xFF94A3B8))
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(broadcast, { broadcast = it }, Modifier.fillMaxWidth(),
                label = { Text("Catatan untuk semua akun") })
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                if (broadcast.isNotBlank() && accounts.isNotEmpty()) scope.launch {
                    accounts.forEach {
                        dao.insertNote(LocalNoteEntity(accountId = it.id, text = "[Multi] ${broadcast.trim()}"))
                    }
                    saved = "Tersimpan ke ${accounts.size} akun."
                    broadcast = ""
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Simpan ke Semua Akun") }
            saved?.let { Text(it, color = Gold) }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Groups, null, tint = Color(0xFFC084FC),
                    modifier = Modifier.size(20.dp))
                Text("  Daftar Akun", fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, color = Color(0xFFF5EFE0))
            }
            Box(Modifier.size(width = 52.dp, height = 3.dp).background(Gold))
            if (accounts.isEmpty()) Text(
                "Belum ada akun. Tambah akun dulu di Dashboard.",
                fontSize = 12.sp, color = Color(0xFF94A3B8))
        }
        items(accounts, key = { it.id }) { account ->
            val character = PIXEL_CHARACTERS[account.characterIndex
                .mod(PIXEL_CHARACTERS.size)]
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Panel)
                .border(1.dp, character.accent, RoundedCornerShape(14.dp))
                .padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
                    .background(character.shirt)
                    .border(2.dp, character.accent, RoundedCornerShape(12.dp))
                    .padding(3.dp)) {
                    PixelCharacterView(account.characterIndex, Modifier.fillMaxSize())
                }
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(account.label + "  •  " + character.name,
                        fontWeight = FontWeight.Bold, color = character.accent,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (account.id in bookmarkedIds) "Bookmark tersimpan di atas"
                         else "Belum ada bookmark untuk akun ini",
                        fontSize = 12.sp, color = Color(0xFF94A3B8))
                }
                OutlinedButton(onClick = { onOpen(account.id) }) { Text("Buka") }
            }
        }
    }
}

/** Emblem bookmark pixel untuk empty state Multi Chat (statis, tanpa aset). */
@Composable
private fun PixelBookmarkEmblem(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val u = size.minDimension / 16f
        fun block(x: Float, y: Float, w: Float, h: Float, color: Color) =
            drawRect(color, androidx.compose.ui.geometry.Offset(x * u, y * u),
                androidx.compose.ui.geometry.Size(w * u, h * u))
        // Bingkai emas + badan ungu + pita bookmark emas, potongan bawah V.
        block(3f, 1f, 10f, 14f, Gold)
        block(4f, 2f, 8f, 12f, Color(0xFF4C1D95))
        block(6f, 3f, 4f, 7f, Gold)
        block(7f, 8f, 2f, 2f, Color(0xFF4C1D95))
        block(1f, 4f, 1f, 1f, Color(0xFFC084FC))
        block(14f, 6f, 1f, 1f, Color(0xFFC084FC))
        block(2f, 11f, 1f, 1f, Gold)
        block(13f, 12f, 1f, 1f, Gold)
    }
}
