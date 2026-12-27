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
    fun repurchase() {
        val l = Ledger("u")
        assertNull(l.page("u", listOf(g), true))
        assertEquals(
            setOf("B"),
            l.page("u", listOf(g.copy(id = "B"), g.copy(cancelled = true)), false),
        )
    }
}
