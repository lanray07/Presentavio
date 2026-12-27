package com.presentavio

import android.app.Application
import androidx.compose.runtime.*
import androidx.room.Room
import com.amazon.device.iap.*
import com.amazon.device.iap.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first

const val SKU = "presentavio_premium_lifetime"

class PresentavioApp : Application() {
    // One connection pool and one asset cache per process, including activity recreation.
    val studio by lazy {
        Room.databaseBuilder(this, Studio::class.java, "studio.db")
            .addMigrations(migrate1to2, migrate2to3)
            .build()
    }
    val translations = java.util.concurrent.ConcurrentHashMap<String, org.json.JSONObject>()
    val modes by lazy { org.json.JSONArray(asset("modes.json")) }
    val languages by lazy { asset("locales.txt").trim().split(" ") }
    private val startup = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        startup.launch { settings.data.first() }
        startup.launch {
            languages
            modes
        }
    }

    val billing by lazy { Store(this) }
}

data class Grant(val id: String, val sku: String, val entitlement: Boolean, val cancelled: Boolean)

fun Receipt.grant() =
    Grant(receiptId.orEmpty(), sku.orEmpty(), productType == ProductType.ENTITLED, isCanceled)

/** A restore becomes authoritative only when every page for the same account succeeded. */
class Ledger(private val account: String) {
    private val candidates = mutableSetOf<String>()
    private val revoked = mutableSetOf<String>()
    private var closed = false

    fun page(user: String, grants: List<Grant>, more: Boolean): Set<String>? {
        require(!closed && account.isNotBlank() && account == user)
        grants
            .filter { it.sku == SKU && it.entitlement && it.id.isNotBlank() }
            .forEach { if (it.cancelled) revoked.add(it.id) else candidates.add(it.id) }
        if (more) return null
        closed = true
        return candidates - revoked
    }
}

class Store(private val app: Application) : PurchasingListener {
    private val cache = app.getSharedPreferences("store", 0)
    private var account = cache.getString("account", null)
    private var market = cache.getString("market", null)
    private var identity: RequestId? = null
    private var catalog: RequestId? = null
    private var updates: RequestId? = null
    private var purchase: RequestId? = null
    private var ledger: Ledger? = null
    private var requestedRestore = false
    private var registered = false
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private val timeout = Runnable { unavailable() }
    var premium by mutableStateOf(!account.isNullOrBlank() && cache.getBoolean("active", false))
        private set

    var price by mutableStateOf("")
        private set

    var status by mutableStateOf("")
        private set

    var checking by mutableStateOf(false)
        private set

    var buying by mutableStateOf(false)
        private set

    private fun unavailable() {
        main.removeCallbacks(timeout)
        checking = false
        identity = null
        catalog = null
        updates = null
        ledger = null
        price = ""
        status = "Store unavailable"
    }

    fun connect(manual: Boolean = false) {
        if (checking || buying) return
        checking = true
        status = ""
        price = ""
        requestedRestore = manual
        runCatching {
                val tester =
                    BuildConfig.DEBUG &&
                        runCatching {
                                app.packageManager.getPackageInfo("com.amazon.sdktestclient", 0)
                            }
                            .isSuccess
                if (!tester) {
                    app.assets.open("AppstoreAuthenticationKey.pem").use {
                        require(it.read() != -1)
                    }
                    app.packageManager.getPackageInfo("com.amazon.venezia", 0)
                }
                if (!registered) {
                    PurchasingService.registerListener(app, this)
                    registered = true
                }
                identity = PurchasingService.getUserData()
                main.postDelayed(timeout, 45000)
            }
            .onFailure { unavailable() }
    }

    fun buy() {
        if (checking || buying || premium || price.isBlank() || account == null) return
        buying = true
        status = ""
        runCatching {
                val id = PurchasingService.purchase(SKU)
                purchase = id
                // Never grant on timeout. Reconcile an interrupted flow from the store.
                main.postDelayed(
                    {
                        if (purchase == id) {
                            purchase = null
                            buying = false
                            connect(true)
                        }
                    },
                    120000,
                )
            }
            .onFailure {
                buying = false
                status = "Purchase not completed"
            }
    }

