package com.multimuse.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountRulesTest {
    @Test fun labelKosongDitolak() {
        assertNull(AccountRules.validateLabel("   "))
        assertNull(AccountRules.validateLabel("x".repeat(41)))
    }

    @Test fun labelValidDirapikan() {
        assertEquals("Muse Utama", AccountRules.validateLabel("  Muse Utama  "))
    }

    @Test fun karakterBerikutnyaBelumDipakai() {
        val existing = listOf(
            AccountEntity(id = "a", label = "A", characterIndex = 0),
            AccountEntity(id = "b", label = "B", characterIndex = 2)
        )
        assertEquals(1, AccountRules.nextCharacterIndex(existing, 8))
    }

    @Test fun gantiLabelIdentitasTetap() {
        val a = AccountEntity(id = "aaa", label = "Lama", characterIndex = 3,
            createdAt = 111L, lastOpenedAt = 222L)
        val r = AccountRules.renamed(a, "  Baru  ")!!
        assertEquals("Baru", r.label)
        assertEquals("aaa", r.id)
        assertEquals(3, r.characterIndex)
        assertEquals(111L, r.createdAt)
        assertEquals(222L, r.lastOpenedAt)
        assertEquals(a.webProfileName, r.webProfileName)
        assertNull(AccountRules.renamed(a, "   "))
        assertNull(AccountRules.renamed(a, "x".repeat(41)))
    }

    @Test fun pilihanSetelahHapus() {
        val a = AccountEntity(id = "a", label = "A", characterIndex = 0)
        val b = AccountEntity(id = "b", label = "B", characterIndex = 1)
        val c = AccountEntity(id = "c", label = "C", characterIndex = 2)
        val all = listOf(a, b, c)
        // Hapus akun lain: pilihan tidak berubah.
        assertEquals("b", AccountRules.selectionAfterDelete(all, "a", "b"))
        // Hapus akun terpilih: pindah ke tersisa pertama.
        assertEquals("a", AccountRules.selectionAfterDelete(all, "b", "b"))
        // Hapus satu-satunya akun: tidak ada pilihan.
        assertNull(AccountRules.selectionAfterDelete(listOf(a), "a", "a"))
    }

    @Test fun profilWebBedaPerAkun() {
        val a = AccountEntity(id = "aaa", label = "A", characterIndex = 0)
        val b = AccountEntity(id = "bbb", label = "B", characterIndex = 1)
        assertEquals("multimuse_aaa", a.webProfileName)
        assertEquals("multimuse_bbb", b.webProfileName)
    }
}

class SessionRulesTest {
    @Test fun sesiHanyaBilaMultiProfileDidukung() {
        // Tanpa multi-profile sesi diblokir agar tidak tercampur profil bersama.
        assertEquals(false, SessionRules.canOpenIsolatedSession(false))
        assertEquals(true, SessionRules.canOpenIsolatedSession(true))
    }

    @Test fun profilStabilDariIdBukanLabel() {
        val a = AccountEntity(id = "aaa", label = "Sama", characterIndex = 0)
        val b = AccountEntity(id = "bbb", label = "Sama", characterIndex = 1)
        // Label sama pun profil tetap beda; rename tidak mengubah profil.
        assertEquals(false, a.webProfileName == b.webProfileName)
        assertEquals(a.webProfileName,
            AccountRules.renamed(a, "Nama Lain")!!.webProfileName)
    }

    // Task 004A poin 1+3: cleanup hanya mengenai akun terpilih, akun lain
    // tetap memiliki profilnya sendiri dan tidak jadi target.
    @Test fun cleanupHanyaProfilTerpilih() {
        val a = AccountEntity(id = "aaa", label = "A", characterIndex = 0)
        val b = AccountEntity(id = "bbb", label = "B", characterIndex = 1)
        assertEquals("multimuse_aaa", SessionRules.cleanupTargetProfile(a))
        assertEquals(false, SessionRules.cleanupTargetProfile(a) == b.webProfileName)
        assertEquals("multimuse_bbb", SessionRules.cleanupTargetProfile(b))
    }

