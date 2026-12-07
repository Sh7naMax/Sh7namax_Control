<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>محمّل GatewayViewModel الكامل (من .html إلى .kt)</title>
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
    <h1>محمّل GatewayViewModel الكامل (من .html إلى .kt)</h1>
    <p class="hint">حمّل الملف بصيغة .html ثم غيّر الامتداد من .html إلى .kt مباشرة لتفادي أخطاء النسخ واللصق على الموبايل.</p>

    <div class="row">
      <div>
        <label for="scopeField">النطاق / المسار المستهدف</label>
        <input type="text" id="scopeField" value="app/src/main/java/com/sh7namax/control/ui/GatewayViewModel.kt" />
      </div>
      <div>
        <label for="nameField">اسم الملف عند التحميل (.html)</label>
        <input type="text" id="nameField" value="GatewayViewModel.kt.html" />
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
    const codeText = "package com.sh7namax.control.ui\n\nimport android.app.Application\nimport android.content.ContentResolver\nimport android.provider.Telephony\nimport androidx.lifecycle.AndroidViewModel\nimport androidx.lifecycle.viewModelScope\nimport com.sh7namax.control.data.DbSyncReport\nimport com.sh7namax.control.data.GatewayRepository\nimport com.sh7namax.control.data.db.AuditLogEntity\nimport com.sh7namax.control.data.db.DepositsEntity\nimport com.sh7namax.control.data.db.IncomingMessagesEntity\nimport com.sh7namax.control.data.network.ClientOverviewDto\nimport com.sh7namax.control.data.network.WalletConfigDto\nimport kotlinx.coroutines.Job\nimport kotlinx.coroutines.delay\nimport kotlinx.coroutines.flow.MutableStateFlow\nimport kotlinx.coroutines.flow.SharingStarted\nimport kotlinx.coroutines.flow.StateFlow\nimport kotlinx.coroutines.flow.asStateFlow\nimport kotlinx.coroutines.flow.stateIn\nimport kotlinx.coroutines.isActive\nimport kotlinx.coroutines.launch\n\nclass GatewayViewModel(app: Application) : AndroidViewModel(app) {\n\n    private val repo = GatewayRepository(app.applicationContext)\n\n    val pendingDeposits: StateFlow<List<DepositsEntity>> = repo.pendingDeposits\n        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())\n\n    val historyDeposits: StateFlow<List<DepositsEntity>> = repo.historyDeposits\n        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())\n\n    val incomingMessages: StateFlow<List<IncomingMessagesEntity>> = repo.incomingMessages\n        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())\n\n    val auditLogs: StateFlow<List<AuditLogEntity>> = repo.auditLogs\n        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())\n\n    val walletState: StateFlow<WalletConfigDto> = repo.walletState\n    val walletsMapState: StateFlow<Map<String, String>> = repo.walletsMapState\n    val autoApproveEnabled: StateFlow<Boolean> = repo.autoApproveEnabled\n\n    private val _clientsOverview = MutableStateFlow<List<ClientOverviewDto>>(emptyList())\n    val clientsOverview: StateFlow<List<ClientOverviewDto>> = _clientsOverview.asStateFlow()\n\n    private val _isLoadingClients = MutableStateFlow(false)\n    val isLoadingClients: StateFlow<Boolean> = _isLoadingClients.asStateFlow()\n\n    private val _isRefreshing = MutableStateFlow(false)\n    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()\n\n    private val _autoRefreshEnabled = MutableStateFlow(true)\n    val autoRefreshEnabled: StateFlow<Boolean> = _autoRefreshEnabled.asStateFlow()\n\n    private val _processingIds = MutableStateFlow<Set<String>>(emptySet())\n    val processingIds: StateFlow<Set<String>> = _processingIds.asStateFlow()\n\n    private val _isSavingWallet = MutableStateFlow(false)\n    val isSavingWallet: StateFlow<Boolean> = _isSavingWallet.asStateFlow()\n\n    private val _feedbackMessage = MutableStateFlow<String?>(null)\n    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()\n\n    private val _syncReport = MutableStateFlow<DbSyncReport?>(null)\n    val syncReport: StateFlow<DbSyncReport?> = _syncReport.asStateFlow()\n\n    private var pollingJob: Job? = null\n\n    init {\n        refreshNow(silent = true)\n        refreshClientsOverview(silent = true)\n        startAutoRefresh()\n    }\n\n    fun clearFeedback() {\n        _feedbackMessage.value = null\n    }\n\n    fun setAutoRefresh(enabled: Boolean) {\n        _autoRefreshEnabled.value = enabled\n        if (enabled) {\n            startAutoRefresh()\n        } else {\n            pollingJob?.cancel()\n        }\n    }\n\n    fun setAutoApprove(enabled: Boolean) {\n        repo.setAutoApprove(enabled)\n        _feedbackMessage.value = if (enabled) {\n            \"\u062a\u0645 \u062a\u0641\u0639\u064a\u0644 \u0627\u0644\u062a\u0623\u0643\u064a\u062f \u0627\u0644\u062a\u0644\u0642\u0627\u0626\u064a \u0644\u0644\u0631\u0633\u0627\u0626\u0644 \u0627\u0644\u0645\u0637\u0627\u0628\u0642\u0629\"\n        } else {\n            \"\u062a\u0645 \u062a\u062d\u0648\u064a\u0644 \u0627\u0644\u0645\u0637\u0627\u0628\u0642\u0629 \u0625\u0644\u0649 \u0627\u0644\u0645\u0631\u0627\u062c\u0639\u0629 \u0627\u0644\u064a\u062f\u0648\u064a\u0629 \u0641\u0642\u0637\"\n        }\n    }\n\n    private fun startAutoRefresh() {\n        pollingJob?.cancel()\n        pollingJob = viewModelScope.launch {\n            while (isActive && _autoRefreshEnabled.value) {\n                delay(8000L)\n                if (_autoRefreshEnabled.value) {\n                    repo.refreshPendingAndWallet()\n                }\n            }\n        }\n    }\n\n    fun refreshNow(silent: Boolean = false) {\n        viewModelScope.launch {\n            _isRefreshing.value = true\n            val res = repo.refreshPendingAndWallet()\n            _isRefreshing.value = false\n            if (!silent) {\n                res.onSuccess { count ->\n                    _feedbackMessage.value = \"\u062a\u0645 \u062a\u062d\u062f\u064a\u062b \u0627\u0644\u0642\u0627\u0626\u0645\u0629 ($count \u0637\u0644\u0628 \u0645\u0639\u0644\u0642)\"\n                }.onFailure { err ->\n                    _feedbackMessage.value = err.message ?: \"\u062a\u0639\u0630\u0631 \u0627\u0644\u062a\u062d\u062f\u064a\u062b \u0627\u0644\u0622\u0646\"\n                }\n            }\n        }\n    }\n\n    fun refreshClientsOverview(silent: Boolean = false) {\n        viewModelScope.launch {\n            _isLoadingClients.value = true\n            val res = repo.fetchClientsOverview()\n            _isLoadingClients.value = false\n            res.onSuccess { list ->\n                _clientsOverview.value = list\n                if (!silent) {\n                    _feedbackMessage.value = \"\u062a\u0645 \u062a\u062d\u062f\u064a\u062b \u0628\u064a\u0627\u0646\u0627\u062a \u0627\u0644\u0639\u0645\u0644\u0627\u0621 (${list.size} \u062d\u0633\u0627\u0628)\"\n                }\n            }.onFailure { err ->\n                if (!silent) {\n                    _feedbackMessage.value = err.message ?: \"\u062a\u0639\u0630\u0631 \u062c\u0644\u0628 \u0628\u064a\u0627\u0646\u0627\u062a \u0627\u0644\u0639\u0645\u0644\u0627\u0621\"\n                }\n            }\n        }\n    }\n\n    fun decideDeposit(reqId: String, approve: Boolean, reason: String? = null) {\n        if (_processingIds.value.contains(reqId)) return\n        viewModelScope.launch {\n            _processingIds.value = _processingIds.value + reqId\n            val res = repo.decideDeposit(reqId, approve, reason)\n            _processingIds.value = _processingIds.value - reqId\n            res.onSuccess { msg ->\n                _feedbackMessage.value = msg\n                refreshClientsOverview(silent = true)\n            }.onFailure { err ->\n                _feedbackMessage.value = err.message ?: \"\u062a\u0639\u0630\u0631 \u062a\u0646\u0641\u064a\u0630 \u0627\u0644\u0639\u0645\u0644\u064a\u0629\"\n            }\n        }\n    }\n\n    fun updateWallet(\n        provider: String,\n        providerLabel: String,\n        walletNumber: String,\n        note: String,\n        walletsOverride: Map<String, String>? = null\n    ) {\n        viewModelScope.launch {\n            _isSavingWallet.value = true\n            val res = repo.updateReceivingWallet(provider, providerLabel, walletNumber, note, walletsOverride)\n            _isSavingWallet.value = false\n            res.onSuccess { msg ->\n                _feedbackMessage.value = msg\n            }.onFailure { err ->\n                _feedbackMessage.value = err.message ?: \"\u0641\u0634\u0644 \u062d\u0641\u0638 \u0625\u0639\u062f\u0627\u062f\u0627\u062a \u0627\u0644\u0645\u062d\u0641\u0638\u0629\"\n            }\n        }\n    }\n\n    fun refundOrder(userId: String, orderReqId: String, amount: Double?, reason: String) {\n        val key = \"$userId:$orderReqId\"\n        if (_processingIds.value.contains(key)) return\n        viewModelScope.launch {\n            _processingIds.value = _processingIds.value + key\n            val res = repo.refundClientOrder(userId, orderReqId, amount, reason)\n            _processingIds.value = _processingIds.value - key\n            res.onSuccess { msg ->\n                _feedbackMessage.value = msg\n                refreshClientsOverview(silent = true)\n            }.onFailure { err ->\n                _feedbackMessage.value = err.message ?: \"\u062a\u0639\u0630\u0631 \u0627\u0633\u062a\u0631\u062f\u0627\u062f \u0627\u0644\u0641\u0627\u062a\u0648\u0631\u0629\"\n            }\n        }\n    }\n\n    fun adjustBalance(userId: String, delta: Double, reason: String) {\n        val key = \"adj:$userId\"\n        if (_processingIds.value.contains(key)) return\n        viewModelScope.launch {\n            _processingIds.value = _processingIds.value + key\n            val res = repo.adjustClientBalance(userId, delta, reason)\n            _processingIds.value = _processingIds.value - key\n            res.onSuccess { msg ->\n                _feedbackMessage.value = msg\n                refreshClientsOverview(silent = true)\n            }.onFailure { err ->\n                _feedbackMessage.value = err.message ?: \"\u062a\u0639\u0630\u0631 \u062a\u0639\u062f\u064a\u0644 \u0627\u0644\u0631\u0635\u064a\u062f\"\n            }\n        }\n    }\n\n    fun manualMatchMessage(message: IncomingMessagesEntity, deposit: DepositsEntity) {\n        viewModelScope.launch {\n            val res = repo.manualMatchAndApprove(message, deposit)\n            res.onSuccess { msg ->\n                _feedbackMessage.value = msg\n                refreshClientsOverview(silent = true)\n            }.onFailure { err ->\n                _feedbackMessage.value = err.message ?: \"\u0641\u0634\u0644\u062a \u0627\u0644\u0645\u0637\u0627\u0628\u0642\u0629 \u0627\u0644\u064a\u062f\u0648\u064a\u0629\"\n            }\n        }\n    }\n\n    fun runDbAndSyncCheck() {\n        viewModelScope.launch {\n            _isRefreshing.value = true\n            val report = repo.runDbAndSyncCheck()\n            _syncReport.value = report\n            _isRefreshing.value = false\n            _feedbackMessage.value = report.summaryMessage\n            refreshClientsOverview(silent = true)\n        }\n    }\n\n    fun scanRecentSmsInbox(resolver: ContentResolver) {\n        viewModelScope.launch {\n            var scanned = 0\n            try {\n                val cursor = resolver.query(\n                    Telephony.Sms.Inbox.CONTENT_URI,\n                    arrayOf(\n                        Telephony.Sms.ADDRESS,\n                        Telephony.Sms.BODY,\n                        Telephony.Sms.DATE\n                    ),\n                    null,\n                    null,\n                    \"${Telephony.Sms.DATE} DESC LIMIT 40\"\n                )\n                cursor?.use {\n                    val addrIdx = it.getColumnIndex(Telephony.Sms.ADDRESS)\n                    val bodyIdx = it.getColumnIndex(Telephony.Sms.BODY)\n                    val dateIdx = it.getColumnIndex(Telephony.Sms.DATE)\n                    while (it.moveToNext()) {\n                        val address = if (addrIdx >= 0) it.getString(addrIdx).orEmpty() else \"\"\n                        val body = if (bodyIdx >= 0) it.getString(bodyIdx).orEmpty() else \"\"\n                        val date = if (dateIdx >= 0) it.getLong(dateIdx) else System.currentTimeMillis()\n                        if (body.isNotBlank()) {\n                            repo.captureIncomingPayment(\"SMS\", address.ifBlank { \"SMS_INBOX\" }, body, date)\n                            scanned++\n                        }\n                    }\n                }\n                _feedbackMessage.value = \"\u062a\u0645 \u0641\u062d\u0635 \u0623\u062d\u062f\u062b $scanned \u0631\u0633\u0627\u0644\u0629 SMS\"\n                refreshClientsOverview(silent = true)\n            } catch (e: Exception) {\n                _feedbackMessage.value = \"\u062a\u0639\u0630\u0631 \u0642\u0631\u0627\u0621\u0629 \u0635\u0646\u062f\u0648\u0642 SMS: ${e.message}\"\n            }\n        }\n    }\n}\n";
    const codeArea = document.getElementById("codeArea");
    const nameField = document.getElementById("nameField");
    const scopeField = document.getElementById("scopeField");
    const statusBox = document.getElementById("status");

    codeArea.value = codeText;

    document.getElementById("downloadBtn").addEventListener("click", () => {
      let fname = (nameField.value || "GatewayViewModel.kt.html").trim();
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
