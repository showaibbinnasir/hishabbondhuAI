package com.example.viewmodel

import com.example.platform.currentTimeMillis
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.BanglaVoiceParser
import com.example.ai.ExtractedTransactionDraft
import com.example.data.local.AppDatabase
import com.example.data.model.AuditLogEntity
import com.example.data.model.BusinessProfileEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.DueNotificationEntity
import com.example.data.model.ProductEntity
import com.example.data.model.SupplierEntity
import com.example.data.model.TransactionEntity
import com.example.data.repository.HisabRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.platform.startOfDay
import com.example.platform.startOfMonth

enum class TimePeriod(val bnLabel: String, val enLabel: String) {
    TODAY("আজ", "Today"),
    YESTERDAY("গতকাল", "Yesterday"),
    LAST_7_DAYS("গত ৭ দিন", "Last 7 Days"),
    THIS_MONTH("চলতি মাস", "This Month"),
    ALL("সব সময়", "All Time");

    val label: String
        get() = if (com.example.ui.components.AppLanguage.isBangla) bnLabel else enLabel
}

data class FinancialSummary(
    val salesRevenue: Double = 0.0,
    val costOfGoodsSold: Double = 0.0,
    val grossProfit: Double = 0.0,
    val operatingExpenses: Double = 0.0,
    val netProfit: Double = 0.0,
    val cashInflow: Double = 0.0,
    val cashOutflow: Double = 0.0,
    val netCashBalance: Double = 0.0,
    val totalCustomerDues: Double = 0.0,
    val totalSupplierPayables: Double = 0.0,
    val orderCount: Int = 0
)

/**
 * App state and actions, shared by Android and iOS.
 * The platform passes in its database (Android: same Room file as before) and PIN storage.
 */
