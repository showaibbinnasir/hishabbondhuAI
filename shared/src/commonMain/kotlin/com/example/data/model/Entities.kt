package com.example.data.model

import androidx.room.Entity
import com.example.platform.currentTimeMillis
import com.example.platform.randomUuid
import androidx.room.PrimaryKey

enum class TransactionType(val bnLabel: String, val enLabel: String) {
    SALE("বিক্রি", "Sale"),
    PURCHASE("ক্রয়/মাল কেনা", "Purchase"),
    EXPENSE("খরচ", "Expense"),
    CUSTOMER_PAYMENT("কাস্টমার জমা", "Customer Payment"),
    SUPPLIER_PAYMENT("সাপ্লায়ার পরিশোধ", "Supplier Payment"),
    REFUND("টাকা ফেরত", "Refund"),
    SALES_RETURN("পণ্য ফেরত", "Sales Return")
}

enum class PaymentMethod(val label: String, val icon: String) {
    CASH("নগদ (Cash)", "💵"),
    BKASH("বিকাশ (bKash)", "📱"),
    NAGAD("নগদ ওয়ালেট (Nagad)", "📲"),
    ROCKET("রকেট (Rocket)", "🚀"),
    CARD("কার্ড (Card)", "💳"),
    BANK_TRANSFER("ব্যাংক (Bank)", "🏦"),
    DUE("বাকি (Credit/Due)", "📝")
}

@Entity(tableName = "business_profile")
data class BusinessProfileEntity(
    @PrimaryKey val id: String = "default_business",
    val businessName: String = "আমার ব্যবসা",
    val businessType: String = "",
    val ownerName: String = "",
    val phone: String = "",
    val currencySymbol: String = "৳/$",
    val language: String = "BN", // BN or EN
    val monthlyBudget: Double = 0000.0,
    val isDemoDataEnabled: Boolean = false,
    val createdAt: Long = currentTimeMillis()
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String = randomUuid(),
    val type: String, // SALE, PURCHASE, EXPENSE, etc.
    val amount: Double,
    val costOfGoodsSold: Double = 0.0,
    val paidAmount: Double = amount, // If less than amount, difference is credit/due
    val customerOrSupplierName: String = "",
    val productName: String = "",
    val quantity: Int = 1,
    val category: String = "সাধারণ",
    val paymentMethod: String = "নগদ (Cash)",
    val description: String = "",
    val notes: String = "",
    val timestamp: Long = currentTimeMillis(),
    val syncStatus: String = "SYNCED" // SYNCED, PENDING
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String = randomUuid(),
    val name: String,
    val sku: String = "",
    val category: String = "পোশাক",
    val purchaseCost: Double,
    val sellingPrice: Double,
    val currentStock: Int,
    val lowStockThreshold: Int = 5,
    val unit: String = "পিস",
    val isActive: Boolean = true
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val id: String = randomUuid(),
    val name: String,
    val phone: String = "",
    val address: String = "",
    val totalSales: Double = 0.0,
    val totalPaid: Double = 0.0,
    val outstandingBalance: Double = 0.0, // Dues owed by customer
    val notes: String = ""
)

@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey val id: String = randomUuid(),
    val name: String,
    val phone: String = "",
    val address: String = "",
    val totalPurchases: Double = 0.0,
    val totalPaid: Double = 0.0,
    val outstandingPayable: Double = 0.0, // Payables owed to supplier
    val notes: String = ""
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String = randomUuid(),
    val action: String, // CREATE, UPDATE, DELETE
    val entityType: String,
    val entityId: String,
    val summary: String,
    val timestamp: Long = currentTimeMillis()
)
