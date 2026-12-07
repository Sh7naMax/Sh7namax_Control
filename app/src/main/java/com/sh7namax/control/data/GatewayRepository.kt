package com.sh7namax.control.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import com.sh7namax.control.data.db.AppDatabase
import com.sh7namax.control.data.db.AuditLogEntity
import com.sh7namax.control.data.db.DepositsEntity
import com.sh7namax.control.data.db.IncomingMessagesEntity
import com.sh7namax.control.data.network.DecideDepositRequest
import com.sh7namax.control.data.network.IncomingPaymentMatchRequest
import com.sh7namax.control.data.network.NetworkClient
import com.sh7namax.control.data.network.UpdateWalletRequest
import com.sh7namax.control.data.network.WalletConfigDto
import com.sh7namax.control.data.network.WorkerConfig
import com.sh7namax.control.domain.MatchResult
import com.sh7namax.control.domain.PaymentMatcher

data class DbSyncReport(
    val depositsCount: Int,
    val messagesCount: Int,
    val logsCount: Int,
    val activePendingOnServer: Int,
    val summaryMessage: String
)

class GatewayRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = AppDatabase.getInstance(appContext)
    private val depositsDao = db.depositsDao()
    private val messagesDao = db.incomingMessagesDao()
    private val auditDao = db.auditLogDao()
    private val api = NetworkClient.api

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("sh7namax_gateway_prefs", Context.MODE_PRIVATE)

    private val _walletState = MutableStateFlow(loadSavedWallet())
    val walletState: StateFlow<WalletConfigDto> = _walletState.asStateFlow()

    private val _autoApproveEnabled = MutableStateFlow(prefs.getBoolean("auto_approve", true))
    val autoApproveEnabled: StateFlow<Boolean> = _autoApproveEnabled.asStateFlow()

    val pendingDeposits: Flow<List<DepositsEntity>> = depositsDao.observePendingDeposits()
    val historyDeposits: Flow<List<DepositsEntity>> = depositsDao.observeHistoryDeposits()
    val incomingMessages: Flow<List<IncomingMessagesEntity>> = messagesDao.observeMessages()
    val auditLogs: Flow<List<AuditLogEntity>> = auditDao.observeLogs()

    private fun loadSavedWallet(): WalletConfigDto {
        return WalletConfigDto(
            provider = prefs.getString("wallet_provider", "vodafone") ?: "vodafone",
            providerLabel = prefs.getString("wallet_label", "فودافون كاش") ?: "فودافون كاش",
            walletNumber = prefs.getString("wallet_number", "01007885684") ?: "01007885684",
            note = prefs.getString("wallet_note", "") ?: ""
        )
    }

    private fun saveWalletLocal(wallet: WalletConfigDto) {
        prefs.edit()
            .putString("wallet_provider", wallet.provider ?: "vodafone")
            .putString("wallet_label", wallet.providerLabel ?: "فودافون كاش")
            .putString("wallet_number", wallet.walletNumber ?: "")
            .putString("wallet_note", wallet.note ?: "")
            .apply()
        _walletState.value = wallet
    }

    fun setAutoApprove(enabled: Boolean) {
        prefs.edit().putBoolean("auto_approve", enabled).apply()
        _autoApproveEnabled.value = enabled
    }

    fun isValidEgyptianWallet(phone: String): Boolean {
        val clean = PaymentMatcher.normalizeArabicDigits(phone).trim()
        return clean.matches(Regex("""^01[0125]\d{8}$"""))
    }

    suspend fun logAction(action: String, details: String) = withContext(Dispatchers.IO) {
        auditDao.insertLog(
            AuditLogEntity(
                action = action,
                details = details,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun refreshPendingAndWallet(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val response = api.getPendingDeposits(
                adminKey = WorkerConfig.ADMIN_KEY,
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (response.ok != true) {
                val errMsg = response.message ?: "فشل جلب البيانات من الخادم"
                logAction("error", "جلب المعلق فشل: $errMsg")
                return@withContext Result.failure(Exception(errMsg))
            }

            response.wallet?.let { remoteWallet ->
                if (!remoteWallet.walletNumber.isNullOrBlank()) {
                    saveWalletLocal(remoteWallet)
                }
            }

            val list = response.deposits.orEmpty()
            val entities = list.map { dto ->
                DepositsEntity(
                    reqId = dto.reqId,
                    userId = dto.userId.orEmpty(),
                    username = dto.username.orEmpty(),
                    senderWallet = dto.senderWallet.orEmpty(),
                    receivingWallet = dto.receivingWallet.orEmpty(),
                    method = dto.method.orEmpty(),
                    netAmount = dto.netAmount ?: 0.0,
                    paidAmount = dto.paidAmount ?: 0.0,
                    cashback = dto.cashback ?: 0.0,
                    status = dto.status ?: "pending",
                    createdAt = dto.createdAt ?: System.currentTimeMillis()
                )
            }

            if (entities.isEmpty()) {
                depositsDao.clearAllPending()
            } else {
                depositsDao.upsertDeposits(entities)
                depositsDao.deleteStalePending(entities.map { it.reqId })
            }

            logAction("fetched_pending", "تم تحديث ${entities.size} طلب إيداع معلق")
            Result.success(entities.size)
        } catch (e: Exception) {
            logAction("error", "خطأ شبكة أثناء التحديث: ${e.message ?: "غير معروف"}")
            Result.failure(e)
        }
    }

    suspend fun decideDeposit(reqId: String, approve: Boolean): Result<String> = withContext(Dispatchers.IO) {
        val decision = if (approve) "approve" else "reject"
        val newStatus = if (approve) "confirmed" else "rejected"
        val now = System.currentTimeMillis()

        // Update local DB immediately so UI responds cleanly
        depositsDao.updateDepositDecision(
            reqId = reqId,
            status = newStatus,
            decidedBy = "manual_apk",
            decidedAt = now
        )

        return@withContext try {
            val res = api.decideDeposit(
                body = DecideDepositRequest(
                    action = "admin_decide_deposit",
                    adminKey = WorkerConfig.ADMIN_KEY,
                    reqId = reqId,
                    decision = decision
                ),
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok == true) {
                val actionName = if (approve) "manual_approve" else "manual_reject"
                val labelAr = if (approve) "تأكيد" else "رفض"
                logAction(actionName, "$labelAr الطلب $reqId")
                Result.success(if (approve) "تم تأكيد الطلب $reqId" else "تم رفض الطلب $reqId")
            } else {
                val msg = res.message ?: "تعذر تنفيذ القرار على الخادم"
                logAction("error", "قرار الطلب $reqId فشل: $msg")
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            logAction("error", "تعذر إرسال قرار $reqId (سيتم المزامنة لاحقاً): ${e.message}")
            Result.failure(Exception("تم الحفظ محلياً وتعذر الاتصال بالخادم: ${e.message}"))
        }
    }

    suspend fun updateReceivingWallet(
        provider: String,
        providerLabel: String,
        walletNumber: String,
        note: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanPhone = PaymentMatcher.normalizeArabicDigits(walletNumber).trim()
        if (!isValidEgyptianWallet(cleanPhone)) {
            return@withContext Result.failure(Exception("رقم المحفظة يجب أن يكون 11 رقماً ويبدأ بـ 010 أو 011 أو 012 أو 015"))
        }

        val updatedWallet = WalletConfigDto(
            provider = provider.trim(),
            providerLabel = providerLabel.trim().ifEmpty { provider.trim() },
            walletNumber = cleanPhone,
            note = note.trim()
        )
        saveWalletLocal(updatedWallet)

        return@withContext try {
            val res = api.updateWalletConfig(
                body = UpdateWalletRequest(
                    action = "update_wallet_config",
                    adminKey = WorkerConfig.ADMIN_KEY,
                    provider = updatedWallet.provider ?: "vodafone",
                    providerLabel = updatedWallet.providerLabel ?: "فودافون كاش",
                    walletNumber = cleanPhone,
                    note = updatedWallet.note ?: ""
                ),
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok == true) {
                logAction("wallet_updated", "تحديث محفظة الاستقبال إلى $cleanPhone (${updatedWallet.providerLabel})")
                Result.success("تم حفظ إعدادات المحفظة بنجاح")
            } else {
                val msg = res.message ?: "فشل تحديث المحفظة على الخادم"
                logAction("error", "تحديث المحفظة فشل: $msg")
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            logAction("error", "تعذر إرسال إعدادات المحفظة: ${e.message}")
            Result.failure(Exception("تم الحفظ محلياً وتعذر الاتصال بالخادم: ${e.message}"))
        }
    }

    suspend fun captureIncomingPayment(
        sourceType: String,
        senderOrPackage: String,
        rawText: String,
        timestamp: Long = System.currentTimeMillis()
    ): String? = withContext(Dispatchers.IO) {
        if (!PaymentMatcher.isFinancialAlert(senderOrPackage, rawText)) {
            return@withContext null
        }

        val fp = PaymentMatcher.fingerprint(sourceType, senderOrPackage, rawText, timestamp)
        if (messagesDao.findByFingerprint(fp) != null) {
            return@withContext null
        }

        val parsed = PaymentMatcher.extractInfo(rawText)

        // Duplicate reference protection
        if (!parsed.referenceCode.isNullOrBlank()) {
            val existingMatched = messagesDao.findMatchedByReference(parsed.referenceCode)
            if (existingMatched != null) {
                messagesDao.insertIfNew(
                    IncomingMessagesEntity(
                        messageFingerprint = fp,
                        sourceType = sourceType,
                        senderOrPackage = senderOrPackage,
                        rawText = rawText,
                        extractedAmount = parsed.amount,
                        extractedSenderPhone = parsed.senderPhone,
                        extractedReference = parsed.referenceCode,
                        matchStatus = "IGNORED",
                        matchedReqId = existingMatched.matchedReqId,
                        receivedAt = timestamp
                    )
                )
                return@withContext "تم تجاهل رسالة مكررة بنفس رقم المرجع (${parsed.referenceCode})"
            }
        }

        val insertedId = messagesDao.insertIfNew(
            IncomingMessagesEntity(
                messageFingerprint = fp,
                sourceType = sourceType,
                senderOrPackage = senderOrPackage,
                rawText = rawText,
                extractedAmount = parsed.amount,
                extractedSenderPhone = parsed.senderPhone,
                extractedReference = parsed.referenceCode,
                matchStatus = "UNMATCHED",
                receivedAt = timestamp
            )
        )
        if (insertedId <= 0L) return@withContext null

        val savedMsg = messagesDao.findByFingerprint(fp) ?: return@withContext null
        val pendingList = depositsDao.getPendingDepositsOnce()
        val match = PaymentMatcher.findBestMatch(parsed, pendingList)

        if (match != null && _autoApproveEnabled.value && parsed.amount != null) {
            return@withContext executeAutoMatch(savedMsg, match)
        }

        return@withContext null
    }

    suspend fun manualMatchAndApprove(message: IncomingMessagesEntity, deposit: DepositsEntity): Result<String> =
        withContext(Dispatchers.IO) {
            val amount = message.extractedAmount ?: deposit.paidAmount
            return@withContext try {
                val res = api.sendIncomingPaymentMatch(
                    body = IncomingPaymentMatchRequest(
                        action = "ai_incoming_payment",
                        adminKey = WorkerConfig.ADMIN_KEY,
                        amount = amount,
                        sender = message.extractedSenderPhone ?: deposit.senderWallet,
                        reference = message.extractedReference,
                        rawText = message.rawText
                    ),
                    headerKey = WorkerConfig.ADMIN_KEY
                )
                if (res.ok == true) {
                    val matchedId = res.matchedReqId ?: deposit.reqId
                    val now = System.currentTimeMillis()
                    messagesDao.updateMatchStatus(message.id, "MATCHED", matchedId)
                    depositsDao.updateDepositDecision(matchedId, "confirmed", "manual_apk", now)
                    logAction("manual_approve", "مطابقة وتأكيد يدوي للرسالة #${message.id} مع الطلب $matchedId")
                    Result.success("تمت المطابقة وتأكيد الطلب $matchedId")
                } else {
                    Result.failure(Exception(res.message ?: "فشل تأكيد المطابقة"))
                }
            } catch (e: Exception) {
                Result.failure(Exception("خطأ أثناء المطابقة: ${e.message}"))
            }
        }

    private suspend fun executeAutoMatch(message: IncomingMessagesEntity, match: MatchResult): String? {
        val amount = message.extractedAmount ?: return null
        return try {
            val res = api.sendIncomingPaymentMatch(
                body = IncomingPaymentMatchRequest(
                    action = "ai_incoming_payment",
                    adminKey = WorkerConfig.ADMIN_KEY,
                    amount = amount,
                    sender = message.extractedSenderPhone ?: match.deposit.senderWallet,
                    reference = message.extractedReference,
                    rawText = message.rawText
                ),
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok == true) {
                val matchedId = res.matchedReqId ?: match.deposit.reqId
                val now = System.currentTimeMillis()
                messagesDao.updateMatchStatus(message.id, "MATCHED", matchedId)
                depositsDao.updateDepositDecision(matchedId, "confirmed", "ai_sms_auto", now)
                logAction("ai_auto_approve", "تأكيد تلقائي للطلب $matchedId (${match.reason})")
                "تأكيد تلقائي للطلب $matchedId"
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun runDbAndSyncCheck(): DbSyncReport = withContext(Dispatchers.IO) {
        val syncRes = refreshPendingAndWallet()
        val serverCount = syncRes.getOrElse { -1 }
        val depCount = depositsDao.countAll()
        val msgCount = messagesDao.countAll()
        val logCount = auditDao.countAll()

        val summary = if (serverCount >= 0) {
            "متصل ومزامن • الطلبات المعلقة بالخادم: $serverCount • السجلات المحلية: $depCount إيداع / $msgCount رسالة"
        } else {
            "تعذر الاتصال بالخادم حالياً • السجلات المحلية: $depCount إيداع / $msgCount رسالة / $logCount سجل"
        }
        logAction("fetched_pending", "فحص قاعدة البيانات والمزامنة: $summary")

        DbSyncReport(
            depositsCount = depCount,
            messagesCount = msgCount,
            logsCount = logCount,
            activePendingOnServer = serverCount,
            summaryMessage = summary
        )
    }
}
