<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>محمّل GatewayViewModel المضبوط (من .html إلى .kt)</title>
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
    <h1>محمّل GatewayViewModel المضبوط (من .html إلى .kt)</h1>
    <p class="hint">حمّل الملف بصيغة .html ثم غيّر الامتداد من .html إلى .kt مباشرة.</p>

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

  <script id="ktSource" type="text/plain">package com.sh7namax.control.ui

import android.app.Application
import android.content.ContentResolver
import android.provider.Telephony
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sh7namax.control.data.DbSyncReport
import com.sh7namax.control.data.GatewayRepository
import com.sh7namax.control.data.db.AuditLogEntity
import com.sh7namax.control.data.db.DepositsEntity
import com.sh7namax.control.data.db.IncomingMessagesEntity
import com.sh7namax.control.data.network.ClientOverviewDto
import com.sh7namax.control.data.network.WalletConfigDto
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GatewayViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = GatewayRepository(app.applicationContext)

    val pendingDeposits: StateFlow<List<DepositsEntity>> = repo.pendingDeposits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historyDeposits: StateFlow<List<DepositsEntity>> = repo.historyDeposits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val incomingMessages: StateFlow<List<IncomingMessagesEntity>> = repo.incomingMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repo.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val walletState: StateFlow<WalletConfigDto> = repo.walletState
    val walletsMapState: StateFlow<Map<String, String>> = repo.walletsMapState
    val autoApproveEnabled: StateFlow<Boolean> = repo.autoApproveEnabled

    private val _clientsOverview = MutableStateFlow<List<ClientOverviewDto>>(emptyList())
    val clientsOverview: StateFlow<List<ClientOverviewDto>> = _clientsOverview.asStateFlow()

    private val _isLoadingClients = MutableStateFlow(false)
    val isLoadingClients: StateFlow<Boolean> = _isLoadingClients.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _autoRefreshEnabled = MutableStateFlow(true)
    val autoRefreshEnabled: StateFlow<Boolean> = _autoRefreshEnabled.asStateFlow()

    private val _processingIds = MutableStateFlow<Set<String>>(emptySet())
    val processingIds: StateFlow<Set<String>> = _processingIds.asStateFlow()

    private val _isSavingWallet = MutableStateFlow(false)
    val isSavingWallet: StateFlow<Boolean> = _isSavingWallet.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _syncReport = MutableStateFlow<DbSyncReport?>(null)
    val syncReport: StateFlow<DbSyncReport?> = _syncReport.asStateFlow()

    private var pollingJob: Job? = null

    init {
        refreshNow(silent = true)
        refreshClientsOverview(silent = true)
        startAutoRefresh()
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun setAutoRefresh(enabled: Boolean) {
        _autoRefreshEnabled.value = enabled
        if (enabled) {
            startAutoRefresh()
        } else {
            pollingJob?.cancel()
        }
    }

    fun setAutoApprove(enabled: Boolean) {
        repo.setAutoApprove(enabled)
        _feedbackMessage.value = if (enabled) {
            "تم تفعيل التأكيد التلقائي للرسائل المطابقة"
        } else {
            "تم تحويل المطابقة إلى المراجعة اليدوية فقط"
        }
    }

    private fun startAutoRefresh() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive && _autoRefreshEnabled.value) {
                delay(8000L)
                if (_autoRefreshEnabled.value) {
                    repo.refreshPendingAndWallet()
                }
            }
        }
    }

    fun refreshNow(silent: Boolean = false) {
        viewModelScope.launch {
            _isRefreshing.value = true
            val res = repo.refreshPendingAndWallet()
            _isRefreshing.value = false
            if (!silent) {
                res.onSuccess { count ->
                    _feedbackMessage.value = "تم تحديث القائمة ($count طلب معلق)"
                }.onFailure { err ->
                    _feedbackMessage.value = err.message ?: "تعذر التحديث الآن"
                }
            }
        }
    }

    fun refreshClientsOverview(silent: Boolean = false) {
        viewModelScope.launch {
            _isLoadingClients.value = true
            val res = repo.fetchClientsOverview()
            _isLoadingClients.value = false
            res.onSuccess { list ->
                _clientsOverview.value = list
                if (!silent) {
                    _feedbackMessage.value = "تم تحديث بيانات العملاء (${list.size} حساب)"
                }
            }.onFailure { err ->
                if (!silent) {
                    _feedbackMessage.value = err.message ?: "تعذر جلب بيانات العملاء"
                }
            }
        }
    }

    fun decideDeposit(reqId: String, approve: Boolean, reason: String? = null) {
        if (_processingIds.value.contains(reqId)) return
        viewModelScope.launch {
            _processingIds.value = _processingIds.value + reqId
            val res = repo.decideDeposit(reqId, approve, reason)
            _processingIds.value = _processingIds.value - reqId
            res.onSuccess { msg ->
                _feedbackMessage.value = msg
                refreshClientsOverview(silent = true)
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "تعذر تنفيذ العملية"
            }
        }
    }

    fun updateWallet(
        provider: String,
        providerLabel: String,
        walletNumber: String,
        note: String,
        walletsOverride: Map<String, String>? = null
    ) {
        viewModelScope.launch {
            _isSavingWallet.value = true
            val res = repo.updateReceivingWallet(provider, providerLabel, walletNumber, note, walletsOverride)
            _isSavingWallet.value = false
            res.onSuccess { msg ->
                _feedbackMessage.value = msg
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "فشل حفظ إعدادات المحفظة"
            }
        }
    }

    fun refundOrder(userId: String, orderReqId: String, amount: Double?, reason: String) {
        val key = "$userId:$orderReqId"
        if (_processingIds.value.contains(key)) return
        viewModelScope.launch {
            _processingIds.value = _processingIds.value + key
            val res = repo.refundClientOrder(userId, orderReqId, amount, reason)
            _processingIds.value = _processingIds.value - key
            res.onSuccess { msg ->
                _feedbackMessage.value = msg
                refreshClientsOverview(silent = true)
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "تعذر استرداد الفاتورة"
            }
        }
    }

    fun adjustBalance(userId: String, delta: Double, reason: String) {
        val key = "adj:$userId"
        if (_processingIds.value.contains(key)) return
        viewModelScope.launch {
            _processingIds.value = _processingIds.value + key
            val res = repo.adjustClientBalance(userId, delta, reason)
            _processingIds.value = _processingIds.value - key
            res.onSuccess { msg ->
                _feedbackMessage.value = msg
                refreshClientsOverview(silent = true)
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "تعذر تعديل الرصيد"
            }
        }
    }

    fun manualMatchMessage(message: IncomingMessagesEntity, deposit: DepositsEntity) {
        viewModelScope.launch {
            val res = repo.manualMatchAndApprove(message, deposit)
            res.onSuccess { msg ->
                _feedbackMessage.value = msg
                refreshClientsOverview(silent = true)
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "فشلت المطابقة اليدوية"
            }
        }
    }

    fun runDbAndSyncCheck() {
        viewModelScope.launch {
            _isRefreshing.value = true
            val report = repo.runDbAndSyncCheck()
            _syncReport.value = report
            _isRefreshing.value = false
            _feedbackMessage.value = report.summaryMessage
            refreshClientsOverview(silent = true)
        }
    }

    fun scanRecentSmsInbox(resolver: ContentResolver) {
        viewModelScope.launch {
            var scanned = 0
            try {
                val cursor = resolver.query(
                    Telephony.Sms.Inbox.CONTENT_URI,
                    arrayOf(
                        Telephony.Sms.ADDRESS,
                        Telephony.Sms.BODY,
                        Telephony.Sms.DATE
                    ),
                    null,
                    null,
                    "${Telephony.Sms.DATE} DESC LIMIT 40"
                )
                cursor?.use {
                    val addrIdx = it.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIdx = it.getColumnIndex(Telephony.Sms.BODY)
                    val dateIdx = it.getColumnIndex(Telephony.Sms.DATE)
                    while (it.moveToNext()) {
                        val address = if (addrIdx >= 0) it.getString(addrIdx).orEmpty() else ""
                        val body = if (bodyIdx >= 0) it.getString(bodyIdx).orEmpty() else ""
                        val date = if (dateIdx >= 0) it.getLong(dateIdx) else System.currentTimeMillis()
                        if (body.isNotBlank()) {
                            repo.captureIncomingPayment("SMS", address.ifBlank { "SMS_INBOX" }, body, date)
                            scanned++
                        }
                    }
                }
                _feedbackMessage.value = "تم فحص أحدث $scanned رسالة SMS"
                refreshClientsOverview(silent = true)
            } catch (e: Exception) {
                _feedbackMessage.value = "تعذر قراءة صندوق SMS: ${e.message}"
            }
        }
    }
}
</script>
  <script>
    const codeArea = document.getElementById("codeArea");
    const nameField = document.getElementById("nameField");
    const scopeField = document.getElementById("scopeField");
    const statusBox = document.getElementById("status");

    codeArea.value = document.getElementById("ktSource").textContent;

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
