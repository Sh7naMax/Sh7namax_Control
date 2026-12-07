<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>أداة تحميل ونسخ كود GatewayViewModel</title>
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
    <h1>أداة تحميل ونسخ كود GatewayViewModel</h1>
    <p class="hint">عدّل المسار أو اسم الملف لأي صيغة تريدها (مثل .kt أو .java أو .txt)، ثم انسخ الكود أو حمّل الملف مباشرة.</p>

    <div class="controls">
      <div>
        <label for="targetPath">مسار الهدف في المستودع (قابل للتعديل)</label>
        <input type="text" id="targetPath" value="app/src/main/java/com/sh7namax/control/ui/GatewayViewModel.kt" />
      </div>
      <div>
        <label for="fileName">اسم الملف عند التحميل (مثلاً GatewayRepository.kt أو GatewayRepository.java)</label>
        <input type="text" id="fileName" value="GatewayViewModel.kt" />
      </div>
    </div>

    <div class="btns">
      <button type="button" class="btn-primary" id="copyBtn">نسخ الكود بالكامل</button>
      <button type="button" class="btn-secondary" id="downloadBtn">تحميل الملف بالاسم المحدد</button>
    </div>

    <textarea id="codeArea" spellcheck="false">package com.sh7namax.control.ui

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

    val pendingDeposits: StateFlow&lt;List&lt;DepositsEntity&gt;&gt; = repo.pendingDeposits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historyDeposits: StateFlow&lt;List&lt;DepositsEntity&gt;&gt; = repo.historyDeposits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val incomingMessages: StateFlow&lt;List&lt;IncomingMessagesEntity&gt;&gt; = repo.incomingMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow&lt;List&lt;AuditLogEntity&gt;&gt; = repo.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val walletState: StateFlow&lt;WalletConfigDto&gt; = repo.walletState
    val walletsMapState: StateFlow&lt;Map&lt;String, String&gt;&gt; = repo.walletsMapState
    val autoApproveEnabled: StateFlow&lt;Boolean&gt; = repo.autoApproveEnabled

    private val _clientsOverview = MutableStateFlow&lt;List&lt;ClientOverviewDto&gt;&gt;(emptyList())
    val clientsOverview: StateFlow&lt;List&lt;ClientOverviewDto&gt;&gt; = _clientsOverview.asStateFlow()

    private val _isLoadingClients = MutableStateFlow(false)
    val isLoadingClients: StateFlow&lt;Boolean&gt; = _isLoadingClients.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow&lt;Boolean&gt; = _isRefreshing.asStateFlow()

    private val _autoRefreshEnabled = MutableStateFlow(true)
    val autoRefreshEnabled: StateFlow&lt;Boolean&gt; = _autoRefreshEnabled.asStateFlow()

    private val _processingIds = MutableStateFlow&lt;Set&lt;String&gt;&gt;(emptySet())
    val processingIds: StateFlow&lt;Set&lt;String&gt;&gt; = _processingIds.asStateFlow()

    private val _isSavingWallet = MutableStateFlow(false)
    val isSavingWallet: StateFlow&lt;Boolean&gt; = _isSavingWallet.asStateFlow()

    private val _feedbackMessage = MutableStateFlow&lt;String?&gt;(null)
    val feedbackMessage: StateFlow&lt;String?&gt; = _feedbackMessage.asStateFlow()

    private val _syncReport = MutableStateFlow&lt;DbSyncReport?&gt;(null)
    val syncReport: StateFlow&lt;DbSyncReport?&gt; = _syncReport.asStateFlow()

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
            &quot;تم تفعيل التأكيد التلقائي للرسائل المطابقة&quot;
        } else {
            &quot;تم تحويل المطابقة إلى المراجعة اليدوية فقط&quot;
        }
    }

    private fun startAutoRefresh() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive &amp;&amp; _autoRefreshEnabled.value) {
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
                res.onSuccess { count -&gt;
                    _feedbackMessage.value = &quot;تم تحديث القائمة ($count طلب معلق)&quot;
                }.onFailure { err -&gt;
                    _feedbackMessage.value = err.message ?: &quot;تعذر التحديث الآن&quot;
                }
            }
        }
    }

    fun refreshClientsOverview(silent: Boolean = false) {
        viewModelScope.launch {
            _isLoadingClients.value = true
            val res = repo.fetchClientsOverview()
            _isLoadingClients.value = false
            res.onSuccess { list -&gt;
                _clientsOverview.value = list
                if (!silent) {
                    _feedbackMessage.value = &quot;تم تحديث بيانات العملاء (${list.size} حساب)&quot;
                }
            }.onFailure { err -&gt;
                if (!silent) {
                    _feedbackMessage.value = err.message ?: &quot;تعذر جلب بيانات العملاء&quot;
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
            res.onSuccess { msg -&gt;
                _feedbackMessage.value = msg
                refreshClientsOverview(silent = true)
            }.onFailure { err -&gt;
                _feedbackMessage.value = err.message ?: &quot;تعذر تنفيذ العملية&quot;
            }
        }
    }

    fun updateWallet(
        provider: String,
        providerLabel: String,
        walletNumber: String,
        note: String,
        walletsOverride: Map&lt;String, String&gt;? = null
    ) {
        viewModelScope.launch {
            _isSavingWallet.value = true
            val res = repo.updateReceivingWallet(provider, providerLabel, walletNumber, note, walletsOverride)
            _isSavingWallet.value = false
            res.onSuccess { msg -&gt;
                _feedbackMessage.value = msg
            }.onFailure { err -&gt;
                _feedbackMessage.value = err.message ?: &quot;فشل حفظ إعدادات المحفظة&quot;
            }
        }
    }

    fun refundOrder(userId: String, orderReqId: String, amount: Double?, reason: String) {
        val key = &quot;$userId:$orderReqId&quot;
        if (_processingIds.value.contains(key)) return
        viewModelScope.launch {
            _processingIds.value = _processingIds.value + key
            val res = repo.refundClientOrder(userId, orderReqId, amount, reason)
            _processingIds.value = _processingIds.value - key
            res.onSuccess { msg -&gt;
                _feedbackMessage.value = msg
                refreshClientsOverview(silent = true)
            }.onFailure { err -&gt;
                _feedbackMessage.value = err.message ?: &quot;تعذر استرداد الفاتورة&quot;
            }
        }
    }

    fun adjustBalance(userId: String, delta: Double, reason: String) {
        val key = &quot;adj:$userId&quot;
        if (_processingIds.value.contains(key)) return
        viewModelScope.launch {
            _processingIds.value = _processingIds.value + key
            val res = repo.adjustClientBalance(userId, delta, reason)
            _processingIds.value = _processingIds.value - key
            res.onSuccess { msg -&gt;
                _feedbackMessage.value = msg
                refreshClientsOverview(silent = true)
            }.onFailure { err -&gt;
                _feedbackMessage.value = err.message ?: &quot;تعذر تعديل الرصيد&quot;
            }
        }
    }

    fun manualMatchMessage(message: IncomingMessagesEntity, deposit: DepositsEntity) {
        viewModelScope.launch {
            val res = repo.manualMatchAndApprove(message, deposit)
            res.onSuccess { msg -&gt;
                _feedbackMessage.value = msg
                refreshClientsOverview(silent = true)
            }.onFailure { err -&gt;
                _feedbackMessage.value = err.message ?: &quot;فشلت المطابقة اليدوية&quot;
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
                    &quot;${Telephony.Sms.DATE} DESC LIMIT 40&quot;
                )
                cursor?.use {
                    val addrIdx = it.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIdx = it.getColumnIndex(Telephony.Sms.BODY)
                    val dateIdx = it.getColumnIndex(Telephony.Sms.DATE)
                    while (it.moveToNext()) {
                        val address = if (addrIdx &gt;= 0) it.getString(addrIdx).orEmpty() else &quot;&quot;
                        val body = if (bodyIdx &gt;= 0) it.getString(bodyIdx).orEmpty() else &quot;&quot;
                        val date = if (dateIdx &gt;= 0) it.getLong(dateIdx) else System.currentTimeMillis()
                        if (body.isNotBlank()) {
                            repo.captureIncomingPayment(&quot;SMS&quot;, address.ifBlank { &quot;SMS_INBOX&quot; }, body, date)
                            scanned++
                        }
                    }
                }
                _feedbackMessage.value = &quot;تم فحص أحدث $scanned رسالة SMS&quot;
                refreshClientsOverview(silent = true)
            } catch (e: Exception) {
                _feedbackMessage.value = &quot;تعذر قراءة صندوق SMS: ${e.message}&quot;
            }
        }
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
