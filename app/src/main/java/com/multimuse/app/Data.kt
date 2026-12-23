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
}

@Database(entities = [AccountEntity::class, LocalNoteEntity::class], version = 1, exportSchema = false)
abstract class MultiMuseDb : RoomDatabase() {
    abstract fun dao(): MultiMuseDao

    companion object {
        @Volatile private var instance: MultiMuseDb? = null
        fun get(context: Context): MultiMuseDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, MultiMuseDb::class.java, "multimuse.db"
            ).build().also { instance = it }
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