    // Task 004A poin 2: kegagalan ditangani jujur — logout tidak diklaim
    // berhasil dan akun lokal tidak dihapus seolah sesi sudah bersih.
    @Test fun kegagalanCleanupDitangani() {
        assertEquals(true, SessionRules.clearSessionMessage(true, true, true)
            .contains("sudah dibersihkan"))
        assertEquals(true, SessionRules.clearSessionMessage(false, false, false)
            .contains("belum tentu berhasil"))
        assertEquals(false, SessionRules.shouldDeleteLocalAccount(
            SessionRules.ProfileDeleteOutcome.FAILED))
        assertEquals(true, SessionRules.profileDeleteFailureMessage("A")
            .contains("TIDAK dihapus"))
    }

    // Task 004A poin 4: profil terhapus / memang tidak ada = tidak ada
    // profil yatim, akun lokal boleh dihapus; ada tapi gagal = FAILED.
    @Test fun hapusProfilTanpaYatim() {
        assertEquals(SessionRules.ProfileDeleteOutcome.DELETED,
            SessionRules.profileDeleteOutcome(profileExists = true, deleteReturned = true))
        assertEquals(SessionRules.ProfileDeleteOutcome.DELETED,
            SessionRules.profileDeleteOutcome(profileExists = false, deleteReturned = false))
        assertEquals(SessionRules.ProfileDeleteOutcome.FAILED,
            SessionRules.profileDeleteOutcome(profileExists = true, deleteReturned = false))
        assertEquals(true, SessionRules.shouldDeleteLocalAccount(
            SessionRules.ProfileDeleteOutcome.DELETED))
    }

    // Task 004A Revision 1: sukses hanya bila cookie + storage + izin
    // lokasi semuanya berhasil; satu gagal = pesan kegagalan jujur.
    @Test fun cookieSuksesStorageGagalBukanSukses() {
        assertEquals(false, SessionRules.clearSessionSucceeded(true, false, true))
        val msg = SessionRules.clearSessionMessage(true, false, true)
        assertEquals(false, msg.contains("sudah dibersihkan"))
        assertEquals(true, msg.contains("storage web"))
        assertEquals(true, msg.contains("belum tentu berhasil"))
    }

    @Test fun cookieSuksesIzinLokasiGagalBukanSukses() {
        assertEquals(false, SessionRules.clearSessionSucceeded(true, true, false))
        val msg = SessionRules.clearSessionMessage(true, true, false)
        assertEquals(false, msg.contains("sudah dibersihkan"))
        assertEquals(true, msg.contains("izin lokasi"))
        assertEquals(true, msg.contains("belum tentu berhasil"))
    }

    @Test fun semuaOperasiSuksesBaruSukses() {
        assertEquals(true, SessionRules.clearSessionSucceeded(true, true, true))
        assertEquals(true, SessionRules.clearSessionMessage(true, true, true)
            .contains("sudah dibersihkan"))
        // Cookie gagal pun bukan sukses walau dua lainnya berhasil.
        assertEquals(false, SessionRules.clearSessionSucceeded(false, true, true))
        assertEquals(true, SessionRules.clearSessionMessage(false, true, true)
            .contains("cookie"))
    }

    // Task 004A poin 5: tanpa multi-profile tetap aman — sesi diblokir,
    // tidak ada profil yatim, pesan cleanup jujur.
    @Test fun tanpaMultiProfileTetapAman() {
        assertEquals(false, SessionRules.canOpenIsolatedSession(false))
        assertEquals(true, SessionRules.shouldDeleteLocalAccount(
            SessionRules.ProfileDeleteOutcome.UNSUPPORTED))
        assertEquals(true, SessionRules.clearSessionUnsupportedMessage()
            .contains("tidak didukung"))
    }
}

class DashboardRulesTest {
    @Test fun kolomGridResponsif() {
        assertEquals(2, DashboardRules.columnsForWidthDp(320))
        assertEquals(3, DashboardRules.columnsForWidthDp(360))
        assertEquals(3, DashboardRules.columnsForWidthDp(412))
        assertEquals(4, DashboardRules.columnsForWidthDp(800))
    }

