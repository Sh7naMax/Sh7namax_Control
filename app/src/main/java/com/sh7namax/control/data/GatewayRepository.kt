package com.sh7namax.control.data

import android.content.Context
import android.content.SharedPreferences
import com.sh7namax.control.data.db.AppDatabase
import com.sh7namax.control.data.db.AuditLogEntity
import com.sh7namax.control.data.db.DepositsEntity
import com.sh7namax.control.data.db.IncomingMessagesEntity
import com.sh7namax.control.data.network.AdjustBalanceRequest
import com.sh7namax.control.data.network.ClientOverviewDto
import com.sh7namax.control.data.network.DecideDepositRequest
import com.sh7namax.control.data.network.IncomingPaymentMatchRequest
import com.sh7namax.control.data.network.NetworkClient
import com.sh7namax.control.data.network.RefundOrderRequest
import com.sh7namax.control.data.network.UpdateWalletRequest
import com.sh7namax.control.data.network.WalletConfigDto
import com.sh7namax.control.data.network.WorkerConfig
import com.sh7namax.control.domain.MatchResult
import com.sh7namax.control.domain.PaymentMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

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

    private val _walletsMapState = MutableStateFlow(loadSavedWalletsMap())
    val walletsMapState = _walletsMapState.asStateFlow()

    private val _autoApproveEnabled = MutableStateFlow(prefs.getBoolean("auto_approve", true))
    val autoApproveEnabled: StateFlow<Boolean> = _autoApproveEnabled.asStateFlow()

    val pendingDeposits: Flow<List<DepositsEntity>> = depositsDao.observePendingDeposits()
    val historyDeposits: Flow<List<DepositsEntity>> = depositsDao.observeHistoryDeposits()
    val incomingMessages: Flow<List<IncomingMessagesEntity>> = messagesDao.observeMessages()
    val auditLogs: Flow<List<AuditLogEntity>> = auditDao.observeLogs()

    private fun defaultWalletsMap(): MutableMap<String, String> = mutableMapOf(
        "vodafone" to "01016594873",
        "instapay" to "01016951659",
        "orange" to "01016594873",
        "etisalat" to "01016594873",
        "we" to "01016594873"
    )

    private fun loadSavedWalletsMap(): Map<String, String> {
        val map = defaultWalletsMap()
        val jsonStr = prefs.getString("wallets_map_json", null)
        if (!jsonStr.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(jsonStr)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val valStr = obj.optString(key, "").trim()
                    if (valStr.isNotEmpty()) {
                        map[key] = valStr
                    }
                }
            }
        }
        return map
    }

    private fun persistWalletsMap(map: Map<String, String>) {
        val obj = JSONObject()
        for ((k, v) in map) {
            obj.put(k, v)
        }
        prefs.edit().putString("wallets_map_json", obj.toString()).apply()
        _walletsMapState.value = map.toMap()
    }

    private fun loadSavedWallet(): WalletConfigDto {
        val map = loadSavedWalletsMap()
        val prov = prefs.getString("wallet_provider", "vodafone") ?: "vodafone"
        val lbl = prefs.getString("wallet_label", "فودافون كاش") ?: "فودافون كاش"
        val num = prefs.getString("wallet_number", map[prov] ?: "01016594873") ?: "01016594873"
        val note = prefs.getString("wallet_note", "") ?: ""
        return WalletConfigDto(
            provider = prov,
            providerLabel = lbl,
            walletNumber = num,
            note = note,
            wallets = map
        )
    }

    private fun saveWalletLocal(wallet: WalletConfigDto, extraWallets: Map<String, String>? = null) {
        val map = loadSavedWalletsMap().toMutableMap()
        wallet.wallets?.forEach { (k, v) -> if (v.isNotBlank()) map[k] = v.trim() }
        extraWallets?.forEach { (k, v) -> if (v.isNotBlank()) map[k] = v.trim() }

        val prov = (wallet.provider ?: "vodafone").trim()
        val num = (wallet.walletNumber ?: map[prov] ?: "").trim()
        if (num.isNotBlank()) {
            map[prov] = num
        }
        val lbl = (wallet.providerLabel ?: "فودافون كاش").trim()
        val note = (wallet.note ?: "").trim()

        prefs.edit()
            .putString("wallet_provider", prov)
            .putString("wallet_label", lbl)
            .putString("wallet_number", num)
            .putString("wallet_note", note)
            .apply()

        persistWalletsMap(map)

        _walletState.value = WalletConfigDto(
            provider = prov,
            providerLabel = lbl,
            walletNumber = num,
            note = note,
            wallets = map,
            updatedAt = wallet.updatedAt
        )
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
                logAction("error", "فشل جلب المعلق: $errMsg")
                return@withContext Result.failure(Exception(errMsg))
            }

            response.wallet?.let { remoteWallet ->
                if (!remoteWallet.walletNumber.isNullOrBlank() ||
                    !remoteWallet.wallets.isNullOrEmpty() ||
                    !response.wallets.isNullOrEmpty()
                ) {
                    saveWalletLocal(remoteWallet, response.wallets)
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
                    netAmount = dto.resolvedNet(),
                    paidAmount = dto.resolvedPaid(),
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

    suspend fun fetchClientsOverview(): Result<List<ClientOverviewDto>> =
        withContext(Dispatchers.IO) {
            try {
                val res = api.getClientsOverview(
                    adminKey = WorkerConfig.ADMIN_KEY,
                    headerKey = WorkerConfig.ADMIN_KEY
                )
                if (res.ok != true) {
                    val msg = res.message ?: "تعذر جلب بيانات العملاء وأوردراتهم"
                    logAction("error", "فشل جلب العملاء: $msg")
                    return@withContext Result.failure(Exception(msg))
                }
                val list = res.clients.orEmpty().sortedBy { it.userId }
                Result.success(list)
            } catch (e: Exception) {
                logAction("error", "خطأ شبكة أثناء جلب العملاء: ${e.message ?: "غير معروف"}")
                Result.failure(e)
            }
        }

    suspend fun decideDeposit(
        reqId: String,
        approve: Boolean,
        reason: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val decision = if (approve) "approve" else "reject"
        val newStatus = if (approve) "confirmed" else "rejected"
        val now = System.currentTimeMillis()

        // تحديث محلي أولاً (offline-first)، ولو السيرفر رفض هيظهر الخطأ للمستخدم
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
                    decision = decision,
                    reason = reason
                ),
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok == true) {
                val actionName = if (approve) "manual_approve" else "manual_reject"
                val labelAr = if (approve) "تأكيد" else "رفض"
                val reasonSuffix = if (!reason.isNullOrBlank()) " • $reason" else ""
                logAction(actionName, "$labelAr الطلب $reqId$reasonSuffix")
                Result.success(
                    res.message ?: if (approve) "تم تأكيد الطلب $reqId" else "تم رفض الطلب $reqId"
                )
            } else {
                val msg = res.message ?: "تعذر تنفيذ القرار على الخادم"
                logAction("error", "فشل قرار الطلب $reqId: $msg")
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            logAction("error", "تعذر إرسال قرار الطلب $reqId: ${e.message}")
            Result.failure(Exception("تم الحفظ محلياً وتعذر الاتصال بالخادم: ${e.message}"))
        }
    }

    suspend fun updateReceivingWallet(
        provider: String,
        providerLabel: String,
        walletNumber: String,
        note: String,
        walletsOverride: Map<String, String>? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanPhone = PaymentMatcher.normalizeArabicDigits(walletNumber).trim()
        if (!isValidEgyptianWallet(cleanPhone)) {
            return@withContext Result.failure(
                Exception("يجب أن يكون رقم المحفظة 11 رقماً ويبدأ بـ 010 أو 011 أو 012 أو 015")
            )
        }

        val mergedMap = loadSavedWalletsMap().toMutableMap()
        walletsOverride?.forEach { (k, v) ->
            val cleanV = PaymentMatcher.normalizeArabicDigits(v).trim()
            if (isValidEgyptianWallet(cleanV)) {
                mergedMap[k] = cleanV
            }
        }
        mergedMap[provider.trim()] = cleanPhone

        val updatedWallet = WalletConfigDto(
            provider = provider.trim(),
            providerLabel = providerLabel.trim().ifEmpty { provider.trim() },
            walletNumber = cleanPhone,
            note = note.trim(),
            wallets = mergedMap
        )
        saveWalletLocal(updatedWallet, mergedMap)

        return@withContext try {
            val res = api.updateWalletConfig(
                body = UpdateWalletRequest(
                    action = "update_wallet_config",
                    adminKey = WorkerConfig.ADMIN_KEY,
                    provider = updatedWallet.provider ?: "vodafone",
                    providerLabel = updatedWallet.providerLabel ?: "فودافون كاش",
                    walletNumber = cleanPhone,
                    note = updatedWallet.note ?: "",
                    wallets = mergedMap
                ),
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok == true) {
                res.wallet?.let { saveWalletLocal(it, res.wallets) }
                logAction("wallet_updated", "تحديث محفظة ${updatedWallet.providerLabel} إلى $cleanPhone")
                Result.success(res.message ?: "تم حفظ إعدادات المحفظة بنجاح")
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

    suspend fun refundClientOrder(
        userId: String,
        orderReqId: String,
        amount: Double?,
        reason: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanReason = reason.trim().ifBlank { "استرداد قيمة الفاتورة وإضافتها للرصيد" }
        try {
            val res = api.refundClientOrder(
                body = RefundOrderRequest(
                    action = "admin_refund_order",
                    adminKey = WorkerConfig.ADMIN_KEY,
                    userId = userId.trim(),
                    orderReqId = orderReqId.trim(),
                    amount = amount,
                    reason = cleanReason
                ),
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok == true) {
                logAction("order_refunded", "استرداد فاتورة $orderReqId للعميل $userId • السبب: $cleanReason")
                Result.success(res.message ?: "تم استرداد الفاتورة وإضافة المبلغ للرصيد")
            } else {
                val msg = res.message ?: "فشل استرداد الفاتورة"
                logAction("error", "استرداد الفاتورة $orderReqId فشل: $msg")
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            logAction("error", "خطأ أثناء استرداد الفاتورة $orderReqId: ${e.message}")
            Result.failure(Exception("تعذر الاسترداد: ${e.message}"))
        }
    }

    suspend fun adjustClientBalance(
        userId: String,
        delta: Double,
        reason: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (delta == 0.0) {
            return@withContext Result.failure(Exception("قيمة التعديل يجب ألا تكون صفر"))
        }
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) {
            return@withContext Result.failure(Exception("يرجى كتابة سبب تعديل الرصيد"))
        }

        try {
            val res = api.adjustClientBalance(
                body = AdjustBalanceRequest(
                    action = "admin_adjust_balance",
                    adminKey = WorkerConfig.ADMIN_KEY,
                    userId = userId.trim(),
                    delta = delta,
                    reason = cleanReason
                ),
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok == true) {
                val signText = if (delta > 0) "+$delta" else "$delta"
                logAction("balance_adjusted", "تعديل رصيد $userId بقيمة $signText • السبب: $cleanReason")
                Result.success(res.message ?: "تم تعديل رصيد العميل وتسجيل السبب")
            } else {
                val msg = res.message ?: "فشل تعديل رصيد العميل"
                logAction("error", "تعديل رصيد $userId فشل: $msg")
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            logAction("error", "خطأ أثناء تعديل رصيد $userId: ${e.message}")
            Result.failure(Exception("تعذر تعديل الرصيد: ${e.message}"))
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

    suspend fun manualMatchAndApprove(
        message: IncomingMessagesEntity,
        deposit: DepositsEntity
    ): Result<String> = withContext(Dispatchers.IO) {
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
                logAction("error", "فشل التأكيد التلقائي: ${res.message ?: "غير معروف"}")
                null
            }
        } catch (e: Exception) {
            logAction("error", "خطأ أثناء التأكيد التلقائي: ${e.message}")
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

        logAction("db_sync_check", "فحص قاعدة البيانات والمزامنة: $summary")

        DbSyncReport(
            depositsCount = depCount,
            messagesCount = msgCount,
            logsCount = logCount,
            activePendingOnServer = serverCount,
            summaryMessage = summary
        )
    }
}
