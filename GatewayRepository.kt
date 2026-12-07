<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>أداة تحميل ونسخ كود GatewayRepository</title>
  <style>
    :root {
      --bg: #0f1115;
      --card: #171a21;
      --border: #2a2f3a;
      --text: #f1f5f9;
      --muted: #94a3b8;
      --accent: #d4af37;
      --accent-hover: #e5c158;
      --ok: #22c55e;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      padding: 16px;
      background: var(--bg);
      color: var(--text);
      font-family: system-ui, -apple-system, "Segoe UI", Tahoma, sans-serif;
      line-height: 1.5;
    }
    .container {
      max-width: 920px;
      margin: 0 auto;
      background: var(--card);
      border: 1px solid var(--border);
      border-radius: 14px;
      padding: 18px;
    }
    h1 {
      margin: 0 0 8px 0;
      font-size: 1.25rem;
      color: var(--accent);
    }
    p.hint {
      margin: 0 0 14px 0;
      color: var(--muted);
      font-size: 0.92rem;
    }
    .controls {
      display: grid;
      grid-template-columns: 1fr;
      gap: 10px;
      margin-bottom: 14px;
    }
    @media (min-width: 640px) {
      .controls {
        grid-template-columns: 2fr 1fr;
      }
    }
    label {
      display: block;
      font-size: 0.85rem;
      color: var(--muted);
      margin-bottom: 4px;
    }
    input[type="text"] {
      width: 100%;
      padding: 10px 12px;
      border-radius: 8px;
      border: 1px solid var(--border);
      background: #0f1115;
      color: var(--text);
      font-family: monospace;
      font-size: 0.9rem;
      direction: ltr;
      text-align: left;
    }
    .btns {
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      margin-bottom: 14px;
    }
    button {
      cursor: pointer;
      border: none;
      border-radius: 9px;
      padding: 10px 16px;
      font-weight: 700;
      font-size: 0.92rem;
      transition: 0.15s ease;
    }
    .btn-primary {
      background: var(--accent);
      color: #0f1115;
    }
    .btn-primary:hover {
      background: var(--accent-hover);
    }
    .btn-secondary {
      background: #232834;
      color: var(--text);
      border: 1px solid var(--border);
    }
    textarea {
      width: 100%;
      min-height: 420px;
      padding: 14px;
      border-radius: 10px;
      border: 1px solid var(--border);
      background: #0b0d11;
      color: #e2e8f0;
      font-family: "JetBrains Mono", Consolas, monospace;
      font-size: 0.85rem;
      line-height: 1.45;
      direction: ltr;
      text-align: left;
      resize: vertical;
    }
    .status {
      margin-top: 10px;
      font-size: 0.88rem;
      color: var(--ok);
      min-height: 20px;
    }
  </style>
