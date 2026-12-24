package com.multimuse.app

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Metadata akun lokal. TIDAK PERNAH menyimpan password/cookie/token:
 * login dilakukan pengguna sendiri di WebView profil terpisah / browser resmi.
 */
@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val label: String,
    /** Indeks karakter pixel (0..) agar tiap akun beda tampilan. */
    val characterIndex: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = 0L
) {
    /** Nama profil WebView terisolasi untuk akun ini. */
    val webProfileName: String get() = "multimuse_$id"
}

/** Riwayat lokal per akun (catatan pengguna). Bukan balasan Muse. */
@Entity(tableName = "local_notes")
data class LocalNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Bookmark "Terakhir Ditandai" Task 006H: maksimal satu per akun (PK
 * accountId). URL/path HANYA tersimpan terenkripsi Android Keystore
 * (Base64 IV+ciphertext); URL mentah tidak pernah disimpan/dicatat log.
 * Judul = judul dokumen WebView saat pengguna menekan Tandai, bukan
 * klaim judul percakapan terverifikasi.
 */
@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val accountId: String,
    val title: String,
    val encryptedUrl: String,
    val markedAt: Long = System.currentTimeMillis()
)

@Dao
interface MultiMuseDao {
    @Query("SELECT * FROM accounts ORDER BY createdAt ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Insert
    suspend fun insertAccount(account: AccountEntity)

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteAccount(id: String)

    @Query("SELECT * FROM local_notes WHERE accountId = :accountId ORDER BY createdAt ASC")
    fun observeNotes(accountId: String): Flow<List<LocalNoteEntity>>

    @Insert
    suspend fun insertNote(note: LocalNoteEntity)

    @Query("DELETE FROM local_notes WHERE accountId = :accountId")
    suspend fun deleteNotesFor(accountId: String)

    @Query("SELECT * FROM bookmarks ORDER BY markedAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE accountId = :accountId")
    suspend fun deleteBookmark(accountId: String)
}

@Database(entities = [AccountEntity::class, LocalNoteEntity::class, BookmarkEntity::class], version = 2, exportSchema = false)
abstract class MultiMuseDb : RoomDatabase() {
    abstract fun dao(): MultiMuseDao

    companion object {
        @Volatile private var instance: MultiMuseDb? = null
        fun get(context: Context): MultiMuseDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, MultiMuseDb::class.java, "multimuse.db"
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }

        /** Migration aditif v1->v2 (Task 006H): data lama dipertahankan. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bookmarks` (" +
                        "`accountId` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                        "`encryptedUrl` TEXT NOT NULL, `markedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`accountId`))"
                )
            }
        }
    }
}

/** Logika murni yang bisa diuji unit test. */
object AccountRules {
    fun validateLabel(raw: String): String? {
        val label = raw.trim()
        return if (label.isEmpty() || label.length > 40) null else label
    }

    /** Karakter berikutnya yang belum dipakai; berputar bila semua terpakai. */
    fun nextCharacterIndex(existing: List<AccountEntity>, characterCount: Int): Int {
        val used = existing.map { it.characterIndex }.toSet()
        return (0 until characterCount).firstOrNull { it !in used }
            ?: (existing.size % characterCount)
    }

    fun profileNameFor(accountId: String): String = "multimuse_$accountId"

    /**
     * Ganti label (Task 003): hanya label yang berubah. Id lokal, karakter,
     * createdAt, dan lastOpenedAt dipertahankan agar identitas akun dan
     * profil WebView-nya konsisten. Null bila label tidak valid.
     */
    fun renamed(account: AccountEntity, rawLabel: String): AccountEntity? =
        validateLabel(rawLabel)?.let { account.copy(label = it) }

    /**
     * Pilihan akun setelah penghapusan: tetap pada akun terpilih bila yang
     * dihapus akun lain; bila akun terpilih yang dihapus, pindah ke akun
     * tersisa pertama, atau null bila tidak ada akun tersisa.
     */
    fun selectionAfterDelete(
        accounts: List<AccountEntity>, deletedId: String, selectedId: String?
    ): String? = when {
        selectedId != null && selectedId != deletedId -> selectedId
        else -> accounts.firstOrNull { it.id != deletedId }?.id
    }
}

/** Aturan murni sesi login Task 004 + cleanup Task 004A. */
object SessionRules {
    /**
     * Sesi WebView hanya boleh dibuka bila multi-profile didukung perangkat.
     * Tanpa itu WebView memakai profil default bersama dan sesi antar akun
     * bisa tercampur, jadi lebih aman diblokir daripada dibuka.
     */
    fun canOpenIsolatedSession(multiProfileSupported: Boolean): Boolean =
        multiProfileSupported

