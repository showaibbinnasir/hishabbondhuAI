package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CustomerEntity
import com.example.ui.theme.BrandInk
import com.example.data.model.DueNotificationChannel
import com.example.data.model.DueNotificationEntity
import com.example.data.model.DueNotificationStatus
import com.example.data.model.SupplierEntity
import com.example.data.model.TransactionEntity
import com.example.data.repository.NameMatcher
import com.example.notification.DueMessageTemplateStore
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatTaka
import com.example.ui.components.parseAmountInput
import com.example.ui.theme.DueInk
import com.example.ui.theme.ExpenseInk
import com.example.ui.theme.IncomeInk
import com.example.viewmodel.HisabViewModel
import com.example.ui.components.t
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.OutlinedButton
import com.example.ui.components.AmountText
import com.example.ui.components.DashedRule
import com.example.ui.components.LedgerCard
import com.example.ui.components.LedgerTabs
import com.example.ui.components.MonoCaption
import com.example.ui.components.MonogramSeal
import com.example.ui.components.localDigits
import com.example.ui.theme.Khata
import com.example.notification.rememberDueMessenger
import com.example.notification.rememberSmsPermissionRequest
import com.example.platform.DateLocale
import com.example.platform.formatDate
import com.example.platform.rememberToaster

/** SMS পারমিশনের উত্তরের অপেক্ষায় থাকা অনুরোধ */
private data class PendingSmsRequest(val customer: CustomerEntity, val message: String)

