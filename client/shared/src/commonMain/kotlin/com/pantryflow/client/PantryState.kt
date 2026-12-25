package com.pantryflow.client

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

interface PantryPreferences {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

enum class HomeTab(val label: String) {
    STOCK("Запасы"), SHOPPING("Покупки"),
}

sealed interface Content<out T> {
    data object Loading : Content<Nothing>
    data class Data<T>(val value: T) : Content<T>
    data class Error(val message: String) : Content<Nothing>
}

enum class Form {
    PROFILE, EXISTING_PROFILE, CREATE_HOME, JOIN_HOME, PRODUCT, BATCH, ADJUST, SHOPPING, PURCHASE, SERVER,
}

class PantryState(
    private val preferences: PantryPreferences,
    private val defaultBackend: String,
    private val makeApi: (String) -> PantryApi = { PantryApi(it) },
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loading: Job? = null
    private var polling: Job? = null
    var backend by mutableStateOf(preferences.get("backend") ?: defaultBackend)
        private set
    private var api = makeApi(backend)

    var profile by mutableStateOf<Profile?>(null)
        private set
    var home by mutableStateOf<Home?>(null)
        private set
    var product by mutableStateOf<Product?>(null)
        private set
    var tab by mutableStateOf(HomeTab.STOCK)
        private set
    var homes by mutableStateOf<Content<List<Home>>>(Content.Loading)
        private set
    var products by mutableStateOf<Content<List<Product>>>(Content.Loading)
        private set
    var batches by mutableStateOf<Content<List<Batch>>>(Content.Loading)
        private set
    var items by mutableStateOf<Content<List<ShoppingItem>>>(Content.Loading)
        private set
    var catalog by mutableStateOf<List<Product>>(emptyList())
        private set
    var catalogLoading by mutableStateOf(false)
        private set
    var catalogError by mutableStateOf<String?>(null)
        private set
    var lowOnly by mutableStateOf(false)
        private set
    var form by mutableStateOf<Form?>(null)
        private set
    var targetBatch by mutableStateOf<Batch?>(null)
        private set
    var targetItem by mutableStateOf<ShoppingItem?>(null)
        private set
    var deletion by mutableStateOf<ShoppingItem?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var formError by mutableStateOf<String?>(null)
        private set
    var uncertainWrite by mutableStateOf(false)
        private set
    var pageError by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var restoring by mutableStateOf(false)
        private set
    val canRestore: Boolean get() = preferences.get("profileId") != null

    init {
        restore()
    }

    fun restore() {
        val profileId = preferences.get("profileId") ?: return
        if (restoring || busy) return
        restoring = true
        pageError = null
        scope.launch {
            try {
                rememberProfile(api.profile(profileId))
            } catch (error: RequestFailure) {
                if (error.status == 404) preferences.put("profileId", null)
                pageError = if (error.status == 404) "Сохранённый профиль больше не найден." else error.userMessage()
            } finally {
                restoring = false
            }
        }
    }

    fun show(form: Form) {
        if (busy || restoring) return
        this.form = form
        formError = null
        uncertainWrite = false
        notice = null
    }

    fun closeForm() {
        if (busy) return
        form = null
        formError = null
        uncertainWrite = false
    }

    fun adjust(batch: Batch) {
        if (busy) return
        targetBatch = batch
        show(Form.ADJUST)
    }

    fun buy(item: ShoppingItem) {
        if (busy) return
        targetItem = item
        show(Form.PURCHASE)
    }

    fun confirmDelete(item: ShoppingItem?) {
        if (busy) return
        deletion = item
        pageError = null
    }

    fun saveBackend(address: String) {
        if (busy || restoring) return
        val changed = Validation.server(address) ?: return
        if (changed != backend) {
            clearProfile()
            api.close()
            backend = changed
            api = makeApi(backend)
            preferences.put("backend", changed)
        }
        closeForm()
        notice = "Адрес сохранён"
    }

    fun clearProfile() {
        if (busy) return
        loading?.cancel()
        stopPolling()
        preferences.put("profileId", null)
        profile = null
        home = null
        product = null
        pageError = null
        notice = null
    }

    fun selectHome(selected: Home) {
        if (busy) return
        loading?.cancel()
        stopPolling()
        home = selected
        product = null
        tab = HomeTab.STOCK
        lowOnly = false
        catalog = emptyList()
        notice = null
        reload()
    }

    fun selectTab(selected: HomeTab) {
        if (busy || tab == selected) return
        stopPolling()
        tab = selected
        product = null
        notice = null
        reload()
    }

    fun selectProduct(selected: Product) {
        if (busy) return
        product = selected
        notice = null
        reload()
    }

    fun toggleLow() {
        if (busy) return
        lowOnly = !lowOnly
        reload()
    }

    fun back(): Boolean {
        if (busy) return true
        when {
            form != null -> closeForm()
            deletion != null -> confirmDelete(null)
            product != null -> {
                product = null
                notice = null
                reload()
            }
            home != null -> {
                home = null
                notice = null
                reload()
            }
            else -> return false
        }
        return true
    }

    fun reload() {
        if (busy) return
        loading?.cancel()
        stopPolling()
        pageError = null
        val selectedHome = home
        val selectedProduct = product
        val selectedProfile = profile ?: return
        when {
            selectedHome == null -> homes = Content.Loading
            selectedProduct != null -> batches = Content.Loading
            tab == HomeTab.STOCK -> products = Content.Loading
            else -> items = Content.Loading
        }
        loading = scope.launch {
            when {
                selectedHome == null -> homes = load { api.homes(selectedProfile) }
                selectedProduct != null -> batches = load { api.batches(selectedHome, selectedProduct) }
                tab == HomeTab.STOCK -> products = load {
                    if (lowOnly) api.lowStock(selectedHome) else api.products(selectedHome)
                }
                else -> {
                    catalogLoading = true
                    catalogError = null
                    launch {
                        try {
                            catalog = api.products(selectedHome)
                        } catch (error: RequestFailure) {
                            catalogError = error.userMessage()
                        } finally {
                            if (isActive) catalogLoading = false
                        }
                    }
                    items = load { api.items(selectedHome) }
                    val pending = (items as? Content.Data)?.value.orEmpty().filter { it.status == ShoppingStatus.PENDING }
                    if (pending.isNotEmpty()) poll(selectedHome, pending)
                }
            }
        }
    }

    fun createProfile(email: String, name: String) = write { rememberProfile(api.createProfile(email, name)) }
    fun openProfile(id: String) = write { rememberProfile(api.profile(id)) }
    fun createHome(name: String) = write { api.createHome(checkNotNull(profile), name) }
    fun joinHome(code: String) = write { api.joinHome(checkNotNull(profile), code) }
    fun createProduct(input: NewProduct) = write { api.createProduct(checkNotNull(home), input) }

    fun addBatch(quantity: String, details: BatchDetails) = write {
        api.addBatch(checkNotNull(home), checkNotNull(product), quantity, details)
    }

    fun adjustBatch(delta: String) = write { api.adjustBatch(checkNotNull(home), checkNotNull(targetBatch), delta) }

    fun addItem(selected: Product, quantity: String) = write { api.addItem(checkNotNull(home), selected, quantity) }

    fun purchase(details: BatchDetails) = write(success = "Покупка принята. Ждём обновления запасов.") {
        api.purchase(checkNotNull(home), checkNotNull(targetItem), details)
    }

    fun delete() {
        val selected = deletion ?: return
        write(inForm = false) { api.deleteItem(checkNotNull(home), selected) }
    }

    private fun rememberProfile(value: Profile) {
        preferences.put("profileId", value.id)
        profile = value
        home = null
        product = null
        if (!busy) reload()
    }

    private fun write(success: String = "Сохранено", inForm: Boolean = true, operation: suspend () -> Unit) {
        if (busy || restoring) return
        busy = true
        formError = null
        uncertainWrite = false
        pageError = null
        notice = null
        scope.launch {
            var saved = false
            try {
                operation()
                saved = true
                form = null
                deletion = null
                notice = success
            } catch (error: RequestFailure) {
                if (inForm) {
                    uncertainWrite = error.uncertain
                    formError = when {
                        form == Form.PROFILE && error.status == 409 -> "Этот email уже используется. Введите другой email или откройте существующий профиль по ID."
                        form == Form.ADJUST && error.status == 409 -> "Укажите изменение, при котором остаток останется в допустимом диапазоне."
                        form == Form.PROFILE && error.uncertain -> "Не удалось подтвердить создание профиля. Проверьте подключение. Если у вас есть ID профиля, откройте его по ID."
                        else -> error.userMessage()
                    }
                } else {
                    deletion = null
                    pageError = error.userMessage()
                }
            } finally {
                busy = false
            }
            if (saved) reload()
        }
    }

    private suspend fun <T> load(operation: suspend () -> T): Content<T> = try {
        Content.Data(operation())
    } catch (error: RequestFailure) {
        Content.Error(error.userMessage())
    }

    private fun poll(selectedHome: Home, pending: List<ShoppingItem>) {
        checking = true
        polling = scope.launch {
            try {
                coroutineScope {
                    pending.forEach { initial ->
                        launch {
                            try {
                                when (val result = waitForPurchase(initial) { api.item(selectedHome, it) }) {
                                    is PurchaseCheck.Finished -> {
                                        val current = (items as? Content.Data)?.value.orEmpty()
                                        items = Content.Data(current.map { if (it.id == result.item.id) result.item else it })
                                        notice = if (result.item.status == ShoppingStatus.PURCHASED) {
                                            "Покупка завершена. Партия добавлена в запасы."
                                        } else {
                                            "Покупка не завершена. Откройте позицию для новой попытки."
                                        }
                                    }
                                    PurchaseCheck.StillPending -> notice = "Покупка ещё в обработке. Обновите список позже."
                                }
                            } catch (_: RequestFailure) {
                                pageError = "Не удалось проверить покупку. Обновите список позже."
                            }
                        }
                    }
                }
            } finally {
                if (isActive) checking = false
            }
        }
    }

    private fun stopPolling() {
        polling?.cancel()
        polling = null
        checking = false
    }

    override fun close() {
        scope.cancel()
        api.close()
    }
}

internal sealed interface PurchaseCheck {
    data class Finished(val item: ShoppingItem) : PurchaseCheck
    data object StillPending : PurchaseCheck
}

internal suspend fun waitForPurchase(
    initial: ShoppingItem,
    attempts: Int = 8,
    intervalMs: Long = 1_250,
    load: suspend (ShoppingItem) -> ShoppingItem,
): PurchaseCheck {
    repeat(attempts) {
        delay(intervalMs)
        val current = load(initial)
        if (current.status != ShoppingStatus.PENDING) return PurchaseCheck.Finished(current)
    }
    return PurchaseCheck.StillPending
}