    /** Hasil penghapusan profil WebView satu akun (Task 004A). */
    enum class ProfileDeleteOutcome { DELETED, FAILED, UNSUPPORTED }

    /**
     * Target cleanup HANYA profil akun terpilih; profil akun lain tidak
     * pernah masuk daftar target.
     */
    fun cleanupTargetProfile(account: AccountEntity): String = account.webProfileName

    /**
     * Akun lokal hanya boleh dihapus bila profilnya benar terhapus, atau
     * perangkat tidak mendukung multi-profile (sesi memang tidak pernah
     * dibuka, jadi tidak ada profil yang bisa yatim). Kegagalan
     * deleteProfile = akun lokal dipertahankan, bukan dihapus diam-diam
     * seolah sesi sudah bersih.
     */
    fun shouldDeleteLocalAccount(outcome: ProfileDeleteOutcome): Boolean =
        outcome != ProfileDeleteOutcome.FAILED

    /** Profil yang tidak ada = tidak ada yang yatim; ada tapi gagal = FAILED. */
    fun profileDeleteOutcome(
        profileExists: Boolean, deleteReturned: Boolean
    ): ProfileDeleteOutcome = when {
        !profileExists -> ProfileDeleteOutcome.DELETED
        deleteReturned -> ProfileDeleteOutcome.DELETED
        else -> ProfileDeleteOutcome.FAILED
    }

    fun profileDeleteFailureMessage(label: String): String =
        "Profil sesi $label gagal dihapus, jadi akun lokal TIDAK dihapus. " +
            "Coba lagi; sesi akun lain tidak disentuh."

    /**
     * Sukses hapus sesi hanya bila cookie, Web Storage, DAN izin lokasi
     * semuanya terkonfirmasi berhasil (Task 004A Revision 1). Satu saja
     * gagal/tidak terkonfirmasi = bukan sukses.
     */
    fun clearSessionSucceeded(
        cookiesRemoved: Boolean,
        webStorageCleared: Boolean,
        geolocationCleared: Boolean
    ): Boolean = cookiesRemoved && webStorageCleared && geolocationCleared

    /**
     * Pesan hasil hapus sesi dari gabungan ketiga operasi. Kegagalan
     * disebut apa adanya per bagian, bukan ditelan jadi klaim sukses.
     */
    fun clearSessionMessage(
        cookiesRemoved: Boolean,
        webStorageCleared: Boolean,
        geolocationCleared: Boolean
    ): String {
        if (clearSessionSucceeded(cookiesRemoved, webStorageCleared, geolocationCleared)) {
            return "Sesi akun ini sudah dibersihkan (logout lokal)."
        }
        val failed = mutableListOf<String>()
        if (!cookiesRemoved) failed += "cookie"
        if (!webStorageCleared) failed += "storage web"
        if (!geolocationCleared) failed += "izin lokasi"
        return "Pembersihan sesi belum terkonfirmasi berhasil " +
            "(${failed.joinToString(", ")}). " +
            "Logout lokal belum tentu berhasil — coba lagi."
    }

    fun clearSessionUnsupportedMessage(): String =
        "Multi-profile tidak didukung perangkat ini, jadi tidak ada sesi " +
            "terpisah yang dibersihkan."
}

/** Aturan murni Private Chat Task 005. */
object PrivateChatRules {
    const val MUSE_URL = "https://muse.ai/"

    /** Catatan lokal TIDAK PERNAH disebut riwayat percakapan Muse. */
    const val NOTES_HEADING =
        "Catatan lokal akun ini — bukan riwayat percakapan Muse"

    enum class NavigationAction { LOAD_IN_WEBVIEW, OPEN_EXTERNAL, BLOCK }

    /**
     * Hanya http/https (dan about:blank untuk popup) dimuat di WebView sesi.
     * mailto/tel/sms diserahkan ke aplikasi resmi perangkat. Skema lain
     * (file, content, javascript, data, intent, blob) diblokir agar halaman
     * tidak bisa membuka jalur lokal/tidak resmi dari dalam sesi.
     */
    fun navigationAction(url: String?): NavigationAction {
        val scheme = url?.substringBefore(':', "")?.lowercase().orEmpty()
        return when (scheme) {
            "https", "http", "about" -> NavigationAction.LOAD_IN_WEBVIEW
            "mailto", "tel", "sms" -> NavigationAction.OPEN_EXTERNAL
            else -> NavigationAction.BLOCK
        }
    }