    @Test fun statusJujurTanpaKlaimLogin() {
        val belum = DashboardRules.statusLabel(0L)
        assertEquals(true, belum.contains("belum pernah dibuka"))
        assertEquals(true, belum.contains("belum diverifikasi"))
        val sudah = DashboardRules.statusLabel(1_700_000_000_000L)
        assertEquals(true, sudah.contains("Terakhir dibuka sesi"))
        assertEquals(true, sudah.contains("belum diverifikasi"))
        assertEquals(false, sudah.contains("online", ignoreCase = true))
    }

    @Test fun karakterTerikatAkunSendiri() {
        val a = AccountEntity(id = "a", label = "A", characterIndex = 0)
        val b = AccountEntity(id = "b", label = "B", characterIndex = 3)
        assertEquals("Maho", PIXEL_CHARACTERS[a.characterIndex].name)
        assertEquals("Bot", PIXEL_CHARACTERS[b.characterIndex].name)
    }
}

class PrivateChatRulesTest {
    @Test fun hanyaWebDimuatDiSesi() {
        assertEquals(PrivateChatRules.NavigationAction.LOAD_IN_WEBVIEW,
            PrivateChatRules.navigationAction("https://muse.ai/"))
        assertEquals(PrivateChatRules.NavigationAction.LOAD_IN_WEBVIEW,
            PrivateChatRules.navigationAction(PrivateChatRules.MUSE_URL))
        assertEquals(PrivateChatRules.NavigationAction.OPEN_EXTERNAL,
            PrivateChatRules.navigationAction("mailto:halo@example.com"))
        // Skema lokal/tidak resmi diblokir dari dalam sesi.
        for (url in listOf("file:///data/x", "content://x", "javascript:alert(1)",
            "data:text/html,x", "intent://x", "blob:https://muse.ai/x", "", null)) {
            assertEquals(PrivateChatRules.NavigationAction.BLOCK,
                PrivateChatRules.navigationAction(url))
        }
    }

    @Test fun catatanBukanRiwayatClaude() {
        assertEquals(true, PrivateChatRules.NOTES_HEADING
            .contains("bukan riwayat percakapan Muse"))
        assertEquals(false, PrivateChatRules.NOTES_HEADING
            .startsWith("Riwayat"))
    }

    // Task 005 Revision 1: popup hanya dengan profil akun yang sama,
    // tidak pernah profil default/bersama atau profil akun lain.
    @Test fun popupProfilAkunYangSama() {
        val a = AccountEntity(id = "aaa", label = "A", characterIndex = 0)
        val b = AccountEntity(id = "bbb", label = "B", characterIndex = 1)
        assertEquals(a.webProfileName, PrivateChatRules.popupProfileName(a))
        assertEquals("multimuse_aaa", PrivateChatRules.popupProfileName(a))
        assertEquals(false,
            PrivateChatRules.popupProfileName(a) == PrivateChatRules.popupProfileName(b))
        // Rename tidak mengubah profil popup (berbasis ID, bukan label).
        assertEquals(PrivateChatRules.popupProfileName(a),
            PrivateChatRules.popupProfileName(AccountRules.renamed(a, "Baru")!!))
    }

    @Test fun popupDiblokirTanpaProfilAman() {
        // Tanpa multi-profile popup diblokir, bukan dibuat berprofil bersama.
        assertEquals(false, PrivateChatRules.canCreatePopup(false, "multimuse_aaa"))
        assertEquals(false, PrivateChatRules.canCreatePopup(true, null))
        assertEquals(false, PrivateChatRules.canCreatePopup(true, "  "))
        assertEquals(true, PrivateChatRules.canCreatePopup(true, "multimuse_aaa"))
        val msg = PrivateChatRules.popupBlockedMessage()
        assertEquals(true, msg.contains("diblokir"))
        assertEquals(true, msg.contains("profil bersama"))
        assertEquals(false, msg.contains("berhasil login"))
    }

    @Test fun pesanErrorTanpaKlaimLogin() {
        assertEquals(true, PrivateChatRules.pageErrorMessage()
            .contains("Login belum terverifikasi"))
        assertEquals(true, PrivateChatRules.pageErrorMessage(403)
            .contains("HTTP 403"))
        assertEquals(true, PrivateChatRules.pageErrorMessage(403)
            .contains("belum terverifikasi"))
    }

