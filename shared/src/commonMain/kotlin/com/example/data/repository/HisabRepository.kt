package com.example.data.repository

import com.example.data.local.AppDatabase
import com.example.platform.randomUuid
import com.example.data.model.AuditLogEntity
import com.example.data.model.BusinessProfileEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.DueNotificationEntity
import com.example.data.model.ProductEntity
import com.example.data.model.SupplierEntity
import com.example.data.model.TransactionEntity
import com.example.data.local.inTransaction
import kotlinx.coroutines.flow.Flow

class HisabRepository(private val db: AppDatabase) {

    val profile: Flow<BusinessProfileEntity?> = db.businessProfileDao().getProfile()
    val transactions: Flow<List<TransactionEntity>> = db.transactionDao().getAllTransactions()
    val products: Flow<List<ProductEntity>> = db.productDao().getAllProducts()
    val customers: Flow<List<CustomerEntity>> = db.customerDao().getAllCustomers()
    val suppliers: Flow<List<SupplierEntity>> = db.supplierDao().getAllSuppliers()
    val auditLogs: Flow<List<AuditLogEntity>> = db.auditLogDao().getAllLogs()
    val dueNotifications: Flow<List<DueNotificationEntity>> = db.dueNotificationDao().getAll()

    suspend fun getProfileSync(): BusinessProfileEntity? = db.businessProfileDao().getProfileSync()

    suspend fun saveProfile(profile: BusinessProfileEntity) {
        db.businessProfileDao().upsertProfile(profile)
    }

