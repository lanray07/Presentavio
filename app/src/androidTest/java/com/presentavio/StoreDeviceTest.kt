package com.presentavio

import android.content.SharedPreferences
import androidx.test.platform.app.InstrumentationRegistry
import com.amazon.device.iap.PurchasingListener
import com.amazon.device.iap.internal.model.*
import com.amazon.device.iap.model.*
import java.util.Date
import org.junit.Assert.*
import org.junit.Test

/** Scripted SDK callbacks on Android. No actual account, checkout or network access. */
class StoreDeviceTest {
    private class Service : PurchaseService {
        lateinit var identity: RequestId
        lateinit var catalog: RequestId
        lateinit var page: RequestId
        lateinit var checkout: RequestId
        val resets = mutableListOf<Boolean>()
        val attempts = mutableListOf<String>()
        var orders = 0
        var offline = false
        var interrupt = false

        override fun prepare(listener: PurchasingListener) { check(!offline) }
        override fun user() = RequestId().also { identity = it }
        override fun products() = RequestId().also { catalog = it }
        override fun updates(reset: Boolean) = RequestId().also { page = it; resets += reset }
        override fun purchase() = RequestId().also { checkout = it; orders++ }
        override fun fulfill(id: String) {
            attempts += id
            check(!interrupt)
        }
    }

    private val service = Service()
    private lateinit var cache: SharedPreferences
    private lateinit var store: Store
    private fun account(market: String) =
        UserDataBuilder().setUserId("test-user").setMarketplace(market).build()

    private fun runCase(test: () -> Unit) {
        val inst = InstrumentationRegistry.getInstrumentation()
        inst.runOnMainSync {
            cache = inst.targetContext.getSharedPreferences("presentavio-store-test", 0)
            cache.edit().clear().commit()
            store = Store(cache, service)
            try {
                test()
            } finally {
                cache.edit().clear().commit()
            }
        }
    }

    private fun connect(market: String = "US", available: Boolean = true) {
        store.connect(true)
        store.onUserDataResponse(
            UserDataResponseBuilder().setRequestId(service.identity)
                .setRequestStatus(UserDataResponse.RequestStatus.SUCCESSFUL)
                .setUserData(account(market)).build()
        )
        val price = if (market == "GB") "£4.99" else "USD 4.99"
        val product = ProductBuilder().setSku(SKU).setProductType(ProductType.ENTITLED)
            .setTitle("Premium").setDescription("Lifetime").setSmallIconUrl("icon")
            .setPrice(price).build()
        store.onProductDataResponse(
            ProductDataResponseBuilder().setRequestId(service.catalog)
                .setRequestStatus(ProductDataResponse.RequestStatus.SUCCESSFUL)
                .setProductData(if (available) mapOf(SKU to product) else emptyMap())
                .setUnavailableSkus(if (available) emptySet() else setOf(SKU)).build()
        )
    }

    private fun receipt(cancel: Boolean = false) =
        ReceiptBuilder().setReceiptId("test-receipt").setProductType(ProductType.ENTITLED)
            .setSku(SKU).setPurchaseDate(Date(1000)).apply {
                if (cancel) setCancelDate(Date(2000))
            }.build()

    private fun page(
        receipts: List<Receipt> = emptyList(),
        more: Boolean = false,
        market: String = "US",
        failed: Boolean = false,
    ) {
        store.onPurchaseUpdatesResponse(
            PurchaseUpdatesResponseBuilder().setRequestId(service.page)
                .setRequestStatus(if (failed) PurchaseUpdatesResponse.RequestStatus.FAILED
                    else PurchaseUpdatesResponse.RequestStatus.SUCCESSFUL)
                .setUserData(account(market)).setReceipts(receipts).setHasMore(more).build()
        )
    }

    private fun response(status: PurchaseResponse.RequestStatus, market: String = "US", canceled: Boolean = false) {
        store.onPurchaseResponse(
            PurchaseResponseBuilder().setRequestId(service.checkout)
                .setRequestStatus(status).setUserData(account(market)).apply {
                    if (status == PurchaseResponse.RequestStatus.SUCCESSFUL) setReceipt(receipt(canceled))
                }.build()
        )
    }

