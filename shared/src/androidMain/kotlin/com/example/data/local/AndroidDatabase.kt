package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase

/** v1 → v2: বকেয়া নোটিফিকেশন হিস্টরি টেবিল যোগ (পুরনো ডাটা অক্ষত থাকে) */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `due_notifications` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`customerId` TEXT NOT NULL, " +
                "`customerName` TEXT NOT NULL, " +
                "`customerPhone` TEXT NOT NULL, " +
                "`dueAmount` REAL NOT NULL, " +
                "`message` TEXT NOT NULL, " +
                "`channel` TEXT NOT NULL, " +
                "`status` TEXT NOT NULL, " +
                "`failureReason` TEXT, " +
                "`createdAt` INTEGER NOT NULL)"
        )
    }
}

@Volatile
private var INSTANCE: AppDatabase? = null

private val lock = Any()

/**
 * Same database as before the multiplatform move: same file, same migration, no SQLite driver set
 * (Room's Android "compatibility mode"), so existing shops keep their ledger.
 */
fun getDatabase(context: Context): AppDatabase {
    return INSTANCE ?: synchronized(lock) {
        val instance = INSTANCE ?: Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            DATABASE_NAME
        )
            // No fallbackToDestructiveMigration(): a missing migration must fail loudly in
            // testing instead of silently erasing a shop's ledger on users' phones.
            // When you change an entity: bump `version` and add a Migration here.
            .addMigrations(MIGRATION_1_2)
            .build()
        INSTANCE = instance
        instance
    }
}

actual suspend fun <R> AppDatabase.inTransaction(block: suspend () -> R): R = withTransaction { block() }
