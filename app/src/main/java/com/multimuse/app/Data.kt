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

/** Aturan murni sesi login Task 004. */
object SessionRules {
    /**
     * Sesi WebView hanya boleh dibuka bila multi-profile didukung perangkat.
     * Tanpa itu WebView memakai profil default bersama dan sesi antar akun
     * bisa tercampur, jadi lebih aman diblokir daripada dibuka.
     */
    fun canOpenIsolatedSession(multiProfileSupported: Boolean): Boolean =
        multiProfileSupported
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
