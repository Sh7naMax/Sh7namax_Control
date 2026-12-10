package com.sh7namax.admin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sh7namax.admin.network.*

@Composable
fun MainAdminScreen(
    workerUrl: String,
    onWorkerUrlChange: (String) -> Unit,
    adminKey: String,
    onAdminKeyChange: (String) -> Unit,
    siteUrl: String,
    onSiteUrlChange: (String) -> Unit,
    snapshot: AdminSnapshot,
    isLoading: Boolean,
    statusBanner: String,
    onRefresh: () -> Unit,
    onResolveOrder: (reqId: String, decision: String, replyText: String?, amount: Double?) -> Unit,
    onAdjustBalance: (userId: String, mode: String, amount: Double, note: String) -> Unit,
    onCreateAccount: (username: String, password: String, balance: Double) -> Unit,
    onSaveConfig: (SiteConfig) -> Unit,
    onBindSiteKeys: (targetSiteUrl: String, label: String, key: String, role: String, permissions: List<String>) -> Unit,
    onSaveWallets: (Map<String, String>) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("الإشعارات", "العملاء", "المتغيرات", "السجلات", "الاتصال والمفاتيح", "المحافظ")

    val canExecute = snapshot.link.allConnected || !snapshot.config.requireStrictTripleLink
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "لوحة تحكم شحنة ماكس (APK)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Button(onClick = onRefresh, enabled = !isLoading) {
                Text(if (isLoading) "..." else "تحديث")
            }
        }

        if (!snapshot.link.allConnected) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(
                    text = "تنبيه الاتصال الثلاثي: الموقع=${if (snapshot.link.client.online) "متصل" else "منقطع"} | الوركر=${if (snapshot.link.worker.online) "متصل" else "منقطع"} | APK=${if (snapshot.link.apk.online) "متصل" else "منقطع"}",
                    modifier = Modifier.padding(10.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        if (statusBanner.isNotBlank()) {
            Text(text = statusBanner, style = MaterialTheme.typography.bodySmall)
        }

        ScrollableTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title) }
                )
            }
        }

        when (selectedTab) {
            0 -> OrdersNotificationTab(
                orders = snapshot.queue,
                canExecute = canExecute,
                onResolveOrder = onResolveOrder
            )
            1 -> CustomersAccountsTab(
                accounts = snapshot.accounts,
                canExecute = canExecute,
                onAdjustBalance = onAdjustBalance,
                onCreateAccount = onCreateAccount,
                onExport = { shareExport(context, snapshot) }
            )
            2 -> ConfigVariablesTab(
                initialConfig = snapshot.config,
                canExecute = canExecute,
                onSaveConfig = onSaveConfig
            )
            3 -> LedgerHistoryTab(entries = snapshot.ledger)
            4 -> TripleLinkAndKeysTab(
                workerUrl = workerUrl,
                onWorkerUrlChange = onWorkerUrlChange,
                adminKey = adminKey,
                onAdminKeyChange = onAdminKeyChange,
                siteUrl = siteUrl,
                onSiteUrlChange = onSiteUrlChange,
                link = snapshot.link,
                bindings = snapshot.bindings,
                onBindSiteKeys = onBindSiteKeys
            )
            5 -> WalletsTab(
                wallets = snapshot.wallets,
                canExecute = canExecute,
                onSaveWallets = onSaveWallets
            )
        }
    }
}