@Composable
fun CustomerSupplierScreen(viewModel: HisabViewModel) {
    val messenger = rememberDueMessenger()
    val showToast = rememberToaster()
    val customers by viewModel.customers.collectAsState()
    val suppliers by viewModel.suppliers.collectAsState()
    val profile by viewModel.profile.collectAsState()
    val notificationHistory by viewModel.dueNotificationHistory.collectAsState()
    val transactions by viewModel.transactions.collectAsState()

    val templateStore = remember { DueMessageTemplateStore() }

    var selectedTabIndex by remember { mutableStateOf(0) } // 0: Customers (পাওনা), 1: Suppliers (দেনা), 2: Notification History
    var showAddPartyDialog by remember { mutableStateOf(false) }
    var payingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var paymentAmountInput by remember { mutableStateOf("") }
    var paymentMethodInput by remember { mutableStateOf("বিকাশ (bKash)") }
    var notifyingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var pendingSmsRequest by remember { mutableStateOf<PendingSmsRequest?>(null) }

    // এডিট ও ডিলিট
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var deletingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var editingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var deletingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }

    val shopName = profile?.businessName?.takeIf { it.isNotBlank() } ?: "আমাদের শপ"

    val totalCustomerDues = customers.sumOf { it.outstandingBalance }
    val totalSupplierPayables = suppliers.sumOf { it.outstandingPayable }

    // ---------------- Due Notification পাঠানোর লজিক ----------------

    fun toast(text: String) = showToast(text)

    /** প্রথমে হিস্টরিতে PENDING হিসেবে লগ হয়, তারপর আসল পাঠানো শুরু হয় */
    fun logAndRun(customer: CustomerEntity, message: String, channel: String, action: (Long) -> Unit) {
        viewModel.logDueNotification(
            DueNotificationEntity(
                customerId = customer.id,
                customerName = customer.name,
                customerPhone = customer.phone,
                dueAmount = customer.outstandingBalance,
                message = message,
                channel = channel,
                status = DueNotificationStatus.PENDING
            ),
            onLogged = action
        )
    }

    fun reportResult(id: Long, status: String, reason: String?) {
        viewModel.updateDueNotificationStatus(id, status, reason)
        when (status) {
            DueNotificationStatus.SENT -> toast(t("নোটিফিকেশন পাঠানো হয়েছে ✅", "Reminder sent ✅"))
            DueNotificationStatus.FAILED -> toast(t("পাঠানো যায়নি: ", "Failed to send: ") + (reason ?: t("অজানা সমস্যা", "unknown error")))
        }
    }

    /** অন্য অ্যাপে হ্যান্ড-অফ (WhatsApp/SMS অ্যাপ/Share) — অ্যাপ খুললেই হিস্টরিতে সরাসরি Sent */
    fun markHandedOff(id: Long, error: String?, note: String) {
        if (error != null) {
            reportResult(id, DueNotificationStatus.FAILED, error)
        } else {
            viewModel.updateDueNotificationStatus(id, DueNotificationStatus.SENT, note)
            toast(t("মেসেজ খোলা হয়েছে — সেখানে Send চাপুন", "Message opened — tap Send there"))
        }
    }

    fun sendSmsDirect(customer: CustomerEntity, message: String) {
        logAndRun(customer, message, DueNotificationChannel.SMS) { id ->
            messenger.sendSmsDirect(customer.phone, message) { status, reason ->
                reportResult(id, status, reason)
            }
        }
    }

    fun openSmsAppFallback(customer: CustomerEntity, message: String) {
        logAndRun(customer, message, DueNotificationChannel.SMS) { id ->
            val error = messenger.openSmsApp(customer.phone, message)
            markHandedOff(id, error, "SMS অ্যাপের মাধ্যমে")
        }
    }

    val requestSmsPermission = rememberSmsPermissionRequest { granted ->
        val request = pendingSmsRequest
        pendingSmsRequest = null
        if (request != null) {
            if (granted) sendSmsDirect(request.customer, request.message)
            else openSmsAppFallback(request.customer, request.message)
        }
    }

    fun dispatchDueNotification(customer: CustomerEntity, message: String, channel: String) {
        when (channel) {
            DueNotificationChannel.SMS -> {
                when {
                    !messenger.deviceCanSendSms() -> openSmsAppFallback(customer, message)
                    messenger.hasSmsPermission() -> sendSmsDirect(customer, message)
                    else -> {
                        pendingSmsRequest = PendingSmsRequest(customer, message)
                        requestSmsPermission()
                    }
                }
            }
            DueNotificationChannel.WHATSAPP -> logAndRun(customer, message, channel) { id ->
                val error = messenger.openWhatsApp(customer.phone, message)
                markHandedOff(id, error, "WhatsApp-এর মাধ্যমে")
            }
            DueNotificationChannel.SHARE -> logAndRun(customer, message, channel) { id ->
                val error = messenger.openShareSheet(message)
                markHandedOff(id, error, "Share অপশনের মাধ্যমে")
            }
        }
    }

    // ---------------- UI ----------------

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("customer_supplier_screen")
    ) {
        // Index tabs
        LedgerTabs(
            items = listOf(
                0 to t("পাওনা (${customers.count { it.outstandingBalance > 0 }})", "Receivable (${customers.count { it.outstandingBalance > 0 }})").let(::localDigits),
                1 to t("দেনা (${suppliers.count { it.outstandingPayable > 0 }})", "Payable (${suppliers.count { it.outstandingPayable > 0 }})").let(::localDigits),
                2 to t("তাগাদার খাতা", "Reminders")
            ),
            selected = selectedTabIndex,
            onSelect = { selectedTabIndex = it },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)
        )

        // Summary Header Card (কাস্টমার ও সাপ্লায়ার ট্যাবে)
        if (selectedTabIndex != 2) {
            val kc = Khata.colors
            val isCustomers = selectedTabIndex == 0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                    .background(kc.sheet)
                    .border(1.dp, kc.rule, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isCustomers) t("মোট পাওনা — আদায় বাকি", "Total receivable") else t("মোট দেনা — শোধ বাকি", "Total payable"),
                        style = MaterialTheme.typography.labelMedium,
                        color = kc.inkSoft
                    )
                    AmountText(
                        amount = if (isCustomers) totalCustomerDues else totalSupplierPayables,
                        color = if (isCustomers) kc.due else kc.info,
                        fontSize = 28.sp
                    )
                }
                OutlinedButton(
                    onClick = { showAddPartyDialog = true },
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.2.dp, kc.brand),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null, tint = kc.brand, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isCustomers) t("কাস্টমার", "Customer") else t("সাপ্লায়ার", "Supplier"), color = kc.brand)
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // List View
        when (selectedTabIndex) {
            0 -> {
                // Customer List
                if (customers.isEmpty()) {
                    EmptyStateView(
                        iconEmoji = "👥",
                        title = t("কোনো কাস্টমার যুক্ত নেই", "No customers yet"),
                        description = t("বাকিতে বা ক্যাশে পণ্য বিক্রির সময় কাস্টমার স্বয়ংক্রিয়ভাবে খাতাভুক্ত হয়।", "Customers are added automatically when you record a credit sale.")
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(customers, key = { it.id }) { customer ->
                            CustomerCard(
                                customer = customer,
                                onSendDueNotification = { notifyingCustomer = customer },
                                onEdit = { editingCustomer = customer },
                                onDelete = { deletingCustomer = customer }
                            )
                        }
                    }
                }
            }
            1 -> {
                // Supplier List
                if (suppliers.isEmpty()) {
                    EmptyStateView(
                        iconEmoji = "🏭",
                        title = t("কোনো সাপ্লায়ার নেই", "No suppliers yet"),
                        description = t("পাইকারি মাল ক্রয়ের সময় সাপ্লায়ারদের হিসাব এই খাতায় সংরক্ষিত হয়।", "Suppliers appear here when you record wholesale purchases.")
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(suppliers, key = { it.id }) { supplier ->
                            SupplierCard(
                                supplier = supplier,
                                onRecordPayment = { payingSupplier = supplier },
                                onEdit = { editingSupplier = supplier },
                                onDelete = { deletingSupplier = supplier }
                            )
                        }
                    }
                }
            }
            else -> {
                DueNotificationHistoryList(history = notificationHistory)
            }
        }
    }

    // Add Party Dialog
    if (showAddPartyDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var initialAmount by remember { mutableStateOf("") }

        val parsedInitial = parseAmountInput(initialAmount)
        val amountError = initialAmount.isNotBlank() && (parsedInitial == null || parsedInitial < 0)

        AlertDialog(
            onDismissRequest = { showAddPartyDialog = false },
            title = { Text(if (selectedTabIndex == 0) t("নতুন কাস্টমার যোগ করুন", "Add customer") else t("নতুন সাপ্লায়ার যোগ করুন", "Add supplier")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(t("নাম (Name)", "Name")) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(t("মোবাইল নম্বর (Phone)", "Phone")) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(t("ঠিকানা (Address)", "Address")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = initialAmount,
                        onValueChange = { initialAmount = it },
                        label = { Text(if (selectedTabIndex == 0) t("পূর্বের বাকি থাকলে (টাকা)", "Opening due, if any (৳)") else t("পূর্বের দেনা থাকলে (টাকা)", "Opening payable, if any (৳)")) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = amountError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        supportingText = {
                            when {
                                amountError -> Text(t("সঠিক টাকার পরিমাণ লিখুন", "Enter a valid amount"))
                                parsedInitial != null && parsedInitial > 0 -> Text(
                                    if (selectedTabIndex == 0) t("বাকি পাওনা হিসেবে দেখাবে: ${formatTaka(parsedInitial)}", "Will show as due: ${formatTaka(parsedInitial)}")
                                    else t("দেনা হিসেবে দেখাবে: ${formatTaka(parsedInitial)}", "Will show as payable: ${formatTaka(parsedInitial)}")
                                )
                            }
                        }
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() && !amountError,
                    onClick = {
                        // ইনপুট দেওয়া পূর্বের টাকাই বাকি পাওনা / দেনা হিসেবে সেভ হয়
                        val initDue = (parsedInitial ?: 0.0).coerceAtLeast(0.0)
                        if (name.isNotBlank()) {
                            if (selectedTabIndex == 0) {
                                viewModel.addCustomer(
                                    CustomerEntity(
                                        name = name.trim(),
                                        phone = phone.trim(),
                                        address = address.trim(),
                                        totalSales = initDue,
                                        totalPaid = 0.0,
                                        outstandingBalance = initDue
                                    )
                                )
                            } else {
                                viewModel.addSupplier(
                                    SupplierEntity(
                                        name = name.trim(),
                                        phone = phone.trim(),
                                        address = address.trim(),
                                        totalPurchases = initDue,
                                        totalPaid = 0.0,
                                        outstandingPayable = initDue
                                    )
                                )
                            }
                            showAddPartyDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandInk)
                ) {
                    Text(t("সংরক্ষণ করুন", "Save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPartyDialog = false }) {
                    Text(t("বাতিল", "Cancel"))
                }
            }
        )
    }

    // Supplier Payment Dialog (শুধু সাপ্লায়ারকে পরিশোধ — কাস্টমারের "জমা নিন" সরানো হয়েছে)
    payingSupplier?.let { selected ->
        val supplier = suppliers.firstOrNull { it.id == selected.id } ?: selected
        val currentDue = supplier.outstandingPayable

        AlertDialog(
            onDismissRequest = { payingSupplier = null },
            title = { Text(t("সাপ্লায়ারকে পরিশোধ", "Pay supplier")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = t("${supplier.name} (বর্তমান দেনা: ${formatTaka(currentDue)})", "${supplier.name} (current payable: ${formatTaka(currentDue)})"),
                        fontWeight = FontWeight.Medium
                    )

                    OutlinedTextField(
                        value = paymentAmountInput,
                        onValueChange = { paymentAmountInput = it },
                        label = { Text(t("পরিশোধকৃত টাকার পরিমাণ", "Amount paid")) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )

                    Text(t("পেমেন্ট মাধ্যম:", "Payment method:"), style = MaterialTheme.typography.labelSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("নগদ (Cash)", "বিকাশ (bKash)", "নগদ ওয়ালেট (Nagad)", "কার্ড (Card)", "রকেট (Rocket)", "ব্যাংক (Bank)").forEach { method ->
                            FilterChip(
                                selected = paymentMethodInput == method,
                                onClick = { paymentMethodInput = method },
                                label = { Text(method) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandInk,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = paymentMethodInput,
                        onValueChange = { paymentMethodInput = it },
                        label = { Text(t("পেমেন্ট মাধ্যম (নগদ/বিকাশ/নগদ ওয়ালেট/কার্ড)", "Payment method (Cash/bKash/Nagad/Card)")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = parseAmountInput(paymentAmountInput) ?: 0.0
                        if (amt > 0) {
                            val tx = TransactionEntity(
                                type = "SUPPLIER_PAYMENT",
                                amount = amt,
                                costOfGoodsSold = 0.0,
                                paidAmount = amt,
                                customerOrSupplierName = supplier.name,
                                paymentMethod = paymentMethodInput,
                                description = "${supplier.name} সাপ্লায়ারকে পরিশোধ",
                                category = "দেনা পরিশোধ"
                            )
                            viewModel.recordLedgerPayment(tx)
                            payingSupplier = null
                            paymentAmountInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandInk)
                ) {
                    Text(t("পরিশোধ নিশ্চিত করুন", "Confirm payment"))
                }
            },
            dismissButton = {
                TextButton(onClick = { payingSupplier = null }) {
                    Text(t("বাতিল", "Cancel"))
                }
            }
        )
    }

    // ---------------- Edit Dialogs ----------------
    editingCustomer?.let { selected ->
        val customer = customers.firstOrNull { it.id == selected.id } ?: selected
        EditPartyDialog(
            title = t("কাস্টমারের তথ্য আপডেট", "Edit customer"),
            initialName = customer.name,
            initialPhone = customer.phone,
            initialAddress = customer.address,
            openingLabel = t("পূর্বের বাকি (টাকা)", "Opening due (৳)"),
            initialOpening = openingAmount(customer.totalSales, customer.name, "SALE", transactions),
            onDismiss = { editingCustomer = null },
            onSave = { name, phone, address, openingChange ->
                // পূর্বের বাকি যতটুকু বদলায়, মোট বিক্রি ও বাকি পাওনা ঠিক ততটুকু বদলায়
                val newSales = (customer.totalSales + openingChange).coerceAtLeast(0.0)
                viewModel.updateCustomer(
                    customer.copy(
                        name = name, phone = phone, address = address,
                        totalSales = newSales,
                        outstandingBalance = (newSales - customer.totalPaid).coerceAtLeast(0.0)
                    )
                )
                editingCustomer = null
                toast(t("কাস্টমারের তথ্য আপডেট হয়েছে", "Customer updated"))
            }
        )
    }

    editingSupplier?.let { selected ->
        val supplier = suppliers.firstOrNull { it.id == selected.id } ?: selected
        EditPartyDialog(
            title = t("সাপ্লায়ারের তথ্য আপডেট", "Edit supplier"),
            initialName = supplier.name,
            initialPhone = supplier.phone,
            initialAddress = supplier.address,
            openingLabel = t("পূর্বের দেনা (টাকা)", "Opening payable (৳)"),
            initialOpening = openingAmount(supplier.totalPurchases, supplier.name, "PURCHASE", transactions),
            onDismiss = { editingSupplier = null },
            onSave = { name, phone, address, openingChange ->
                // পূর্বের দেনা যতটুকু বদলায়, মোট ক্রয় ও দেনা ঠিক ততটুকু বদলায়
                val newPurchases = (supplier.totalPurchases + openingChange).coerceAtLeast(0.0)
                viewModel.updateSupplier(
                    supplier.copy(
                        name = name, phone = phone, address = address,
                        totalPurchases = newPurchases,
                        outstandingPayable = (newPurchases - supplier.totalPaid).coerceAtLeast(0.0)
                    )
                )
                editingSupplier = null
                toast(t("সাপ্লায়ারের তথ্য আপডেট হয়েছে", "Supplier updated"))
            }
        )
    }

    // ---------------- Delete Confirm Dialogs ----------------
    deletingCustomer?.let { selected ->
        val customer = customers.firstOrNull { it.id == selected.id } ?: selected
        DeletePartyDialog(
            name = customer.name,
            warning = if (customer.outstandingBalance > 0)
                t("এই কাস্টমারের কাছে এখনো ${formatTaka(customer.outstandingBalance)} বাকি পাওনা আছে। মুছে ফেললে এই হিসাব আর দেখা যাবে না।", "This customer still owes ${formatTaka(customer.outstandingBalance)}. If you delete them, this record will no longer be shown.")
            else null,
            onDismiss = { deletingCustomer = null },
            onConfirm = {
                viewModel.deleteCustomer(customer)
                if (notifyingCustomer?.id == customer.id) notifyingCustomer = null
                deletingCustomer = null
                toast(t("কাস্টমার মুছে ফেলা হয়েছে", "Customer deleted"))
            }
        )
    }

    deletingSupplier?.let { selected ->
        val supplier = suppliers.firstOrNull { it.id == selected.id } ?: selected
        DeletePartyDialog(
            name = supplier.name,
            warning = if (supplier.outstandingPayable > 0)
                t("এই সাপ্লায়ারের কাছে এখনো ${formatTaka(supplier.outstandingPayable)} দেনা আছে। মুছে ফেললে এই হিসাব আর দেখা যাবে না।", "You still owe this supplier ${formatTaka(supplier.outstandingPayable)}. If you delete them, this record will no longer be shown.")
            else null,
            onDismiss = { deletingSupplier = null },
            onConfirm = {
                viewModel.deleteSupplier(supplier)
                if (payingSupplier?.id == supplier.id) payingSupplier = null
                deletingSupplier = null
                toast(t("সাপ্লায়ার মুছে ফেলা হয়েছে", "Supplier deleted"))
            }
        )
    }

    // Due Notification Dialog — সবসময় ডাটাবেসের লাইভ বকেয়া দেখায়
    notifyingCustomer?.let { selected ->
        val liveCustomer = customers.firstOrNull { it.id == selected.id } ?: selected
        DueNotificationDialog(
            customer = liveCustomer,
            businessName = shopName,
            templateStore = templateStore,
            onDismiss = { notifyingCustomer = null },
            onSend = { message, channel ->
                notifyingCustomer = null
                dispatchDueNotification(liveCustomer, message, channel)
            }
        )
    }
}

@Composable
fun CustomerCard(
    customer: CustomerEntity,
    onSendDueNotification: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val kc = Khata.colors
    val hasDue = customer.outstandingBalance > 0
    PartyCard(
        name = customer.name,
        phone = customer.phone,
        address = customer.address,
        sealColor = if (hasDue) kc.due else kc.income,
        amountLabel = if (hasDue) t("বাকি পাওনা", "Due") else t("হিসাব পরিষ্কার", "Settled"),
        amount = customer.outstandingBalance,
        amountColor = if (hasDue) kc.due else kc.income,
        onEdit = onEdit,
        onDelete = onDelete
    ) {
        Button(
            onClick = onSendDueNotification,
            enabled = hasDue, // বকেয়া শূন্য হলে Disable
            shape = RoundedCornerShape(6.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            colors = ButtonDefaults.buttonColors(containerColor = kc.due, contentColor = kc.sheet)
        ) {
            Icon(imageVector = Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(t("তাগাদা পাঠান", "Send reminder"), fontSize = 12.sp)
        }
    }
}

@Composable
fun SupplierCard(
    supplier: SupplierEntity,
    onRecordPayment: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val kc = Khata.colors
    val owes = supplier.outstandingPayable > 0
    PartyCard(
        name = supplier.name,
        phone = supplier.phone,
        address = supplier.address,
        sealColor = kc.info,
        amountLabel = if (owes) t("দেনা", "Payable") else t("হিসাব পরিষ্কার", "Settled"),
        amount = supplier.outstandingPayable,
        amountColor = if (owes) kc.expense else kc.income,
        onEdit = onEdit,
        onDelete = onDelete
    ) {
        Button(
            onClick = onRecordPayment,
            shape = RoundedCornerShape(6.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            colors = ButtonDefaults.buttonColors(containerColor = kc.brand)
        ) {
            Icon(imageVector = Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(t("পরিশোধ করুন", "Pay"), fontSize = 12.sp)
        }
    }
}

/** Shared index-card layout for customers and suppliers. */
@Composable
private fun PartyCard(
    name: String,
    phone: String,
    address: String,
    sealColor: Color,
    amountLabel: String,
    amount: Double,
    amountColor: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    action: @Composable () -> Unit
) {
    val kc = Khata.colors
    LedgerCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 6.dp, end = 14.dp, top = 14.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonogramSeal(name = name, color = sealColor)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = name, style = MaterialTheme.typography.titleMedium, color = kc.ink, maxLines = 1)
                if (phone.isNotBlank()) {
                    MonoCaption(localDigits(phone), color = kc.inkSoft, fontSize = 12.sp)
                }
                if (address.isNotBlank()) {
                    Text(text = address, style = MaterialTheme.typography.labelSmall, color = kc.inkFaint, maxLines = 1)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = amountLabel, style = MaterialTheme.typography.labelSmall, color = kc.inkFaint)
                AmountText(amount = amount, color = amountColor, fontSize = 19.sp)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        DashedRule()
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PartyEditDeleteActions(onEdit = onEdit, onDelete = onDelete)
            Spacer(modifier = Modifier.weight(1f))
            action()
        }
    }
}

// =====================================================================
// কাস্টমার / সাপ্লায়ার — Edit ও Delete
// =====================================================================

@Composable
private fun PartyEditDeleteActions(onEdit: () -> Unit, onDelete: () -> Unit) {
    val kc = Khata.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = t("এডিট", "Edit"),
                tint = kc.inkSoft,
                modifier = Modifier.size(19.dp)
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = t("ডিলিট", "Delete"),
                tint = kc.inkFaint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/**
 * পূর্বের (ওপেনিং) বাকি/দেনা = মোট বিক্রি/ক্রয় থেকে এই নামের লেনদেনগুলো বাদ দিলে যা থাকে।
 * কাস্টমার/সাপ্লায়ার যোগ করার সময় দেওয়া পূর্বের টাকা এই মোটের মধ্যেই রাখা হয়।
 */
private fun openingAmount(total: Double, name: String, type: String, transactions: List<TransactionEntity>): Double {
    // খাতার মতোই নাম মেলানো হয় ("করিম ভাই" = "করিম")
    val key = NameMatcher.normalize(name)
    val fromTransactions = transactions
        .filter { tx ->
            tx.type == type && (
                tx.customerOrSupplierName.trim() == name.trim() ||
                    (key.isNotEmpty() && NameMatcher.normalize(tx.customerOrSupplierName) == key)
                )
        }
        .sumOf { it.amount }
    return (total - fromTransactions).coerceAtLeast(0.0)
}

private fun amountInputText(amount: Double): String =
    if (amount <= 0.0) "" else if (amount % 1.0 == 0.0) amount.toLong().toString() else amount.toString()

/**
 * নাম, মোবাইল, ঠিকানা ও পূর্বের বাকি/দেনা আপডেট। লেনদেনের বাকি লেনদেন থেকেই হিসাব হয়;
 * এখানে শুধু পূর্বের টাকাটা বদলানো যায়, আর [onSave] পায় পূর্বের টাকার পরিবর্তন (নতুন − আগের)।
 */
@Composable
private fun EditPartyDialog(
    title: String,
    initialName: String,
    initialPhone: String,
    initialAddress: String,
    openingLabel: String,
    initialOpening: Double,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, address: String, openingChange: Double) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    var address by remember { mutableStateOf(initialAddress) }
    var opening by remember { mutableStateOf(amountInputText(initialOpening)) }

    val parsedOpening = parseAmountInput(opening)
    val openingError = opening.isNotBlank() && (parsedOpening == null || parsedOpening < 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(t("নাম (Name)", "Name")) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = name.isBlank(),
                    supportingText = { if (name.isBlank()) Text(t("নাম দিতে হবে", "Name is required")) }
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(t("মোবাইল নম্বর (Phone)", "Phone")) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(t("ঠিকানা (Address)", "Address")) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = opening,
                    onValueChange = { opening = it },
                    label = { Text(openingLabel) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = openingError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    supportingText = {
                        if (openingError) Text(t("সঠিক টাকার পরিমাণ লিখুন", "Enter a valid amount"))
                        else Text(t("আগে ছিল: ${formatTaka(initialOpening)}", "Was: ${formatTaka(initialOpening)}"))
                    }
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && !openingError,
                onClick = {
                    val newOpening = (parsedOpening ?: 0.0).coerceAtLeast(0.0)
                    onSave(name.trim(), phone.trim(), address.trim(), newOpening - initialOpening)
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandInk)
            ) {
                Text(t("আপডেট করুন", "Update"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t("বাতিল", "Cancel")) }
        }
    )
}

@Composable
private fun DeletePartyDialog(
    name: String,
    warning: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("মুছে ফেলবেন?", "Delete?")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(t("\"$name\" কার্ডটি স্থায়ীভাবে মুছে যাবে। এটি আর ফেরত আনা যাবে না।", "\"$name\" will be permanently deleted. This cannot be undone."))
                warning?.let {
                    Text(it, color = ExpenseInk, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = ExpenseInk)
            ) {
                Text(t("ডিলিট করুন", "Delete"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(t("বাতিল", "Cancel")) }
        }
    )
}

// =====================================================================
// Customer Due Notification — Dialog
// =====================================================================

@Composable
fun DueNotificationDialog(
    customer: CustomerEntity,
    businessName: String,
    templateStore: DueMessageTemplateStore,
    onDismiss: () -> Unit,
    onSend: (message: String, channel: String) -> Unit
) {
    val hasPhone = customer.phone.isNotBlank()
    val due = customer.outstandingBalance

    var template by remember { mutableStateOf(templateStore.get()) }
    var message by remember {
        mutableStateOf(DueMessageTemplateStore.fill(template, customer.name, businessName, due))
    }
    var messageEdited by remember { mutableStateOf(false) }
    var editingTemplate by remember { mutableStateOf(false) }
    var channel by remember {
        mutableStateOf(if (hasPhone) DueNotificationChannel.SMS else DueNotificationChannel.SHARE)
    }

    // বকেয়া বদলালে (পেমেন্ট হলে) মেসেজও স্বয়ংক্রিয়ভাবে আপডেট — যদি ইউজার নিজে এডিট না করে থাকেন
    LaunchedEffect(due, template) {
        if (!messageEdited) {
            message = DueMessageTemplateStore.fill(template, customer.name, businessName, due)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Send Due Notification") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column {
                    Text(customer.name, fontWeight = FontWeight.Bold)
                    Text(
                        text = t("বর্তমান বকেয়া: ${formatTaka(due)}", "Current due: ${formatTaka(due)}"),
                        color = DueInk,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (editingTemplate) {
                    Text(t("ডিফল্ট মেসেজ টেমপ্লেট", "Default message template"), style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = template,
                        onValueChange = { template = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp)
                    )
                    Text(
                        text = t("ব্যবহারযোগ্য ট্যাগ: [Customer Name], [Business Name], [Due Amount]", "Available tags: [Customer Name], [Business Name], [Due Amount]"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { template = DueMessageTemplateStore.DEFAULT_TEMPLATE }) {
                            Text(t("ডিফল্টে ফেরত", "Restore default"))
                        }
                        Button(
                            onClick = {
                                templateStore.save(template)
                                message = DueMessageTemplateStore.fill(template, customer.name, businessName, due)
                                messageEdited = false
                                editingTemplate = false
                            },
                            enabled = template.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandInk)
                        ) {
                            Text(t("টেমপ্লেট সংরক্ষণ", "Save template"))
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = message,
                        onValueChange = {
                            message = it
                            messageEdited = true
                        },
                        label = { Text(t("মেসেজ (পাঠানোর আগে এডিট করা যাবে)", "Message (you can edit before sending)")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp)
                    )
                    TextButton(onClick = { editingTemplate = true }) {
                        Text(t("✏️ ডিফল্ট টেমপ্লেট পরিবর্তন করুন", "✏️ Edit default template"))
                    }
                }

                Text(t("পাঠানোর মাধ্যম", "Send via"), style = MaterialTheme.typography.titleSmall)

                ChannelOption(
                    title = "SMS",
                    subtitle = if (hasPhone) t("${customer.phone} নম্বরে SMS", "SMS to ${customer.phone}") else t("মোবাইল নম্বর যুক্ত নেই", "No mobile number added"),
                    selected = channel == DueNotificationChannel.SMS,
                    enabled = hasPhone,
                    onSelect = { channel = DueNotificationChannel.SMS }
                )
                ChannelOption(
                    title = "WhatsApp",
                    subtitle = if (hasPhone) t("WhatsApp চ্যাট খুলবে, সেখানে Send চাপুন", "Opens WhatsApp — tap Send there") else t("মোবাইল নম্বর যুক্ত নেই", "No mobile number added"),
                    selected = channel == DueNotificationChannel.WHATSAPP,
                    enabled = hasPhone,
                    onSelect = { channel = DueNotificationChannel.WHATSAPP }
                )
                ChannelOption(
                    title = t("অন্যান্য অ্যাপ (Share)", "Other apps (Share)"),
                    subtitle = t("Messenger, Imo, Telegram ইত্যাদি", "Messenger, Imo, Telegram, etc."),
                    selected = channel == DueNotificationChannel.SHARE,
                    enabled = true,
                    onSelect = { channel = DueNotificationChannel.SHARE }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSend(message.trim(), channel) },
                enabled = !editingTemplate && message.isNotBlank() && due > 0,
                colors = ButtonDefaults.buttonColors(containerColor = BrandInk)
            ) {
                Text(t("পাঠান", "Send"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(t("বাতিল", "Cancel"))
            }
        }
    )
}

@Composable
private fun ChannelOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit
) {
    val contentAlpha = if (enabled) 1f else 0.45f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onSelect)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = if (enabled) onSelect else null,
            enabled = enabled
        )
        Column {
            Text(
                text = title,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
            )
        }
    }
}

// =====================================================================
// Customer Due Notification — History
// =====================================================================

@Composable
fun DueNotificationHistoryList(
    history: List<DueNotificationEntity>
) {
    if (history.isEmpty()) {
        EmptyStateView(
            iconEmoji = "🔔",
            title = t("কোনো নোটিফিকেশন পাঠানো হয়নি", "No reminders sent yet"),
            description = t("কাস্টমার তালিকা থেকে 'Send Due Notification' চাপলে এখানে হিস্টরি দেখা যাবে।", "Reminders you send from the customer list appear here.")
        )
        return
    }


    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(history, key = { it.id }) { item ->
            DueNotificationHistoryCard(
                item = item,
                formattedTime = formatDate(item.createdAt, "dd MMM yyyy, hh:mm a", DateLocale.DEVICE)
            )
        }
    }
}

@Composable
private fun DueNotificationHistoryCard(
    item: DueNotificationEntity,
    formattedTime: String
) {
    // ম্যানুয়াল নিশ্চিতকরণ নেই — ব্যর্থ না হলে সরাসরি "Sent"
    val (statusLabel, statusColor) = when (item.status) {
        DueNotificationStatus.FAILED -> "Failed" to ExpenseInk
        else -> "Sent" to IncomeInk
    }
    val channelLabel = when (item.channel) {
        DueNotificationChannel.SMS -> "SMS"
        DueNotificationChannel.WHATSAPP -> "WhatsApp"
        DueNotificationChannel.SHARE -> t("অন্যান্য অ্যাপ (Share)", "Other apps (Share)")
        else -> item.channel
    }

    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.customerName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(statusColor.copy(alpha = 0.15f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(statusLabel, color = statusColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = t("বকেয়া ছিল: ${formatTaka(item.dueAmount)}", "Due at the time: ${formatTaka(item.dueAmount)}"),
                style = MaterialTheme.typography.bodyMedium,
                color = DueInk
            )
            Text(
                text = t("মাধ্যম: $channelLabel", "Via: $channelLabel"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = t("সময়: $formattedTime", "Time: $formattedTime"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            item.failureReason?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.status == DueNotificationStatus.FAILED) ExpenseInk else MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}
