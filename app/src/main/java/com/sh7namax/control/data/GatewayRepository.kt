<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>محمّل GatewayRepository (من .html إلى .kt)</title>
  <style>
    :root {
      --bg: #0c0e12;
      --panel: #151821;
      --border: #292f3d;
      --text: #f1f5f9;
      --muted: #94a3b8;
      --gold: #d4af37;
      --gold-hover: #e4c04b;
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
    .card {
      max-width: 920px;
      margin: 0 auto;
      background: var(--panel);
      border: 1px solid var(--border);
      border-radius: 14px;
      padding: 18px;
    }
    h1 {
      margin: 0 0 6px 0;
      font-size: 1.2rem;
      color: var(--gold);
    }
    .hint {
      margin: 0 0 14px 0;
      color: var(--muted);
      font-size: 0.88rem;
    }
    .row {
      display: grid;
      grid-template-columns: 1fr;
      gap: 10px;
      margin-bottom: 14px;
    }
    @media (min-width: 640px) {
      .row {
        grid-template-columns: 2fr 1fr;
      }
    }
    label {
      display: block;
      font-size: 0.84rem;
      color: var(--muted);
      margin-bottom: 4px;
    }
    input[type="text"] {
      width: 100%;
      padding: 10px 12px;
      border-radius: 8px;
      border: 1px solid var(--border);
      background: #0b0d11;
      color: var(--text);
      font-family: monospace;
      font-size: 0.86rem;
      direction: ltr;
      text-align: left;
    }
    .btns {
      display: flex;
      flex-wrap: wrap;
      gap: 10px;
      margin-bottom: 12px;
    }
    button {
      padding: 11px 16px;
      border-radius: 9px;
      border: none;
      font-weight: 700;
      font-size: 0.9rem;
      cursor: pointer;
    }
    .gold {
      background: var(--gold);
      color: #0c0e12;
    }
    .gold:hover {
      background: var(--gold-hover);
    }
    .dark {
      background: #222836;
      color: var(--text);
      border: 1px solid var(--border);
    }
    textarea {
      width: 100%;
      min-height: 410px;
      padding: 14px;
      border-radius: 10px;
      border: 1px solid var(--border);
      background: #090b0e;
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
      font-size: 0.88rem;
      min-height: 22px;
    }
  </style>
</head>
<body>
  <div class="card">
    <h1>محمّل GatewayRepository (من .html إلى .kt)</h1>
    <p class="hint">حمّل الملف بصيغة .html ثم غيّر الامتداد من .html إلى .kt مباشرة لتفادي أخطاء النسخ واللصق على الموبايل.</p>

    <div class="row">
      <div>
        <label for="scopeField">النطاق / المسار المستهدف</label>
        <input type="text" id="scopeField" value="app/src/main/java/com/sh7namax/control/data/GatewayRepository.kt" />
      </div>
      <div>
        <label for="nameField">اسم الملف عند التحميل (.html)</label>
        <input type="text" id="nameField" value="GatewayRepository.kt.html" />
      </div>
    </div>

    <div class="btns">
      <button type="button" class="gold" id="downloadBtn">تحميل ملف (.html)</button>
      <button type="button" class="dark" id="copyBtn">نسخ الكود بالكامل</button>
    </div>

    <textarea id="codeArea" spellcheck="false"></textarea>
    <div id="status"></div>
  </div>

  <script>
    const codeText = "package com.sh7namax.control.data\n\nimport android.content.Context\nimport android.content.SharedPreferences\nimport com.sh7namax.control.data.db.AppDatabase\nimport com.sh7namax.control.data.db.AuditLogEntity\nimport com.sh7namax.control.data.db.DepositsEntity\nimport com.sh7namax.control.data.db.IncomingMessagesEntity\nimport com.sh7namax.control.data.network.AdjustBalanceRequest\nimport com.sh7namax.control.data.network.ClientOverviewDto\nimport com.sh7namax.control.data.network.DecideDepositRequest\nimport com.sh7namax.control.data.network.IncomingPaymentMatchRequest\nimport com.sh7namax.control.data.network.NetworkClient\nimport com.sh7namax.control.data.network.RefundOrderRequest\nimport com.sh7namax.control.data.network.UpdateWalletRequest\nimport com.sh7namax.control.data.network.WalletConfigDto\nimport com.sh7namax.control.data.network.WorkerConfig\nimport com.sh7namax.control.domain.MatchResult\nimport com.sh7namax.control.domain.PaymentMatcher\nimport kotlinx.coroutines.Dispatchers\nimport kotlinx.coroutines.flow.Flow\nimport kotlinx.coroutines.flow.MutableStateFlow\nimport kotlinx.coroutines.flow.StateFlow\nimport kotlinx.coroutines.flow.asStateFlow\nimport kotlinx.coroutines.withContext\nimport org.json.JSONObject\n\ndata class DbSyncReport(\n    val depositsCount: Int,\n    val messagesCount: Int,\n    val logsCount: Int,\n    val activePendingOnServer: Int,\n    val summaryMessage: String\n)\n\nclass GatewayRepository(context: Context) {\n\n    private val appContext = context.applicationContext\n    private val db = AppDatabase.getInstance(appContext)\n    private val depositsDao = db.depositsDao()\n    private val messagesDao = db.incomingMessagesDao()\n    private val auditDao = db.auditLogDao()\n    private val api = NetworkClient.api\n\n    private val prefs: SharedPreferences =\n        appContext.getSharedPreferences(\"sh7namax_gateway_prefs\", Context.MODE_PRIVATE)\n\n    private val _walletState = MutableStateFlow(loadSavedWallet())\n    val walletState: StateFlow<WalletConfigDto> = _walletState.asStateFlow()\n\n    private val _walletsMapState = MutableStateFlow(loadSavedWalletsMap())\n    val walletsMapState: StateFlow<Map<String, String>> = _walletsMapState.asStateFlow()\n\n    private val _autoApproveEnabled = MutableStateFlow(prefs.getBoolean(\"auto_approve\", true))\n    val autoApproveEnabled: StateFlow<Boolean> = _autoApproveEnabled.asStateFlow()\n\n    val pendingDeposits: Flow<List<DepositsEntity>> = depositsDao.observePendingDeposits()\n    val historyDeposits: Flow<List<DepositsEntity>> = depositsDao.observeHistoryDeposits()\n    val incomingMessages: Flow<List<IncomingMessagesEntity>> = messagesDao.observeMessages()\n    val auditLogs: Flow<List<AuditLogEntity>> = auditDao.observeLogs()\n\n    private fun defaultWalletsMap(): MutableMap<String, String> = mutableMapOf(\n        \"vodafone\" to \"01016594873\",\n        \"instapay\" to \"01016951659\",\n        \"orange\" to \"01016594873\",\n        \"etisalat\" to \"01016594873\",\n        \"we\" to \"01016594873\"\n    )\n\n    private fun loadSavedWalletsMap(): Map<String, String> {\n        val map = defaultWalletsMap()\n        val jsonStr = prefs.getString(\"wallets_map_json\", null)\n        if (!jsonStr.isNullOrBlank()) {\n            runCatching {\n                val obj = JSONObject(jsonStr)\n                val keys = obj.keys()\n                while (keys.hasNext()) {\n                    val key = keys.next()\n                    val valStr = obj.optString(key, \"\").trim()\n                    if (valStr.isNotEmpty()) {\n                        map[key] = valStr\n                    }\n                }\n            }\n        }\n        return map\n    }\n\n    private fun persistWalletsMap(map: Map<String, String>) {\n        val obj = JSONObject()\n        for ((k, v) in map) {\n            obj.put(k, v)\n        }\n        prefs.edit().putString(\"wallets_map_json\", obj.toString()).apply()\n        _walletsMapState.value = map.toMap()\n    }\n\n    private fun loadSavedWallet(): WalletConfigDto {\n        val map = loadSavedWalletsMap()\n        val prov = prefs.getString(\"wallet_provider\", \"vodafone\") ?: \"vodafone\"\n        val lbl = prefs.getString(\"wallet_label\", \"\u0641\u0648\u062f\u0627\u0641\u0648\u0646 \u0643\u0627\u0634\") ?: \"\u0641\u0648\u062f\u0627\u0641\u0648\u0646 \u0643\u0627\u0634\"\n        val num = prefs.getString(\"wallet_number\", map[prov] ?: \"01016594873\") ?: \"01016594873\"\n        val note = prefs.getString(\"wallet_note\", \"\") ?: \"\"\n        return WalletConfigDto(\n            provider = prov,\n            providerLabel = lbl,\n            walletNumber = num,\n            note = note,\n            wallets = map\n        )\n    }\n\n    private fun saveWalletLocal(wallet: WalletConfigDto, extraWallets: Map<String, String>? = null) {\n        val map = loadSavedWalletsMap().toMutableMap()\n        wallet.wallets?.forEach { (k, v) -> if (v.isNotBlank()) map[k] = v.trim() }\n        extraWallets?.forEach { (k, v) -> if (v.isNotBlank()) map[k] = v.trim() }\n\n        val prov = (wallet.provider ?: \"vodafone\").trim()\n        val num = (wallet.walletNumber ?: map[prov] ?: \"\").trim()\n        if (num.isNotBlank()) {\n            map[prov] = num\n        }\n\n        val lbl = (wallet.providerLabel ?: \"\u0641\u0648\u062f\u0627\u0641\u0648\u0646 \u0643\u0627\u0634\").trim()\n        val note = (wallet.note ?: \"\").trim()\n\n        prefs.edit()\n            .putString(\"wallet_provider\", prov)\n            .putString(\"wallet_label\", lbl)\n            .putString(\"wallet_number\", num)\n            .putString(\"wallet_note\", note)\n            .apply()\n        persistWalletsMap(map)\n\n        _walletState.value = WalletConfigDto(\n            provider = prov,\n            providerLabel = lbl,\n            walletNumber = num,\n            note = note,\n            wallets = map,\n            updatedAt = wallet.updatedAt\n        )\n    }\n\n    fun setAutoApprove(enabled: Boolean) {\n        prefs.edit().putBoolean(\"auto_approve\", enabled).apply()\n        _autoApproveEnabled.value = enabled\n    }\n\n    fun isValidEgyptianWallet(phone: String): Boolean {\n        val clean = PaymentMatcher.normalizeArabicDigits(phone).trim()\n        return clean.matches(Regex(\"\"\"^01[0125]\\d{8}$\"\"\"))\n    }\n\n    suspend fun logAction(action: String, details: String) = withContext(Dispatchers.IO) {\n        auditDao.insertLog(\n            AuditLogEntity(\n                action = action,\n                details = details,\n                timestamp = System.currentTimeMillis()\n            )\n        )\n    }\n\n    suspend fun refreshPendingAndWallet(): Result<Int> = withContext(Dispatchers.IO) {\n        try {\n            val response = api.getPendingDeposits(\n                adminKey = WorkerConfig.ADMIN_KEY,\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (response.ok != true) {\n                val errMsg = response.message ?: \"\u0641\u0634\u0644 \u062c\u0644\u0628 \u0627\u0644\u0628\u064a\u0627\u0646\u0627\u062a \u0645\u0646 \u0627\u0644\u062e\u0627\u062f\u0645\"\n                logAction(\"error\", \"\u062c\u0644\u0628 \u0627\u0644\u0645\u0639\u0644\u0642 \u0641\u0634\u0644: $errMsg\")\n                return@withContext Result.failure(Exception(errMsg))\n            }\n\n            response.wallet?.let { remoteWallet ->\n                if (!remoteWallet.walletNumber.isNullOrBlank() || !remoteWallet.wallets.isNullOrEmpty() || !response.wallets.isNullOrEmpty()) {\n                    saveWalletLocal(remoteWallet, response.wallets)\n                }\n            }\n\n            val list = response.deposits.orEmpty()\n            val entities = list.map { dto ->\n                DepositsEntity(\n                    reqId = dto.reqId,\n                    userId = dto.userId.orEmpty(),\n                    username = dto.username.orEmpty(),\n                    senderWallet = dto.senderWallet.orEmpty(),\n                    receivingWallet = dto.receivingWallet.orEmpty(),\n                    method = dto.method.orEmpty(),\n                    netAmount = dto.resolvedNet(),\n                    paidAmount = dto.resolvedPaid(),\n                    cashback = dto.cashback ?: 0.0,\n                    status = dto.status ?: \"pending\",\n                    createdAt = dto.createdAt ?: System.currentTimeMillis()\n                )\n            }\n\n            if (entities.isEmpty()) {\n                depositsDao.clearAllPending()\n            } else {\n                depositsDao.upsertDeposits(entities)\n                depositsDao.deleteStalePending(entities.map { it.reqId })\n            }\n\n            logAction(\"fetched_pending\", \"\u062a\u0645 \u062a\u062d\u062f\u064a\u062b ${entities.size} \u0637\u0644\u0628 \u0625\u064a\u062f\u0627\u0639 \u0645\u0639\u0644\u0642\")\n            Result.success(entities.size)\n        } catch (e: Exception) {\n            logAction(\"error\", \"\u062e\u0637\u0623 \u0634\u0628\u0643\u0629 \u0623\u062b\u0646\u0627\u0621 \u0627\u0644\u062a\u062d\u062f\u064a\u062b: ${e.message ?: \"\u063a\u064a\u0631 \u0645\u0639\u0631\u0648\u0641\"}\")\n            Result.failure(e)\n        }\n    }\n\n    suspend fun fetchClientsOverview(): Result<List<ClientOverviewDto>> = withContext(Dispatchers.IO) {\n        try {\n            val res = api.getClientsOverview(\n                adminKey = WorkerConfig.ADMIN_KEY,\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok != true) {\n                val msg = res.message ?: \"\u062a\u0639\u0630\u0631 \u062c\u0644\u0628 \u0628\u064a\u0627\u0646\u0627\u062a \u0627\u0644\u0639\u0645\u0644\u0627\u0621 \u0648\u0623\u0648\u0631\u062f\u0631\u0627\u062a\u0647\u0645\"\n                logAction(\"error\", \"\u062c\u0644\u0628 \u0627\u0644\u0639\u0645\u0644\u0627\u0621 \u0641\u0634\u0644: $msg\")\n                return@withContext Result.failure(Exception(msg))\n            }\n            val list = res.clients.orEmpty().sortedBy { it.userId }\n            Result.success(list)\n        } catch (e: Exception) {\n            logAction(\"error\", \"\u062e\u0637\u0623 \u0634\u0628\u0643\u0629 \u0623\u062b\u0646\u0627\u0621 \u062c\u0644\u0628 \u0627\u0644\u0639\u0645\u0644\u0627\u0621: ${e.message ?: \"\u063a\u064a\u0631 \u0645\u0639\u0631\u0648\u0641\"}\")\n            Result.failure(e)\n        }\n    }\n\n    suspend fun decideDeposit(\n        reqId: String,\n        approve: Boolean,\n        reason: String? = null\n    ): Result<String> = withContext(Dispatchers.IO) {\n        val decision = if (approve) \"approve\" else \"reject\"\n        val newStatus = if (approve) \"confirmed\" else \"rejected\"\n        val now = System.currentTimeMillis()\n\n        depositsDao.updateDepositDecision(\n            reqId = reqId,\n            status = newStatus,\n            decidedBy = \"manual_apk\",\n            decidedAt = now\n        )\n\n        return@withContext try {\n            val res = api.decideDeposit(\n                body = DecideDepositRequest(\n                    action = \"admin_decide_deposit\",\n                    adminKey = WorkerConfig.ADMIN_KEY,\n                    reqId = reqId,\n                    decision = decision,\n                    reason = reason\n                ),\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok == true) {\n                val actionName = if (approve) \"manual_approve\" else \"manual_reject\"\n                val labelAr = if (approve) \"\u062a\u0623\u0643\u064a\u062f\" else \"\u0631\u0641\u0636\"\n                logAction(actionName, \"$labelAr \u0627\u0644\u0637\u0644\u0628 $reqId${if (!reason.isNullOrBlank()) \" \u2022 $reason\" else \"\"}\")\n                Result.success(res.message ?: if (approve) \"\u062a\u0645 \u062a\u0623\u0643\u064a\u062f \u0627\u0644\u0637\u0644\u0628 $reqId\" else \"\u062a\u0645 \u0631\u0641\u0636 \u0627\u0644\u0637\u0644\u0628 $reqId\")\n            } else {\n                val msg = res.message ?: \"\u062a\u0639\u0630\u0631 \u062a\u0646\u0641\u064a\u0630 \u0627\u0644\u0642\u0631\u0627\u0631 \u0639\u0644\u0649 \u0627\u0644\u062e\u0627\u062f\u0645\"\n                logAction(\"error\", \"\u0642\u0631\u0627\u0631 \u0627\u0644\u0637\u0644\u0628 $reqId \u0641\u0634\u0644: $msg\")\n                Result.failure(Exception(msg))\n            }\n        } catch (e: Exception) {\n            logAction(\"error\", \"\u062a\u0639\u0630\u0631 \u0625\u0631\u0633\u0627\u0644 \u0642\u0631\u0627\u0631 $reqId: ${e.message}\")\n            Result.failure(Exception(\"\u062a\u0645 \u0627\u0644\u062d\u0641\u0638 \u0645\u062d\u0644\u064a\u0627\u064b \u0648\u062a\u0639\u0630\u0631 \u0627\u0644\u0627\u062a\u0635\u0627\u0644 \u0628\u0627\u0644\u062e\u0627\u062f\u0645: ${e.message}\"))\n        }\n    }\n\n    suspend fun updateReceivingWallet(\n        provider: String,\n        providerLabel: String,\n        walletNumber: String,\n        note: String,\n        walletsOverride: Map<String, String>? = null\n    ): Result<String> = withContext(Dispatchers.IO) {\n        val cleanPhone = PaymentMatcher.normalizeArabicDigits(walletNumber).trim()\n        if (!isValidEgyptianWallet(cleanPhone)) {\n            return@withContext Result.failure(Exception(\"\u0631\u0642\u0645 \u0627\u0644\u0645\u062d\u0641\u0638\u0629 \u064a\u062c\u0628 \u0623\u0646 \u064a\u0643\u0648\u0646 11 \u0631\u0642\u0645\u0627\u064b \u0648\u064a\u0628\u062f\u0623 \u0628\u0640 010 \u0623\u0648 011 \u0623\u0648 012 \u0623\u0648 015\"))\n        }\n\n        val mergedMap = loadSavedWalletsMap().toMutableMap()\n        walletsOverride?.forEach { (k, v) ->\n            val cleanV = PaymentMatcher.normalizeArabicDigits(v).trim()\n            if (isValidEgyptianWallet(cleanV)) {\n                mergedMap[k] = cleanV\n            }\n        }\n        mergedMap[provider.trim()] = cleanPhone\n\n        val updatedWallet = WalletConfigDto(\n            provider = provider.trim(),\n            providerLabel = providerLabel.trim().ifEmpty { provider.trim() },\n            walletNumber = cleanPhone,\n            note = note.trim(),\n            wallets = mergedMap\n        )\n        saveWalletLocal(updatedWallet, mergedMap)\n\n        return@withContext try {\n            val res = api.updateWalletConfig(\n                body = UpdateWalletRequest(\n                    action = \"update_wallet_config\",\n                    adminKey = WorkerConfig.ADMIN_KEY,\n                    provider = updatedWallet.provider ?: \"vodafone\",\n                    providerLabel = updatedWallet.providerLabel ?: \"\u0641\u0648\u062f\u0627\u0641\u0648\u0646 \u0643\u0627\u0634\",\n                    walletNumber = cleanPhone,\n                    note = updatedWallet.note ?: \"\",\n                    wallets = mergedMap\n                ),\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok == true) {\n                res.wallet?.let { saveWalletLocal(it, res.wallets) }\n                logAction(\"wallet_updated\", \"\u062a\u062d\u062f\u064a\u062b \u0645\u062d\u0641\u0638\u0629 ${updatedWallet.providerLabel} \u0625\u0644\u0649 $cleanPhone\")\n                Result.success(res.message ?: \"\u062a\u0645 \u062d\u0641\u0638 \u0625\u0639\u062f\u0627\u062f\u0627\u062a \u0627\u0644\u0645\u062d\u0641\u0638\u0629 \u0628\u0646\u062c\u0627\u062d\")\n            } else {\n                val msg = res.message ?: \"\u0641\u0634\u0644 \u062a\u062d\u062f\u064a\u062b \u0627\u0644\u0645\u062d\u0641\u0638\u0629 \u0639\u0644\u0649 \u0627\u0644\u062e\u0627\u062f\u0645\"\n                logAction(\"error\", \"\u062a\u062d\u062f\u064a\u062b \u0627\u0644\u0645\u062d\u0641\u0638\u0629 \u0641\u0634\u0644: $msg\")\n                Result.failure(Exception(msg))\n            }\n        } catch (e: Exception) {\n            logAction(\"error\", \"\u062a\u0639\u0630\u0631 \u0625\u0631\u0633\u0627\u0644 \u0625\u0639\u062f\u0627\u062f\u0627\u062a \u0627\u0644\u0645\u062d\u0641\u0638\u0629: ${e.message}\")\n            Result.failure(Exception(\"\u062a\u0645 \u0627\u0644\u062d\u0641\u0638 \u0645\u062d\u0644\u064a\u0627\u064b \u0648\u062a\u0639\u0630\u0631 \u0627\u0644\u0627\u062a\u0635\u0627\u0644 \u0628\u0627\u0644\u062e\u0627\u062f\u0645: ${e.message}\"))\n        }\n    }\n\n    suspend fun refundClientOrder(\n        userId: String,\n        orderReqId: String,\n        amount: Double?,\n        reason: String\n    ): Result<String> = withContext(Dispatchers.IO) {\n        val cleanReason = reason.trim().ifBlank { \"\u0627\u0633\u062a\u0631\u062f\u0627\u062f \u0642\u064a\u0645\u0629 \u0627\u0644\u0641\u0627\u062a\u0648\u0631\u0629 \u0648\u0625\u0636\u0627\u0641\u062a\u0647\u0627 \u0644\u0644\u0631\u0635\u064a\u062f\" }\n        try {\n            val res = api.refundClientOrder(\n                body = RefundOrderRequest(\n                    action = \"admin_refund_order\",\n                    adminKey = WorkerConfig.ADMIN_KEY,\n                    userId = userId.trim(),\n                    orderReqId = orderReqId.trim(),\n                    amount = amount,\n                    reason = cleanReason\n                ),\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok == true) {\n                logAction(\"order_refunded\", \"\u0627\u0633\u062a\u0631\u062f\u0627\u062f \u0641\u0627\u062a\u0648\u0631\u0629 $orderReqId \u0644\u0644\u0639\u0645\u064a\u0644 $userId \u2022 \u0627\u0644\u0633\u0628\u0628: $cleanReason\")\n                Result.success(res.message ?: \"\u062a\u0645 \u0627\u0633\u062a\u0631\u062f\u0627\u062f \u0627\u0644\u0641\u0627\u062a\u0648\u0631\u0629 \u0648\u0625\u0636\u0627\u0641\u0629 \u0627\u0644\u0645\u0628\u0644\u063a \u0644\u0644\u0631\u0635\u064a\u062f\")\n            } else {\n                val msg = res.message ?: \"\u0641\u0634\u0644 \u0627\u0633\u062a\u0631\u062f\u0627\u062f \u0627\u0644\u0641\u0627\u062a\u0648\u0631\u0629\"\n                logAction(\"error\", \"\u0627\u0633\u062a\u0631\u062f\u0627\u062f \u0627\u0644\u0641\u0627\u062a\u0648\u0631\u0629 $orderReqId \u0641\u0634\u0644: $msg\")\n                Result.failure(Exception(msg))\n            }\n        } catch (e: Exception) {\n            logAction(\"error\", \"\u062e\u0637\u0623 \u0623\u062b\u0646\u0627\u0621 \u0627\u0633\u062a\u0631\u062f\u0627\u062f \u0627\u0644\u0641\u0627\u062a\u0648\u0631\u0629 $orderReqId: ${e.message}\")\n            Result.failure(Exception(\"\u062a\u0639\u0630\u0631 \u0627\u0644\u0627\u0633\u062a\u0631\u062f\u0627\u062f: ${e.message}\"))\n        }\n    }\n\n    suspend fun adjustClientBalance(\n        userId: String,\n        delta: Double,\n        reason: String\n    ): Result<String> = withContext(Dispatchers.IO) {\n        if (delta == 0.0) {\n            return@withContext Result.failure(Exception(\"\u0642\u064a\u0645\u0629 \u0627\u0644\u062a\u0639\u062f\u064a\u0644 \u064a\u062c\u0628 \u0623\u0644\u0627 \u062a\u0643\u0648\u0646 \u0635\u0641\u0631\"))\n        }\n        val cleanReason = reason.trim()\n        if (cleanReason.isEmpty()) {\n            return@withContext Result.failure(Exception(\"\u064a\u0631\u062c\u0649 \u0643\u062a\u0627\u0628\u0629 \u0633\u0628\u0628 \u062a\u0639\u062f\u064a\u0644 \u0627\u0644\u0631\u0635\u064a\u062f\"))\n        }\n\n        try {\n            val res = api.adjustClientBalance(\n                body = AdjustBalanceRequest(\n                    action = \"admin_adjust_balance\",\n                    adminKey = WorkerConfig.ADMIN_KEY,\n                    userId = userId.trim(),\n                    delta = delta,\n                    reason = cleanReason\n                ),\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok == true) {\n                val signText = if (delta > 0) \"+$delta\" else \"$delta\"\n                logAction(\"balance_adjusted\", \"\u062a\u0639\u062f\u064a\u0644 \u0631\u0635\u064a\u062f $userId \u0628\u0642\u064a\u0645\u0629 $signText \u2022 \u0627\u0644\u0633\u0628\u0628: $cleanReason\")\n                Result.success(res.message ?: \"\u062a\u0645 \u062a\u0639\u062f\u064a\u0644 \u0631\u0635\u064a\u062f \u0627\u0644\u0639\u0645\u064a\u0644 \u0648\u062a\u0633\u062c\u064a\u0644 \u0627\u0644\u0633\u0628\u0628\")\n            } else {\n                val msg = res.message ?: \"\u0641\u0634\u0644 \u062a\u0639\u062f\u064a\u0644 \u0631\u0635\u064a\u062f \u0627\u0644\u0639\u0645\u064a\u0644\"\n                logAction(\"error\", \"\u062a\u0639\u062f\u064a\u0644 \u0631\u0635\u064a\u062f $userId \u0641\u0634\u0644: $msg\")\n                Result.failure(Exception(msg))\n            }\n        } catch (e: Exception) {\n            logAction(\"error\", \"\u062e\u0637\u0623 \u0623\u062b\u0646\u0627\u0621 \u062a\u0639\u062f\u064a\u0644 \u0631\u0635\u064a\u062f $userId: ${e.message}\")\n            Result.failure(Exception(\"\u062a\u0639\u0630\u0631 \u062a\u0639\u062f\u064a\u0644 \u0627\u0644\u0631\u0635\u064a\u062f: ${e.message}\"))\n        }\n    }\n\n    suspend fun captureIncomingPayment(\n        sourceType: String,\n        senderOrPackage: String,\n        rawText: String,\n        timestamp: Long = System.currentTimeMillis()\n    ): String? = withContext(Dispatchers.IO) {\n        if (!PaymentMatcher.isFinancialAlert(senderOrPackage, rawText)) {\n            return@withContext null\n        }\n\n        val fp = PaymentMatcher.fingerprint(sourceType, senderOrPackage, rawText, timestamp)\n        if (messagesDao.findByFingerprint(fp) != null) {\n            return@withContext null\n        }\n\n        val parsed = PaymentMatcher.extractInfo(rawText)\n\n        if (!parsed.referenceCode.isNullOrBlank()) {\n            val existingMatched = messagesDao.findMatchedByReference(parsed.referenceCode)\n            if (existingMatched != null) {\n                messagesDao.insertIfNew(\n                    IncomingMessagesEntity(\n                        messageFingerprint = fp,\n                        sourceType = sourceType,\n                        senderOrPackage = senderOrPackage,\n                        rawText = rawText,\n                        extractedAmount = parsed.amount,\n                        extractedSenderPhone = parsed.senderPhone,\n                        extractedReference = parsed.referenceCode,\n                        matchStatus = \"IGNORED\",\n                        matchedReqId = existingMatched.matchedReqId,\n                        receivedAt = timestamp\n                    )\n                )\n                return@withContext \"\u062a\u0645 \u062a\u062c\u0627\u0647\u0644 \u0631\u0633\u0627\u0644\u0629 \u0645\u0643\u0631\u0631\u0629 \u0628\u0646\u0641\u0633 \u0631\u0642\u0645 \u0627\u0644\u0645\u0631\u062c\u0639 (${parsed.referenceCode})\"\n            }\n        }\n\n        val insertedId = messagesDao.insertIfNew(\n            IncomingMessagesEntity(\n                messageFingerprint = fp,\n                sourceType = sourceType,\n                senderOrPackage = senderOrPackage,\n                rawText = rawText,\n                extractedAmount = parsed.amount,\n                extractedSenderPhone = parsed.senderPhone,\n                extractedReference = parsed.referenceCode,\n                matchStatus = \"UNMATCHED\",\n                receivedAt = timestamp\n            )\n        )\n        if (insertedId <= 0L) return@withContext null\n\n        val savedMsg = messagesDao.findByFingerprint(fp) ?: return@withContext null\n        val pendingList = depositsDao.getPendingDepositsOnce()\n        val match = PaymentMatcher.findBestMatch(parsed, pendingList)\n\n        if (match != null && _autoApproveEnabled.value && parsed.amount != null) {\n            return@withContext executeAutoMatch(savedMsg, match)\n        }\n\n        return@withContext null\n    }\n\n    suspend fun manualMatchAndApprove(message: IncomingMessagesEntity, deposit: DepositsEntity): Result<String> =\n        withContext(Dispatchers.IO) {\n            val amount = message.extractedAmount ?: deposit.paidAmount\n            return@withContext try {\n                val res = api.sendIncomingPaymentMatch(\n                    body = IncomingPaymentMatchRequest(\n                        action = \"ai_incoming_payment\",\n                        adminKey = WorkerConfig.ADMIN_KEY,\n                        amount = amount,\n                        sender = message.extractedSenderPhone ?: deposit.senderWallet,\n                        reference = message.extractedReference,\n                        rawText = message.rawText\n                    ),\n                    headerKey = WorkerConfig.ADMIN_KEY\n                )\n                if (res.ok == true) {\n                    val matchedId = res.matchedReqId ?: deposit.reqId\n                    val now = System.currentTimeMillis()\n                    messagesDao.updateMatchStatus(message.id, \"MATCHED\", matchedId)\n                    depositsDao.updateDepositDecision(matchedId, \"confirmed\", \"manual_apk\", now)\n                    logAction(\"manual_approve\", \"\u0645\u0637\u0627\u0628\u0642\u0629 \u0648\u062a\u0623\u0643\u064a\u062f \u064a\u062f\u0648\u064a \u0644\u0644\u0631\u0633\u0627\u0644\u0629 #${message.id} \u0645\u0639 \u0627\u0644\u0637\u0644\u0628 $matchedId\")\n                    Result.success(\"\u062a\u0645\u062a \u0627\u0644\u0645\u0637\u0627\u0628\u0642\u0629 \u0648\u062a\u0623\u0643\u064a\u062f \u0627\u0644\u0637\u0644\u0628 $matchedId\")\n                } else {\n                    Result.failure(Exception(res.message ?: \"\u0641\u0634\u0644 \u062a\u0623\u0643\u064a\u062f \u0627\u0644\u0645\u0637\u0627\u0628\u0642\u0629\"))\n                }\n            } catch (e: Exception) {\n                Result.failure(Exception(\"\u062e\u0637\u0623 \u0623\u062b\u0646\u0627\u0621 \u0627\u0644\u0645\u0637\u0627\u0628\u0642\u0629: ${e.message}\"))\n            }\n        }\n\n    private suspend fun executeAutoMatch(message: IncomingMessagesEntity, match: MatchResult): String? {\n        val amount = message.extractedAmount ?: return null\n        return try {\n            val res = api.sendIncomingPaymentMatch(\n                body = IncomingPaymentMatchRequest(\n                    action = \"ai_incoming_payment\",\n                    adminKey = WorkerConfig.ADMIN_KEY,\n                    amount = amount,\n                    sender = message.extractedSenderPhone ?: match.deposit.senderWallet,\n                    reference = message.extractedReference,\n                    rawText = message.rawText\n                ),\n                headerKey = WorkerConfig.ADMIN_KEY\n            )\n            if (res.ok == true) {\n                val matchedId = res.matchedReqId ?: match.deposit.reqId\n                val now = System.currentTimeMillis()\n                messagesDao.updateMatchStatus(message.id, \"MATCHED\", matchedId)\n                depositsDao.updateDepositDecision(matchedId, \"confirmed\", \"ai_sms_auto\", now)\n                logAction(\"ai_auto_approve\", \"\u062a\u0623\u0643\u064a\u062f \u062a\u0644\u0642\u0627\u0626\u064a \u0644\u0644\u0637\u0644\u0628 $matchedId (${match.reason})\")\n                \"\u062a\u0623\u0643\u064a\u062f \u062a\u0644\u0642\u0627\u0626\u064a \u0644\u0644\u0637\u0644\u0628 $matchedId\"\n            } else {\n                null\n            }\n        } catch (_: Exception) {\n            null\n        }\n    }\n\n    suspend fun runDbAndSyncCheck(): DbSyncReport = withContext(Dispatchers.IO) {\n        val syncRes = refreshPendingAndWallet()\n        val serverCount = syncRes.getOrElse { -1 }\n        val depCount = depositsDao.countAll()\n        val msgCount = messagesDao.countAll()\n        val logCount = auditDao.countAll()\n\n        val summary = if (serverCount >= 0) {\n            \"\u0645\u062a\u0635\u0644 \u0648\u0645\u0632\u0627\u0645\u0646 \u2022 \u0627\u0644\u0637\u0644\u0628\u0627\u062a \u0627\u0644\u0645\u0639\u0644\u0642\u0629 \u0628\u0627\u0644\u062e\u0627\u062f\u0645: $serverCount \u2022 \u0627\u0644\u0633\u062c\u0644\u0627\u062a \u0627\u0644\u0645\u062d\u0644\u064a\u0629: $depCount \u0625\u064a\u062f\u0627\u0639 / $msgCount \u0631\u0633\u0627\u0644\u0629\"\n        } else {\n            \"\u062a\u0639\u0630\u0631 \u0627\u0644\u0627\u062a\u0635\u0627\u0644 \u0628\u0627\u0644\u062e\u0627\u062f\u0645 \u062d\u0627\u0644\u064a\u0627\u064b \u2022 \u0627\u0644\u0633\u062c\u0644\u0627\u062a \u0627\u0644\u0645\u062d\u0644\u064a\u0629: $depCount \u0625\u064a\u062f\u0627\u0639 / $msgCount \u0631\u0633\u0627\u0644\u0629 / $logCount \u0633\u062c\u0644\"\n        }\n        logAction(\"fetched_pending\", \"\u0641\u062d\u0635 \u0642\u0627\u0639\u062f\u0629 \u0627\u0644\u0628\u064a\u0627\u0646\u0627\u062a \u0648\u0627\u0644\u0645\u0632\u0627\u0645\u0646\u0629: $summary\")\n\n        DbSyncReport(\n            depositsCount = depCount,\n            messagesCount = msgCount,\n            logsCount = logCount,\n            activePendingOnServer = serverCount,\n            summaryMessage = summary\n        )\n    }\n}\n";
    const codeArea = document.getElementById("codeArea");
    const nameField = document.getElementById("nameField");
    const scopeField = document.getElementById("scopeField");
    const statusBox = document.getElementById("status");

    codeArea.value = codeText;

    document.getElementById("downloadBtn").addEventListener("click", () => {
      let fname = (nameField.value || "GatewayRepository.kt.html").trim();
      if (!fname.toLowerCase().endsWith(".html")) {
        fname = fname + ".html";
      }
      const blob = new Blob([codeArea.value], { type: "text/html;charset=utf-8" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = fname;
      document.body.appendChild(a);
      a.click();
      document.body.removeChild(a);
      URL.revokeObjectURL(url);
      statusBox.textContent = "تم تحميل " + fname + " — غيّر الامتداد من .html إلى .kt ثم ارفعه إلى: " + scopeField.value;
    });

    document.getElementById("copyBtn").addEventListener("click", async () => {
      try {
        if (navigator.clipboard && navigator.clipboard.writeText) {
          await navigator.clipboard.writeText(codeArea.value);
          statusBox.textContent = "تم نسخ الكود بالكامل.";
          return;
        }
      } catch (_) {}
      codeArea.focus();
      codeArea.select();
      codeArea.setSelectionRange(0, codeArea.value.length);
      document.execCommand("copy");
      statusBox.textContent = "تم تحديد ونسخ الكود بالكامل.";
    });
  </script>
</body>
</html>
