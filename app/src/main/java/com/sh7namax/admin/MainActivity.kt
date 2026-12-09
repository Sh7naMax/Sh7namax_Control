الحزمة com.sh7namax.admin

استيراد android.content.Context
استيراد android.os.Bundle
استيراد androidx.activity.ComponentActivity
استيراد androidx.activity.compose.setContent
استيراد androidx.compose.material3.MaterialTheme
استيراد androidx.compose.runtime.*
استيراد androidx.lifecycle.lifecycleScope
استيراد com.sh7namax.admin.network.AdminSnapshot
استيراد com.sh7namax.admin.network.SiteConfig
استيراد com.sh7namax.admin.network.WorkerApiClient
استيراد com.sh7namax.admin.ui.MainAdminScreen
استيراد kotlinx.coroutines.delay
استيراد kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("sh7namax_admin_prefs", Context.MODE_PRIVATE)
        val deviceId = prefs.getString("device_id", null) ?: run {
            val generated = "APK-" + java.util.UUID.randomUUID().toString().take(8)
            prefs.edit().putString("device_id", generated).apply()
            تم إنشاؤه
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
                        adminKeyProvider = { adminKey }،
                        siteUrlProvider = { siteUrl },
                        deviceIdProvider = { deviceId }
                    )
                }

                دالة refreshAll() {
                    lifecycleScope.launch {
                        isLoading = true
                        val next = apiClient.fetchSnapshot()
                        لقطة = التالي
                        إذا لم تكن الخطوة التالية ناجحة ولم يكن الخطأ فارغًا، {
                            statusBanner = next.error
                        } else {
                            StatusBanner = "تمت التحويل"
                        }
                        isLoading = false
                    }
                }

                LaunchedEffect(apiClient) {
                    refreshAll()
                    بينما (صحيح) {
                        تأخير (8000 لتر)
                        apiClient.sendHeartbeat()
                        val next = apiClient.fetchSnapshot()
                        إذا كان (next.ok) snapshot = next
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
                    لقطة = لقطة،
                    isLoading = isLoading,
                    statusBanner = statusBanner,
                    onRefresh = { refreshAll() },
                    onResolveOrder = { reqId, decision, replyText, amt ->
                        lifecycleScope.launch {
                            val ok = apiClient.resolveOrder(reqId, decision, replyText, amt)
                            StatusBanner = if (ok) "تم تقديم المنح الدراسية $reqId" وإلا "فشل في مواصلة التعلم"
                            refreshAll()
                        }
                    },
                    onAdjustBalance = { userId, mode, amt, note ->
                        lifecycleScope.launch {
                            val ok = apiClient.adjustBalance(userId, mode, amt, note)
                            StatusBanner = if (ok) "تم تحديث رصيد $userId" else "فشل تحديث الرصيد"
                            refreshAll()
                        }
                    },
                    onCreateAccount = { username, password, bal ->
                        lifecycleScope.launch {
                            val (ok, msg) = apiClient.createAccount(username, password, bal)
                            statusBanner = msg
                            إذا (موافق) تحديث الكل()
                        }
                    },
                    onSaveConfig = { cfg: SiteConfig ->
                        lifecycleScope.launch {
                            val ok = apiClient.updateConfig(cfg)
                            StatusBanner = if (ok) "تم حفظ الاتصال والنسب" else "فشل حفظ الاتصال"
                            refreshAll()
                        }
                    },
                    onBindSiteKeys = { targetSite, label, key, role, perms ->
                        lifecycleScope.launch {
                            val res = apiClient.saveSiteBinding(targetSite, label, key, role, perms)
                            StatusBanner = if (res?.optBoolean("ok", false) == true) "تم حفظ المفتاح الجنوبي" else "فشل حفظ المفتاح"
                            refreshAll()
                        }
                    }
                )
            }
        }
    }
}
