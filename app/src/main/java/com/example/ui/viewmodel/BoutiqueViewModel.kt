package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdminModule
import com.example.data.model.AppRole
import com.example.data.model.AppShellMode
import com.example.data.model.AuditLog
import com.example.data.model.BackupMetaEntry
import com.example.data.model.BannerItem
import com.example.data.model.CartItem
import com.example.data.model.CashMovement
import com.example.data.model.CashShift
import com.example.data.model.CatalogDefaults
import com.example.data.model.CatalogImportEntry
import com.example.data.model.ClientAddress
import com.example.data.model.ClientPreferences
import com.example.data.model.ClientProfile
import com.example.data.model.ClientTab
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.GoodsReceipt
import com.example.data.model.GoodsReceiptLineItem
import com.example.data.model.KardexMovement
import com.example.data.model.NotificationItem
import com.example.data.model.OrderLineItem
import com.example.data.model.OrderRecord
import com.example.data.model.Product
import com.example.data.model.Promotion
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderLineItem
import com.example.data.model.ReturnLineItem
import com.example.data.model.ReturnRecord
import com.example.data.model.Sale
import com.example.data.model.SaleLineItem
import com.example.data.model.SchoolList
import com.example.data.model.StaffUserEntry
import com.example.data.model.StoreConfig
import com.example.data.model.Supplier
import com.example.data.model.SupportTicket
import com.example.data.model.TaxonomyItem
import com.example.data.model.WorkerPermissions
import com.example.data.repository.BoutiqueRepository
import com.example.data.repository.CommercialAndClientRepository
import com.example.domain.BusinessLogic
import com.example.util.ExportAndTicketUtils
import com.example.util.FullExportDataSet
import com.example.util.OfficialReportType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

sealed interface UiStreamState<out T> {
    data object Loading : UiStreamState<Nothing>
    data class Success<T>(val data: T) : UiStreamState<T>
    data class Error(val message: String) : UiStreamState<Nothing>
}

data class MariaJoseUiState(
    val isLoading: Boolean = true,
    val isGuest: Boolean = false,
    val streamError: String? = null,
    val shellMode: AppShellMode = AppShellMode.CLIENT_STOREFRONT,
    val activeAdminModule: AdminModule = AdminModule.DASHBOARD,
    val activeClientTab: ClientTab = ClientTab.INICIO,
    val selectedProductId: String? = null,
    val lastCreatedOrder: OrderRecord? = null,
    val selectedCategoryFilter: String = "Todas",
    val effectiveRole: AppRole = AppRole.CLIENTE,
    val baseAssignedRole: AppRole = AppRole.CLIENTE,
    val workerPermissions: WorkerPermissions = WorkerPermissions.defaultWorker(),
    val authenticatedDisplayName: String = "",
    val staffSessionUsername: String = "",
    val staffSessionDisplayName: String = "",
    val storeConfig: StoreConfig = StoreConfig(),
    val preferences: ClientPreferences = ClientPreferences(),
    val profile: ClientProfile = ClientProfile(),
    val products: List<Product> = emptyList(),
    val banners: List<BannerItem> = emptyList(),
    val sales: List<Sale> = emptyList(),
    val kardex: List<KardexMovement> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val purchaseOrders: List<PurchaseOrder> = emptyList(),
    val goodsReceipts: List<GoodsReceipt> = emptyList(),
    val orders: List<OrderRecord> = emptyList(),
    val cashShifts: List<CashShift> = emptyList(),
    val cashMovements: List<CashMovement> = emptyList(),
    val returns: List<ReturnRecord> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val promotions: List<Promotion> = emptyList(),
    val schoolLists: List<SchoolList> = emptyList(),
    val taxonomies: List<TaxonomyItem> = emptyList(),
    val addresses: List<ClientAddress> = emptyList(),
    val supportTickets: List<SupportTicket> = emptyList(),
    val notifications: List<NotificationItem> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList(),
    val cart: List<CartItem> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val staffUsers: List<StaffUserEntry> = emptyList(),
    val importHistory: List<CatalogImportEntry> = emptyList(),
    val backupsHistory: List<BackupMetaEntry> = emptyList(),
    val isBusy: Boolean = false,
    val ticketModalSale: Sale? = null,
    val labelModalProduct: Product? = null,
    val snackbarMessage: String? = null,
) {
    val openCashShift: CashShift?
        get() = cashShifts.firstOrNull { it.estado == "Abierta" }

    val productsById: Map<String, Product>
        get() = products.associateBy { it.id }

    val activeCategories: Set<String>
        get() = taxonomies.filter { it.tipo == "Categoria" && it.estado == "Activo" }.map { it.nombre }.toSet()

    val activeBrands: Set<String>
        get() = taxonomies.filter { it.tipo == "Marca" && it.estado == "Activo" }.map { it.nombre }.toSet()

    val publicCatalogProducts: List<Product>
        get() = products.filter { BusinessLogic.isPublicCatalogVisible(it, activeCategories, activeBrands) }

    val currentCustomerLoyalty: Customer?
        get() = customers.firstOrNull { it.correo.equals(profile.correo, ignoreCase = true) }
            ?: customers.firstOrNull()

    val unreadNotificationsCount: Int
        get() = notifications.count { !it.leida }

    val activeBanners: List<BannerItem>
        get() {
            val today = BusinessLogic.todayLimaIso()
            return banners.filter {
                it.activo && BusinessLogic.isDateInRangeLima(today, it.fechaInicio, it.fechaFin)
            }.sortedBy { it.orden }
        }
}

private data class NavUiSlice(
    val shellMode: AppShellMode? = null,
    val previewRoleOverride: AppRole? = null,
    val adminModule: AdminModule = AdminModule.DASHBOARD,
    val clientTab: ClientTab = ClientTab.INICIO,
    val selectedProductId: String? = null,
    val lastCreatedOrder: OrderRecord? = null,
    val categoryFilter: String = "Todas",
    val isBusy: Boolean = false,
    val ticketModalSale: Sale? = null,
    val labelModalProduct: Product? = null,
    val snackbarMessage: String? = null,
)