class HisabViewModel(
    db: AppDatabase,
    val pinSecurityManager: com.example.security.PinSecurityManager = com.example.security.PinSecurityManager()
) : ViewModel() {

    val repository = HisabRepository(db)

    val profile: StateFlow<BusinessProfileEntity?> = repository.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val transactions: StateFlow<List<TransactionEntity>> = repository.transactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val products: StateFlow<List<ProductEntity>> = repository.products
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = repository.customers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val suppliers: StateFlow<List<SupplierEntity>> = repository.suppliers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dueNotificationHistory: StateFlow<List<DueNotificationEntity>> = repository.dueNotifications
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _selectedPeriod = MutableStateFlow(TimePeriod.TODAY)
    val selectedPeriod: StateFlow<TimePeriod> = _selectedPeriod.asStateFlow()

    // Modals visibility
    private val _showVoiceDialog = MutableStateFlow(false)
    val showVoiceDialog = _showVoiceDialog.asStateFlow()

    private val _showManualDialog = MutableStateFlow(false)
    val showManualDialog = _showManualDialog.asStateFlow()

    private val _showProductDialog = MutableStateFlow(false)
    val showProductDialog = _showProductDialog.asStateFlow()

    private val _showSettingsDialog = MutableStateFlow(false)
    val showSettingsDialog = _showSettingsDialog.asStateFlow()

    // Voice & Text Draft
    private val _currentDraft = MutableStateFlow<ExtractedTransactionDraft?>(null)
    val currentDraft: StateFlow<ExtractedTransactionDraft?> = _currentDraft.asStateFlow()

    // App Lock State (Security Manager comes from the constructor)

    private val _isLocked = MutableStateFlow(pinSecurityManager.isAppLockEnabled && pinSecurityManager.hasPin())
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    val isAppLockEnabled = MutableStateFlow(pinSecurityManager.isAppLockEnabled)
    val autoLockTimeout = MutableStateFlow(pinSecurityManager.autoLockTimeout)

    fun setAppLockEnabled(enabled: Boolean) {
        pinSecurityManager.isAppLockEnabled = enabled
        isAppLockEnabled.value = enabled
        if (!enabled) {
            _isLocked.value = false
        }
    }

    fun setAutoLockTimeout(timeout: String) {
        pinSecurityManager.autoLockTimeout = timeout
        autoLockTimeout.value = timeout
    }

    fun savePin(pin: String): Boolean {
        if (!com.example.security.PinSecurityManager.isValidPin(pin)) return false
        val success = pinSecurityManager.setPin(pin)
        if (success) {
            pinSecurityManager.isAppLockEnabled = true
            isAppLockEnabled.value = true
        }
        return success
    }

    /** Length of the saved PIN (0 = unknown, PIN from an older version). */
    val savedPinLength: Int get() = pinSecurityManager.pinLength

    /**
     * PBKDF2 is deliberately slow, so the check runs off the main thread.
     * [onResult] is called on the main thread.
     */
    fun verifyPin(enteredPin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = withContext(Dispatchers.Default) { pinSecurityManager.verifyPin(enteredPin) }
            if (success) {
                pinSecurityManager.markForegrounded()
                _isLocked.value = false
            }
            onResult(success)
        }
    }

    fun unlockApp() {
        pinSecurityManager.markForegrounded()
        _isLocked.value = false
    }

    fun lockApp() {
        if (pinSecurityManager.isAppLockEnabled && pinSecurityManager.hasPin()) {
            _isLocked.value = true
        }
    }

    /** Called from MainActivity.onStop – remembers when the app left the screen. */
    fun onAppBackgrounded() {
        if (pinSecurityManager.isAppLockEnabled && pinSecurityManager.hasPin() && !_isLocked.value) {
            pinSecurityManager.markBackgrounded()
        }
    }

    /** Called from MainActivity.onStart – locks if the auto-lock timeout has passed. */
    fun onAppForegrounded() {
        if (pinSecurityManager.shouldLockAfterBackground()) {
            lockApp()
        }
        if (!_isLocked.value) pinSecurityManager.markForegrounded()
    }

    /**
     * "Forgot PIN" recovery. The PIN cannot be recovered, so – as the dialog tells the user –
     * ALL business data is erased before the lock is removed. Without this, anyone holding
     * the phone could bypass the lock by "resetting" it.
     */
    fun resetSecurityAndWipeData(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.clearAllData()
            pinSecurityManager.resetSecurity()
            isAppLockEnabled.value = false
            autoLockTimeout.value = pinSecurityManager.autoLockTimeout
            onDone()
        }
    }

    fun isLockedOut(): Boolean = pinSecurityManager.isLockedOut()
    fun getRemainingLockoutSeconds(): Int = pinSecurityManager.getRemainingLockoutSeconds()

    init {
        // Keep the UI language (used by t()) in step with the saved profile.
        viewModelScope.launch {
            repository.profile.collect { p ->
                com.example.ui.components.AppLanguage.isBangla = p?.language != "EN"
            }
        }
        // Initialize default business profile if not present
        viewModelScope.launch {
            val existing = repository.getProfileSync()
            if (existing == null) {
                repository.saveProfile(BusinessProfileEntity())
            }
        }
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
    }

    fun setPeriod(period: TimePeriod) {
        _selectedPeriod.value = period
    }

    fun openVoiceDialog() {
        _showVoiceDialog.value = true
    }

    fun closeVoiceDialog() {
        _showVoiceDialog.value = false
        _currentDraft.value = null
    }

    fun openManualDialog() {
        _showManualDialog.value = true
    }

    fun closeManualDialog() {
        _showManualDialog.value = false
    }

    fun openProductDialog() {
        _showProductDialog.value = true
    }

    fun closeProductDialog() {
        _showProductDialog.value = false
    }

    fun openSettingsDialog() {
        _showSettingsDialog.value = true
    }

    fun closeSettingsDialog() {
        _showSettingsDialog.value = false
    }

    fun parseVoiceOrTextInput(input: String) {
        val draft = BanglaVoiceParser.parseSpokenText(
            rawInput = input,
            knownProducts = products.value.map { it.name },
            knownParties = customers.value.map { it.name } + suppliers.value.map { it.name }
        )
        _currentDraft.value = draft
    }

    fun updateDraft(draft: ExtractedTransactionDraft) {
        _currentDraft.value = draft
    }

    // One-shot messages (warnings) for the UI – shown as a Toast by HisabBondhuApp.
    private val _userMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val userMessages: SharedFlow<String> = _userMessages.asSharedFlow()

    /** True while a transaction is being written – the Save buttons are disabled meanwhile. */
    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private fun saveTransaction(tx: TransactionEntity, onSaved: () -> Unit) {
        if (_isSaving.value) return // ignore double taps
        _isSaving.value = true
        viewModelScope.launch {
            try {
                val warnings = repository.addTransaction(tx)
                warnings.forEach { _userMessages.tryEmit(it) }
                onSaved()
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun saveDraft(draft: ExtractedTransactionDraft) {
        if (draft.amount <= 0.0) {
            _userMessages.tryEmit("টাকার পরিমাণ ০ এর বেশি হতে হবে।")
            return
        }
        val tx = TransactionEntity(
            type = draft.type.name,
            amount = draft.amount,
            costOfGoodsSold = draft.costOfGoodsSold,
            paidAmount = draft.paidAmount.coerceIn(0.0, draft.amount),
            customerOrSupplierName = draft.customerOrSupplierName,
            productName = draft.productName,
            quantity = draft.quantity,
            category = draft.category,
            paymentMethod = draft.paymentMethod,
            description = draft.description,
            notes = draft.notes
        )
        saveTransaction(tx) { closeVoiceDialog() }
    }

    fun addManualTransaction(tx: TransactionEntity) {
        saveTransaction(tx) { closeManualDialog() }
    }

    /** Records a payment from the ledger screen (does not close any dialog). */
    fun recordLedgerPayment(tx: TransactionEntity) {
        saveTransaction(tx) { }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
        }
    }

    fun addProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.addProduct(product)
        }
    }

    fun updateProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.updateProduct(product)
        }
    }

    fun deleteProduct(id: String) {
        viewModelScope.launch {
            repository.deleteProduct(id)
        }
    }

    fun addCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.addCustomer(customer)
        }
    }

    fun addSupplier(supplier: SupplierEntity) {
        viewModelScope.launch {
            repository.addSupplier(supplier)
        }
    }

    fun updateCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.updateCustomer(customer)
        }
    }

    fun deleteCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.deleteCustomer(customer.id)
        }
    }

    fun updateSupplier(supplier: SupplierEntity) {
        viewModelScope.launch {
            repository.updateSupplier(supplier)
        }
    }

    fun deleteSupplier(supplier: SupplierEntity) {
        viewModelScope.launch {
            repository.deleteSupplier(supplier.id)
        }
    }

    /** হিস্টরিতে লগ করে নতুন id মেইন থ্রেডে onLogged-এ ফেরত দেয় */
    fun logDueNotification(notification: DueNotificationEntity, onLogged: (Long) -> Unit) {
        viewModelScope.launch {
            val id = repository.logDueNotification(notification)
            onLogged(id)
        }
    }

    fun updateDueNotificationStatus(id: Long, status: String, reason: String?) {
        viewModelScope.launch {
            repository.updateDueNotificationStatus(id, status, reason)
        }
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val current = profile.value ?: return@launch
            val nextLang = if (current.language == "BN") "EN" else "BN"
            repository.saveProfile(current.copy(language = nextLang))
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.clearAllData()
        }
    }

    fun updateBusinessProfile(name: String, type: String, phone: String, budget: Double) {
        viewModelScope.launch {
            val current = profile.value ?: BusinessProfileEntity()
            repository.saveProfile(
                current.copy(
                    businessName = name,
                    businessType = type,
                    phone = phone,
                    monthlyBudget = budget
                )
            )
            closeSettingsDialog()
        }
    }

    fun getFilteredSummary(period: TimePeriod, allTransactions: List<TransactionEntity>): FinancialSummary {
        val now = currentTimeMillis()

        val filtered = when (period) {
            TimePeriod.TODAY -> {
                val start = startOfDay(now)
                allTransactions.filter { it.timestamp >= start }
            }
            TimePeriod.YESTERDAY -> {
                val startOfToday = startOfDay(now)
                val startOfYesterday = startOfToday - (24 * 60 * 60 * 1000L)
                allTransactions.filter { it.timestamp in startOfYesterday until startOfToday }
            }
            TimePeriod.LAST_7_DAYS -> {
                val sevenDaysAgo = now - (7 * 24 * 60 * 60 * 1000L)
                allTransactions.filter { it.timestamp >= sevenDaysAgo }
            }
            TimePeriod.THIS_MONTH -> {
                val start = startOfMonth(now)
                allTransactions.filter { it.timestamp >= start }
            }
            TimePeriod.ALL -> allTransactions
        }

        val sales = filtered.filter { it.type == "SALE" }
        val revenue = sales.sumOf { it.amount }
        val cogs = sales.sumOf { it.costOfGoodsSold }
        val grossProfit = revenue - cogs
        val expenses = filtered.filter { it.type == "EXPENSE" }.sumOf { it.amount }
        val netProfit = grossProfit - expenses

        // Cash flow calculations (Strict accounting separation)
        // Inflows: Cash/MFS collected from sales + Customer payments collected
        val salesCashIn = sales.sumOf { it.paidAmount }
        val customerPaymentsIn = filtered.filter { it.type == "CUSTOMER_PAYMENT" }.sumOf { it.amount }
        val totalCashIn = salesCashIn + customerPaymentsIn

        // Outflows: Purchases paid + Operating Expenses + Supplier payments
        val purchasesCashOut = filtered.filter { it.type == "PURCHASE" }.sumOf { it.paidAmount }
        val supplierPaymentsOut = filtered.filter { it.type == "SUPPLIER_PAYMENT" }.sumOf { it.amount }
        val totalCashOut = purchasesCashOut + expenses + supplierPaymentsOut

        val dues = customers.value.sumOf { it.outstandingBalance }
        val payables = suppliers.value.sumOf { it.outstandingPayable }

        return FinancialSummary(
            salesRevenue = revenue,
            costOfGoodsSold = cogs,
            grossProfit = grossProfit,
            operatingExpenses = expenses,
            netProfit = netProfit,
            cashInflow = totalCashIn,
            cashOutflow = totalCashOut,
            netCashBalance = totalCashIn - totalCashOut,
            totalCustomerDues = dues,
            totalSupplierPayables = payables,
            orderCount = sales.size
        )
    }
}