    /** Pesan error halaman tanpa membocorkan URL/token apa pun. */
    fun pageErrorMessage(httpStatus: Int? = null): String =
        if (httpStatus != null)
            "Halaman Muse.ai membalas HTTP $httpStatus. Login belum " +
                "terverifikasi — coba Muat Ulang atau tombol Browser."
        else
            "Halaman Muse.ai gagal dimuat (jaringan/WebView). Login belum " +
                "terverifikasi — coba Muat Ulang atau tombol Browser."

    fun blockedNavigationMessage(): String =
        "Tautan dengan skema tidak didukung diblokir demi keamanan sesi."

    /**
     * Popup login (Task 005 Revision 1) HANYA boleh dibuat dengan profil
     * akun yang sama persis dengan WebView utama akun terpilih — tidak
     * pernah profil default/bersama. Profil diturunkan dari ID akun,
     * bukan label tampilan.
     */
    fun popupProfileName(account: AccountEntity): String = account.webProfileName

    /**
     * Popup hanya dibuat bila multi-profile didukung DAN nama profil akun
     * ada. Selain itu popup diblokir eksplisit, bukan dibuat tanpa profil.
     */
    fun canCreatePopup(multiProfileSupported: Boolean, profileName: String?): Boolean =
        multiProfileSupported && !profileName.isNullOrBlank()

    /** Pesan jujur saat popup diblokir; tidak mengklaim popup/login berhasil. */
    fun popupBlockedMessage(): String =
        "Popup tidak bisa dibuka dengan profil akun ini, jadi diblokir agar " +
            "tidak memakai profil bersama. Coba lagi atau gunakan tombol " +
            "Browser (sesi browser tidak terpisah antar akun)."
}

/** Aturan murni Dashboard Task 002: grid kantor + status jujur dari data lokal. */
object DashboardRules {
    /** Kolom meja kantor mengikuti lebar layar; sempit tetap terbaca. */
    fun columnsForWidthDp(widthDp: Int): Int = when {
        widthDp < 340 -> 2
        widthDp < 560 -> 3
        else -> 4
    }

    /**
     * Status akun HANYA dari data lokal nyata. Login tidak pernah diklaim
     * aktif/terverifikasi karena aplikasi tidak memeriksa sesi Muse.ai.
     */
    fun statusLabel(lastOpenedAt: Long): String =
        if (lastOpenedAt <= 0L) "Sesi belum pernah dibuka • login belum diverifikasi"
        else "Terakhir dibuka sesi: ${formatTime(lastOpenedAt)} • login belum diverifikasi"

    fun formatTime(epochMs: Long): String =
        java.text.SimpleDateFormat("d MMM yyyy HH:mm", java.util.Locale("in", "ID"))
            .format(java.util.Date(epochMs))
}

/** Aturan murni bookmark Task 006H. */
object BookmarkRules {
    const val LABEL = "Terakhir Ditandai"

