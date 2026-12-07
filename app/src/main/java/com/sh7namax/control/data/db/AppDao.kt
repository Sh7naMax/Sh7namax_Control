package com.sh7namax.control.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DepositsDao {
    @Query("SELECT * FROM deposits WHERE status = 'pending' ORDER BY createdAt DESC")
    fun observePendingDeposits(): Flow<List<DepositsEntity>>

    @Query("SELECT * FROM deposits WHERE status != 'pending' ORDER BY decidedAt DESC, createdAt DESC")
    fun observeHistoryDeposits(): Flow<List<DepositsEntity>>

    @Query("SELECT * FROM deposits WHERE reqId = :reqId LIMIT 1")
    suspend fun getDepositById(reqId: String): DepositsEntity?

    @Query("SELECT * FROM deposits WHERE status = 'pending'")
    suspend fun getPendingDepositsOnce(): List<DepositsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeposits(deposits: List<DepositsEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeposit(deposit: DepositsEntity)

    @Query("UPDATE deposits SET status = :status, decidedBy = :decidedBy, decidedAt = :decidedAt WHERE reqId = :reqId")
    suspend fun updateDepositDecision(
        reqId: String,
        status: String,
        decidedBy: String,
        decidedAt: Long
    )

    @Query("DELETE FROM deposits WHERE status = 'pending' AND reqId NOT IN (:activeIds)")
    suspend fun deleteStalePending(activeIds: List<String>)

    @Query("DELETE FROM deposits WHERE status = 'pending'")
    suspend fun clearAllPending()

    @Query("SELECT COUNT(*) FROM deposits")
    suspend fun countAll(): Int
}

@Dao
interface IncomingMessagesDao {
    @Query("SELECT * FROM incoming_messages ORDER BY receivedAt DESC")
    fun observeMessages(): Flow<List<IncomingMessagesEntity>>

    @Query("SELECT * FROM incoming_messages WHERE messageFingerprint = :fingerprint LIMIT 1")
    suspend fun findByFingerprint(fingerprint: String): IncomingMessagesEntity?

    @Query("SELECT * FROM incoming_messages WHERE extractedReference = :ref AND matchStatus = 'MATCHED' LIMIT 1")
    suspend fun findMatchedByReference(ref: String): IncomingMessagesEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfNew(message: IncomingMessagesEntity): Long

    @Update
    suspend fun updateMessage(message: IncomingMessagesEntity)

    @Query("UPDATE incoming_messages SET matchStatus = :status, matchedReqId = :matchedReqId WHERE id = :id")
    suspend fun updateMatchStatus(id: Long, status: String, matchedReqId: String?)

    @Query("SELECT COUNT(*) FROM incoming_messages")
    suspend fun countAll(): Int
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeLogs(): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insertLog(log: AuditLogEntity)

    @Query("SELECT COUNT(*) FROM audit_logs")
    suspend fun countAll(): Int
}
