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

    @Test fun profilWebBedaPerAkun() {
        val a = AccountEntity(id = "aaa", label = "A", characterIndex = 0)
        val b = AccountEntity(id = "bbb", label = "B", characterIndex = 1)
        assertEquals("multimuse_aaa", a.webProfileName)
        assertEquals("multimuse_bbb", b.webProfileName)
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
