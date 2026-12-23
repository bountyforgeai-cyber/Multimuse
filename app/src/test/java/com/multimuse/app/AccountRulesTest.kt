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