</head>
<body>
  <div class="container">
    <h1>أداة تحميل ونسخ كود GatewayRepository</h1>
    <p class="hint">عدّل المسار أو اسم الملف لأي صيغة تريدها (مثل .kt أو .java أو .txt)، ثم انسخ الكود أو حمّل الملف مباشرة.</p>

    <div class="controls">
      <div>
        <label for="targetPath">مسار الهدف في المستودع (قابل للتعديل)</label>
        <input type="text" id="targetPath" value="app/src/main/java/com/sh7namax/control/data/GatewayRepository.kt" />
      </div>
      <div>
        <label for="fileName">اسم الملف عند التحميل (مثلاً GatewayRepository.kt أو GatewayRepository.java)</label>
        <input type="text" id="fileName" value="GatewayRepository.kt" />
      </div>
    </div>

    <div class="btns">
      <button type="button" class="btn-primary" id="copyBtn">نسخ الكود بالكامل</button>
      <button type="button" class="btn-secondary" id="downloadBtn">تحميل الملف بالاسم المحدد</button>
    </div>

    <textarea id="codeArea" spellcheck="false">package com.sh7namax.control.data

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
        appContext.getSharedPreferences(&quot;sh7namax_gateway_prefs&quot;, Context.MODE_PRIVATE)

    private val _walletState = MutableStateFlow(loadSavedWallet())
    val walletState: StateFlow&lt;WalletConfigDto&gt; = _walletState.asStateFlow()

    private val _walletsMapState = MutableStateFlow(loadSavedWalletsMap())
    val walletsMapState: StateFlow&lt;Map&lt;String, String&gt;&gt; = _walletsMapState.asStateFlow()

    private val _autoApproveEnabled = MutableStateFlow(prefs.getBoolean(&quot;auto_approve&quot;, true))
    val autoApproveEnabled: StateFlow&lt;Boolean&gt; = _autoApproveEnabled.asStateFlow()

    val pendingDeposits: Flow&lt;List&lt;DepositsEntity&gt;&gt; = depositsDao.observePendingDeposits()
    val historyDeposits: Flow&lt;List&lt;DepositsEntity&gt;&gt; = depositsDao.observeHistoryDeposits()
    val incomingMessages: Flow&lt;List&lt;IncomingMessagesEntity&gt;&gt; = messagesDao.observeMessages()
    val auditLogs: Flow&lt;List&lt;AuditLogEntity&gt;&gt; = auditDao.observeLogs()

    private fun defaultWalletsMap(): MutableMap&lt;String, String&gt; = mutableMapOf(
        &quot;vodafone&quot; to &quot;01016594873&quot;,
        &quot;instapay&quot; to &quot;01016951659&quot;,
        &quot;orange&quot; to &quot;01016594873&quot;,
        &quot;etisalat&quot; to &quot;01016594873&quot;,
        &quot;we&quot; to &quot;01016594873&quot;
    )

    private fun loadSavedWalletsMap(): Map&lt;String, String&gt; {
        val map = defaultWalletsMap()
        val jsonStr = prefs.getString(&quot;wallets_map_json&quot;, null)
        if (!jsonStr.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(jsonStr)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val valStr = obj.optString(key, &quot;&quot;).trim()
                    if (valStr.isNotEmpty()) {
                        map[key] = valStr
                    }
                }
            }
        }
        return map
    }

    private fun persistWalletsMap(map: Map&lt;String, String&gt;) {
        val obj = JSONObject()
        for ((k, v) in map) {
            obj.put(k, v)
        }
        prefs.edit().putString(&quot;wallets_map_json&quot;, obj.toString()).apply()
        _walletsMapState.value = map.toMap()
    }

    private fun loadSavedWallet(): WalletConfigDto {
        val map = loadSavedWalletsMap()
        val prov = prefs.getString(&quot;wallet_provider&quot;, &quot;vodafone&quot;) ?: &quot;vodafone&quot;
        val lbl = prefs.getString(&quot;wallet_label&quot;, &quot;فودافون كاش&quot;) ?: &quot;فودافون كاش&quot;
        val num = prefs.getString(&quot;wallet_number&quot;, map[prov] ?: &quot;01016594873&quot;) ?: &quot;01016594873&quot;
        val note = prefs.getString(&quot;wallet_note&quot;, &quot;&quot;) ?: &quot;&quot;
        return WalletConfigDto(
            provider = prov,
            providerLabel = lbl,
            walletNumber = num,
            note = note,
            wallets = map
        )
    }

    private fun saveWalletLocal(wallet: WalletConfigDto, extraWallets: Map&lt;String, String&gt;? = null) {
        val map = loadSavedWalletsMap().toMutableMap()
        wallet.wallets?.forEach { (k, v) -&gt; if (v.isNotBlank()) map[k] = v.trim() }
        extraWallets?.forEach { (k, v) -&gt; if (v.isNotBlank()) map[k] = v.trim() }

        val prov = (wallet.provider ?: &quot;vodafone&quot;).trim()
        val num = (wallet.walletNumber ?: map[prov] ?: &quot;&quot;).trim()
        if (num.isNotBlank()) {
            map[prov] = num
        }

        val lbl = (wallet.providerLabel ?: &quot;فودافون كاش&quot;).trim()
        val note = (wallet.note ?: &quot;&quot;).trim()

        prefs.edit()
            .putString(&quot;wallet_provider&quot;, prov)
            .putString(&quot;wallet_label&quot;, lbl)
            .putString(&quot;wallet_number&quot;, num)
            .putString(&quot;wallet_note&quot;, note)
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
        prefs.edit().putBoolean(&quot;auto_approve&quot;, enabled).apply()
        _autoApproveEnabled.value = enabled
    }

    fun isValidEgyptianWallet(phone: String): Boolean {
        val clean = PaymentMatcher.normalizeArabicDigits(phone).trim()
        return clean.matches(Regex(&quot;&quot;&quot;^01[0125]\d{8}$&quot;&quot;&quot;))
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

    suspend fun refreshPendingAndWallet(): Result&lt;Int&gt; = withContext(Dispatchers.IO) {
        try {
            val response = api.getPendingDeposits(
                adminKey = WorkerConfig.ADMIN_KEY,
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (response.ok != true) {
                val errMsg = response.message ?: &quot;فشل جلب البيانات من الخادم&quot;
                logAction(&quot;error&quot;, &quot;جلب المعلق فشل: $errMsg&quot;)
                return@withContext Result.failure(Exception(errMsg))
            }

            response.wallet?.let { remoteWallet -&gt;
                if (!remoteWallet.walletNumber.isNullOrBlank() || !remoteWallet.wallets.isNullOrEmpty() || !response.wallets.isNullOrEmpty()) {
                    saveWalletLocal(remoteWallet, response.wallets)
                }
            }

            val list = response.deposits.orEmpty()
            val entities = list.map { dto -&gt;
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
                    status = dto.status ?: &quot;pending&quot;,
                    createdAt = dto.createdAt ?: System.currentTimeMillis()
                )
            }

            if (entities.isEmpty()) {
                depositsDao.clearAllPending()
            } else {
                depositsDao.upsertDeposits(entities)
                depositsDao.deleteStalePending(entities.map { it.reqId })
            }

            logAction(&quot;fetched_pending&quot;, &quot;تم تحديث ${entities.size} طلب إيداع معلق&quot;)
            Result.success(entities.size)
        } catch (e: Exception) {
            logAction(&quot;error&quot;, &quot;خطأ شبكة أثناء التحديث: ${e.message ?: &quot;غير معروف&quot;}&quot;)
            Result.failure(e)
        }
    }

    suspend fun fetchClientsOverview(): Result&lt;List&lt;ClientOverviewDto&gt;&gt; = withContext(Dispatchers.IO) {
        try {
            val res = api.getClientsOverview(
                adminKey = WorkerConfig.ADMIN_KEY,
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok != true) {
                val msg = res.message ?: &quot;تعذر جلب بيانات العملاء وأوردراتهم&quot;
                logAction(&quot;error&quot;, &quot;جلب العملاء فشل: $msg&quot;)
                return@withContext Result.failure(Exception(msg))
            }
            val list = res.clients.orEmpty().sortedBy { it.userId }
            Result.success(list)
        } catch (e: Exception) {
            logAction(&quot;error&quot;, &quot;خطأ شبكة أثناء جلب العملاء: ${e.message ?: &quot;غير معروف&quot;}&quot;)
            Result.failure(e)
        }
    }

    suspend fun decideDeposit(
        reqId: String,
        approve: Boolean,
        reason: String? = null
    ): Result&lt;String&gt; = withContext(Dispatchers.IO) {
        val decision = if (approve) &quot;approve&quot; else &quot;reject&quot;
        val newStatus = if (approve) &quot;confirmed&quot; else &quot;rejected&quot;
        val now = System.currentTimeMillis()

        depositsDao.updateDepositDecision(
            reqId = reqId,
            status = newStatus,
            decidedBy = &quot;manual_apk&quot;,
            decidedAt = now
        )

        return@withContext try {
            val res = api.decideDeposit(
                body = DecideDepositRequest(
                    action = &quot;admin_decide_deposit&quot;,
                    adminKey = WorkerConfig.ADMIN_KEY,
                    reqId = reqId,
                    decision = decision,
                    reason = reason
                ),
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok == true) {
                val actionName = if (approve) &quot;manual_approve&quot; else &quot;manual_reject&quot;
                val labelAr = if (approve) &quot;تأكيد&quot; else &quot;رفض&quot;
                logAction(actionName, &quot;$labelAr الطلب $reqId${if (!reason.isNullOrBlank()) &quot; • $reason&quot; else &quot;&quot;}&quot;)
                Result.success(res.message ?: if (approve) &quot;تم تأكيد الطلب $reqId&quot; else &quot;تم رفض الطلب $reqId&quot;)
            } else {
                val msg = res.message ?: &quot;تعذر تنفيذ القرار على الخادم&quot;
                logAction(&quot;error&quot;, &quot;قرار الطلب $reqId فشل: $msg&quot;)
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            logAction(&quot;error&quot;, &quot;تعذر إرسال قرار $reqId: ${e.message}&quot;)
            Result.failure(Exception(&quot;تم الحفظ محلياً وتعذر الاتصال بالخادم: ${e.message}&quot;))
        }
    }

    suspend fun updateReceivingWallet(
        provider: String,
        providerLabel: String,
        walletNumber: String,
        note: String,
        walletsOverride: Map&lt;String, String&gt;? = null
    ): Result&lt;String&gt; = withContext(Dispatchers.IO) {
        val cleanPhone = PaymentMatcher.normalizeArabicDigits(walletNumber).trim()
        if (!isValidEgyptianWallet(cleanPhone)) {
            return@withContext Result.failure(Exception(&quot;رقم المحفظة يجب أن يكون 11 رقماً ويبدأ بـ 010 أو 011 أو 012 أو 015&quot;))
        }

        val mergedMap = loadSavedWalletsMap().toMutableMap()
        walletsOverride?.forEach { (k, v) -&gt;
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
                    action = &quot;update_wallet_config&quot;,
                    adminKey = WorkerConfig.ADMIN_KEY,
                    provider = updatedWallet.provider ?: &quot;vodafone&quot;,
                    providerLabel = updatedWallet.providerLabel ?: &quot;فودافون كاش&quot;,
                    walletNumber = cleanPhone,
                    note = updatedWallet.note ?: &quot;&quot;,
                    wallets = mergedMap
                ),
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok == true) {
                res.wallet?.let { saveWalletLocal(it, res.wallets) }
                logAction(&quot;wallet_updated&quot;, &quot;تحديث محفظة ${updatedWallet.providerLabel} إلى $cleanPhone&quot;)
                Result.success(res.message ?: &quot;تم حفظ إعدادات المحفظة بنجاح&quot;)
            } else {
                val msg = res.message ?: &quot;فشل تحديث المحفظة على الخادم&quot;
                logAction(&quot;error&quot;, &quot;تحديث المحفظة فشل: $msg&quot;)
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            logAction(&quot;error&quot;, &quot;تعذر إرسال إعدادات المحفظة: ${e.message}&quot;)
            Result.failure(Exception(&quot;تم الحفظ محلياً وتعذر الاتصال بالخادم: ${e.message}&quot;))
        }
    }

    suspend fun refundClientOrder(
        userId: String,
        orderReqId: String,
        amount: Double?,
        reason: String
    ): Result&lt;String&gt; = withContext(Dispatchers.IO) {
        val cleanReason = reason.trim().ifBlank { &quot;استرداد قيمة الفاتورة وإضافتها للرصيد&quot; }
        try {
            val res = api.refundClientOrder(
                body = RefundOrderRequest(
                    action = &quot;admin_refund_order&quot;,
                    adminKey = WorkerConfig.ADMIN_KEY,
                    userId = userId.trim(),
                    orderReqId = orderReqId.trim(),
                    amount = amount,
                    reason = cleanReason
                ),
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok == true) {
                logAction(&quot;order_refunded&quot;, &quot;استرداد فاتورة $orderReqId للعميل $userId • السبب: $cleanReason&quot;)
                Result.success(res.message ?: &quot;تم استرداد الفاتورة وإضافة المبلغ للرصيد&quot;)
            } else {
                val msg = res.message ?: &quot;فشل استرداد الفاتورة&quot;
                logAction(&quot;error&quot;, &quot;استرداد الفاتورة $orderReqId فشل: $msg&quot;)
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            logAction(&quot;error&quot;, &quot;خطأ أثناء استرداد الفاتورة $orderReqId: ${e.message}&quot;)
            Result.failure(Exception(&quot;تعذر الاسترداد: ${e.message}&quot;))
        }
    }

    suspend fun adjustClientBalance(
        userId: String,
        delta: Double,
        reason: String
    ): Result&lt;String&gt; = withContext(Dispatchers.IO) {
        if (delta == 0.0) {
            return@withContext Result.failure(Exception(&quot;قيمة التعديل يجب ألا تكون صفر&quot;))
        }
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) {
            return@withContext Result.failure(Exception(&quot;يرجى كتابة سبب تعديل الرصيد&quot;))
        }

        try {
            val res = api.adjustClientBalance(
                body = AdjustBalanceRequest(
                    action = &quot;admin_adjust_balance&quot;,
                    adminKey = WorkerConfig.ADMIN_KEY,
                    userId = userId.trim(),
                    delta = delta,
                    reason = cleanReason
                ),
                headerKey = WorkerConfig.ADMIN_KEY
            )
            if (res.ok == true) {
                val signText = if (delta &gt; 0) &quot;+$delta&quot; else &quot;$delta&quot;
                logAction(&quot;balance_adjusted&quot;, &quot;تعديل رصيد $userId بقيمة $signText • السبب: $cleanReason&quot;)
                Result.success(res.message ?: &quot;تم تعديل رصيد العميل وتسجيل السبب&quot;)
            } else {
                val msg = res.message ?: &quot;فشل تعديل رصيد العميل&quot;
                logAction(&quot;error&quot;, &quot;تعديل رصيد $userId فشل: $msg&quot;)
                Result.failure(Exception(msg))
            }
        } catch (e: Exception) {
            logAction(&quot;error&quot;, &quot;خطأ أثناء تعديل رصيد $userId: ${e.message}&quot;)
            Result.failure(Exception(&quot;تعذر تعديل الرصيد: ${e.message}&quot;))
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
                        matchStatus = &quot;IGNORED&quot;,
                        matchedReqId = existingMatched.matchedReqId,
                        receivedAt = timestamp
                    )
                )
                return@withContext &quot;تم تجاهل رسالة مكررة بنفس رقم المرجع (${parsed.referenceCode})&quot;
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
                matchStatus = &quot;UNMATCHED&quot;,
                receivedAt = timestamp
            )
        )
        if (insertedId &lt;= 0L) return@withContext null

        val savedMsg = messagesDao.findByFingerprint(fp) ?: return@withContext null
        val pendingList = depositsDao.getPendingDepositsOnce()
        val match = PaymentMatcher.findBestMatch(parsed, pendingList)

        if (match != null &amp;&amp; _autoApproveEnabled.value &amp;&amp; parsed.amount != null) {
            return@withContext executeAutoMatch(savedMsg, match)
        }

        return@withContext null
    }

    suspend fun manualMatchAndApprove(message: IncomingMessagesEntity, deposit: DepositsEntity): Result&lt;String&gt; =
        withContext(Dispatchers.IO) {
            val amount = message.extractedAmount ?: deposit.paidAmount
            return@withContext try {
                val res = api.sendIncomingPaymentMatch(
                    body = IncomingPaymentMatchRequest(
                        action = &quot;ai_incoming_payment&quot;,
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
                    messagesDao.updateMatchStatus(message.id, &quot;MATCHED&quot;, matchedId)
                    depositsDao.updateDepositDecision(matchedId, &quot;confirmed&quot;, &quot;manual_apk&quot;, now)
                    logAction(&quot;manual_approve&quot;, &quot;مطابقة وتأكيد يدوي للرسالة #${message.id} مع الطلب $matchedId&quot;)
                    Result.success(&quot;تمت المطابقة وتأكيد الطلب $matchedId&quot;)
                } else {
                    Result.failure(Exception(res.message ?: &quot;فشل تأكيد المطابقة&quot;))
                }
            } catch (e: Exception) {
                Result.failure(Exception(&quot;خطأ أثناء المطابقة: ${e.message}&quot;))
            }
        }

    private suspend fun executeAutoMatch(message: IncomingMessagesEntity, match: MatchResult): String? {
        val amount = message.extractedAmount ?: return null
        return try {
            val res = api.sendIncomingPaymentMatch(
                body = IncomingPaymentMatchRequest(
                    action = &quot;ai_incoming_payment&quot;,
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
                messagesDao.updateMatchStatus(message.id, &quot;MATCHED&quot;, matchedId)
                depositsDao.updateDepositDecision(matchedId, &quot;confirmed&quot;, &quot;ai_sms_auto&quot;, now)
                logAction(&quot;ai_auto_approve&quot;, &quot;تأكيد تلقائي للطلب $matchedId (${match.reason})&quot;)
                &quot;تأكيد تلقائي للطلب $matchedId&quot;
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

        val summary = if (serverCount &gt;= 0) {
            &quot;متصل ومزامن • الطلبات المعلقة بالخادم: $serverCount • السجلات المحلية: $depCount إيداع / $msgCount رسالة&quot;
        } else {
            &quot;تعذر الاتصال بالخادم حالياً • السجلات المحلية: $depCount إيداع / $msgCount رسالة / $logCount سجل&quot;
        }
        logAction(&quot;fetched_pending&quot;, &quot;فحص قاعدة البيانات والمزامنة: $summary&quot;)

        DbSyncReport(
            depositsCount = depCount,
            messagesCount = msgCount,
            logsCount = logCount,
            activePendingOnServer = serverCount,
            summaryMessage = summary
        )
    }
}
</textarea>
    <div class="status" id="statusMsg"></div>
  </div>

  <script>
    const codeArea = document.getElementById('codeArea');
    const targetPath = document.getElementById('targetPath');
    const fileName = document.getElementById('fileName');
    const statusMsg = document.getElementById('statusMsg');

    targetPath.addEventListener('input', () => {
      const parts = targetPath.value.split('/').filter(Boolean);
      if (parts.length > 0) {
        fileName.value = parts[parts.length - 1];
      }
    });

    document.getElementById('copyBtn').addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(codeArea.value);
        statusMsg.textContent = 'تم نسخ الكود بالكامل للمسار: ' + targetPath.value;
      } catch (e) {
        codeArea.select();
        document.execCommand('copy');
        statusMsg.textContent = 'تم تحديد ونسخ الكود للمسار: ' + targetPath.value;
      }
    });

    document.getElementById('downloadBtn').addEventListener('click', () => {
      const name = (fileName.value || 'code.kt').trim();
      const blob = new Blob([codeArea.value], { type: 'text/plain;charset=utf-8' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = name;
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      URL.revokeObjectURL(url);
      statusMsg.textContent = 'تم تجهيز تحميل الملف (' + name + ') للمسار: ' + targetPath.value;
    });
  </script>
</body>
</html>
