package com.example.data.model

import androidx.room.Entity
import com.example.platform.currentTimeMillis
import androidx.room.PrimaryKey

/** কাস্টমারকে পাঠানো বকেয়া তাগাদার হিস্টরি */
@Entity(tableName = "due_notifications")
data class DueNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: String,
    val customerName: String,
    val customerPhone: String = "",
    val dueAmount: Double,
    val message: String,
    val channel: String,          // DueNotificationChannel
    val status: String,           // DueNotificationStatus
    val failureReason: String? = null,
    val createdAt: Long = currentTimeMillis()
)

/** পাঠানোর মাধ্যম */
object DueNotificationChannel {
    const val SMS = "SMS"
    const val WHATSAPP = "WHATSAPP"
    const val SHARE = "SHARE"
}

/** পাঠানোর অবস্থা */
object DueNotificationStatus {
    const val PENDING = "PENDING"
    const val SENT = "SENT"
    const val FAILED = "FAILED"
}
