package com.presentavio

import org.junit.Assert.*
import org.junit.Test

class BillingTest {
    val g = Grant("A", SKU, true, false)

    @Test
    fun rejectWrongItem() {
        assertTrue(
            Ledger("u")
                .page(
                    "u",
                    listOf(g.copy(sku = "bad"), g.copy(entitlement = false), g.copy(id = "")),
                    false,
                )!!
                .isEmpty()
        )
    }

    @Test
    fun cancellationWinsAcrossPages() {
        val l = Ledger("u")
        assertNull(l.page("u", listOf(g.copy(cancelled = true)), true))
        assertTrue(l.page("u", listOf(g, g), false)!!.isEmpty())
    }

    @Test
    fun duplicatePurchases() {
        val l = Ledger("u")
        assertEquals(setOf("A"), l.page("u", listOf(g, g), false))
        assertTrue(runCatching { l.page("u", listOf(g), false) }.isFailure)
    }

    @Test
    fun otherAccount() {
        assertTrue(runCatching { Ledger("u").page("x", listOf(g), false) }.isFailure)
    }

    @Test
    fun refundSurvivesReplayAndColdRestore() {
        val refunded = g.copy(cancelled = true)
        val update = Ledger("buyer")
        assertNull(update.page("buyer", listOf(g), true))
        assertEquals(emptySet<String>(), update.page("buyer", listOf(refunded, refunded), false))
        assertEquals(emptySet<String>(), Ledger("buyer").page("buyer", listOf(refunded), false))
        assertEquals(emptySet<String>(), Ledger("buyer").page("buyer", emptyList(), false))
    }

    @Test
    fun accountSwitchDuringRestoreCannotTransferOwnership() {
        val pending = Ledger("buyer")
        assertNull(pending.page("buyer", listOf(g), true))
        assertThrows(IllegalArgumentException::class.java) {
            pending.page("second", emptyList(), false)
        }
        assertEquals(emptySet<String>(), Ledger("second").page("second", emptyList(), false))
        assertEquals(setOf(g.id), Ledger("buyer").page("buyer", listOf(g), false))
    }

    @Test
    fun repurchase() {
        val l = Ledger("u")
        assertNull(l.page("u", listOf(g), true))
        assertEquals(
            setOf("B"),
            l.page("u", listOf(g.copy(id = "B"), g.copy(cancelled = true)), false),
        )
    }
}