class MariaJoseViewModel(
    application: Application,
    private val userId: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val entryRole: AppRole = AppRole.CLIENTE,
    private val verifiedStaffGate: Boolean = false,
    private val staffUsername: String? = null,
    private val staffDisplayName: String? = null,
    private val initialWorkerPermissions: WorkerPermissions = WorkerPermissions.defaultWorker(),
    private val repo: BoutiqueRepository,
    private val commRepo: CommercialAndClientRepository,
) : AndroidViewModel(application), StorefrontActions {

    private val prefs = application.getSharedPreferences("mj_offline_cache", Context.MODE_PRIVATE)
    private val navSlice = MutableStateFlow(NavUiSlice())

    private fun <T> safeStream(flow: kotlinx.coroutines.flow.Flow<T>, defaultVal: T): StateFlow<T> =
        flow.catch { error ->
            val fsEx = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsEx == null && error is CancellationException) throw error
            emit(defaultVal)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), defaultVal)

    private val productsFlow = safeStream(repo.observeProducts(userId), emptyList())
    private val salesFlow = safeStream(repo.observeSales(userId), emptyList())
    private val kardexFlow = safeStream(repo.observeKardex(userId), emptyList())
    private val suppliersFlow = safeStream(repo.observeSuppliers(userId), emptyList())
    private val poFlow = safeStream(repo.observePurchaseOrders(userId), emptyList())
    private val receiptsFlow = safeStream(repo.observeGoodsReceipts(userId), emptyList())
    private val ordersFlow = safeStream(repo.observeOrders(userId), emptyList())
    private val shiftsFlow = safeStream(repo.observeCashShifts(userId), emptyList())
    private val cashMovsFlow = safeStream(repo.observeCashMovements(userId), emptyList())
    private val returnsFlow = safeStream(repo.observeReturns(userId), emptyList())
    private val expensesFlow = safeStream(repo.observeExpenses(userId), emptyList())

    private val customersFlow = safeStream(commRepo.observeCustomers(userId), emptyList())
    private val promosFlow = safeStream(commRepo.observePromotions(userId), emptyList())
    private val schoolListsFlow = safeStream(commRepo.observeSchoolLists(userId), emptyList())
    private val taxonomiesFlow = safeStream(commRepo.observeTaxonomies(userId), emptyList())
    private val addressesFlow = safeStream(commRepo.observeAddresses(userId), emptyList())
    private val supportFlow = safeStream(commRepo.observeSupportTickets(userId), emptyList())
    private val notifsFlow = safeStream(commRepo.observeNotifications(userId), emptyList())
    private val auditFlow = safeStream(commRepo.observeAuditLogs(userId), emptyList())
    private val bannersFlow = safeStream(commRepo.observeBanners(userId), emptyList())
    private val storeFlow = safeStream(commRepo.observeStoreConfig(userId), null)
    private val prefsFlow = safeStream(commRepo.observePreferences(userId), null)
    private val profileFlow = safeStream(commRepo.observeProfile(userId), null)
    private val cartFlow = safeStream(commRepo.observeCart(userId), emptyList())
    private val favFlow = safeStream(commRepo.observeFavorites(userId), emptySet())
    private val staffFlow = safeStream(commRepo.observeStaffUsers(userId), emptyList())
    private val importsFlow = safeStream(commRepo.observeImportHistory(userId), emptyList())
    private val backupsFlow = safeStream(commRepo.observeBackupsHistory(userId), emptyList())

    val uiState: StateFlow<MariaJoseUiState> = combine(
        navSlice,
        combine(productsFlow, salesFlow, kardexFlow, suppliersFlow, poFlow) { a, b, c, d, e -> listOf(a, b, c, d, e) },
        combine(receiptsFlow, ordersFlow, shiftsFlow, cashMovsFlow, returnsFlow) { a, b, c, d, e -> listOf(a, b, c, d, e) },
        combine(expensesFlow, customersFlow, promosFlow, schoolListsFlow, taxonomiesFlow) { a, b, c, d, e -> listOf(a, b, c, d, e) },
        combine(
            combine(addressesFlow, supportFlow, notifsFlow, auditFlow, storeFlow) { a, b, c, d, e -> listOf(a, b, c, d, e) },
            combine(prefsFlow, profileFlow, cartFlow, favFlow, staffFlow) { a, b, c, d, e -> listOf(a, b, c, d, e) },
            combine(importsFlow, backupsFlow, bannersFlow) { a, b, c -> Triple(a, b, c) }
        ) { c1, c2, c3 -> Triple(c1, c2, c3) }
    ) { nav, g1, g2, g3, g4 ->
        @Suppress("UNCHECKED_CAST")
        val products = g1[0] as List<Product>
        @Suppress("UNCHECKED_CAST")
        val sales = g1[1] as List<Sale>
        @Suppress("UNCHECKED_CAST")
        val kardex = g1[2] as List<KardexMovement>
        @Suppress("UNCHECKED_CAST")
        val suppliers = g1[3] as List<Supplier>
        @Suppress("UNCHECKED_CAST")
        val pos = g1[4] as List<PurchaseOrder>

        @Suppress("UNCHECKED_CAST")
        val receipts = g2[0] as List<GoodsReceipt>
        @Suppress("UNCHECKED_CAST")
        val orders = g2[1] as List<OrderRecord>
        @Suppress("UNCHECKED_CAST")
        val shifts = g2[2] as List<CashShift>
        @Suppress("UNCHECKED_CAST")
        val cashMovs = g2[3] as List<CashMovement>
        @Suppress("UNCHECKED_CAST")
        val returns = g2[4] as List<ReturnRecord>

        @Suppress("UNCHECKED_CAST")
        val expenses = g3[0] as List<Expense>
        @Suppress("UNCHECKED_CAST")
        val customers = g3[1] as List<Customer>
        @Suppress("UNCHECKED_CAST")
        val promos = g3[2] as List<Promotion>
        @Suppress("UNCHECKED_CAST")
        val schoolLists = g3[3] as List<SchoolList>
        @Suppress("UNCHECKED_CAST")
        val taxonomies = g3[4] as List<TaxonomyItem>

        @Suppress("UNCHECKED_CAST")
        val addresses = g4.first[0] as List<ClientAddress>
        @Suppress("UNCHECKED_CAST")
        val supportTickets = g4.first[1] as List<SupportTicket>
        @Suppress("UNCHECKED_CAST")
        val notifications = g4.first[2] as List<NotificationItem>
        @Suppress("UNCHECKED_CAST")
        val auditLogs = g4.first[3] as List<AuditLog>
        val storeConfig = (g4.first[4] as? StoreConfig) ?: StoreConfig()

        val clientPrefs = (g4.second[0] as? ClientPreferences) ?: ClientPreferences()
        val profile = (g4.second[1] as? ClientProfile) ?: ClientProfile(nombreCliente = userDisplayName, correo = userEmail)
        @Suppress("UNCHECKED_CAST")
        val cart = g4.second[2] as List<CartItem>
        @Suppress("UNCHECKED_CAST")
        val favorites = g4.second[3] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val staffUsers = g4.second[4] as List<StaffUserEntry>

        val importHist = g4.third.first
        val backupsHist = g4.third.second
        val banners = g4.third.third

        val cloudAssignedRole = BusinessLogic.resolveEffectiveRole(userEmail, profile, staffUsers)
        val baseAssignedRole = when (entryRole) {
            AppRole.CLIENTE -> AppRole.CLIENTE
            AppRole.TRABAJADOR -> if (verifiedStaffGate) AppRole.TRABAJADOR else AppRole.CLIENTE
            AppRole.ADMINISTRADOR -> if (verifiedStaffGate) AppRole.ADMINISTRADOR else cloudAssignedRole
        }
        val effectiveRole = if (baseAssignedRole == AppRole.ADMINISTRADOR && nav.previewRoleOverride != null) {
            nav.previewRoleOverride
        } else {
            baseAssignedRole
        }
        val resolvedPermissions = BusinessLogic.effectivePermissions(effectiveRole, initialWorkerPermissions)
        val defaultShell = if (effectiveRole == AppRole.CLIENTE) AppShellMode.CLIENT_STOREFRONT else AppShellMode.ADMIN_PANEL
        val shell = if (effectiveRole == AppRole.CLIENTE) {
            AppShellMode.CLIENT_STOREFRONT
        } else {
            nav.shellMode ?: defaultShell
        }

        if (products.isNotEmpty()) {
            saveOfflineCatalogCache(products)
        }

        MariaJoseUiState(
            isLoading = false,
            isGuest = false,
            shellMode = shell,
            activeAdminModule = nav.adminModule,
            activeClientTab = nav.clientTab,
            selectedProductId = nav.selectedProductId,
            lastCreatedOrder = nav.lastCreatedOrder,
            selectedCategoryFilter = nav.categoryFilter,
            effectiveRole = effectiveRole,
            baseAssignedRole = baseAssignedRole,
            workerPermissions = resolvedPermissions,
            authenticatedDisplayName = userDisplayName,
            staffSessionUsername = staffUsername.orEmpty(),
            staffSessionDisplayName = staffDisplayName.orEmpty(),
            storeConfig = storeConfig,
            preferences = clientPrefs,
            profile = profile,
            products = products,
            banners = banners,
            sales = sales,
            kardex = kardex,
            suppliers = suppliers,
            purchaseOrders = pos,
            goodsReceipts = receipts,
            orders = orders,
            cashShifts = shifts,
            cashMovements = cashMovs,
            returns = returns,
            expenses = expenses,
            customers = customers,
            promotions = promos,
            schoolLists = schoolLists,
            taxonomies = taxonomies,
            addresses = addresses,
            supportTickets = supportTickets,
            notifications = notifications,
            auditLogs = auditLogs,
            cart = cart,
            favorites = favorites,
            staffUsers = staffUsers,
            importHistory = importHist,
            backupsHistory = backupsHist,
            isBusy = nav.isBusy,
            ticketModalSale = nav.ticketModalSale,
            labelModalProduct = nav.labelModalProduct,
            snackbarMessage = nav.snackbarMessage,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), MariaJoseUiState())

    init {
        viewModelScope.launch {
            repo.ensureInitialSeed(userEmail, userDisplayName)
        }
    }

    private fun saveOfflineCatalogCache(products: List<Product>) {
        val arr = JSONArray()
        products.take(150).forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("codigoProducto", p.codigoProducto)
                    put("nombreProducto", p.nombreProducto)
                    put("categoria", p.categoria)
                    put("precioVenta", p.precioVenta)
                    put("stockActual", p.stockActual)
                }
            )
        }
        prefs.edit().putString("mj_offline_catalog_v1", arr.toString()).apply()
    }

    // Navigation & UI Modals
    override fun switchShell(mode: AppShellMode) {
        if (uiState.value.effectiveRole == AppRole.CLIENTE && mode == AppShellMode.ADMIN_PANEL) {
            postMessage("Acceso denegado: El rol CLIENTE solo tiene acceso a la Tienda Virtual.")
            return
        }
        navSlice.update { it.copy(shellMode = mode) }
    }

    fun openAdminModule(module: AdminModule) {
        val st = uiState.value
        val error = BusinessLogic.resolveModuleAccessError(st.effectiveRole, st.workerPermissions, module)
        if (error != null) {
            postMessage(error)
            return
        }
        navSlice.update { it.copy(shellMode = AppShellMode.ADMIN_PANEL, adminModule = module) }
    }

    override fun openClientTab(tab: ClientTab, categoryFilter: String?) {
        navSlice.update {
            it.copy(
                shellMode = AppShellMode.CLIENT_STOREFRONT,
                clientTab = tab,
                categoryFilter = categoryFilter ?: it.categoryFilter,
            )
        }
    }

    override fun openProductDetail(productId: String) {
        val st = uiState.value
        if (st.effectiveRole == AppRole.CLIENTE) {
            val isPublic = st.publicCatalogProducts.any { it.id == productId }
            if (!isPublic && st.publicCatalogProducts.isNotEmpty()) {
                postMessage("Producto no disponible en la tienda.")
                return
            }
        }
        navSlice.update {
            it.copy(
                shellMode = AppShellMode.CLIENT_STOREFRONT,
                clientTab = ClientTab.DETALLE,
                selectedProductId = productId,
            )
        }
    }

    override fun setCategoryFilter(cat: String) {
        navSlice.update { it.copy(categoryFilter = cat) }
    }

    override fun requestSignIn() {
        // Authenticated session already active
    }

    fun showTicketModal(sale: Sale?) {
        navSlice.update { it.copy(ticketModalSale = sale) }
    }

    fun showLabelModal(product: Product?) {
        navSlice.update { it.copy(labelModalProduct = product) }
    }

    fun postMessage(msg: String) {
        navSlice.update { it.copy(snackbarMessage = msg) }
    }

    fun clearMessage() {
        navSlice.update { it.copy(snackbarMessage = null) }
    }

    fun switchRolePreview(role: AppRole) {
        if (uiState.value.baseAssignedRole != AppRole.ADMINISTRADOR) {
            postMessage("Solo el administrador principal puede previsualizar otros roles.")
            return
        }
        val nextOverride = if (role == AppRole.ADMINISTRADOR) null else role
        val previewPerms = BusinessLogic.effectivePermissions(role, initialWorkerPermissions)
        navSlice.update {
            it.copy(
                previewRoleOverride = nextOverride,
                shellMode = if (role == AppRole.CLIENTE) AppShellMode.CLIENT_STOREFRONT else AppShellMode.ADMIN_PANEL,
                clientTab = if (role == AppRole.CLIENTE) ClientTab.INICIO else it.clientTab,
                adminModule = if (!BusinessLogic.canAccessAdminModule(role, previewPerms, it.adminModule)) {
                    AdminModule.DASHBOARD
                } else {
                    it.adminModule
                },
            )
        }
        postMessage("Vista temporal cambiada a rol ${role.label}")
    }

    // Storefront Cart & Favorites
    override fun addToCart(product: Product, qty: Int, color: String) {
        if (product.estado != "Activo") {
            postMessage("${product.nombreProducto} no está activo para la venta.")
            return
        }
        val current = uiState.value.cart.toMutableList()
        val selectedColor = color.ifBlank { product.effectiveColors.firstOrNull() ?: "" }
        val unitPrice = product.variantPriceForColor(selectedColor)
        if (unitPrice <= 0.0) {
            postMessage("Este producto requiere completar precio comercial antes de venderse.")
            return
        }
        val availForColor = product.variantStockForColor(selectedColor)
        if (availForColor <= 0) {
            postMessage("Sin stock disponible para ${product.nombreProducto}${if (selectedColor.isNotBlank()) " ($selectedColor)" else ""}.")
            return
        }
        val idx = current.indexOfFirst { it.productoId == product.id && it.colorSeleccionado == selectedColor }
        val maxAllowed = availForColor.coerceAtLeast(1)
        if (idx >= 0) {
            val nextQty = (current[idx].cantidad + qty).coerceAtMost(maxAllowed)
            current[idx] = current[idx].copy(cantidad = nextQty, precioVenta = unitPrice)
        } else {
            current.add(
                CartItem(
                    productoId = product.id,
                    codigoProducto = product.codigoProducto,
                    nombreProducto = product.nombreProducto,
                    categoria = product.categoria,
                    colorSeleccionado = selectedColor,
                    precioVenta = unitPrice,
                    cantidad = qty.coerceIn(1, maxAllowed),
                )
            )
        }
        persistCart(current, "${product.nombreProducto} agregado al carrito.")
    }

    override fun updateCartQty(item: CartItem, delta: Int) {
        val prod = uiState.value.productsById[item.productoId]
        val maxQty = prod?.variantStockForColor(item.colorSeleccionado) ?: 99
        val updated = uiState.value.cart.mapNotNull { c ->
            if (c.productoId == item.productoId && c.colorSeleccionado == item.colorSeleccionado) {
                val nq = c.cantidad + delta
                if (nq <= 0) null else c.copy(cantidad = nq.coerceAtMost(maxQty.coerceAtLeast(1)))
            } else c
        }
        persistCart(updated, null)
    }

    override fun clearCart() = persistCart(emptyList(), null)

    private fun persistCart(items: List<CartItem>, successMsg: String?) {
        val arr = JSONArray()
        items.forEach { c ->
            arr.put(JSONObject().apply {
                put("productoId", c.productoId)
                put("cantidad", c.cantidad)
            })
        }
        prefs.edit().putString("mj_client_cart_v1", arr.toString()).apply()
        viewModelScope.launch {
            commRepo.saveCart(items)
                .onSuccess { if (successMsg != null) postMessage(successMsg) }
                .onFailure { postMessage(it.localizedMessage ?: "Error al actualizar carrito.") }
        }
    }

    override fun toggleFavorite(productId: String) {
        val next = uiState.value.favorites.toMutableSet()
        val added = if (next.contains(productId)) {
            next.remove(productId); false
        } else {
            next.add(productId); true
        }
        viewModelScope.launch {
            commRepo.saveFavorites(next)
                .onSuccess { postMessage(if (added) "Guardado en favoritos." else "Quitado de favoritos.") }
                .onFailure { postMessage(it.localizedMessage ?: "Error al guardar favorito.") }
        }
    }

    // Mutations delegated cleanly to Repositories
    private fun launchMutation(block: suspend () -> Unit) {
        viewModelScope.launch {
            navSlice.update { it.copy(isBusy = true) }
            try {
                block()
            } finally {
                navSlice.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun requireAdmin(actionLabel: String): Boolean {
        if (uiState.value.effectiveRole != AppRole.ADMINISTRADOR) {
            postMessage("Acceso denegado: $actionLabel es exclusivo para ADMINISTRADOR.")
            return false
        }
        return true
    }

    private fun requireWorkerCapability(
        actionLabel: String,
        predicate: (WorkerPermissions) -> Boolean,
    ): Boolean {
        val st = uiState.value
        if (st.effectiveRole == AppRole.CLIENTE) {
            postMessage("Acceso denegado: El rol CLIENTE no tiene permiso para $actionLabel.")
            return false
        }
        if (st.effectiveRole == AppRole.ADMINISTRADOR) return true
        if (!predicate(st.workerPermissions)) {
            postMessage("Acceso denegado: Tu cuenta de Trabajador no está autorizada para $actionLabel.")
            return false
        }
        return true
    }

    fun saveProduct(product: Product) = launchMutation {
        val isNew = product.id.isBlank()
        val allowed = if (isNew) {
            requireWorkerCapability("registrar nuevos productos") { it.canCreateProducts }
        } else {
            requireWorkerCapability("editar productos") { it.canEditProducts }
        }
        if (!allowed) return@launchMutation
        repo.saveProduct(product, userDisplayName)
            .onSuccess { postMessage("Producto guardado correctamente.") }
            .onFailure { postMessage(it.localizedMessage ?: "No se pudo guardar el producto.") }
    }

    fun adjustStock(product: Product, delta: Int, motivo: String) = launchMutation {
        if (!requireWorkerCapability("ajustar existencias") { it.canAdjustStock }) return@launchMutation
        repo.adjustProductStock(product, delta, motivo, userDisplayName)
            .onSuccess { postMessage("Stock y Kardex actualizados.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al ajustar stock.") }
    }

    fun setProductActive(product: Product, active: Boolean) = launchMutation {
        if (!requireAdmin("activar o desactivar productos")) return@launchMutation
        val nextStatus = if (active) "Activo" else "Inactivo"
        repo.saveProduct(product.copy(estado = nextStatus), userDisplayName)
            .onSuccess {
                postMessage(
                    if (active) "Producto reactivado en catálogo." else "Producto desactivado y ocultado de la tienda."
                )
            }
            .onFailure { postMessage(it.localizedMessage ?: "Error al cambiar estado del producto.") }
    }

    fun deleteProduct(product: Product) = launchMutation {
        if (!requireAdmin("eliminar productos")) return@launchMutation
        repo.deleteProduct(product, userDisplayName)
            .onSuccess { postMessage("Producto eliminado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al eliminar.") }
    }

    fun recordPosSale(
        items: List<SaleLineItem>,
        customer: Customer?,
        customerName: String,
        metodoPago: String,
        referenciaPago: String,
        subtotal: Double,
        descuentoTotal: Double,
        descuentoPuntos: Double,
        puntosGanados: Int,
        puntosCanjeados: Int,
        igv: Double,
        total: Double,
        montoRecibido: Double,
        vuelto: Double,
        onClearCart: () -> Unit,
    ) = launchMutation {
        if (!requireWorkerCapability("registrar ventas POS") { it.canSellPos }) return@launchMutation
        val st = uiState.value
        repo.recordPosSale(
            items = items,
            productsById = st.productsById,
            customer = customer,
            customerName = customerName,
            metodoPago = metodoPago,
            referenciaPago = referenciaPago,
            subtotal = subtotal,
            descuentoTotal = descuentoTotal,
            descuentoPuntos = descuentoPuntos,
            puntosGanados = puntosGanados,
            puntosCanjeados = puntosCanjeados,
            igv = igv,
            total = total,
            montoRecibido = montoRecibido,
            vuelto = vuelto,
            openShift = st.openCashShift,
            requiereCajaAbierta = st.storeConfig.requiereCajaAbierta,
            actorName = userDisplayName,
        ).onSuccess { sale ->
            onClearCart()
            navSlice.update { it.copy(ticketModalSale = sale) }
            postMessage("Venta ${sale.numeroVenta} registrada.")
        }.onFailure {
            postMessage(it.localizedMessage ?: "No se pudo registrar la venta.")
        }
    }

    fun voidSale(sale: Sale, reason: String) = launchMutation {
        if (!requireAdmin("anular ventas registradas")) return@launchMutation
        val st = uiState.value
        repo.voidSale(sale, reason, st.productsById, st.openCashShift, userDisplayName)
            .onSuccess { postMessage("Venta ${sale.numeroVenta} anulada y stock restaurado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al anular venta.") }
    }

    fun openCashShift(saldoInicial: Double, obs: String) = launchMutation {
        if (!requireWorkerCapability("abrir turno de caja") { it.canManageCash }) return@launchMutation
        repo.openCashShift(saldoInicial, obs, userDisplayName)
            .onSuccess { postMessage("Turno de caja abierto.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al abrir caja.") }
    }

    fun addCashMovement(shift: CashShift, tipo: String, monto: Double, desc: String) = launchMutation {
        if (!requireWorkerCapability("registrar movimientos de caja") { it.canManageCash }) return@launchMutation
        repo.addCashMovement(shift, tipo, monto, desc, userDisplayName)
            .onSuccess { postMessage("Movimiento registrado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error en movimiento.") }
    }

    fun closeCashShift(shift: CashShift, contado: Double, obs: String) = launchMutation {
        if (!requireWorkerCapability("cerrar caja") { it.canManageCash }) return@launchMutation
        repo.closeCashShift(shift, contado, obs, userDisplayName)
            .onSuccess { postMessage("Caja cerrada con arqueo registrado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al cerrar caja.") }
    }

    fun recordExpense(cat: String, desc: String, importe: Double, metodo: String, desdeCaja: Boolean, comp: String) = launchMutation {
        if (!requireAdmin("registrar gastos")) return@launchMutation
        repo.recordExpense(cat, desc, importe, metodo, desdeCaja, comp, uiState.value.openCashShift, userDisplayName)
            .onSuccess { postMessage("Gasto registrado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al registrar gasto.") }
    }

    fun recordReturnOrChange(
        sale: Sale,
        tipo: String,
        motivo: String,
        obs: String,
        items: List<ReturnLineItem>,
        reembolsoCaja: Boolean,
    ) = launchMutation {
        if (!requireWorkerCapability("registrar devoluciones o cambios") { it.canProcessReturns }) return@launchMutation
        val st = uiState.value
        repo.recordReturnOrChange(sale, tipo, motivo, obs, items, reembolsoCaja, st.productsById, st.openCashShift, userDisplayName)
            .onSuccess { code -> postMessage("$tipo $code registrada.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error en devolución/cambio.") }
    }

    fun saveSupplier(supplier: Supplier) = launchMutation {
        if (!requireWorkerCapability("gestionar proveedores") { it.canManageSuppliers }) return@launchMutation
        val dup = BusinessLogic.findDuplicateSupplier(
            candidateRuc = supplier.ruc,
            candidateRazonSocial = supplier.razonSocial,
            existingSuppliers = uiState.value.suppliers,
            excludeSupplierId = supplier.id,
        )
        if (dup != null) {
            postMessage("Duplicado detectado: ${dup.reason}")
            return@launchMutation
        }
        repo.saveSupplier(supplier, userDisplayName)
            .onSuccess { postMessage("Proveedor guardado correctamente.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al guardar proveedor.") }
    }

    fun setSupplierActive(supplier: Supplier, active: Boolean) = launchMutation {
        if (!requireWorkerCapability("activar o desactivar proveedores") { it.canManageSuppliers }) return@launchMutation
        repo.setSupplierActive(supplier, active, userDisplayName)
            .onSuccess {
                postMessage(if (active) "Proveedor activado." else "Proveedor desactivado.")
            }
            .onFailure { postMessage(it.localizedMessage ?: "Error al actualizar estado del proveedor.") }
    }

    fun createPurchaseOrder(supplier: Supplier, fechaEsperada: String, obs: String, items: List<PurchaseOrderLineItem>) = launchMutation {
        if (!requireAdmin("emitir órdenes de compra")) return@launchMutation
        repo.createPurchaseOrder(supplier, fechaEsperada, obs, items, userDisplayName)
            .onSuccess { oc -> postMessage("Orden de compra $oc emitida.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al emitir O.C.") }
    }

    fun recordGoodsReceipt(
        modo: String,
        supplier: Supplier?,
        po: PurchaseOrder?,
        obs: String,
        items: List<GoodsReceiptLineItem>,
        estante: String,
        nivel: String,
        posicion: String,
        fechaIngreso: String = BusinessLogic.todayLimaIso(),
    ) = launchMutation {
        if (!requireWorkerCapability("registrar ingresos de mercadería") { it.canRegisterGoodsReceipt }) return@launchMutation
        repo.recordGoodsReceipt(
            modo = modo,
            supplier = supplier,
            purchaseOrder = po,
            observacion = obs,
            items = items,
            productsById = uiState.value.productsById,
            estanteOverride = estante,
            nivelOverride = nivel,
            posicionOverride = posicion,
            actorName = userDisplayName,
            fechaIngreso = fechaIngreso,
        )
            .onSuccess { ing -> postMessage("Ingreso $ing registrado en stock y Kardex.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al registrar ingreso.") }
    }

    override fun submitClientOrder(order: OrderRecord, clearCartAfter: Boolean) = launchMutation {
        repo.createOrder(order, uiState.value.productsById, reserveStock = order.tipoPedido == "Web", actorName = userDisplayName)
            .onSuccess { created ->
                if (clearCartAfter) commRepo.saveCart(emptyList())
                navSlice.update {
                    it.copy(
                        lastCreatedOrder = created,
                        clientTab = if (order.tipoPedido == "Web") ClientTab.CONFIRMACION else it.clientTab,
                    )
                }
                postMessage("Pedido ${created.codigoPedido} registrado.")
            }
            .onFailure { postMessage(it.localizedMessage ?: "Error al registrar pedido.") }
    }

    fun addOrderPayment(order: OrderRecord, monto: Double, metodo: String, ref: String, validarYape: Boolean) = launchMutation {
        if (!requireWorkerCapability("registrar abonos de pedidos") { it.canManageOrders }) return@launchMutation
        repo.addOrderPayment(order, monto, metodo, ref, validarYape, userDisplayName)
            .onSuccess { postMessage("Abono registrado en ${order.codigoPedido}.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error en abono.") }
    }

    fun updateOrderStatus(order: OrderRecord, estado: String, comentario: String) = launchMutation {
        if (!requireWorkerCapability("actualizar pedidos") { it.canManageOrders }) return@launchMutation
        repo.updateOrderStatus(order, estado, comentario, uiState.value.productsById, userDisplayName)
            .onSuccess { postMessage("Pedido ${order.codigoPedido} -> $estado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al actualizar pedido.") }
    }

    fun deliverOrderAsSale(order: OrderRecord, metodoPago: String) = launchMutation {
        if (!requireWorkerCapability("entregar y facturar pedidos") { it.canManageOrders }) return@launchMutation
        val st = uiState.value
        val customer = st.customers.firstOrNull { it.id == order.clienteId || it.nombreCliente.equals(order.clienteNombre, true) }
        repo.deliverOrderAsSale(order, st.productsById, customer, metodoPago, st.openCashShift, st.storeConfig.requiereCajaAbierta, userDisplayName)
            .onSuccess { sale ->
                navSlice.update { it.copy(ticketModalSale = sale) }
                postMessage("Pedido entregado -> Venta ${sale.numeroVenta}.")
            }
            .onFailure { postMessage(it.localizedMessage ?: "Error al entregar pedido.") }
    }

    fun saveCustomer(c: Customer) = launchMutation {
        if (!requireAdmin("administrar clientes")) return@launchMutation
        commRepo.saveCustomer(c, userDisplayName)
            .onSuccess { postMessage("Cliente guardado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al guardar cliente.") }
    }

    fun adjustLoyaltyPoints(c: Customer, delta: Int, reason: String) = launchMutation {
        if (!requireAdmin("ajustar puntos manualmente")) return@launchMutation
        commRepo.adjustLoyaltyPoints(c, delta, reason, userDisplayName)
            .onSuccess { postMessage("Puntos actualizados.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al ajustar puntos.") }
    }

    fun savePromotion(p: Promotion) = launchMutation {
        if (!requireAdmin("gestionar promociones")) return@launchMutation
        commRepo.savePromotion(p, userDisplayName)
            .onSuccess { postMessage("Promoción guardada.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al guardar promoción.") }
    }

    fun saveSchoolList(list: SchoolList) = launchMutation {
        if (!requireAdmin("gestionar listas escolares")) return@launchMutation
        commRepo.saveSchoolList(list, userDisplayName)
            .onSuccess { postMessage("Lista escolar guardada.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al guardar lista escolar.") }
    }

    fun saveTaxonomy(item: TaxonomyItem) = launchMutation {
        if (!requireAdmin("crear o editar categorías y marcas")) return@launchMutation
        commRepo.saveTaxonomy(item, userDisplayName)
            .onSuccess { postMessage("${item.tipo} guardado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al guardar catálogo.") }
    }

    fun saveBanner(banner: BannerItem) = launchMutation {
        if (uiState.value.effectiveRole != AppRole.ADMINISTRADOR) {
            postMessage("Solo ADMINISTRADOR puede gestionar banners de inicio.")
            return@launchMutation
        }
        commRepo.saveBanner(banner, userDisplayName)
            .onSuccess { postMessage("Banner guardado en tienda.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al guardar banner.") }
    }

    fun deleteBanner(banner: BannerItem) = launchMutation {
        if (uiState.value.effectiveRole != AppRole.ADMINISTRADOR) {
            postMessage("Solo ADMINISTRADOR puede eliminar banners.")
            return@launchMutation
        }
        commRepo.deleteBanner(banner, userDisplayName)
            .onSuccess { postMessage("Banner eliminado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al eliminar banner.") }
    }

    override fun saveAddress(address: ClientAddress) = launchMutation {
        commRepo.saveAddress(address, uiState.value.addresses)
            .onSuccess { postMessage("Dirección guardada.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al guardar dirección.") }
    }

    override fun deleteAddress(id: String) = launchMutation {
        commRepo.deleteAddress(id)
            .onSuccess { postMessage("Dirección eliminada.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al eliminar.") }
    }

    override fun saveProfile(profile: ClientProfile) = launchMutation {
        commRepo.saveProfile(profile, uiState.value.customers)
            .onSuccess { postMessage("Perfil actualizado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al guardar perfil.") }
    }

    override fun savePreferences(prefs: ClientPreferences) = launchMutation {
        commRepo.savePreferences(prefs)
            .onSuccess { postMessage("Preferencias guardadas.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al guardar preferencias.") }
    }

    override fun createSupportTicket(motivo: String, detalle: String, telefono: String, correo: String) = launchMutation {
        commRepo.createSupportTicket(motivo, detalle, telefono, correo)
            .onSuccess { code -> postMessage("Ticket $code creado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al crear soporte.") }
    }

    override fun markNotificationRead(id: String) {
        viewModelScope.launch {
            commRepo.markNotificationRead(id)
        }
    }

    fun saveStoreConfig(config: StoreConfig) = launchMutation {
        if (uiState.value.effectiveRole != AppRole.ADMINISTRADOR) {
            postMessage("Solo ADMINISTRADOR puede editar la configuración de tienda.")
            return@launchMutation
        }
        commRepo.saveStoreConfig(config, userDisplayName)
            .onSuccess { postMessage("Configuración guardada.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al guardar configuración.") }
    }

    fun saveStaffUsers(users: List<StaffUserEntry>) = launchMutation {
        if (uiState.value.effectiveRole != AppRole.ADMINISTRADOR) {
            postMessage("Solo ADMINISTRADOR puede administrar usuarios y roles.")
            return@launchMutation
        }
        commRepo.saveStaffUsers(users, userDisplayName)
            .onSuccess { postMessage("Usuarios y roles actualizados.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al actualizar usuarios.") }
    }

    fun executeCatalogImport(
        fileName: String,
        source: String,
        newProds: List<Product>,
        updatedProds: List<Product>,
        errors: Int,
        overwritePrices: Boolean = false,
        overwriteStock: Boolean = true,
    ) = launchMutation {
        if (!requireWorkerCapability("importar productos desde Excel") { it.canCreateProducts }) return@launchMutation
        commRepo.executeCatalogImport(
            fileName = fileName,
            source = source,
            newProducts = newProds,
            updatedProducts = updatedProds,
            errorCount = errors,
            existingHistory = uiState.value.importHistory,
            actorName = userDisplayName,
            overwriteExistingPrices = overwritePrices,
            overwriteExistingStock = overwriteStock,
        )
            .onSuccess { postMessage(it) }
            .onFailure { postMessage(it.localizedMessage ?: "Error en importación.") }
    }

    fun executeSuppliersImport(
        fileName: String,
        source: String,
        newSuppliers: List<Supplier>,
        updatedSuppliers: List<Supplier>,
        errors: Int,
    ) = launchMutation {
        if (!requireWorkerCapability("importar proveedores desde Excel") { it.canManageSuppliers }) return@launchMutation
        commRepo.executeSuppliersImport(
            fileName = fileName,
            source = source,
            newSuppliers = newSuppliers,
            updatedSuppliers = updatedSuppliers,
            errorCount = errors,
            existingHistory = uiState.value.importHistory,
            actorName = userDisplayName,
        )
            .onSuccess { postMessage(it) }
            .onFailure { postMessage(it.localizedMessage ?: "Error al importar proveedores.") }
    }

    fun exportProductsExcel(context: Context) {
        if (!requireWorkerCapability("exportar productos") { it.canViewCatalogPricesStock || it.canCreateProducts }) return
        val st = uiState.value
        val dataset = FullExportDataSet(
            storeConfig = st.storeConfig,
            products = st.products,
            sales = st.sales,
            kardex = st.kardex,
            suppliers = st.suppliers,
            purchaseOrders = st.purchaseOrders,
            receipts = st.goodsReceipts,
            orders = st.orders,
            cashMovements = st.cashMovements,
            returns = st.returns,
            expenses = st.expenses,
            customers = st.customers,
            schoolLists = st.schoolLists,
        )
        ExportAndTicketUtils.shareSpreadsheetReport(context, OfficialReportType.REGISTRO_PRODUCTOS, dataset)
            .onSuccess { postMessage("Productos exportados a $it.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al exportar productos.") }
    }

    fun exportProductsTemplate(context: Context) {
        if (!requireWorkerCapability("descargar plantilla de productos") { it.canCreateProducts }) return
        ExportAndTicketUtils.shareCsvTemplate(
            context,
            "plantilla_productos_maria_jose.csv",
            ExportAndTicketUtils.buildProductsTemplateCsv(),
        )
            .onSuccess { postMessage("Plantilla $it lista para completar.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al generar plantilla.") }
    }

    fun exportSuppliersExcel(context: Context) {
        if (!requireWorkerCapability("exportar proveedores") { it.canManageSuppliers }) return
        val st = uiState.value
        ExportAndTicketUtils.shareSuppliersExcel(
            context = context,
            suppliers = st.suppliers,
            receipts = st.goodsReceipts,
            purchaseOrders = st.purchaseOrders,
        )
            .onSuccess { postMessage("Proveedores exportados a $it.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al exportar proveedores.") }
    }

    fun exportSuppliersTemplate(context: Context) {
        if (!requireWorkerCapability("descargar plantilla de proveedores") { it.canManageSuppliers }) return
        ExportAndTicketUtils.shareCsvTemplate(
            context,
            "plantilla_proveedores_maria_jose.csv",
            ExportAndTicketUtils.buildSuppliersTemplateCsv(),
        )
            .onSuccess { postMessage("Plantilla $it lista para completar.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al generar plantilla.") }
    }

    fun exportOfficialReport(context: Context, reportType: OfficialReportType) {
        if (!requireAdmin("exportar reportes financieros")) return
        val st = uiState.value
        val dataset = FullExportDataSet(
            storeConfig = st.storeConfig,
            products = st.products,
            sales = st.sales,
            kardex = st.kardex,
            suppliers = st.suppliers,
            purchaseOrders = st.purchaseOrders,
            receipts = st.goodsReceipts,
            orders = st.orders,
            cashMovements = st.cashMovements,
            returns = st.returns,
            expenses = st.expenses,
            customers = st.customers,
            schoolLists = st.schoolLists,
        )
        ExportAndTicketUtils.shareSpreadsheetReport(context, reportType, dataset)
            .onSuccess { postMessage("Reporte $it generado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al exportar reporte.") }
    }

    fun exportBackupJson(context: Context) = launchMutation {
        if (!requireAdmin("generar respaldos del sistema")) return@launchMutation
        val st = uiState.value
        val dataset = FullExportDataSet(
            storeConfig = st.storeConfig,
            products = st.products,
            sales = st.sales,
            kardex = st.kardex,
            suppliers = st.suppliers,
            purchaseOrders = st.purchaseOrders,
            receipts = st.goodsReceipts,
            orders = st.orders,
            cashMovements = st.cashMovements,
            returns = st.returns,
            expenses = st.expenses,
            customers = st.customers,
            schoolLists = st.schoolLists,
        )
        val (fileName, hash, sizeBytes) = ExportAndTicketUtils.generateBackupJsonWithSha256(context, dataset)
        val meta = BackupMetaEntry(
            nombreArchivo = fileName,
            fechaGeneracion = BusinessLogic.formatLimaDateTime(System.currentTimeMillis()),
            tamanoBytes = sizeBytes,
            hashSha256 = hash,
            estado = "Verificado SHA-256",
        )
        commRepo.recordBackupMetadata(meta, st.backupsHistory, userDisplayName)
            .onSuccess { postMessage("Backup $fileName (SHA-256) exportado.") }
            .onFailure { postMessage(it.localizedMessage ?: "Error al registrar backup.") }
    }

    class Factory(
        private val application: Application,
        private val userId: String,
        private val userDisplayName: String,
        private val userEmail: String,
        private val entryRole: AppRole = AppRole.CLIENTE,
        private val verifiedStaffGate: Boolean = false,
        private val staffUsername: String? = null,
        private val staffDisplayName: String? = null,
        private val workerPermissions: WorkerPermissions = WorkerPermissions.defaultWorker(),
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MariaJoseViewModel(
                application = application,
                userId = userId,
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                entryRole = entryRole,
                verifiedStaffGate = verifiedStaffGate,
                staffUsername = staffUsername,
                staffDisplayName = staffDisplayName,
                initialWorkerPermissions = workerPermissions,
                repo = BoutiqueRepository(application),
                commRepo = CommercialAndClientRepository(application),
            ) as T
        }
    }
}
