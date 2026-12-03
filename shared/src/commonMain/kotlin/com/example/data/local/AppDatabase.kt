package com.example.data.local

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import com.example.data.model.AuditLogEntity
import com.example.data.model.BusinessProfileEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.DueNotificationEntity
import com.example.data.model.ProductEntity
import com.example.data.model.SupplierEntity
import com.example.data.model.TransactionEntity

@Database(
    entities = [
        BusinessProfileEntity::class,
        TransactionEntity::class,
        ProductEntity::class,
        CustomerEntity::class,
        SupplierEntity::class,
        AuditLogEntity::class,
        DueNotificationEntity::class
    ],
    version = 2,
    exportSchema = false
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun businessProfileDao(): BusinessProfileDao
    abstract fun transactionDao(): TransactionDao
    abstract fun productDao(): ProductDao
    abstract fun customerDao(): CustomerDao
    abstract fun supplierDao(): SupplierDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun dueNotificationDao(): DueNotificationDao
}

/** The Room compiler generates the `actual` implementations. */
@Suppress("NO_ACTUAL_FOR_EXPECT", "KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** Runs [block] in one database transaction (Android: Room's withTransaction, unchanged). */
expect suspend fun <R> AppDatabase.inTransaction(block: suspend () -> R): R

/** Database file name — kept identical so existing Android data is reused. */
const val DATABASE_NAME = "hisabbondhu_database"
