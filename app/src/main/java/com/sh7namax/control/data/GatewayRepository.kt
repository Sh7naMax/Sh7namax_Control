<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>أداة تحميل ملفات kt.kt - Sh7naMax</title>
  <style>
    :root {
      --bg: #0f1115;
      --card: #171a21;
      --border: #2b313e;
      --text: #f1f5f9;
      --muted: #94a3b8;
      --gold: #d4af37;
      --gold-hover: #e5c158;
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
    .wrap {
      max-width: 920px;
      margin: 0 auto;
      background: var(--card);
      border: 1px solid var(--border);
      border-radius: 14px;
      padding: 18px;
    }
    h1 {
      margin: 0 0 6px 0;
      font-size: 1.25rem;
      color: var(--gold);
    }
    .sub {
      margin: 0 0 16px 0;
      color: var(--muted);
      font-size: 0.9rem;
    }
    .tabs {
      display: flex;
      gap: 10px;
      margin-bottom: 14px;
      flex-wrap: wrap;
    }
    .tab-btn {
      padding: 9px 14px;
      border-radius: 9px;
      border: 1px solid var(--border);
      background: #1e232d;
      color: var(--text);
      font-weight: 700;
      cursor: pointer;
    }
    .tab-btn.active {
      background: var(--gold);
      color: #0f1115;
      border-color: var(--gold);
    }
    .grid {
      display: grid;
      grid-template-columns: 1fr;
      gap: 12px;
      margin-bottom: 14px;
    }
    @media (min-width: 640px) {
      .grid {
        grid-template-columns: 2fr 1fr;
      }
    }
    label {
      display: block;
      font-size: 0.85rem;
      color: var(--muted);
      margin-bottom: 5px;
    }
    input[type="text"] {
      width: 100%;
      padding: 10px 12px;
      border-radius: 8px;
      border: 1px solid var(--border);
      background: #0d0f13;
      color: var(--text);
      font-family: monospace;
      font-size: 0.9rem;
      direction: ltr;
      text-align: left;
    }
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      margin-bottom: 12px;
    }
    button.action {
      padding: 10px 16px;
      border-radius: 9px;
      border: none;
      font-weight: 700;
      cursor: pointer;
    }
    .btn-gold {
      background: var(--gold);
      color: #0f1115;
    }
    .btn-gold:hover {
      background: var(--gold-hover);
    }
    .btn-dark {
      background: #232936;
      color: var(--text);
      border: 1px solid var(--border);
    }
    textarea {
      width: 100%;
      min-height: 390px;
      padding: 14px;
      border-radius: 10px;
      border: 1px solid var(--border);
      background: #0b0d11;
      color: #e2e8f0;
      font-family: monospace;
      font-size: 0.84rem;
      line-height: 1.45;
      direction: ltr;
      text-align: left;
      resize: vertical;
    }
    #status {
      margin-top: 10px;
      color: var(--ok);
      font-size: 0.9rem;
      min-height: 22px;
    }
  </style>
