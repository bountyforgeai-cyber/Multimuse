package com.multimuse.app

import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.DriverManager

/**
 * Task 006H Revision 1: migrasi Room v1->v2, kegagalan Keystore, dan
 * pengerasan validasi URL. Tes migrasi memakai SQLite asli lewat JDBC
 * (hanya JVM) dengan skema v1 persis entity lama; ini membuktikan SQL
 * migrasi mempertahankan data, BUKAN tes Keystore/perangkat nyata.
 */
class Migration1To2Test {

    /** SupportSQLiteDatabase minimal: hanya execSQL yang dipakai migrasi. */
    private fun supportDb(conn: Connection, executed: MutableList<String>): SupportSQLiteDatabase {
        val handler = java.lang.reflect.InvocationHandler { _, method, args ->
            when (method.name) {
                "execSQL" -> {
                    val sql = args[0] as String
                    executed += sql
                    conn.createStatement().use { it.execute(sql) }
                    null
                }
                "toString" -> "JdbcSupportSQLiteDatabase"
                else -> throw UnsupportedOperationException(
                    "Tes migrasi hanya mendukung execSQL, bukan ${method.name}")
            }
        }
        return Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java),
            handler
        ) as SupportSQLiteDatabase
    }

    private fun rows(conn: Connection, sql: String): List<List<String>> =
        conn.createStatement().use { st ->
            st.executeQuery(sql).use { rs ->
                val cols = rs.metaData.columnCount
                val out = mutableListOf<List<String>>()
                while (rs.next()) out += (1..cols).map { rs.getString(it) ?: "NULL" }
                out
            }
        }

    @Test fun migrasiV1KeV2DataUtuhBookmarksAda() {
        val file = File.createTempFile("multimuse-v1-", ".db")
        file.delete()
        try {
            DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { conn ->
                // Skema v1 persis entity sebelum Task 006H (accounts +
                // local_notes), tanpa tabel bookmarks.
                conn.createStatement().use { st ->
                    st.execute(
                        "CREATE TABLE IF NOT EXISTS `accounts` (" +
                            "`id` TEXT NOT NULL, `label` TEXT NOT NULL, " +
                            "`characterIndex` INTEGER NOT NULL, " +
                            "`createdAt` INTEGER NOT NULL, " +
                            "`lastOpenedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                    st.execute(
                        "CREATE TABLE IF NOT EXISTS `local_notes` (" +
                            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`accountId` TEXT NOT NULL, `text` TEXT NOT NULL, " +
                            "`createdAt` INTEGER NOT NULL)")
                    st.execute("PRAGMA user_version = 1")
                    st.execute(
                        "INSERT INTO accounts VALUES " +
                            "('aaa','Akun A',0,111,222),('bbb','Akun B',3,333,0)")
                    st.execute(
                        "INSERT INTO local_notes (accountId,text,createdAt) VALUES " +
                            "('aaa','catatan A',1000),('bbb','catatan B',2000)")
                }
                val accountsBefore = rows(conn,
                    "SELECT id,label,characterIndex,createdAt,lastOpenedAt " +
                        "FROM accounts ORDER BY id")
                val notesBefore = rows(conn,
                    "SELECT accountId,text,createdAt FROM local_notes ORDER BY id")
                assertEquals(2, accountsBefore.size)
                assertEquals(2, notesBefore.size)
                assertTrue(rows(conn,
                    "SELECT name FROM sqlite_master WHERE type='table' " +
                        "AND name='bookmarks'").isEmpty())

                val executed = mutableListOf<String>()
                MultiMuseDb.MIGRATION_1_2.migrate(supportDb(conn, executed))

                // Bukan destructive: tidak ada DROP/DELETE/ALTER data lama.
                assertTrue(executed.isNotEmpty())
                for (sql in executed) {
                    val upper = sql.uppercase()
                    assertFalse(upper, upper.contains("DROP"))
                    assertFalse(upper, upper.contains("DELETE"))
                    assertFalse(upper, upper.contains("ALTER"))
                }
                // Data akun + catatan lama utuh persis.
                assertEquals(accountsBefore, rows(conn,
                    "SELECT id,label,characterIndex,createdAt,lastOpenedAt " +
                        "FROM accounts ORDER BY id"))
                assertEquals(notesBefore, rows(conn,
                    "SELECT accountId,text,createdAt FROM local_notes ORDER BY id"))
                // Tabel bookmarks tersedia dengan kolom + PK accountId.
                val cols = rows(conn, "PRAGMA table_info(bookmarks)")
                assertEquals(
                    listOf("accountId", "title", "encryptedUrl", "markedAt"),
                    cols.map { it[1] })
                assertEquals("1", cols.first { it[1] == "accountId" }[5])
                // Bookmark bisa ditulis (satu per akun, REPLACE per PK).
                conn.createStatement().use { st ->
                    st.execute("INSERT INTO bookmarks VALUES ('aaa','Judul','enc',5000)")
                    st.execute(
                        "INSERT OR REPLACE INTO bookmarks VALUES " +
                            "('aaa','Judul Baru','enc2',6000)")
                }
                assertEquals(
                    listOf(listOf("aaa", "Judul Baru", "enc2", "6000")),
                    rows(conn, "SELECT * FROM bookmarks"))
                // Migrasi idempoten: jalan lagi tidak menghapus apa pun.
                MultiMuseDb.MIGRATION_1_2.migrate(supportDb(conn, mutableListOf()))
                assertEquals(accountsBefore, rows(conn,
                    "SELECT id,label,characterIndex,createdAt,lastOpenedAt " +
                        "FROM accounts ORDER BY id"))
                assertEquals(1, rows(conn, "SELECT * FROM bookmarks").size)
            }
        } finally {
            file.delete()
        }
    }
}

