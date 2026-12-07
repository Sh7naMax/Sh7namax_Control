package com.sh7namax.control.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sh7namax.control.data.api.WorkerRepository
import com.sh7namax.control.data.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminUiState(
    val deposits: List<Deposit> = emptyList(),
    val wallet: WalletConfig = WalletConfig(),
    val loading: Set<String> = emptySet(),
    val refreshing: Boolean = false,
    val offline: Boolean = false,
    val autoRefresh: Boolean = true,
    val message: String? = null
)

class AdminViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = WorkerRepository(app)
    private val _state = MutableStateFlow(
        AdminUiState().let {
            it.copy(deposits = repo.cached().deposits, wallet = repo.cached().wallet)
        }
    )
    val state = _state.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            while (true) {
                delay(8_000)
                if (_state.value.autoRefresh) refresh()
            }
        }
    }

    fun toggleAuto() {
        _state.update { it.copy(autoRefresh = !it.autoRefresh) }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    fun refresh() = viewModelScope.launch {
        _state.update { it.copy(refreshing = true) }
        try {
            val snapshot = repo.refresh()
            _state.update {
                it.copy(
                    deposits = snapshot.deposits,
                    wallet = snapshot.wallet,
                    offline = false,
                    refreshing = false
                )
            }
        } catch (_: Exception) {
            _state.update {
                it.copy(
                    offline = it.deposits.isNotEmpty() || it.wallet.walletNumber.isNotBlank(),
                    refreshing = false,
                    message = if (it.deposits.isEmpty()) "تعذر الاتصال بالخادم" else null
                )
            }
        }
    }

    fun decide(item: Deposit, approve: Boolean) = viewModelScope.launch {
        _state.update { it.copy(loading = it.loading + item.reqId) }
        try {
            val result = repo.decide(item.reqId, approve)
            if (!result.ok) error(result.reply ?: "تعذر تنفيذ الطلب")
            val next = _state.value.copy(
                deposits = _state.value.deposits.filterNot { it.reqId == item.reqId },
                loading = _state.value.loading - item.reqId,
                message = if (approve) "تم تأكيد التحويل بنجاح" else "تم رفض طلب التحويل"
            )
            repo.cache(CachedSnapshot(next.deposits, next.wallet))
            _state.value = next
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    loading = it.loading - item.reqId,
                    message = e.message ?: "حدث خطأ أثناء تنفيذ الطلب"
                )
            }
        }
    }

    fun updateWallet(provider: String, label: String, number: String, note: String) = viewModelScope.launch {
        _state.update { it.copy(loading = it.loading + "wallet") }
        try {
            val result = repo.updateWallet(provider, label, number, note)
            if (!result.ok) error(result.reply ?: "تعذر حفظ إعدادات المحفظة")
            val wallet = result.wallet ?: WalletConfig(provider, label, number, note)
            val next = _state.value.copy(
                wallet = wallet,
                loading = _state.value.loading - "wallet",
                message = "تم تحديث بيانات المحفظة بنجاح"
            )
            repo.cache(CachedSnapshot(next.deposits, next.wallet))
            _state.value = next
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    loading = it.loading - "wallet",
                    message = e.message ?: "تعذر حفظ إعدادات المحفظة"
                )
            }
        }
    }
}