</head>
<body>
  <div class="wrap">
    <h1>أداة استخراج وتحميل ملفات kt.kt</h1>
    <p class="sub">اختر الملف، اضبط النطاق أو الاسم، وانسخ أو حمّل الملف بصيغة kt.kt مباشرة دون قص أو تعليق.</p>

    <div class="tabs">
      <button type="button" class="tab-btn active" id="tabRepo">GatewayRepository</button>
      <button type="button" class="tab-btn" id="tabVm">GatewayViewModel</button>
    </div>

    <div class="grid">
      <div>
        <label for="scopeInput">النطاق / المسار المستهدف (قابل للتعديل)</label>
        <input type="text" id="scopeInput" value="app/src/main/java/com/sh7namax/control/data/GatewayRepository.kt.kt" />
      </div>
      <div>
        <label for="fileNameInput">اسم الملف عند التحميل (kt.kt)</label>
        <input type="text" id="fileNameInput" value="GatewayRepository.kt.kt" />
      </div>
    </div>

    <div class="actions">
      <button type="button" class="action btn-gold" id="copyBtn">نسخ الكود بالكامل</button>
      <button type="button" class="action btn-dark" id="selectAllBtn">تحديد الكل يدوياً</button>
      <button type="button" class="action btn-dark" id="downloadBtn">تحميل ملف kt.kt</button>
    </div>

    <textarea id="codeBox" spellcheck="false"></textarea>
    <div id="status"></div>
  </div>

  <script>
    const filesData = {
      repo: {
        scope: "app/src/main/java/com/sh7namax/control/data/GatewayRepository.kt.kt",
        name: "GatewayRepository.kt.kt",
        code: &#x27;package com.sh7namax.control.data\n\nimport android.content.Context\nimport android.content.SharedPreferences\nimport com.sh7namax.control.data.db.AppDatabase\nimport com.sh7namax.control.data.db.AuditLogEntity\nimport com.sh7namax.control.data.db.DepositsEntity\nimport com.sh7namax.control.data.db.IncomingMessagesEntity\nimport com.sh7namax.control.data.network.AdjustBalanceRequest\nimport com.sh7namax.control.data.network.ClientOverviewDto\nimport com.sh7namax.control.data.network.DecideDepositRequest\nimport com.sh7namax.control.data.network.IncomingPaymentMatchRequest\nimport com.sh7namax.control.data.network.NetworkClient\nimport com.sh7namax.control.data.network.RefundOrderRequest\nimport com.sh7namax.control.data.network.UpdateWalletRequest\nimport com.sh7namax.control.data.network.WalletConfigDto\nimport com.sh7namax.control.data.network.WorkerConfig\nimport com.sh7namax.control.domain.MatchResult\nimport com.sh7namax.control.domain.PaymentMatcher\nimport kotlinx.coroutines.Dispatchers\nimport kotlinx.coroutines.flow.Flow\nimport kotlinx.coroutines.flow.MutableStateFlow\nimport kotlinx.coroutines.flow.StateFlow\nimport kotlinx.coroutines.flow.asStateFlow\nimport kotlinx.coroutines.withContext\nimport org.json.JSONObject\n\ndata class DbSyncReport(\n    val depositsCount: Int,\n    val messagesCount: Int,\n    val logsCount: Int,\n    val activePendingOnServer: Int,\n    val summaryMessage: String\n)\n\nclass GatewayRepository(context: Context) {\n\n    private val appContext = context.applicationContext\n    private val db = AppDatabase.getInstance(appContext)\n    private val depositsDao = db.depositsDao()\n    private val messagesDao = db.incomingMessagesDao()\n    private val auditDao = db.auditLogDao()\n    private val api = NetworkClient.api\n\n    private val prefs: SharedPreferences =\n        appContext.getSharedPreferences(&quot;sh7namax_gateway_prefs&quot;, Context.MODE_PRIVATE)\n\n    private val _walletState = MutableStateFlow(loadSavedWallet())\n    val walletState: StateFlow&lt;WalletConfigDto&gt; = _walletState.asStateFlow()\n\n    private val _walletsMapState = MutableStateFlow(loadSavedWalletsMap())\n    val walletsMapState: StateFlow&lt;Map&lt;String, String&gt;&gt; = _walletsMapState.asStateFlow()\n\n    private val _autoApproveEnabled = MutableStateFlow(prefs.getBoolean(&quot;auto_approve&quot;, true))\n    val autoApproveEnabled: StateFlow&lt;Boolean&gt; = _autoApproveEnabled.asStateFlow()\n\n    val pendingDeposits: Flow&lt;List&lt;DepositsEntity&gt;&gt; = depositsDao.observePendingDeposits()\n    val historyDeposits: Flow&lt;List&lt;DepositsEntity&gt;&gt; = depositsDao.observeHistoryDeposits()\n    val incomingMessages: Flow&lt;List&lt;IncomingMessagesEntity&gt;&gt; = messagesDao.observeMessages()\n    val auditLogs: Flow&lt;List&lt;AuditLogEntity&gt;&gt; = auditDao.observeLogs()\n\n    private fun defaultWalletsMap(): MutableMap&lt;String, String&gt; = mutableMapOf(\n        &quot;vodafone&quot; to &quot;01016594873&quot;,\n        &quot;instapay&quot; to &quot;01016951659&quot;,\n        &quot;orange&quot; to &quot;01016594873&quot;,\n        &quot;etisalat&quot; to &quot;01016594873&quot;,\n        &quot;we&quot; to &quot;01016594873&quot;\n    )\n\n    private fun loadSavedWalletsMap(): Map&lt;String, String&gt; {\n        val map = defaultWalletsMap()\n        val jsonStr = prefs.getString(&quot;wallets_map_json&quot;, null)\n        if (!jsonStr.isNullOrBlank()) {\n            runCatching {\n                val obj = JSONObject(jsonStr)\n                val keys = obj.keys()\n                while (keys.hasNext()) {\n                    val key = keys.next()\n                    val valStr = obj.optString(key, &quot;&quot;).trim()\n                    if (valStr.isNotEmpty()) {\n                        map[key] = valStr\n                    }\n                }\n            }\n        }\n        return map\n    }\n\n    private fun persistWalletsMap(map: Map&lt;String, String&gt;) {\n        val obj = JSONObject()\n        for ((k, v) in map) {\n            obj.put(k, v)\n        }\n        prefs.edit().putString(&quot;wallets_map_json&quot;, obj.toString()).apply()\n        _walletsMapState.value = map.toMap()\n    }\n\n    private fun loadSavedWallet(): WalletConfigDto {\n        val map = loadSavedWalletsMap()\n        val prov = prefs.getString(&quot;wallet_provider&quot;, &quot;vodafone&quot;) ?: &quot;vodafone&quot;\n        val lbl = prefs.getString(&quot;wallet_label&quot;, &quot;فودافون كاش&quot;) ?: &quot;فودافون كاش&quot;\n        val num = prefs.getString(&quot;wallet_number&quot;, map[prov] ?: &quot;01016594873&quot;) ?: &quot;01016594873&quot;\n        val note = prefs.getString(&quot;wallet_note&quot;, &quot;&quot;) ?: &quot;&quot;\n        return WalletConfigDto(\n            provider = prov,\n            providerLabel = lbl,\n            walletNumber = num,\n            note = note,\n            wallets = map\n        )\n    }\n\n    private fun saveWalletLocal(wallet: WalletConfigDto, extraWallets: Map&lt;String, String&gt;? = null) {\n        val map = loadSavedWalletsMap().toMutableMap()\n        wallet.wallets?.forEach { (k, v) -&gt; if (v.isNotBlank()) map[k] = v.trim() }\n        extraWallets?.forEach { (k, v) -&gt; if (v.isNotBlank()) map[k] = v.trim() }\n\n        val prov = (wallet.provider ?: &quot;vodafone&quot;).trim()\n        val num = (wallet.walletNumber ?: map[prov] ?: &quot;&quot;).trim()\n        if (num.isNotBlank()) {\n            map[prov] = num\n        }\n\n        val lbl = (wallet.providerLabel ?: &quot;فودافون كاش&quot;).trim()\n        val note = (wallet.note ?: &quot;&quot;).trim()\n\n        prefs.edit()\n            .putString(&quot;wallet_provider&quot;, prov)\n            .putString(&quot;wallet_label&quot;, lbl)\n            .putString(&quot;wallet_number&quot;, num)\n            .putString(&quot;wallet_note&quot;, note)\n            .apply()\n        persistWalletsMap(map)\n\n        _walletState.value = WalletConfigDto(\n            provider = prov,\n            providerLabel = lbl,\n            walletNumber = num,\n            note = note,\n            wallets = map,\n            updatedAt = wallet.updatedAt\n        )\n    }\n\n    fun setAutoApprove(enabled: Boolean) {\n        prefs.edit().putBoolean(&quot;auto_approve&quot;, enabled).apply()\n        _autoApproveEnabled.value = enabled\n    }\n\n    fun isValidEgyptianWallet(phone: String): Boolean {\n        val clean = PaymentMatcher.normalizeArabicDigits(phone).trim()\n        return clean.matches(Regex(&quot;&quot;&quot;^01[0125]\\d{8}$&quot;&quot;&quot;))\n    }\n\n    suspend fun logAction(action: String, details: String) = withContext(Dispatchers.IO) {\n        auditDao.insertLog(\n            AuditLogEntity(\n                action = action,\n                details = details,\n                timestamp = System.currentTimeMillis()\n            )\n        )\n    }\n\n    suspend fun refreshPendingAndWallet(): Result&lt;Int&gt; = withContext(Dispatchers.IO) {\n        try {\n            val response = api.getPendingDeposits(\n                adminKey = WorkerConfig.ADMIN_KEY,\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (response.ok != true) {\n                val errMsg = response.message ?: &quot;فشل جلب البيانات من الخادم&quot;\n                logAction(&quot;error&quot;, &quot;جلب المعلق فشل: $errMsg&quot;)\n                return@withContext Result.failure(Exception(errMsg))\n            }\n\n            response.wallet?.let { remoteWallet -&gt;\n                if (!remoteWallet.walletNumber.isNullOrBlank() || !remoteWallet.wallets.isNullOrEmpty() || !response.wallets.isNullOrEmpty()) {\n                    saveWalletLocal(remoteWallet, response.wallets)\n                }\n            }\n\n            val list = response.deposits.orEmpty()\n            val entities = list.map { dto -&gt;\n                DepositsEntity(\n                    reqId = dto.reqId,\n                    userId = dto.userId.orEmpty(),\n                    username = dto.username.orEmpty(),\n                    senderWallet = dto.senderWallet.orEmpty(),\n                    receivingWallet = dto.receivingWallet.orEmpty(),\n                    method = dto.method.orEmpty(),\n                    netAmount = dto.resolvedNet(),\n                    paidAmount = dto.resolvedPaid(),\n                    cashback = dto.cashback ?: 0.0,\n                    status = dto.status ?: &quot;pending&quot;,\n                    createdAt = dto.createdAt ?: System.currentTimeMillis()\n                )\n            }\n\n            if (entities.isEmpty()) {\n                depositsDao.clearAllPending()\n            } else {\n                depositsDao.upsertDeposits(entities)\n                depositsDao.deleteStalePending(entities.map { it.reqId })\n            }\n\n            logAction(&quot;fetched_pending&quot;, &quot;تم تحديث ${entities.size} طلب إيداع معلق&quot;)\n            Result.success(entities.size)\n        } catch (e: Exception) {\n            logAction(&quot;error&quot;, &quot;خطأ شبكة أثناء التحديث: ${e.message ?: &quot;غير معروف&quot;}&quot;)\n            Result.failure(e)\n        }\n    }\n\n    suspend fun fetchClientsOverview(): Result&lt;List&lt;ClientOverviewDto&gt;&gt; = withContext(Dispatchers.IO) {\n        try {\n            val res = api.getClientsOverview(\n                adminKey = WorkerConfig.ADMIN_KEY,\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok != true) {\n                val msg = res.message ?: &quot;تعذر جلب بيانات العملاء وأوردراتهم&quot;\n                logAction(&quot;error&quot;, &quot;جلب العملاء فشل: $msg&quot;)\n                return@withContext Result.failure(Exception(msg))\n            }\n            val list = res.clients.orEmpty().sortedBy { it.userId }\n            Result.success(list)\n        } catch (e: Exception) {\n            logAction(&quot;error&quot;, &quot;خطأ شبكة أثناء جلب العملاء: ${e.message ?: &quot;غير معروف&quot;}&quot;)\n            Result.failure(e)\n        }\n    }\n\n    suspend fun decideDeposit(\n        reqId: String,\n        approve: Boolean,\n        reason: String? = null\n    ): Result&lt;String&gt; = withContext(Dispatchers.IO) {\n        val decision = if (approve) &quot;approve&quot; else &quot;reject&quot;\n        val newStatus = if (approve) &quot;confirmed&quot; else &quot;rejected&quot;\n        val now = System.currentTimeMillis()\n\n        depositsDao.updateDepositDecision(\n            reqId = reqId,\n            status = newStatus,\n            decidedBy = &quot;manual_apk&quot;,\n            decidedAt = now\n        )\n\n        return@withContext try {\n            val res = api.decideDeposit(\n                body = DecideDepositRequest(\n                    action = &quot;admin_decide_deposit&quot;,\n                    adminKey = WorkerConfig.ADMIN_KEY,\n                    reqId = reqId,\n                    decision = decision,\n                    reason = reason\n                ),\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok == true) {\n                val actionName = if (approve) &quot;manual_approve&quot; else &quot;manual_reject&quot;\n                val labelAr = if (approve) &quot;تأكيد&quot; else &quot;رفض&quot;\n                logAction(actionName, &quot;$labelAr الطلب $reqId${if (!reason.isNullOrBlank()) &quot; • $reason&quot; else &quot;&quot;}&quot;)\n                Result.success(res.message ?: if (approve) &quot;تم تأكيد الطلب $reqId&quot; else &quot;تم رفض الطلب $reqId&quot;)\n            } else {\n                val msg = res.message ?: &quot;تعذر تنفيذ القرار على الخادم&quot;\n                logAction(&quot;error&quot;, &quot;قرار الطلب $reqId فشل: $msg&quot;)\n                Result.failure(Exception(msg))\n            }\n        } catch (e: Exception) {\n            logAction(&quot;error&quot;, &quot;تعذر إرسال قرار $reqId: ${e.message}&quot;)\n            Result.failure(Exception(&quot;تم الحفظ محلياً وتعذر الاتصال بالخادم: ${e.message}&quot;))\n        }\n    }\n\n    suspend fun updateReceivingWallet(\n        provider: String,\n        providerLabel: String,\n        walletNumber: String,\n        note: String,\n        walletsOverride: Map&lt;String, String&gt;? = null\n    ): Result&lt;String&gt; = withContext(Dispatchers.IO) {\n        val cleanPhone = PaymentMatcher.normalizeArabicDigits(walletNumber).trim()\n        if (!isValidEgyptianWallet(cleanPhone)) {\n            return@withContext Result.failure(Exception(&quot;رقم المحفظة يجب أن يكون 11 رقماً ويبدأ بـ 010 أو 011 أو 012 أو 015&quot;))\n        }\n\n        val mergedMap = loadSavedWalletsMap().toMutableMap()\n        walletsOverride?.forEach { (k, v) -&gt;\n            val cleanV = PaymentMatcher.normalizeArabicDigits(v).trim()\n            if (isValidEgyptianWallet(cleanV)) {\n                mergedMap[k] = cleanV\n            }\n        }\n        mergedMap[provider.trim()] = cleanPhone\n\n        val updatedWallet = WalletConfigDto(\n            provider = provider.trim(),\n            providerLabel = providerLabel.trim().ifEmpty { provider.trim() },\n            walletNumber = cleanPhone,\n            note = note.trim(),\n            wallets = mergedMap\n        )\n        saveWalletLocal(updatedWallet, mergedMap)\n\n        return@withContext try {\n            val res = api.updateWalletConfig(\n                body = UpdateWalletRequest(\n                    action = &quot;update_wallet_config&quot;,\n                    adminKey = WorkerConfig.ADMIN_KEY,\n                    provider = updatedWallet.provider ?: &quot;vodafone&quot;,\n                    providerLabel = updatedWallet.providerLabel ?: &quot;فودافون كاش&quot;,\n                    walletNumber = cleanPhone,\n                    note = updatedWallet.note ?: &quot;&quot;,\n                    wallets = mergedMap\n                ),\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok == true) {\n                res.wallet?.let { saveWalletLocal(it, res.wallets) }\n                logAction(&quot;wallet_updated&quot;, &quot;تحديث محفظة ${updatedWallet.providerLabel} إلى $cleanPhone&quot;)\n                Result.success(res.message ?: &quot;تم حفظ إعدادات المحفظة بنجاح&quot;)\n            } else {\n                val msg = res.message ?: &quot;فشل تحديث المحفظة على الخادم&quot;\n                logAction(&quot;error&quot;, &quot;تحديث المحفظة فشل: $msg&quot;)\n                Result.failure(Exception(msg))\n            }\n        } catch (e: Exception) {\n            logAction(&quot;error&quot;, &quot;تعذر إرسال إعدادات المحفظة: ${e.message}&quot;)\n            Result.failure(Exception(&quot;تم الحفظ محلياً وتعذر الاتصال بالخادم: ${e.message}&quot;))\n        }\n    }\n\n    suspend fun refundClientOrder(\n        userId: String,\n        orderReqId: String,\n        amount: Double?,\n        reason: String\n    ): Result&lt;String&gt; = withContext(Dispatchers.IO) {\n        val cleanReason = reason.trim().ifBlank { &quot;استرداد قيمة الفاتورة وإضافتها للرصيد&quot; }\n        try {\n            val res = api.refundClientOrder(\n                body = RefundOrderRequest(\n                    action = &quot;admin_refund_order&quot;,\n                    adminKey = WorkerConfig.ADMIN_KEY,\n                    userId = userId.trim(),\n                    orderReqId = orderReqId.trim(),\n                    amount = amount,\n                    reason = cleanReason\n                ),\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok == true) {\n                logAction(&quot;order_refunded&quot;, &quot;استرداد فاتورة $orderReqId للعميل $userId • السبب: $cleanReason&quot;)\n                Result.success(res.message ?: &quot;تم استرداد الفاتورة وإضافة المبلغ للرصيد&quot;)\n            } else {\n                val msg = res.message ?: &quot;فشل استرداد الفاتورة&quot;\n                logAction(&quot;error&quot;, &quot;استرداد الفاتورة $orderReqId فشل: $msg&quot;)\n                Result.failure(Exception(msg))\n            }\n        } catch (e: Exception) {\n            logAction(&quot;error&quot;, &quot;خطأ أثناء استرداد الفاتورة $orderReqId: ${e.message}&quot;)\n            Result.failure(Exception(&quot;تعذر الاسترداد: ${e.message}&quot;))\n        }\n    }\n\n    suspend fun adjustClientBalance(\n        userId: String,\n        delta: Double,\n        reason: String\n    ): Result&lt;String&gt; = withContext(Dispatchers.IO) {\n        if (delta == 0.0) {\n            return@withContext Result.failure(Exception(&quot;قيمة التعديل يجب ألا تكون صفر&quot;))\n        }\n        val cleanReason = reason.trim()\n        if (cleanReason.isEmpty()) {\n            return@withContext Result.failure(Exception(&quot;يرجى كتابة سبب تعديل الرصيد&quot;))\n        }\n\n        try {\n            val res = api.adjustClientBalance(\n                body = AdjustBalanceRequest(\n                    action = &quot;admin_adjust_balance&quot;,\n                    adminKey = WorkerConfig.ADMIN_KEY,\n                    userId = userId.trim(),\n                    delta = delta,\n                    reason = cleanReason\n                ),\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok == true) {\n                val signText = if (delta &gt; 0) &quot;+$delta&quot; else &quot;$delta&quot;\n                logAction(&quot;balance_adjusted&quot;, &quot;تعديل رصيد $userId بقيمة $signText • السبب: $cleanReason&quot;)\n                Result.success(res.message ?: &quot;تم تعديل رصيد العميل وتسجيل السبب&quot;)\n            } else {\n                val msg = res.message ?: &quot;فشل تعديل رصيد العميل&quot;\n                logAction(&quot;error&quot;, &quot;تعديل رصيد $userId فشل: $msg&quot;)\n                Result.failure(Exception(msg))\n            }\n        } catch (e: Exception) {\n            logAction(&quot;error&quot;, &quot;خطأ أثناء تعديل رصيد $userId: ${e.message}&quot;)\n            Result.failure(Exception(&quot;تعذر تعديل الرصيد: ${e.message}&quot;))\n        }\n    }\n\n    suspend fun captureIncomingPayment(\n        sourceType: String,\n        senderOrPackage: String,\n        rawText: String,\n        timestamp: Long = System.currentTimeMillis()\n    ): String? = withContext(Dispatchers.IO) {\n        if (!PaymentMatcher.isFinancialAlert(senderOrPackage, rawText)) {\n            return@withContext null\n        }\n\n        val fp = PaymentMatcher.fingerprint(sourceType, senderOrPackage, rawText, timestamp)\n        if (messagesDao.findByFingerprint(fp) != null) {\n            return@withContext null\n        }\n\n        val parsed = PaymentMatcher.extractInfo(rawText)\n\n        if (!parsed.referenceCode.isNullOrBlank()) {\n            val existingMatched = messagesDao.findMatchedByReference(parsed.referenceCode)\n            if (existingMatched != null) {\n                messagesDao.insertIfNew(\n                    IncomingMessagesEntity(\n                        messageFingerprint = fp,\n                        sourceType = sourceType,\n                        senderOrPackage = senderOrPackage,\n                        rawText = rawText,\n                        extractedAmount = parsed.amount,\n                        extractedSenderPhone = parsed.senderPhone,\n                        extractedReference = parsed.referenceCode,\n                        matchStatus = &quot;IGNORED&quot;,\n                        matchedReqId = existingMatched.matchedReqId,\n                        receivedAt = timestamp\n                    )\n                )\n                return@withContext &quot;تم تجاهل رسالة مكررة بنفس رقم المرجع (${parsed.referenceCode})&quot;\n            }\n        }\n\n        val insertedId = messagesDao.insertIfNew(\n            IncomingMessagesEntity(\n                messageFingerprint = fp,\n                sourceType = sourceType,\n                senderOrPackage = senderOrPackage,\n                rawText = rawText,\n                extractedAmount = parsed.amount,\n                extractedSenderPhone = parsed.senderPhone,\n                extractedReference = parsed.referenceCode,\n                matchStatus = &quot;UNMATCHED&quot;,\n                receivedAt = timestamp\n            )\n        )\n        if (insertedId &lt;= 0L) return@withContext null\n\n        val savedMsg = messagesDao.findByFingerprint(fp) ?: return@withContext null\n        val pendingList = depositsDao.getPendingDepositsOnce()\n        val match = PaymentMatcher.findBestMatch(parsed, pendingList)\n\n        if (match != null &amp;&amp; _autoApproveEnabled.value &amp;&amp; parsed.amount != null) {\n            return@withContext executeAutoMatch(savedMsg, match)\n        }\n\n        return@withContext null\n    }\n\n    suspend fun manualMatchAndApprove(message: IncomingMessagesEntity, deposit: DepositsEntity): Result&lt;String&gt; =\n        withContext(Dispatchers.IO) {\n            val amount = message.extractedAmount ?: deposit.paidAmount\n            return@withContext try {\n                val res = api.sendIncomingPaymentMatch(\n                    body = IncomingPaymentMatchRequest(\n                        action = &quot;ai_incoming_payment&quot;,\n                        adminKey = WorkerConfig.ADMIN_KEY,\n                        amount = amount,\n                        sender = message.extractedSenderPhone ?: deposit.senderWallet,\n                        reference = message.extractedReference,\n                        rawText = message.rawText\n                    ),\n                    headerKey = WorkerConfig.ADMIN_KEY\n                )\n                if (res.ok == true) {\n                    val matchedId = res.matchedReqId ?: deposit.reqId\n                    val now = System.currentTimeMillis()\n                    messagesDao.updateMatchStatus(message.id, &quot;MATCHED&quot;, matchedId)\n                    depositsDao.updateDepositDecision(matchedId, &quot;confirmed&quot;, &quot;manual_apk&quot;, now)\n                    logAction(&quot;manual_approve&quot;, &quot;مطابقة وتأكيد يدوي للرسالة #${message.id} مع الطلب $matchedId&quot;)\n                    Result.success(&quot;تمت المطابقة وتأكيد الطلب $matchedId&quot;)\n                } else {\n                    Result.failure(Exception(res.message ?: &quot;فشل تأكيد المطابقة&quot;))\n                }\n            } catch (e: Exception) {\n                Result.failure(Exception(&quot;خطأ أثناء المطابقة: ${e.message}&quot;))\n            }\n        }\n\n    private suspend fun executeAutoMatch(message: IncomingMessagesEntity, match: MatchResult): String? {\n        val amount = message.extractedAmount ?: return null\n        return try {\n            val res = api.sendIncomingPaymentMatch(\n                body = IncomingPaymentMatchRequest(\n                    action = &quot;ai_incoming_payment&quot;,\n                    adminKey = WorkerConfig.ADMIN_KEY,\n                    amount = amount,\n                    sender = message.extractedSenderPhone ?: match.deposit.senderWallet,\n                    reference = message.extractedReference,\n                    rawText = message.rawText\n                ),\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok == true) {\n                val matchedId = res.matchedReqId ?: match.deposit.reqId\n                val now = System.currentTimeMillis()\n                messagesDao.updateMatchStatus(message.id, &quot;MATCHED&quot;, matchedId)\n                depositsDao.updateDepositDecision(matchedId, &quot;confirmed&quot;, &quot;ai_sms_auto&quot;, now)\n                logAction(&quot;ai_auto_approve&quot;, &quot;تأكيد تلقائي للطلب $matchedId (${match.reason})&quot;)\n                &quot;تأكيد تلقائي للطلب $matchedId&quot;\n            } else {\n                null\n            }\n        } catch (_: Exception) {\n            null\n        }\n    }\n\n    suspend fun runDbAndSyncCheck(): DbSyncReport = withContext(Dispatchers.IO) {\n        val syncRes = refreshPendingAndWallet()\n        val serverCount = syncRes.getOrElse { -1 }\n        val depCount = depositsDao.countAll()\n        val msgCount = messagesDao.countAll()\n        val logCount = auditDao.countAll()\n\n        val summary = if (serverCount &gt;= 0) {\n            &quot;متصل ومزامن • الطلبات المعلقة بالخادم: $serverCount • السجلات المحلية: $depCount إيداع / $msgCount رسالة&quot;\n        } else {\n            &quot;تعذر الاتصال بالخادم حالياً • السجلات المحلية: $depCount إيداع / $msgCount رسالة / $logCount سجل&quot;\n        }\n        logAction(&quot;fetched_pending&quot;, &quot;فحص قاعدة البيانات والمزامنة: $summary&quot;)\n\n        DbSyncReport(\n            depositsCount = depCount,\n            messagesCount = msgCount,\n            logsCount = logCount,\n            activePendingOnServer = serverCount,\n            summaryMessage = summary\n        )\n    }\n}\n&#x27;
      },
      vm: {
        scope: "app/src/main/java/com/sh7namax/control/ui/GatewayViewModel.kt.kt",
        name: "GatewayViewModel.kt.kt",
        code: &#x27;package com.sh7namax.control.ui\n\nimport android.app.Application\nimport android.content.ContentResolver\nimport android.provider.Telephony\nimport androidx.lifecycle.AndroidViewModel\nimport androidx.lifecycle.viewModelScope\nimport com.sh7namax.control.data.DbSyncReport\nimport com.sh7namax.control.data.GatewayRepository\nimport com.sh7namax.control.data.db.AuditLogEntity\nimport com.sh7namax.control.data.db.DepositsEntity\nimport com.sh7namax.control.data.db.IncomingMessagesEntity\nimport com.sh7namax.control.data.network.ClientOverviewDto\nimport com.sh7namax.control.data.network.WalletConfigDto\nimport kotlinx.coroutines.Job\nimport kotlinx.coroutines.delay\nimport kotlinx.coroutines.flow.MutableStateFlow\nimport kotlinx.coroutines.flow.SharingStarted\nimport kotlinx.coroutines.flow.StateFlow\nimport kotlinx.coroutines.flow.asStateFlow\nimport kotlinx.coroutines.flow.stateIn\nimport kotlinx.coroutines.isActive\nimport kotlinx.coroutines.launch\n\nclass GatewayViewModel(app: Application) : AndroidViewModel(app) {\n\n    private val repo = GatewayRepository(app.applicationContext)\n\n    val pendingDeposits: StateFlow&lt;List&lt;DepositsEntity&gt;&gt; = repo.pendingDeposits\n        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())\n\n    val historyDeposits: StateFlow&lt;List&lt;DepositsEntity&gt;&gt; = repo.historyDeposits\n        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())\n\n    val incomingMessages: StateFlow&lt;List&lt;IncomingMessagesEntity&gt;&gt; = repo.incomingMessages\n        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())\n\n    val auditLogs: StateFlow&lt;List&lt;AuditLogEntity&gt;&gt; = repo.auditLogs\n        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())\n\n    val walletState: StateFlow&lt;WalletConfigDto&gt; = repo.walletState\n    val walletsMapState: StateFlow&lt;Map&lt;String, String&gt;&gt; = repo.walletsMapState\n    val autoApproveEnabled: StateFlow&lt;Boolean&gt; = repo.autoApproveEnabled\n\n    private val _clientsOverview = MutableStateFlow&lt;List&lt;ClientOverviewDto&gt;&gt;(emptyList())\n    val clientsOverview: StateFlow&lt;List&lt;ClientOverviewDto&gt;&gt; = _clientsOverview.asStateFlow()\n\n    private val _isLoadingClients = MutableStateFlow(false)\n    val isLoadingClients: StateFlow&lt;Boolean&gt; = _isLoadingClients.asStateFlow()\n\n    private val _isRefreshing = MutableStateFlow(false)\n    val isRefreshing: StateFlow&lt;Boolean&gt; = _isRefreshing.asStateFlow()\n\n    private val _autoRefreshEnabled = MutableStateFlow(true)\n    val autoRefreshEnabled: StateFlow&lt;Boolean&gt; = _autoRefreshEnabled.asStateFlow()\n\n    private val _processingIds = MutableStateFlow&lt;Set&lt;String&gt;&gt;(emptySet())\n    val processingIds: StateFlow&lt;Set&lt;String&gt;&gt; = _processingIds.asStateFlow()\n\n    private val _isSavingWallet = MutableStateFlow(false)\n    val isSavingWallet: StateFlow&lt;Boolean&gt; = _isSavingWallet.asStateFlow()\n\n    private val _feedbackMessage = MutableStateFlow&lt;String?&gt;(null)\n    val feedbackMessage: StateFlow&lt;String?&gt; = _feedbackMessage.asStateFlow()\n\n    private val _syncReport = MutableStateFlow&lt;DbSyncReport?&gt;(null)\n    val syncReport: StateFlow&lt;DbSyncReport?&gt; = _syncReport.asStateFlow()\n\n    private var pollingJob: Job? = null\n\n    init {\n        refreshNow(silent = true)\n        refreshClientsOverview(silent = true)\n        startAutoRefresh()\n    }\n\n    fun clearFeedback() {\n        _feedbackMessage.value = null\n    }\n\n    fun setAutoRefresh(enabled: Boolean) {\n        _autoRefreshEnabled.value = enabled\n        if (enabled) {\n            startAutoRefresh()\n        } else {\n            pollingJob?.cancel()\n        }\n    }\n\n    fun setAutoApprove(enabled: Boolean) {\n        repo.setAutoApprove(enabled)\n        _feedbackMessage.value = if (enabled) {\n            &quot;تم تفعيل التأكيد التلقائي للرسائل المطابقة&quot;\n        } else {\n            &quot;تم تحويل المطابقة إلى المراجعة اليدوية فقط&quot;\n        }\n    }\n\n    private fun startAutoRefresh() {\n        pollingJob?.cancel()\n        pollingJob = viewModelScope.launch {\n            while (isActive &amp;&amp; _autoRefreshEnabled.value) {\n                delay(8000L)\n                if (_autoRefreshEnabled.value) {\n                    repo.refreshPendingAndWallet()\n                }\n            }\n        }\n    }\n\n    fun refreshNow(silent: Boolean = false) {\n        viewModelScope.launch {\n            _isRefreshing.value = true\n            val res = repo.refreshPendingAndWallet()\n            _isRefreshing.value = false\n            if (!silent) {\n                res.onSuccess { count -&gt;\n                    _feedbackMessage.value = &quot;تم تحديث القائمة ($count طلب معلق)&quot;\n                }.onFailure { err -&gt;\n                    _feedbackMessage.value = err.message ?: &quot;تعذر التحديث الآن&quot;\n                }\n            }\n        }\n    }\n\n    fun refreshClientsOverview(silent: Boolean = false) {\n        viewModelScope.launch {\n            _isLoadingClients.value = true\n            val res = repo.fetchClientsOverview()\n            _isLoadingClients.value = false\n            res.onSuccess { list -&gt;\n                _clientsOverview.value = list\n                if (!silent) {\n                    _feedbackMessage.value = &quot;تم تحديث بيانات العملاء (${list.size} حساب)&quot;\n                }\n            }.onFailure { err -&gt;\n                if (!silent) {\n                    _feedbackMessage.value = err.message ?: &quot;تعذر جلب بيانات العملاء&quot;\n                }\n            }\n        }\n    }\n\n    fun decideDeposit(reqId: String, approve: Boolean, reason: String? = null) {\n        if (_processingIds.value.contains(reqId)) return\n        viewModelScope.launch {\n            _processingIds.value = _processingIds.value + reqId\n            val res = repo.decideDeposit(reqId, approve, reason)\n            _processingIds.value = _processingIds.value - reqId\n            res.onSuccess { msg -&gt;\n                _feedbackMessage.value = msg\n                refreshClientsOverview(silent = true)\n            }.onFailure { err -&gt;\n                _feedbackMessage.value = err.message ?: &quot;تعذر تنفيذ العملية&quot;\n            }\n        }\n    }\n\n    fun updateWallet(\n        provider: String,\n        providerLabel: String,\n        walletNumber: String,\n        note: String,\n        walletsOverride: Map&lt;String, String&gt;? = null\n    ) {\n        viewModelScope.launch {\n            _isSavingWallet.value = true\n            val res = repo.updateReceivingWallet(provider, providerLabel, walletNumber, note, walletsOverride)\n            _isSavingWallet.value = false\n            res.onSuccess { msg -&gt;\n                _feedbackMessage.value = msg\n            }.onFailure { err -&gt;\n                _feedbackMessage.value = err.message ?: &quot;فشل حفظ إعدادات المحفظة&quot;\n            }\n        }\n    }\n\n    fun refundOrder(userId: String, orderReqId: String, amount: Double?, reason: String) {\n        val key = &quot;$userId:$orderReqId&quot;\n        if (_processingIds.value.contains(key)) return\n        viewModelScope.launch {\n            _processingIds.value = _processingIds.value + key\n            val res = repo.refundClientOrder(userId, orderReqId, amount, reason)\n            _processingIds.value = _processingIds.value - key\n            res.onSuccess { msg -&gt;\n                _feedbackMessage.value = msg\n                refreshClientsOverview(silent = true)\n            }.onFailure { err -&gt;\n                _feedbackMessage.value = err.message ?: &quot;تعذر استرداد الفاتورة&quot;\n            }\n        }\n    }\n\n    fun adjustBalance(userId: String, delta: Double, reason: String) {\n        val key = &quot;adj:$userId&quot;\n        if (_processingIds.value.contains(key)) return\n        viewModelScope.launch {\n            _processingIds.value = _processingIds.value + key\n            val res = repo.adjustClientBalance(userId, delta, reason)\n            _processingIds.value = _processingIds.value - key\n            res.onSuccess { msg -&gt;\n                _feedbackMessage.value = msg\n                refreshClientsOverview(silent = true)\n            }.onFailure { err -&gt;\n                _feedbackMessage.value = err.message ?: &quot;تعذر تعديل الرصيد&quot;\n            }\n        }\n    }\n\n    fun manualMatchMessage(message: IncomingMessagesEntity, deposit: DepositsEntity) {\n        viewModelScope.launch {\n            val res = repo.manualMatchAndApprove(message, deposit)\n            res.onSuccess { msg -&gt;\n                _feedbackMessage.value = msg\n                refreshClientsOverview(silent = true)\n            }.onFailure { err -&gt;\n                _feedbackMessage.value = err.message ?: &quot;فشلت المطابقة اليدوية&quot;\n            }\n        }\n    }\n\n    fun runDbAndSyncCheck() {\n        viewModelScope.launch {\n            _isRefreshing.value = true\n            val report = repo.runDbAndSyncCheck()\n            _syncReport.value = report\n            _isRefreshing.value = false\n            _feedbackMessage.value = report.summaryMessage\n            refreshClientsOverview(silent = true)\n        }\n    }\n\n    fun scanRecentSmsInbox(resolver: ContentResolver) {\n        viewModelScope.launch {\n            var scanned = 0\n            try {\n                val cursor = resolver.query(\n                    Telephony.Sms.Inbox.CONTENT_URI,\n                    arrayOf(\n                        Telephony.Sms.ADDRESS,\n                        Telephony.Sms.BODY,\n                        Telephony.Sms.DATE\n                    ),\n                    null,\n                    null,\n                    &quot;${Telephony.Sms.DATE} DESC LIMIT 40&quot;\n                )\n                cursor?.use {\n                    val addrIdx = it.getColumnIndex(Telephony.Sms.ADDRESS)\n                    val bodyIdx = it.getColumnIndex(Telephony.Sms.BODY)\n                    val dateIdx = it.getColumnIndex(Telephony.Sms.DATE)\n                    while (it.moveToNext()) {\n                        val address = if (addrIdx &gt;= 0) it.getString(addrIdx).orEmpty() else &quot;&quot;\n                        val body = if (bodyIdx &gt;= 0) it.getString(bodyIdx).orEmpty() else &quot;&quot;\n                        val date = if (dateIdx &gt;= 0) it.getLong(dateIdx) else System.currentTimeMillis()\n                        if (body.isNotBlank()) {\n                            repo.captureIncomingPayment(&quot;SMS&quot;, address.ifBlank { &quot;SMS_INBOX&quot; }, body, date)\n                            scanned++\n                        }\n                    }\n                }\n                _feedbackMessage.value = &quot;تم فحص أحدث $scanned رسالة SMS&quot;\n                refreshClientsOverview(silent = true)\n            } catch (e: Exception) {\n                _feedbackMessage.value = &quot;تعذر قراءة صندوق SMS: ${e.message}&quot;\n            }\n        }\n    }\n}\n&#x27;
      }
    };

    let currentKey = "repo";
    const tabRepo = document.getElementById("tabRepo");
    const tabVm = document.getElementById("tabVm");
    const scopeInput = document.getElementById("scopeInput");
    const fileNameInput = document.getElementById("fileNameInput");
    const codeBox = document.getElementById("codeBox");
    const statusEl = document.getElementById("status");

    function loadFile(key) {
      currentKey = key;
      tabRepo.classList.toggle("active", key === "repo");
      tabVm.classList.toggle("active", key === "vm");
      scopeInput.value = filesData[key].scope;
      fileNameInput.value = filesData[key].name;
      codeBox.value = filesData[key].code;
      statusEl.textContent = "تم تحميل " + filesData[key].name;
    }

    function ensureKtKtName(rawName) {
      let clean = (rawName || "file.kt.kt").trim();
      if (!clean.endsWith(".kt.kt")) {
        if (clean.endsWith(".kt")) {
          clean = clean + ".kt";
        } else {
          clean = clean + ".kt.kt";
        }
      }
      return clean;
    }

    tabRepo.addEventListener("click", () => loadFile("repo"));
    tabVm.addEventListener("click", () => loadFile("vm"));

    scopeInput.addEventListener("input", () => {
      const parts = scopeInput.value.split("/").filter(Boolean);
      if (parts.length > 0) {
        fileNameInput.value = ensureKtKtName(parts[parts.length - 1]);
      }
    });

    fileNameInput.addEventListener("change", () => {
      fileNameInput.value = ensureKtKtName(fileNameInput.value);
    });

    document.getElementById("copyBtn").addEventListener("click", async () => {
      const text = codeBox.value;
      try {
        if (navigator.clipboard && navigator.clipboard.writeText) {
          await navigator.clipboard.writeText(text);
          statusEl.textContent = "تم نسخ الكود بالكامل (" + fileNameInput.value + ")";
          return;
        }
      } catch (_) {}
      codeBox.focus();
      codeBox.select();
      codeBox.setSelectionRange(0, text.length);
      document.execCommand("copy");
      statusEl.textContent = "تم تحديد ونسخ الكود بالكامل (" + fileNameInput.value + ")";
    });

    document.getElementById("selectAllBtn").addEventListener("click", () => {
      codeBox.focus();
      codeBox.select();
      codeBox.setSelectionRange(0, codeBox.value.length);
      statusEl.textContent = "تم تحديد الكود بالكامل — اضغط نسخ من قائمة الموبايل.";
    });

    document.getElementById("downloadBtn").addEventListener("click", () => {
      const finalName = ensureKtKtName(fileNameInput.value);
      fileNameInput.value = finalName;
      const blob = new Blob([codeBox.value], { type: "text/plain;charset=utf-8" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = finalName;
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      URL.revokeObjectURL(url);
      statusEl.textContent = "تم تنزيل الملف: " + finalName + " | النطاق: " + scopeInput.value;
    });

    loadFile("repo");
  </script>
</body>
</html>