class BookmarkKeystoreFailureTest {
    private val clean = "https://muse.ai/chat/abc"

    // Simulasi JVM: Keystore tidak tersedia / kunci gagal dibuat.
    // Ini BUKAN tes Keystore perangkat nyata.
    @Test fun keystoreGagalEnkripsiGagalBookmarkTidakDisimpan() {
        assertNull(BookmarkCrypto.encryptUrl(clean) {
            throw IllegalStateException("AndroidKeyStore tidak tersedia (simulasi)")
        })
        assertNull(BookmarkCrypto.encryptUrl(clean) { null })
        assertNull(BookmarkCrypto.decryptUrl("apa-pun") {
            throw IllegalStateException("AndroidKeyStore tidak tersedia (simulasi)")
        })
        // Keputusan simpan: enkripsi gagal = tidak ada entity sama sekali,
        // jadi tidak ada yang bisa disimpan pemanggil (termasuk URL mentah).
        assertNull(BookmarkCrypto.bookmarkToSave("aaa", "Judul", clean, 123L) { null })
        assertNull(BookmarkCrypto.bookmarkToSave("aaa", "Judul", clean, 123L) {
            throw IllegalStateException("enkripsi gagal (simulasi)")
        })
        // Hasil enkripsi yang sama dengan URL mentah pun ditolak.
        assertNull(BookmarkCrypto.bookmarkToSave("aaa", "Judul", clean, 123L) { it })
    }

    @Test fun keystoreBerhasilHanyaCiphertextYangDisimpan() {
        val key = javax.crypto.KeyGenerator.getInstance("AES")
            .apply { init(256) }.generateKey()
        val bookmark = BookmarkCrypto.bookmarkToSave("aaa", "Judul", clean, 123L) {
            BookmarkCrypto.encryptUrl(it) { key }
        }
        assertNotNull(bookmark)
        assertEquals("aaa", bookmark!!.accountId)
        assertFalse(bookmark.encryptedUrl.contains("muse.ai"))
        assertFalse(bookmark.encryptedUrl.contains("/chat/abc"))
        assertFalse(bookmark.encryptedUrl == clean)
        assertEquals(clean, BookmarkCrypto.decryptUrl(bookmark.encryptedUrl) { key })
    }
}

class BookmarkUrlHardeningTest {
    private fun rejected(url: String) =
        assertNull(url, BookmarkRules.sanitizedUrl(url))