    /**
     * Validasi URL aktif WebView sebelum ditandai: hanya HTTPS host
     * muse.ai / subdomain resminya, tanpa userinfo/port aneh, bukan
     * halaman login/auth. Query + fragment DIBUANG (ID percakapan di
     * sana tidak dicari jalan pintasnya). Null = jangan simpan.
     */
    fun sanitizedUrl(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val uri = runCatching { java.net.URI(raw.trim()) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = uri.host?.lowercase() ?: return null
        if (host != "muse.ai" && !host.endsWith(".muse.ai")) return null
        // Label host harus valid (tanpa underscore/titik ganda/titik akhir).
        if (!host.split('.').all { it.matches(Regex("[a-z0-9]([a-z0-9-]*[a-z0-9])?")) }) {
            return null
        }
        if (uri.userInfo != null) return null
        if (uri.port != -1 && uri.port != 443) return null
        val rawPath = uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val path = normalizedPath(rawPath) ?: return null
        // Periksa SELURUH segmen ternormalisasi (Task 006H Revision 2):
        // marker login/auth di segmen mana pun ditolak, mis. /foo/login,
        // /chat/auth, /account/oauth/callback, /chat/%6cogin (sudah
        // ternormalisasi jadi /chat/login sebelum sampai sini).
        val loginMarkers = listOf("login", "signin", "sign-in", "auth", "oauth")
        val hasLoginMarker = path.split('/').any { rawSegment ->
            val segment = rawSegment.lowercase().trimEnd('.', '~')
            loginMarkers.any {
                segment == it || segment.startsWith("$it-") ||
                    segment.startsWith("${it}_")
            }
        }
        if (hasLoginMarker) return null
        return "https://$host$path"
    }

    /**
     * Normalisasi path sebelum disimpan (Task 006H Revision 1): tiap
     * segmen di-percent-decode ketat lalu di-encode ulang kanonik,
     * dot-segment (. / ..) diselesaikan, segmen kosong diruntuhkan.
     * Ditolak (null): percent-encoding tidak valid, separator terenkode
     * (%2f/%5c, termasuk double-encoding %252f), backslash, karakter
     * kontrol/NUL, dan ';' (parameter path). Dengan begitu variasi
     * login/auth tersamar seperti /%6cogin, /chat/../login, /%2e/login,
     * //login tidak lolos sebagai halaman chat.
     */
    private fun normalizedPath(rawPath: String): String? {
        if (rawPath.contains('\\')) return null
        val segments = mutableListOf<String>()
        for (rawSegment in rawPath.split('/')) {
            if (rawSegment.isEmpty()) continue
            val decoded = percentDecode(rawSegment) ?: return null
            // Double-encoding: sisa %XX setelah satu decode = tolak,
            // agar %252f tidak menyembunyikan separator/login.
            if (Regex("%[0-9a-fA-F]{2}").containsMatchIn(decoded)) return null
            if (decoded.any { it == '/' || it == '\\' || it == ';' || it.code < 0x20 || it.code == 0x7f }) {
                return null
            }
            when (decoded) {
                "." -> Unit
                ".." -> {
                    if (segments.isEmpty()) return null
                    segments.removeAt(segments.lastIndex)
                }
                else -> segments += decoded
            }
        }
        if (segments.isEmpty()) return "/"
        val encoded = segments.joinToString("/") { percentEncodeSegment(it) }
        val trailing = if (rawPath.endsWith('/') || rawPath.endsWith("/.") ||
            rawPath.endsWith("/..")) "/" else ""
        return "/$encoded$trailing"
    }

    /** Percent-decode ketat UTF-8; '%' tanpa dua hex valid = null. */
    private fun percentDecode(segment: String): String? {
        val bytes = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < segment.length) {
            val c = segment[i]
            if (c == '%') {
                if (i + 2 >= segment.length) return null
                val hex = segment.substring(i + 1, i + 3)
                if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                    return null
                }
                bytes.write(hex.toInt(16))
                i += 3
            } else {
                bytes.write(c.toString().toByteArray(Charsets.UTF_8))
                i++
            }
        }
        return runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(bytes.toByteArray())).toString()
        }.getOrNull()
    }

    /** Encode ulang segmen: hanya unreserved yang dibiarkan mentah. */
    private fun percentEncodeSegment(segment: String): String {
        val sb = StringBuilder()
        for (byte in segment.toByteArray(Charsets.UTF_8)) {
            val v = byte.toInt() and 0xff
            val ch = v.toChar()
            if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' ||
                ch == '-' || ch == '.' || ch == '_' || ch == '~') {
                sb.append(ch)
            } else {
                sb.append('%').append("%02X".format(v))
            }
        }
        return sb.toString()
    }

    /** Judul dokumen WebView: trim + potong 120; kosong = label jujur umum. */
    fun sanitizedTitle(raw: String?): String {
        val title = raw?.trim().orEmpty()
        return if (title.isEmpty()) "Halaman Muse.ai" else title.take(120)
    }

    fun invalidUrlMessage(): String =
        "Halaman ini tidak bisa ditandai (bukan halaman muse.ai yang valid " +
            "atau masih halaman login). Bookmark tidak disimpan."

    fun encryptFailedMessage(): String =
        "Enkripsi URL gagal, jadi bookmark tidak disimpan. " +
            "URL mentah tidak pernah disimpan sebagai cadangan."

    fun decryptFailedMessage(): String =
        "URL bookmark tidak dapat dipulihkan di perangkat ini. " +
            "Hapus bookmark ini lalu tandai ulang dari Private Chat."

    fun markedMessage(): String =
        "Chat ditandai. Labelnya Terakhir Ditandai — membuka ulang halaman " +
            "yang sama belum dijamin sampai teruji di perangkat."

    /** Urut bookmark terbaru ditandai dulu; pemetaan akun via accountId. */
    fun sorted(bookmarks: List<BookmarkEntity>): List<BookmarkEntity> =
        bookmarks.sortedByDescending { it.markedAt }
}