    @Test fun incompleteOfflineGrantCannotUnlock() = runCase {
        connect()
        page(listOf(receipt()))
        assertTrue(Store(cache, service).premium)
        for (key in listOf("account", "market", "receipts", "active")) {
            cache.edit().remove(key).commit()
            assertFalse(Store(cache, service).premium)
            connect()
            page(listOf(receipt()))
            // Restore identity for the next independent cache corruption.
            cache.edit().putString("account", "test-user").putString("market", "US").commit()
            assertTrue(Store(cache, service).premium)
        }
        cache.edit().putStringSet("receipts", setOf(" ")).commit()
        assertFalse(Store(cache, service).premium)
    }

    @Test fun canceledCheckoutReconcilesBeforeGrant() = runCase {
        connect()
        page()
        store.buy()
        response(PurchaseResponse.RequestStatus.SUCCESSFUL, canceled = true)
        assertTrue(store.checking)
        assertFalse(store.premium)
        connect()
        page(listOf(receipt(true)))
        assertFalse(store.premium)
        assertTrue(service.attempts.isEmpty())
    }

    @Test fun mismatchedCheckoutAndRestoreAreRejected() = runCase {
        connect()
        page()
        store.buy()
        response(PurchaseResponse.RequestStatus.SUCCESSFUL, market = "GB")
        assertTrue(store.checking)
        assertFalse(store.premium)
        connect("GB")
        page(listOf(receipt()), market = "US")
        assertFalse(Store(cache, service).premium)
        assertEquals("Store unavailable", store.status)
        assertTrue(service.attempts.isEmpty())
    }

    @Test fun missingSkuAndFailedCheckoutStayLocked() = runCase {
        connect(available = false)
        page()
        store.buy()
        assertTrue(store.price.isEmpty())
        assertEquals(0, service.orders)
        connect()
        page()
        store.buy()
        response(PurchaseResponse.RequestStatus.FAILED)
        assertFalse(store.premium)
        assertFalse(store.buying)
        assertEquals("Purchase not completed", store.status)
    }

    @Test fun pendingWaitsForReceipt() = runCase {
        connect()
        page()
        store.buy()
        response(PurchaseResponse.RequestStatus.PENDING)
        assertEquals("Purchase pending", store.status)
        assertFalse(store.premium)
        assertTrue(service.attempts.isEmpty())
        connect()
        page(listOf(receipt()))
        assertTrue(store.premium)
    }

    @Test fun alreadyOwnedReconcilesAndDuplicatesFulfillOnce() = runCase {
        connect()
        page()
        store.buy()
        store.buy()
        assertEquals(1, service.orders)
        response(PurchaseResponse.RequestStatus.ALREADY_PURCHASED)
        assertTrue(store.checking)
        assertFalse(store.premium)
        connect()
        page(listOf(receipt(), receipt()))
        assertTrue(store.premium)
        store.buy()
        assertEquals(1, service.orders)
        assertEquals(listOf("test-receipt"), service.attempts)
    }

    @Test fun pagedRestoreIsAtomicEvenOnFailureAndRevocation() = runCase {
        connect()
        page(listOf(receipt()), more = true)
        assertEquals(listOf(true, false), service.resets)
        assertFalse(store.premium)
        assertTrue(service.attempts.isEmpty())
        page(listOf(receipt(true)))
        assertFalse(store.premium)
        connect()
        page(listOf(receipt()))
        connect()
        page(listOf(receipt(true)), more = true)
        assertTrue(store.premium)
        page(failed = true)
        assertTrue(store.premium)
        assertEquals("Store unavailable", store.status)
        connect()
        page(listOf(receipt(true)))
        assertFalse(store.premium)
        assertFalse(Store(cache, service).premium)
    }

    @Test fun outagePreservesGrantUntilMarketplaceChanges() = runCase {
        connect()
        page(listOf(receipt()))
        service.offline = true
        store = Store(cache, service)
        store.connect()
        assertTrue(store.premium)
        assertEquals("Store unavailable", store.status)
        service.offline = false
        connect("GB")
        assertFalse(store.premium)
        assertEquals("£4.99", store.price)
        page(market = "GB")
        assertFalse(Store(cache, service).premium)
    }

    @Test fun interruptedFulfillmentRetriesOnlyUntilSuccessful() = runCase {
        connect()
        page()
        store.buy()
        service.interrupt = true
        response(PurchaseResponse.RequestStatus.SUCCESSFUL)
        assertTrue(store.premium)
        assertEquals("Store unavailable", store.status)
        service.interrupt = false
        store = Store(cache, service)
        repeat(2) {
            connect()
            page(listOf(receipt()))
        }
        assertEquals(listOf("test-receipt", "test-receipt"), service.attempts)
        assertTrue(store.premium)
    }
}