    @Test fun loginAuthTersamarDitolak() {
        // Percent-encoding huruf login/auth.
        rejected("https://muse.ai/%6cogin")
        rejected("https://muse.ai/%6C%6F%67%69%6E")
        rejected("https://muse.ai/log%69n")
        rejected("https://muse.ai/%61uth/callback")
        rejected("https://muse.ai/oauth%2fcallback")
        // Separator terenkode + double-encoding.
        rejected("https://muse.ai/%2flogin")
        rejected("https://muse.ai/foo%2flogin")
        rejected("https://muse.ai/foo%5clogin")
        rejected("https://muse.ai/%252flogin")
        rejected("https://muse.ai/%25252flogin")
        rejected("https://muse.ai\\login")
        // Dot-segment menuju login.
        rejected("https://muse.ai/chat/../login")
        rejected("https://muse.ai/./login")
        rejected("https://muse.ai/%2e/login")
        rejected("https://muse.ai/chat/%2e%2e/auth")
        rejected("https://muse.ai/chat/..%2flogin")
        rejected("https://muse.ai//login")
        rejected("https://muse.ai/login.")
        rejected("https://muse.ai/login;jsessionid=x")
        rejected("https://muse.ai/sign%2din")
        // Percent tidak valid / kontrol / NUL.
        rejected("https://muse.ai/chat/%zz")
        rejected("https://muse.ai/chat/%")
        rejected("https://muse.ai/chat/a%00b")
        rejected("https://muse.ai/chat/a%1fb")
        // Host tersamar / tidak valid.
        rejected("https://muse.ai./chat/abc")
        rejected("https://app_muse.muse.ai/chat/abc")
        rejected("https://muse.ai@evil.com/chat/abc")
    }

    @Test fun markerLoginAuthDiSegmenManaPunDitolak() {
        // Task 006H Revision 2: bukan hanya segmen pertama.
        rejected("https://muse.ai/foo/login")
        rejected("https://muse.ai/chat/auth")
        rejected("https://muse.ai/account/oauth/callback")
        rejected("https://muse.ai/chat/%6cogin")
        rejected("https://muse.ai/foo/signin")
        rejected("https://muse.ai/foo/sign-in")
        rejected("https://muse.ai/foo/%61uth")
        rejected("https://muse.ai/foo/oauth")
        rejected("https://muse.ai/chat/login-callback")
        // URL chat biasa tetap diterima.
        assertEquals("https://muse.ai/chat/abc",
            BookmarkRules.sanitizedUrl("https://muse.ai/chat/abc"))
        assertEquals("https://muse.ai/chat/author",
            BookmarkRules.sanitizedUrl("https://muse.ai/chat/author"))
    }

    @Test fun pathDinormalisasiQueryFragmentDibuang() {
        assertEquals("https://muse.ai/chat/abc",
            BookmarkRules.sanitizedUrl("https://muse.ai/chat/./abc?id=x#y"))
        assertEquals("https://muse.ai/chat/abc",
            BookmarkRules.sanitizedUrl("https://muse.ai/foo/../chat/abc"))
        assertEquals("https://muse.ai/chat/abc",
            BookmarkRules.sanitizedUrl("https://muse.ai/%63hat/%61bc"))
        assertEquals("https://muse.ai/chat/a%20b",
            BookmarkRules.sanitizedUrl("https://muse.ai/chat/a%20b?token=x"))
        assertEquals("https://muse.ai/chat/abc/",
            BookmarkRules.sanitizedUrl("https://muse.ai/chat/abc/"))
        assertEquals("https://muse.ai/",
            BookmarkRules.sanitizedUrl("https://muse.ai/chat/.."))
        assertEquals("https://app.muse.ai/chat/abc",
            BookmarkRules.sanitizedUrl("https://APP.muse.ai/chat/abc"))
        // ID percakapan di query tetap dibuang, tidak diambil.
        assertEquals("https://muse.ai/chat",
            BookmarkRules.sanitizedUrl("https://muse.ai/chat?id=rahasia"))
    }
}