    override fun onUserDataResponse(r: UserDataResponse) {
        if (r.requestId != identity) return
        identity = null
        val user = r.userData
        if (
            r.requestStatus != UserDataResponse.RequestStatus.SUCCESSFUL ||
                user == null ||
                user.userId.isNullOrBlank()
        ) {
            unavailable()
            return
        }
        val id = user.userId
        if (id != account || market != user.marketplace) {
            premium = false
            if (
                !cache
                    .edit()
                    .clear()
                    .putString("account", id)
                    .putString("market", user.marketplace)
                    .commit()
            ) {
                unavailable()
                return
            }
            account = id
            market = user.marketplace
        }
        runCatching {
                catalog = PurchasingService.getProductData(setOf(SKU))
                ledger = Ledger(id)
                updates = PurchasingService.getPurchaseUpdates(true)
            }
            .onFailure { unavailable() }
    }

    override fun onProductDataResponse(r: ProductDataResponse) {
        if (r.requestId != catalog) return
        catalog = null
        val product = r.productData?.get(SKU)
        if (
            r.requestStatus == ProductDataResponse.RequestStatus.SUCCESSFUL &&
                product?.productType == ProductType.ENTITLED &&
                product.sku == SKU
        )
            price = product.price.orEmpty()
        if (price.isBlank() && !premium) status = "Store unavailable"
    }

    override fun onPurchaseResponse(r: PurchaseResponse) {
        if (purchase != r.requestId) {
            if (
                !buying && !checking && r.requestStatus == PurchaseResponse.RequestStatus.SUCCESSFUL
            )
                connect()
            return
        }
        buying = false
        purchase = null
        when (r.requestStatus) {
            PurchaseResponse.RequestStatus.SUCCESSFUL -> {
                val receipt = r.receipt
                if (
                    receipt == null ||
                        r.userData?.userId != account ||
                        r.userData?.marketplace != market
                ) {
                    connect(true)
                    return
                }
                val ids =
                    Ledger(account!!).page(account!!, listOf(receipt.grant()), false).orEmpty()
                if (ids.isEmpty()) {
                    status = "Purchase not completed"
                    return
                }
                persist(ids)
            }
            PurchaseResponse.RequestStatus.ALREADY_PURCHASED -> connect(true)
            PurchaseResponse.RequestStatus.PENDING -> status = "Purchase pending"
            else -> status = "Purchase not completed"
        }
    }

    override fun onPurchaseUpdatesResponse(r: PurchaseUpdatesResponse) {
        if (r.requestId != updates) return
        updates = null
        runCatching {
                require(r.requestStatus == PurchaseUpdatesResponse.RequestStatus.SUCCESSFUL)
                require(r.userData?.marketplace == market)
                val complete =
                    ledger!!.page(r.userData.userId, r.receipts.map { it.grant() }, r.hasMore())
                if (complete == null) {
                    updates = PurchasingService.getPurchaseUpdates(false)
                    return
                }
                ledger = null
                checking = false
                main.removeCallbacks(timeout)
                persist(complete)
            }
            .onFailure { unavailable() }
    }

    private fun persist(ids: Set<String>) {
        val sent =
            cache.getStringSet("fulfilled", emptySet()).orEmpty().intersect(ids).toMutableSet()
        // Commit access and the retry set together before signalling fulfillment.
        val committed =
            cache
                .edit()
                .putBoolean("active", ids.isNotEmpty())
                .putStringSet("receipts", ids)
                .putStringSet("fulfilled", sent.toSet())
                .commit()
        if (!committed) {
            unavailable()
            return
        }
        premium = ids.isNotEmpty()
        status =
            when {
                premium -> "Purchase restored"
                requestedRestore -> "No purchase found"
                else -> ""
            }
        for (id in ids - sent) {
            runCatching { PurchasingService.notifyFulfillment(id, FulfillmentResult.FULFILLED) }
                .onSuccess {
                    sent.add(id)
                    cache.edit().putStringSet("fulfilled", sent.toSet()).commit()
                }
                .onFailure { status = "Store unavailable" }
        }
    }
}