    // Task 006H: validasi URL bookmark — hanya HTTPS muse.ai/subdomain
    // resmi, query+fragment dibuang, halaman login ditolak.
    @Test fun bookmarkUrlValidasi() {
        assertEquals("https://muse.ai/chat/abc",
            BookmarkRules.sanitizedUrl("https://muse.ai/chat/abc?token=x#frag"))
        assertEquals("https://app.muse.ai/",
            BookmarkRules.sanitizedUrl("https://app.muse.ai"))
        assertEquals(null, BookmarkRules.sanitizedUrl("http://muse.ai/chat/abc"))
        assertEquals(null, BookmarkRules.sanitizedUrl("https://muse.ai.evil.com/chat"))
        assertEquals(null, BookmarkRules.sanitizedUrl("https://evil-muse.ai/chat"))
        assertEquals(null, BookmarkRules.sanitizedUrl("https://muse.ai/login"))
        assertEquals(null, BookmarkRules.sanitizedUrl("https://muse.ai/auth/callback?code=x"))
        assertEquals(null, BookmarkRules.sanitizedUrl("https://user@muse.ai/chat"))
        assertEquals(null, BookmarkRules.sanitizedUrl("https://muse.ai:8443/chat"))
        assertEquals(null, BookmarkRules.sanitizedUrl(null))
        assertEquals(null, BookmarkRules.sanitizedUrl("bukan url"))
        // ID di query dibuang, tidak dicari jalan pintasnya.
        assertEquals("https://muse.ai/chat",
            BookmarkRules.sanitizedUrl("https://muse.ai/chat?id=rahasia"))
    }

    @Test fun bookmarkJudulJujur() {
        assertEquals("Halaman Muse.ai", BookmarkRules.sanitizedTitle(null))
        assertEquals("Halaman Muse.ai", BookmarkRules.sanitizedTitle("  "))
        assertEquals("Judul", BookmarkRules.sanitizedTitle("  Judul  "))
        assertEquals(120, BookmarkRules.sanitizedTitle("x".repeat(200)).length)
        assertEquals("Terakhir Ditandai", BookmarkRules.LABEL)
    }

    // Enkripsi AES-GCM: round-trip, ciphertext bukan URL mentah, kunci
    // salah / data rusak = gagal (null), bukan fallback mentah.
    @Test fun bookmarkEnkripsiDekripsi() {
        val keyGen = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }
        val key = keyGen.generateKey()
        val otherKey = keyGen.generateKey()
        val url = "https://muse.ai/chat/abc"
        val encrypted = BookmarkCrypto.encryptWithKey(key, url)!!
        assertEquals(false, encrypted.contains("muse.ai"))
        assertEquals(false, encrypted.contains("/chat/abc"))
        assertEquals(url, BookmarkCrypto.decryptWithKey(key, encrypted))
        assertEquals(null, BookmarkCrypto.decryptWithKey(otherKey, encrypted))
        assertEquals(null, BookmarkCrypto.decryptWithKey(key, "bukan-base64!!"))
        assertEquals(null, BookmarkCrypto.decryptWithKey(key,
            java.util.Base64.getEncoder().encodeToString(ByteArray(8))))
        // IV acak: enkripsi ulang tidak menghasilkan ciphertext sama.
        assertEquals(false, encrypted == BookmarkCrypto.encryptWithKey(key, url))
    }

    // Pemetaan akun + urutan: bookmark terikat accountId pemiliknya,
    // terbaru ditandai dulu, satu entri per akun (PK accountId).
    @Test fun bookmarkPemetaanDanUrutan() {
        val lama = BookmarkEntity("aaa", "Lama", "enc1", markedAt = 100)
        val baru = BookmarkEntity("bbb", "Baru", "enc2", markedAt = 200)
        val sorted = BookmarkRules.sorted(listOf(lama, baru))
        assertEquals(listOf("bbb", "aaa"), sorted.map { it.accountId })
        assertEquals("aaa", lama.accountId)
    }
}
