package com.sh7namax.admin

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.sh7namax.admin.network.AdminSnapshot
import com.sh7namax.admin.network.SiteConfig
import com.sh7namax.admin.network.WorkerApiClient
import com.sh7namax.admin.ui.MainAdminScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("sh7namax_admin_prefs", Context.MODE_PRIVATE)
        val deviceId = prefs.getString("device_id", null) ?: run {
            val generated = "APK-" + java.util.UUID.randomUUID().toString().take(8)
            prefs.edit().putString("device_id", generated).apply()
            generated
        }

        setContent {
            MaterialTheme {
                var workerUrl by remember {
                    mutableStateOf(
                        prefs.getString("worker_url", "https://yellow-mouse-aca6.alkhdry108.workers.dev/") ?: ""
                    )
                }
                var adminKey by remember {
                    mutableStateOf(prefs.getString("admin_key", "") ?: "")
                }
                var siteUrl by remember {
                    mutableStateOf(prefs.getString("site_url", "") ?: "")
                }

                var snapshot by remember { mutableStateOf(AdminSnapshot()) }
                var isLoading by remember { mutableStateOf(false) }
                var statusBanner by remember { mutableStateOf("") }

                val apiClient = remember(workerUrl, adminKey, siteUrl, deviceId) {
                    WorkerApiClient(
                        workerUrlProvider = { workerUrl },
                        adminKeyProvider = { adminKey },
                        siteUrlProvider = { siteUrl },
                        deviceIdProvider = { deviceId }
                    )
                }

                fun refreshAll() {
                    lifecycleScope.launch {
                        isLoading = true
                        val next = apiClient.fetchSnapshot()
                        snapshot = next
                        if (!next.ok && next.error.isNotBlank()) {
                            statusBanner = next.error
                        } else {
                            statusBanner = "تمت المزامنة"
                        }
                        isLoading = false
                    }
                }

                LaunchedEffect(apiClient) {
                    refreshAll()
                    while (true) {
                        delay(8000L)
                        apiClient.sendHeartbeat()
                        val next = apiClient.fetchSnapshot()
                        if (next.ok) snapshot = next
                    }
                }

                MainAdminScreen(
                    workerUrl = workerUrl,
                    onWorkerUrlChange = {
                        workerUrl = it
                        prefs.edit().putString("worker_url", it).apply()
                    },
                    adminKey = adminKey,
                    onAdminKeyChange = {
                        adminKey = it
                        prefs.edit().putString("admin_key", it).apply()
                    },
                    siteUrl = siteUrl,
                    onSiteUrlChange = {
                        siteUrl = it
                        prefs.edit().putString("site_url", it).apply()
                    },
                    snapshot = snapshot,
                    isLoading = isLoading,
                    statusBanner = statusBanner,
                    onRefresh = { refreshAll() },
                    onResolveOrder = { reqId, decision, replyText, amt ->
                        lifecycleScope.launch {
                            val ok = apiClient.resolveOrder(reqId, decision, replyText, amt)
                            statusBanner = if (ok) "تم إرسال القرار للطلب $reqId" else "فشل إرسال القرار"
                            refreshAll()
                        }
                    },
                    onAdjustBalance = { userId, mode, amt, note ->
                        lifecycleScope.launch {
                            val ok = apiClient.adjustBalance(userId, mode, amt, note)
                            statusBanner = if (ok) "تم تحديث رصيد $userId" else "فشل تحديث الرصيد"
                            refreshAll()
                        }
                    },
                    onCreateAccount = { username, password, bal ->
                        lifecycleScope.launch {
                            val (ok, msg) = apiClient.createAccount(username, password, bal)
                            statusBanner = msg
                            if (ok) refreshAll()
                        }
                    },
                    onSaveConfig = { cfg: SiteConfig ->
                        lifecycleScope.launch {
                            val ok = apiClient.updateConfig(cfg)
                            statusBanner = if (ok) "تم حفظ المتغيرات والنسب" else "فشل حفظ المتغيرات"
                            refreshAll()
                        }
                    },
                    onBindSiteKeys = { targetSite, label, key, role, perms ->
                        lifecycleScope.launch {
                            val res = apiClient.saveSiteBinding(targetSite, label, key, role, perms)
                            statusBanner = if (res?.optBoolean("ok", false) == true) "تم حفظ مفتاح الربط" else "فشل حفظ المفتاح"
                            refreshAll()
                        }
                    },
                    onSaveWallets = { wallets ->
                        lifecycleScope.launch {
                            val ok = apiClient.updateWallets(wallets)
                            statusBanner = if (ok) "تم حفظ المحافظ" else "فشل حفظ المحافظ"
                            refreshAll()
                        }
                    }
                )
            }
        }
    }
}