@Composable
private fun OrdersNotificationTab(
    orders: List<AdminOrderItem>,
    canExecute: Boolean,
    onResolveOrder: (String, String, String?, Double?) -> Unit
) {
    var customAmountText by remember { mutableStateOf("") }

    OutlinedTextField(
        value = customAmountText,
        onValueChange = { customAmountText = it },
        label = { Text("قيمة الفاتورة أو الباقة عند الفحص (اختياري)") },
        modifier = Modifier.fillMaxWidth()
    )

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(orders, key = { it.reqId.ifBlank { it.hashCode().toString() } }) { ord ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("طلب: ${ord.reqId} | الحالة: ${ord.status}", fontWeight = FontWeight.Bold)
                    Text("النوع: ${ord.action.ifBlank { ord.type }} | المستخدم: ${ord.username} (${ord.userId})")
                    if (ord.time.isNotBlank()) Text("الوقت: ${ord.time}", style = MaterialTheme.typography.bodySmall)
                    if (ord.details.isNotEmpty()) {
                        Text("تفاصيل الطلب كاملة:", fontWeight = FontWeight.Bold)
                        ord.details.forEach { (k, v) -> Text("$k: $v", style = MaterialTheme.typography.bodySmall) }
                    }
                    if (ord.wallet.isNotBlank() || ord.phone.isNotBlank() || ord.number.isNotBlank()) {
                        Text("البيانات: ${ord.wallet}${ord.phone}${ord.number} | المبلغ: ${if (ord.net > 0) ord.net else ord.amount}")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = canExecute && ord.status != "confirmed",
                            onClick = {
                                val amt = customAmountText.toDoubleOrNull()
                                onResolveOrder(ord.reqId, "confirmed", "تم الشحن", amt)
                            }
                        ) {
                            Text("قبول / تأكيد")
                        }
                        OutlinedButton(
                            enabled = canExecute && ord.status != "rejected",
                            onClick = {
                                onResolveOrder(ord.reqId, "rejected", "مرفوض", null)
                            }
                        ) {
                            Text("رفض")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomersAccountsTab(
    accounts: List<CustomerAccount>,
    canExecute: Boolean,
    onAdjustBalance: (String, String, Double, String) -> Unit,
    onCreateAccount: (String, String, Double) -> Unit,
    onExport: () -> Unit
) {
    var selectedUserId by remember { mutableStateOf("") }
    var adjustAmount by remember { mutableStateOf("") }
    var adjustNote by remember { mutableStateOf("") }

    var newUser by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var newInitBal by remember { mutableStateOf("0") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                Text("تصدير كل بيانات العملاء والطلبات (ملف)")
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("إنشاء حساب جديد في القاعدة", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = newUser, onValueChange = { newUser = it }, label = { Text("اسم المستخدم") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newPass, onValueChange = { newPass = it }, label = { Text("كلمة المرور") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = newInitBal, onValueChange = { newInitBal = it }, label = { Text("رصيد ابتدائي") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        enabled = canExecute && newUser.isNotBlank() && newPass.isNotBlank(),
                        onClick = {
                            val bal = newInitBal.toDoubleOrNull() ?: 0.0
                            onCreateAccount(newUser.trim(), newPass.trim(), bal)
                            newUser = ""
                            newPass = ""
                            newInitBal = "0"
                        }
                    ) {
                        Text("إضافة حساب")
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("تعديل رصيد عميل (ID: ${selectedUserId.ifBlank { "اختر عميلاً" }})", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = selectedUserId, onValueChange = { selectedUserId = it }, label = { Text("ID العميل") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = adjustAmount, onValueChange = { adjustAmount = it }, label = { Text("المبلغ") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = adjustNote, onValueChange = { adjustNote = it }, label = { Text("ملاحظة") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = canExecute && selectedUserId.isNotBlank() && (adjustAmount.toDoubleOrNull() ?: 0.0) > 0.0,
                            onClick = {
                                onAdjustBalance(selectedUserId.trim(), "add", adjustAmount.toDouble(), adjustNote)
                                adjustAmount = ""
                            }
                        ) { Text("إضافة رصيد +") }
                        OutlinedButton(
                            enabled = canExecute && selectedUserId.isNotBlank() && (adjustAmount.toDoubleOrNull() ?: 0.0) > 0.0,
                            onClick = {
                                onAdjustBalance(selectedUserId.trim(), "deduct", adjustAmount.toDouble(), adjustNote)
                                adjustAmount = ""
                            }
                        ) { Text("خصم رصيد -") }
                    }
                }
            }
        }

        items(accounts, key = { it.userId }) { acc ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("${acc.username} (${acc.userId})", fontWeight = FontWeight.Bold)
                        Text("الرصيد: ${acc.balance} | كاش باك: ${acc.cashback}")
                    }
                    Button(onClick = { selectedUserId = acc.userId }) {
                        Text("اختيار")
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfigVariablesTab(
    initialConfig: SiteConfig,
    canExecute: Boolean,
    onSaveConfig: (SiteConfig) -> Unit
) {
    var siteName by remember(initialConfig) { mutableStateOf(initialConfig.siteName) }
    var depositFee by remember(initialConfig) { mutableStateOf(initialConfig.depositFeeRate.toString()) }
    var topupFee by remember(initialConfig) { mutableStateOf(initialConfig.carrierTopupFeeRate.toString()) }
    var orderFee by remember(initialConfig) { mutableStateOf(initialConfig.orderShippingFeeRate.toString()) }
    var cashback by remember(initialConfig) { mutableStateOf(initialConfig.cashbackRate.toString()) }
    var strictLink by remember(initialConfig) { mutableStateOf(initialConfig.requireStrictTripleLink) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = siteName, onValueChange = { siteName = it }, label = { Text("اسم الموقع") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = depositFee, onValueChange = { depositFee = it }, label = { Text("نسبة الإيداع (مثال 0.02)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = topupFee, onValueChange = { topupFee = it }, label = { Text("نسبة شحن الرصيد للشركات الأربع (مثال 0.15)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = orderFee, onValueChange = { orderFee = it }, label = { Text("نسبة الأوردرات والخدمات (مثال 0.01)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = cashback, onValueChange = { cashback = it }, label = { Text("نسبة الكاش باك (مثال 0.0025)") }, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = strictLink, onCheckedChange = { strictLink = it })
                Text("إلزام الاتصال الثلاثي الكامل قبل قبول أي طلب")
            }
            Text(
                text = "ملاحظة: شحن رصيد الشركات الأربع يحدد العامل سعره وقت التنفيذ.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                enabled = canExecute,
                onClick = {
                    onSaveConfig(
                        initialConfig.copy(
                            siteName = siteName.trim().ifBlank { initialConfig.siteName },
                            depositFeeRate = depositFee.toDoubleOrNull() ?: initialConfig.depositFeeRate,
                            carrierTopupFeeRate = topupFee.toDoubleOrNull() ?: initialConfig.carrierTopupFeeRate,
                            orderShippingFeeRate = orderFee.toDoubleOrNull() ?: initialConfig.orderShippingFeeRate,
                            cashbackRate = cashback.toDoubleOrNull() ?: initialConfig.cashbackRate,
                            requireStrictTripleLink = strictLink
                        )
                    )
                }
            ) {
                Text("حفظ المتغيرات والنسب")
            }
            }
        }
    }
}

@Composable
private fun LedgerHistoryTab(entries: List<AdminOrderItem>) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(entries) { it ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("${it.reqId} • ${it.type.ifBlank { it.action }} • ${it.status}", fontWeight = FontWeight.Bold)
                    Text("المستخدم: ${it.userId} | المبلغ: ${if (it.amount > 0) it.amount else it.net}")
                    if (it.replyText.isNotBlank()) Text("الرد: ${it.replyText}")
                }
            }
        }
    }
}

@Composable
private fun TripleLinkAndKeysTab(
    workerUrl: String,
    onWorkerUrlChange: (String) -> Unit,
    adminKey: String,
    onAdminKeyChange: (String) -> Unit,
    siteUrl: String,
    onSiteUrlChange: (String) -> Unit,
    link: TripleLinkStatus,
    bindings: Map<String, SiteBindingInfo>,
    onBindSiteKeys: (String, String, String, String, List<String>) -> Unit
) {
    var bindLabel by remember { mutableStateOf("موقع فرعي") }
    var bindRole by remember { mutableStateOf("operator") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("حالة الاتصال الثلاثي (العميل / الوركر / APK)", fontWeight = FontWeight.Bold)
                    Text("العميل (الموقع): ${if (link.client.online) "متصل" else "غير متصل"}")
                    Text("السيرفر (الوركر): ${if (link.worker.online) "متصل" else "غير متصل"}")
                    Text("التطبيق (APK): ${if (link.apk.online) "متصل" else "غير متصل"}")
                    Text("جميع الأطراف متصلة: ${if (link.allConnected) "نعم" else "لا — التنفيذ متوقف"}")
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ربط الوركر واستخراج مفاتيح المواقع والتطبيقات", fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = workerUrl, onValueChange = onWorkerUrlChange, label = { Text("رابط Cloudflare Worker") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = siteUrl, onValueChange = onSiteUrlChange, label = { Text("رابط الموقع المستهدف") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = adminKey, onValueChange = onAdminKeyChange, label = { Text("مفتاح الربط / التحكم") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bindLabel, onValueChange = { bindLabel = it }, label = { Text("اسم الربط / الموظف") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = bindRole, onValueChange = { bindRole = it }, label = { Text("الدور (admin / operator / orders / customers)") }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onBindSiteKeys(siteUrl.trim(), bindLabel.trim(), adminKey.trim(), bindRole.trim(), listOf("all"))
                        }
                    ) {
                        Text("حفظ / استخراج مفتاح الربط")
                    }
                    Text("المواقع والمفاتيح المسجلة: ${bindings.size}")
                }
            }
        }
    }
}

private val WALLET_LABELS = linkedMapOf(
    "vf_cash" to "فودافون كاش",
    "instapay" to "إنستا باي",
    "or_cash" to "أورانج كاش",
    "et_cash" to "اتصالات كاش",
    "we_pay" to "WE Pay"
)

@Composable
private fun WalletsTab(
    wallets: Map<String, String>,
    canExecute: Boolean,
    onSaveWallets: (Map<String, String>) -> Unit
) {
    // الحقول بتتعاد تعبئتها بس لو المحتوى اتغير على السيرفر (مش كل 8 ثواني)
    val fields = remember(wallets) {
        val m = mutableStateMapOf<String, String>()
        WALLET_LABELS.keys.forEach { m[it] = wallets[it] ?: "" }
        wallets.forEach { (k, v) -> if (!WALLET_LABELS.containsKey(k)) m[k] = v }
        m
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                text = "أرقام المحافظ اللي بتظهر للعميل. الحقل الفاضي = المحفظة مش ظاهرة للعميل.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        items(fields.keys.toList()) { key ->
            OutlinedTextField(
                value = fields[key] ?: "",
                onValueChange = { fields[key] = it },
                label = { Text(WALLET_LABELS[key] ?: key) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Button(
                enabled = canExecute,
                onClick = { onSaveWallets(fields.toMap()) }
            ) {
                Text("حفظ المحافظ")
            }
        }
    }
}

private fun csvCell(v: String): String = "\"" + v.replace("\"", "\"\"") + "\""

private fun buildExportText(snapshot: AdminSnapshot): String {
    val sb = StringBuilder()
    sb.append("=== العملاء ===\n")
    sb.append("userId,username,balance,cashback\n")
    snapshot.accounts.forEach { a ->
        sb.append("${csvCell(a.userId)},${csvCell(a.username)},${a.balance},${a.cashback}\n")
    }
    sb.append("\n=== الطلبات ===\n")
    sb.append("reqId,userId,username,type,status,amount,net,paid,createdAt,details\n")
    (snapshot.queue + snapshot.ledger).forEach { o ->
        val det = o.details.entries.joinToString(" | ") { "${it.key}=${it.value}" }
        sb.append(
            "${csvCell(o.reqId)},${csvCell(o.userId)},${csvCell(o.username)},${csvCell(o.type.ifBlank { o.action })}," +
            "${csvCell(o.status)},${o.amount},${o.net},${o.paid},${csvCell(o.time)},${csvCell(det)}\n"
        )
    }
    return sb.toString()
}

private fun shareExport(context: android.content.Context, snapshot: AdminSnapshot) {
    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(android.content.Intent.EXTRA_SUBJECT, "بيانات شحنة ماكس")
        putExtra(android.content.Intent.EXTRA_TEXT, buildExportText(snapshot))
    }
    context.startActivity(android.content.Intent.createChooser(intent, "حفظ / مشاركة الملف"))
}