    /**
     * Inserts a transaction and applies its ledger effects (customer/supplier balances, stock)
     * atomically. Returns warnings the UI should show (empty = all good).
     */
    suspend fun addTransaction(tx: TransactionEntity): List<String> {
        val clean = tx.copy(
            customerOrSupplierName = tx.customerOrSupplierName.trim(),
            productName = tx.productName.trim()
        )
        val warnings = mutableListOf<String>()
        db.inTransaction {
            db.transactionDao().insertTransaction(clean)
            applyLedgerEffect(clean, reverse = false, warnings = warnings)
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    action = "CREATE",
                    entityType = "TRANSACTION",
                    entityId = clean.id,
                    summary = "যোগ করা হয়েছে: ${clean.type} ৳${clean.amount.toInt()} (${clean.description.ifEmpty { clean.category }})"
                )
            )
        }
        return warnings
    }

    /**
     * Deletes a transaction AND reverses everything it changed when it was added
     * (stock, customer/supplier totals and dues), in one database transaction.
     */
    suspend fun deleteTransaction(tx: TransactionEntity) {
        db.inTransaction {
            // Use the stored row (source of truth) if it still exists.
            val stored = db.transactionDao().getTransactionById(tx.id) ?: return@inTransaction
            applyLedgerEffect(stored, reverse = true, warnings = mutableListOf())
            db.transactionDao().deleteTransactionById(stored.id)
            db.auditLogDao().insertLog(
                AuditLogEntity(
                    action = "DELETE",
                    entityType = "TRANSACTION",
                    entityId = stored.id,
                    summary = "মুছে ফেলা হয়েছে (হিসাব ফেরত সমন্বয় করা হয়েছে): ${stored.type} ৳${stored.amount.toInt()} (${stored.description.ifEmpty { stored.category }})"
                )
            )
        }
    }

    /**
     * Applies (or, with [reverse] = true, undoes) the effect of a transaction on the
     * customer/supplier ledger and on product stock. Balances are always recomputed as
     * total − paid, so add followed by reverse returns every number to where it was.
     */
    private suspend fun applyLedgerEffect(tx: TransactionEntity, reverse: Boolean, warnings: MutableList<String>) {
        val sign = if (reverse) -1.0 else 1.0
        val name = tx.customerOrSupplierName
        when (tx.type) {
            "SALE" -> {
                if (name.isNotBlank()) {
                    val existing = findCustomer(name)
                    if (existing != null) {
                        val newSales = existing.totalSales + sign * tx.amount
                        val newPaid = existing.totalPaid + sign * tx.paidAmount
                        db.customerDao().updateCustomer(
                            existing.copy(
                                totalSales = newSales,
                                totalPaid = newPaid,
                                outstandingBalance = (newSales - newPaid).coerceAtLeast(0.0)
                            )
                        )
                    } else if (!reverse && tx.amount > tx.paidAmount) {
                        db.customerDao().insertCustomer(
                            CustomerEntity(
                                name = name,
                                totalSales = tx.amount,
                                totalPaid = tx.paidAmount,
                                outstandingBalance = tx.amount - tx.paidAmount
                            )
                        )
                    }
                }
                adjustStock(tx, delta = if (reverse) tx.quantity else -tx.quantity, warnings = warnings)
            }
            "PURCHASE" -> {
                if (name.isNotBlank()) {
                    val existing = findSupplier(name)
                    if (existing != null) {
                        val newPurchases = existing.totalPurchases + sign * tx.amount
                        val newPaid = existing.totalPaid + sign * tx.paidAmount
                        db.supplierDao().updateSupplier(
                            existing.copy(
                                totalPurchases = newPurchases,
                                totalPaid = newPaid,
                                outstandingPayable = (newPurchases - newPaid).coerceAtLeast(0.0)
                            )
                        )
                    } else if (!reverse && tx.amount > tx.paidAmount) {
                        db.supplierDao().insertSupplier(
                            SupplierEntity(
                                name = name,
                                totalPurchases = tx.amount,
                                totalPaid = tx.paidAmount,
                                outstandingPayable = tx.amount - tx.paidAmount
                            )
                        )
                    }
                }
                adjustStock(tx, delta = if (reverse) -tx.quantity else tx.quantity, warnings = warnings)
            }
            "CUSTOMER_PAYMENT" -> {
                if (name.isNotBlank()) {
                    val existing = findCustomer(name)
                    if (existing != null) {
                        val newPaid = existing.totalPaid + sign * tx.amount
                        db.customerDao().updateCustomer(
                            existing.copy(
                                totalPaid = newPaid,
                                outstandingBalance = (existing.totalSales - newPaid).coerceAtLeast(0.0)
                            )
                        )
                    } else if (!reverse) {
                        warnings += "'$name' নামে কোনো কাস্টমার খাতায় নেই — পেমেন্ট সংরক্ষিত হয়েছে, কিন্তু কারো বকেয়া কমানো হয়নি।"
                    }
                } else if (!reverse) {
                    warnings += "কাস্টমারের নাম দেওয়া হয়নি — কারো বকেয়া কমানো হয়নি।"
                }
            }
            "SUPPLIER_PAYMENT" -> {
                if (name.isNotBlank()) {
                    val existing = findSupplier(name)
                    if (existing != null) {
                        val newPaid = existing.totalPaid + sign * tx.amount
                        db.supplierDao().updateSupplier(
                            existing.copy(
                                totalPaid = newPaid,
                                outstandingPayable = (existing.totalPurchases - newPaid).coerceAtLeast(0.0)
                            )
                        )
                    } else if (!reverse) {
                        warnings += "'$name' নামে কোনো সাপ্লায়ার খাতায় নেই — পেমেন্ট সংরক্ষিত হয়েছে, কিন্তু কারো দেনা কমানো হয়নি।"
                    }
                }
            }
        }
    }

    private suspend fun adjustStock(tx: TransactionEntity, delta: Int, warnings: MutableList<String>) {
        if (tx.productName.isBlank() || tx.quantity <= 0) return
        val product = db.productDao().findProductByName(tx.productName) ?: return
        val raw = product.currentStock + delta
        if (raw < 0) {
            warnings += "সতর্কতা: '${product.name}' এর স্টক ছিল ${product.currentStock} পিস, বিক্রি হয়েছে ${-delta} পিস। স্টক ০ ধরা হয়েছে — পণ্য তালিকায় স্টক ঠিক করে নিন।"
        }
        db.productDao().updateStock(product.id, raw.coerceAtLeast(0))
    }

    /** Exact (case-insensitive) match first, then a match ignoring honorifics like "ভাই"/"সাহেব". */
    private suspend fun findCustomer(name: String): CustomerEntity? =
        db.customerDao().findCustomerByName(name.trim())
            ?: NameMatcher.normalize(name).takeIf { it.isNotEmpty() }?.let { key ->
                db.customerDao().getAllCustomersSync().firstOrNull { NameMatcher.normalize(it.name) == key }
            }

    private suspend fun findSupplier(name: String): SupplierEntity? =
        db.supplierDao().findSupplierByName(name.trim())
            ?: NameMatcher.normalize(name).takeIf { it.isNotEmpty() }?.let { key ->
                db.supplierDao().getAllSuppliersSync().firstOrNull { NameMatcher.normalize(it.name) == key }
            }

    suspend fun addProduct(product: ProductEntity) {
        db.productDao().insertProduct(product)
        db.auditLogDao().insertLog(
            AuditLogEntity(
                action = "CREATE",
                entityType = "PRODUCT",
                entityId = product.id,
                summary = "পণ্য যোগ: ${product.name} (স্টক: ${product.currentStock})"
            )
        )
    }

    suspend fun updateProduct(product: ProductEntity) {
        db.productDao().updateProduct(product)
        log("UPDATE", "PRODUCT", product.id, "পণ্য আপডেট: ${product.name} (স্টক: ${product.currentStock})")
    }

    suspend fun deleteProduct(id: String) {
        val name = db.productDao().getProductById(id)?.name ?: id
        db.productDao().deleteProductById(id)
        log("DELETE", "PRODUCT", id, "পণ্য মুছে ফেলা হয়েছে: $name")
    }

    suspend fun addCustomer(customer: CustomerEntity) {
        val clean = customer.copy(name = customer.name.trim())
        db.customerDao().insertCustomer(clean)
        log("CREATE", "CUSTOMER", clean.id, "কাস্টমার যোগ: ${clean.name} (বকেয়া ৳${clean.outstandingBalance.toInt()})")
    }

    suspend fun updateCustomer(customer: CustomerEntity) {
        db.customerDao().updateCustomer(customer.copy(name = customer.name.trim()))
        log("UPDATE", "CUSTOMER", customer.id, "কাস্টমার আপডেট: ${customer.name.trim()}")
    }

    suspend fun deleteCustomer(id: String) {
        db.customerDao().deleteCustomerById(id)
        log("DELETE", "CUSTOMER", id, "কাস্টমার মুছে ফেলা হয়েছে")
    }

    suspend fun addSupplier(supplier: SupplierEntity) {
        val clean = supplier.copy(name = supplier.name.trim())
        db.supplierDao().insertSupplier(clean)
        log("CREATE", "SUPPLIER", clean.id, "সাপ্লায়ার যোগ: ${clean.name} (দেনা ৳${clean.outstandingPayable.toInt()})")
    }

    suspend fun updateSupplier(supplier: SupplierEntity) {
        db.supplierDao().updateSupplier(supplier.copy(name = supplier.name.trim()))
        log("UPDATE", "SUPPLIER", supplier.id, "সাপ্লায়ার আপডেট: ${supplier.name.trim()}")
    }

    suspend fun deleteSupplier(id: String) {
        db.supplierDao().deleteSupplierById(id)
        log("DELETE", "SUPPLIER", id, "সাপ্লায়ার মুছে ফেলা হয়েছে")
    }

    private suspend fun log(action: String, type: String, id: String, summary: String) {
        db.auditLogDao().insertLog(AuditLogEntity(action = action, entityType = type, entityId = id, summary = summary))
    }

    suspend fun logDueNotification(notification: DueNotificationEntity): Long =
        db.dueNotificationDao().insert(notification)

    suspend fun updateDueNotificationStatus(id: Long, status: String, reason: String?) {
        db.dueNotificationDao().updateStatus(id, status, reason)
    }

    suspend fun seedDemoData() {
        // Clear old
        db.transactionDao().clearAll()
        db.productDao().clearAll()
        db.customerDao().clearAll()
        db.supplierDao().clearAll()
        db.auditLogDao().clearAll()
        db.dueNotificationDao().clearAll()

        // Insert new demo
        db.businessProfileDao().upsertProfile(SampleDataProvider.getSampleProfile())
        SampleDataProvider.getSampleProducts().forEach { db.productDao().insertProduct(it) }
        SampleDataProvider.getSampleCustomers().forEach { db.customerDao().insertCustomer(it) }
        SampleDataProvider.getSampleSuppliers().forEach { db.supplierDao().insertSupplier(it) }
        SampleDataProvider.getSampleTransactions().forEach { db.transactionDao().insertTransaction(it) }

        db.auditLogDao().insertLog(
            AuditLogEntity(
                action = "SEED",
                entityType = "SYSTEM",
                entityId = randomUuid(),
                summary = "ডেমো ডেটা সফলভাবে লোড করা হয়েছে।"
            )
        )
    }

    suspend fun clearAllData() = db.inTransaction {
        db.transactionDao().clearAll()
        db.productDao().clearAll()
        db.customerDao().clearAll()
        db.supplierDao().clearAll()
        db.auditLogDao().clearAll()
        db.dueNotificationDao().clearAll()
        db.businessProfileDao().upsertProfile(
            BusinessProfileEntity(
                isDemoDataEnabled = false,
                businessName = "আমার নতুন ব্যবসা"
            )
        )
    }
}
