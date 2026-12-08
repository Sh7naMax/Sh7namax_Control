package com.sh7namax.control.ui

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val walletsMapState = repo.walletsMapState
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
        // المفتاح لازم يكون فريد لكل فاتورة عشان ميتعطلش استرداد فاتورة تانية
        val key = "refund:$userId:$orderReqId"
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
                // قراءة الـ SMS وتخزينها بتتم على thread الـ IO مش على الـ Main thread
                withContext(Dispatchers.IO) {
                    val cursor = resolver.query(
                        Telephony.Sms.Inbox.CONTENT_URI,
                        arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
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
                }
                _feedbackMessage.value = "تم فحص أحدث $scanned رسالة SMS"
                refreshClientsOverview(silent = true)
            } catch (e: Exception) {
                _feedbackMessage.value = "تعذر قراءة صندوق SMS: ${e.message}"
            }
        }
    }
}