/**
 * Enkripsi URL bookmark AES-256-GCM. Kunci produksi dari Android
 * Keystore (alias tetap, tidak pernah keluar Keystore); fungsi
 * encrypt/decryptWithKey murni javax.crypto agar bisa diuji JVM.
 * Format simpan: Base64(IV 12 byte || ciphertext+tag). Kegagalan apa
 * pun = null, tidak ada fallback URL mentah, URL tidak dicatat log.
 */
object BookmarkCrypto {
    private const val KEY_ALIAS = "multimuse_bookmark_url"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun encryptWithKey(key: javax.crypto.SecretKey, plaintext: String): String? =
        runCatching {
            val cipher = javax.crypto.Cipher.getInstance(TRANSFORMATION)
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val body = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            java.util.Base64.getEncoder().encodeToString(iv + body)
        }.getOrNull()

    fun decryptWithKey(key: javax.crypto.SecretKey, encoded: String): String? =
        runCatching {
            val raw = java.util.Base64.getDecoder().decode(encoded)
            require(raw.size > IV_BYTES)
            val cipher = javax.crypto.Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                javax.crypto.Cipher.DECRYPT_MODE, key,
                javax.crypto.spec.GCMParameterSpec(TAG_BITS, raw.copyOfRange(0, IV_BYTES))
            )
            String(cipher.doFinal(raw.copyOfRange(IV_BYTES, raw.size)), Charsets.UTF_8)
        }.getOrNull()

    /** Kunci Keystore; dibuat sekali bila belum ada. Null bila Keystore gagal. */
    private fun keystoreKey(): javax.crypto.SecretKey? = runCatching {
        val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore")
            .apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? java.security.KeyStore.SecretKeyEntry)
            ?.secretKey
            ?: run {
                val generator = javax.crypto.KeyGenerator.getInstance(
                    android.security.keystore.KeyProperties.KEY_ALGORITHM_AES,
                    "AndroidKeyStore"
                )
                generator.init(
                    android.security.keystore.KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                            android.security.keystore.KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(
                            android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
                generator.generateKey()
            }
    }.getOrNull()

    /** Enkripsi URL bersih; null = jangan simpan bookmark. */
    fun encryptUrl(cleanUrl: String): String? = encryptUrl(cleanUrl, ::keystoreKey)

    /**
     * Varian dengan penyedia kunci yang bisa disuntik (Task 006H
     * Revision 1) agar kegagalan Keystore dapat disimulasikan di tes
     * JVM: penyedia melempar exception / mengembalikan null (kunci
     * tidak bisa didapat/dibuat) = enkripsi gagal = null. Tidak ada
     * fallback URL mentah di jalur mana pun.
     */
    fun encryptUrl(
        cleanUrl: String,
        keyProvider: () -> javax.crypto.SecretKey?
    ): String? = runCatching { keyProvider() }.getOrNull()
        ?.let { encryptWithKey(it, cleanUrl) }

    /**
     * Dekripsi + validasi ulang; hasil yang tidak lolos sanitizedUrl
     * (mis. data rusak) diperlakukan gagal, tidak pernah dibuka.
     */
    fun decryptUrl(encoded: String): String? = decryptUrl(encoded, ::keystoreKey)

    fun decryptUrl(
        encoded: String,
        keyProvider: () -> javax.crypto.SecretKey?
    ): String? = runCatching { keyProvider() }.getOrNull()
        ?.let { decryptWithKey(it, encoded) }
        ?.let { BookmarkRules.sanitizedUrl(it) }

    /**
     * Satu-satunya keputusan simpan bookmark: entity hanya dibuat bila
     * enkripsi berhasil dan hasilnya bukan URL mentah. Enkripsi gagal
     * (termasuk Keystore tidak tersedia) = null = pemanggil TIDAK
     * menyimpan apa pun, bukan menyimpan URL mentah sebagai cadangan.
     */
    fun bookmarkToSave(
        accountId: String,
        title: String,
        cleanUrl: String,
        markedAt: Long = System.currentTimeMillis(),
        encrypt: (String) -> String? = ::encryptUrl
    ): BookmarkEntity? {
        val encrypted = runCatching { encrypt(cleanUrl) }.getOrNull() ?: return null
        if (encrypted == cleanUrl || encrypted.contains(cleanUrl)) return null
        return BookmarkEntity(
            accountId = accountId, title = title,
            encryptedUrl = encrypted, markedAt = markedAt
        )
    }
}
