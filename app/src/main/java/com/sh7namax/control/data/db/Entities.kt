package com.sh7namax.control.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "deposits")
data class DepositsEntity(
    @PrimaryKey
    val reqId: String,
    val userId: String = "",
    val username: String = "",
    val senderWallet: String = "",
    val receivingWallet: String = "",
    val method: String = "",
    val netAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val cashback: Double = 0.0,
    val status: String = "pending", // pending, confirmed, rejected, expired
    val decidedBy: String? = null, // manual_apk, ai_sms_auto, expired
    val decidedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "incoming_messages",
    indices = [
        Index(value = ["extractedReference"], unique = false),
        Index(value = ["rawText"], unique = false)
    ]
)
data class IncomingMessagesEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val messageFingerprint: String,
    val sourceType: String, // SMS or NOTIFICATION
    val senderOrPackage: String,
    val rawText: String,
    val extractedAmount: Double? = null,
    val extractedSenderPhone: String? = null,
    val extractedReference: String? = null,
    val matchStatus: String = "UNMATCHED", // UNMATCHED, MATCHED, IGNORED
    val matchedReqId: String? = null,
    val receivedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val action: String, // fetched_pending, manual_approve, manual_reject, ai_auto_approve, wallet_updated, error
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)
