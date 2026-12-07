package com.sh7namax.control

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sh7namax.control.data.db.AuditLogEntity
import com.sh7namax.control.data.db.DepositsEntity
import com.sh7namax.control.data.db.IncomingMessagesEntity
import com.sh7namax.control.data.network.ClientLedgerItemDto
import com.sh7namax.control.data.network.ClientOrderDto
import com.sh7namax.control.data.network.ClientOverviewDto
import com.sh7namax.control.data.network.WalletConfigDto
import com.sh7namax.control.ui.GatewayViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MainTab(val title: String, val icon: ImageVector) {
    PENDING("المعلقة", Icons.Default.ListAlt),
    CLIENTS("العملاء", Icons.Default.Group),
    WALLET("المحفظة", Icons.Default.AccountBalanceWallet),
    MESSAGES("الرسائل", Icons.Default.Message),
    HISTORY("السجل", Icons.Default.History),
    SETTINGS("الإعدادات", Icons.Default.Settings)
}

private data class WalletProviderOption(
    val key: String,
    val label: String,
    val defaultNumber: String
)

private val PROVIDER_OPTIONS = listOf(
    WalletProviderOption("vodafone", "فودافون كاش", "01016594873"),
    WalletProviderOption("instapay", "إنستاباي", "01016951659"),
    WalletProviderOption("orange", "أورانج كاش", "01016594873"),
    WalletProviderOption("etisalat", "اتصالات كاش", "01016594873"),
    WalletProviderOption("we", "وي باي", "01016594873")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        GatewayAppRoot()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GatewayAppRoot(vm: GatewayViewModel = viewModel()) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val pendingDeposits by vm.pendingDeposits.collectAsState()
    val historyDeposits by vm.historyDeposits.collectAsState()
    val clientsOverview by vm.clientsOverview.collectAsState()
    val isLoadingClients by vm.isLoadingClients.collectAsState()
    val incomingMessages by vm.incomingMessages.collectAsState()
    val auditLogs by vm.auditLogs.collectAsState()
    val wallet by vm.walletState.collectAsState()
    val walletsMap by vm.walletsMapState.collectAsState()
    val autoRefresh by vm.autoRefreshEnabled.collectAsState()
    val autoApprove by vm.autoApproveEnabled.collectAsState()
    val isRefreshing by vm.isRefreshing.collectAsState()
    val isSavingWallet by vm.isSavingWallet.collectAsState()
    val processingIds by vm.processingIds.collectAsState()
    val feedbackMessage by vm.feedbackMessage.collectAsState()
    val syncReport by vm.syncReport.collectAsState()

    var selectedTab by remember { mutableStateOf(MainTab.PENDING) }
    var rejectTargetDeposit by remember { mutableStateOf<DepositsEntity?>(null) }
    var matchTargetMessage by remember { mutableStateOf<IncomingMessagesEntity?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val smsGranted = grants[Manifest.permission.RECEIVE_SMS] == true ||
            grants[Manifest.permission.READ_SMS] == true
        if (smsGranted) {
            vm.scanRecentSmsInbox(context.contentResolver)
        }
    }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearFeedback()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "شحنة ماكس • بوابة التحكم",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "محفظة ${wallet.providerLabel ?: "فودافون كاش"}: ${wallet.walletNumber ?: ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (isRefreshing || isLoadingClients) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(22.dp)
                                .padding(end = 6.dp),
                            strokeWidth = 2.dp
                        )
                    }
                    IconButton(onClick = {
                        vm.refreshNow(silent = false)
                        vm.refreshClientsOverview(silent = true)
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "تحديث")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column {
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MainTab.entries.forEach { tab ->
                        val active = selectedTab == tab
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    selectedTab = tab
                                    if (tab == MainTab.CLIENTS) {
                                        vm.refreshClientsOverview(silent = true)
                                    }
                                }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                modifier = Modifier.size(20.dp),
                                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                MainTab.PENDING -> PendingDepositsTab(
                    deposits = pendingDeposits,
                    processingIds = processingIds,
                    onApprove = { dep -> vm.decideDeposit(dep.reqId, approve = true) },
                    onRejectClick = { dep -> rejectTargetDeposit = dep }
                )

                MainTab.CLIENTS -> ClientsOverviewTab(
                    clients = clientsOverview,
                    isLoading = isLoadingClients,
                    processingIds = processingIds,
                    onRefresh = { vm.refreshClientsOverview(silent = false) },
                    onRefundOrder = { userId, order, reason ->
                        vm.refundOrder(userId, order.reqId, order.amount, reason)
                    },
                    onAdjustBalance = { userId, delta, reason ->
                        vm.adjustBalance(userId, delta, reason)
                    },
                    onConfirmDelayedDeposit = { reqId, reason ->
                        vm.decideDeposit(reqId, approve = true, reason = reason)
                    }
                )

                MainTab.WALLET -> WalletConfigTab(
                    currentWallet = wallet,
                    walletsMap = walletsMap,
                    isSaving = isSavingWallet,
                    onSaveWallet = { provider, label, number, note, allMap ->
                        vm.updateWallet(provider, label, number, note, allMap)
                    }
                )

                MainTab.MESSAGES -> IncomingMessagesTab(
                    messages = incomingMessages,
                    pendingDeposits = pendingDeposits,
                    onOpenManualMatch = { msg -> matchTargetMessage = msg },
                    onScanSmsNow = {
                        val perms = mutableListOf(
                            Manifest.permission.RECEIVE_SMS,
                            Manifest.permission.READ_SMS
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            perms.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        val allGranted = perms.all {
                            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                        }
                        if (allGranted) {
                            vm.scanRecentSmsInbox(context.contentResolver)
                        } else {
                            permissionLauncher.launch(perms.toTypedArray())
                        }
                    }
                )

                MainTab.HISTORY -> HistoryAndAuditTab(
                    historyDeposits = historyDeposits,
                    auditLogs = auditLogs
                )

                MainTab.SETTINGS -> SettingsTab(
                    autoRefresh = autoRefresh,
                    autoApprove = autoApprove,
                    syncReport = syncReport,
                    onToggleAutoRefresh = vm::setAutoRefresh,
                    onToggleAutoApprove = vm::setAutoApprove,
                    onRunDbCheck = vm::runDbAndSyncCheck,
                    onOpenNotificationListenerSettings = {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    onRequestSmsPermissions = {
                        val perms = mutableListOf(
                            Manifest.permission.RECEIVE_SMS,
                            Manifest.permission.READ_SMS
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            perms.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        permissionLauncher.launch(perms.toTypedArray())
                    }
                )
            }
        }
    }

    rejectTargetDeposit?.let { target ->
        var reasonText by remember(target.reqId) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectTargetDeposit = null },
            title = { Text("رفض طلب الإيداع ${target.reqId}") },
            text = {
                Column {
                    Text("العميل: ${target.username.ifBlank { target.userId }} • المدفوع: ${formatAmount(target.paidAmount)} ج.م")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("سبب الرفض (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val r = reasonText.trim().ifEmpty { null }
                        rejectTargetDeposit = null
                        vm.decideDeposit(target.reqId, approve = false, reason = r)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("تأكيد الرفض")
                }
            },
            dismissButton = {
                TextButton(onClick = { rejectTargetDeposit = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    matchTargetMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { matchTargetMessage = null },
            title = { Text("مطابقة الرسالة #${msg.id} يدوياً") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = msg.rawText,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    HorizontalDivider()
                    if (pendingDeposits.isEmpty()) {
                        Text("لا توجد طلبات معلقة حالياً للمطابقة.")
                    } else {
                        pendingDeposits.forEach { dep ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        matchTargetMessage = null
                                        vm.manualMatchMessage(msg, dep)
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${dep.reqId} • ${formatAmount(dep.paidAmount)} ج.م", fontWeight = FontWeight.Bold)
                                    Text("المرسل: ${dep.senderWallet}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { matchTargetMessage = null }) {
                    Text("إغلاق")
                }
            }
        )
    }
}

@Composable
private fun PendingDepositsTab(
    deposits: List<DepositsEntity>,
    processingIds: Set<String>,
    onApprove: (DepositsEntity) -> Unit,
    onRejectClick: (DepositsEntity) -> Unit
) {
    if (deposits.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("لا توجد طلبات إيداع معلقة حالياً", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(deposits, key = { it.reqId }) { dep ->
            val busy = processingIds.contains(dep.reqId)
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dep.reqId,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formatAmount(dep.paidAmount) + " ج.م",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "العميل: ${dep.username.ifBlank { "—" }} (ID: ${dep.userId.ifBlank { "—" }})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "محفظة المرسل: ${dep.senderWallet.ifBlank { "—" }} • الطريقة: ${dep.method.ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "الصافي: ${formatAmount(dep.netAmount)} ج.م • كاش باك: ${formatAmount(dep.cashback)} ج.م",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "الوقت: ${formatTimestamp(dep.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onApprove(dep) },
                            enabled = !busy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("تأكيد")
                        }
                        OutlinedButton(
                            onClick = { onRejectClick(dep) },
                            enabled = !busy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("رفض")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientsOverviewTab(
    clients: List<ClientOverviewDto>,
    isLoading: Boolean,
    processingIds: Set<String>,
    onRefresh: () -> Unit,
    onRefundOrder: (String, ClientOrderDto, String) -> Unit,
    onAdjustBalance: (String, Double, String) -> Unit,
    onConfirmDelayedDeposit: (String, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedClientId by remember { mutableStateOf<String?>(null) }
    var refundTarget by remember { mutableStateOf<Pair<String, ClientOrderDto>?>(null) }

    val sortedClients = remember(clients, searchQuery) {
        val q = searchQuery.trim()
        clients
            .sortedBy { it.userId }
            .filter { c ->
                q.isEmpty() ||
                    c.userId.contains(q, ignoreCase = true) ||
                    c.username.contains(q, ignoreCase = true)
            }
    }

    val activeClient = remember(sortedClients, selectedClientId) {
        sortedClients.find { it.userId == selectedClientId }
    }

    if (activeClient != null) {
        ClientDetailScreen(
            client = activeClient,
            processingIds = processingIds,
            onBack = { selectedClientId = null },
            onRequestRefund = { order -> refundTarget = activeClient.userId to order },
            onAdjustBalance = { delta, reason -> onAdjustBalance(activeClient.userId, delta, reason) },
            onConfirmDelayedDeposit = { reqId, reason -> onConfirmDelayedDeposit(reqId, reason) }
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("بحث برقم ID أو اسم العميل") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = onRefresh, enabled = !isLoading) {
                        Text("تحديث")
                    }
                }
            }

            if (sortedClients.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isLoading) "جاري تحميل العملاء..." else "لا توجد حسابات عملاء مسجلة حالياً",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(sortedClients, key = { it.userId }) { client ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedClientId = client.userId },
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ID: ${client.userId}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${formatAmount(client.balance)} ج.م",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "الاسم: ${client.username.ifBlank { "عميل" }}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "الطلبات: ${client.orders.size} • حركات الرصيد: ${client.ledger.size} • كاش باك: ${formatAmount(client.cashback)} ج.م",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    refundTarget?.let { (userId, order) ->
        var reasonText by remember(order.reqId) {
            mutableStateOf("استرداد قيمة الفاتورة وإضافتها للرصيد")
        }
        AlertDialog(
            onDismissRequest = { refundTarget = null },
            title = { Text("استرداد الفاتورة ${order.reqId}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("العميل ID: $userId • إجمالي الفاتورة: ${formatAmount(order.amount)} ج.م")
                    Text(
                        text = "سيتم خصم المبلغ من المصروفات وإضافته إلى رصيد العميل وتحديث الموقع والتطبيق.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it },
                        label = { Text("سبب الاسترداد") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val r = reasonText.trim().ifEmpty { "استرداد قيمة الفاتورة وإضافتها للرصيد" }
                        refundTarget = null
                        onRefundOrder(userId, order, r)
                    }
                ) {
                    Text("تأكيد الاسترداد")
                }
            },
            dismissButton = {
                TextButton(onClick = { refundTarget = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun ClientDetailScreen(
    client: ClientOverviewDto,
    processingIds: Set<String>,
    onBack: () -> Unit,
    onRequestRefund: (ClientOrderDto) -> Unit,
    onAdjustBalance: (Double, String) -> Unit,
    onConfirmDelayedDeposit: (String, String) -> Unit
) {
    var detailTab by remember(client.userId) { mutableStateOf(0) } // 0 = الرصيد, 1 = الطلبات
    var deltaInput by remember(client.userId) { mutableStateOf("") }
    var adjustReasonInput by remember(client.userId) { mutableStateOf("") }
    var isAddOperation by remember(client.userId) { mutableStateOf(true) }

    val adjustingBusy = processingIds.contains("adj:${client.userId}")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "ID العميل: ${client.userId}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = client.username.ifBlank { "عميل" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = onBack) {
                            Text("رجوع")
                        }
                    }
                    HorizontalDivider()
                    Text(
                        text = "الرصيد الموحد الحالي: ${formatAmount(client.balance)} ج.م",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            TabRow(selectedTabIndex = detailTab) {
                Tab(
                    selected = detailTab == 0,
                    onClick = { detailTab = 0 },
                    text = { Text("الرصيد (${client.ledger.size})") }
                )
                Tab(
                    selected = detailTab == 1,
                    onClick = { detailTab = 1 },
                    text = { Text("الطلبات (${client.orders.size})") }
                )
            }
        }

        if (detailTab == 0) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "تعديل رصيد العميل يدويًا (زيادة / خصم)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = isAddOperation,
                                onClick = { isAddOperation = true },
                                label = { Text("إضافة رصيد (+)") }
                            )
                            FilterChip(
                                selected = !isAddOperation,
                                onClick = { isAddOperation = false },
                                label = { Text("خصم رصيد (-)") }
                            )
                        }
                        OutlinedTextField(
                            value = deltaInput,
                            onValueChange = { deltaInput = it },
                            label = { Text("المبلغ (ج.م)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = adjustReasonInput,
                            onValueChange = { adjustReasonInput = it },
                            label = { Text("سبب التعديل (إجباري للوضوح)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val parsed = deltaInput.trim().toDoubleOrNull() ?: 0.0
                                val signedDelta = if (isAddOperation) kotlin.math.abs(parsed) else -kotlin.math.abs(parsed)
                                if (signedDelta != 0.0 && adjustReasonInput.trim().isNotEmpty()) {
                                    onAdjustBalance(signedDelta, adjustReasonInput.trim())
                                    deltaInput = ""
                                    adjustReasonInput = ""
                                }
                            },
                            enabled = !adjustingBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (adjustingBusy) "جاري التنفيذ..." else "حفظ وتحديث الرصيد")
                        }
                    }
                }
            }

            if (client.ledger.isEmpty()) {
                item {
                    Text(
                        text = "لا توجد حركات رصيد مسجلة لهذا العميل.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            } else {
                items(client.ledger) { entry ->
                    ClientLedgerEntryCard(
                        entry = entry,
                        onConfirmDelayed = {
                            onConfirmDelayedDeposit(
                                entry.reqId,
                                "تأكيد إيداع متأخر يدوي من لوحة التحكم"
                            )
                        }
                    )
                }
            }
        } else {
            if (client.orders.isEmpty()) {
                item {
                    Text(
                        text = "لا توجد طلبات أو فواتير لهذا العميل.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            } else {
                items(client.orders, key = { it.reqId }) { order ->
                    val isRefunded = order.status.equals("refunded", ignoreCase = true)
                    val refundBusy = processingIds.contains("${client.userId}:${order.reqId}")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = order.reqId,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${formatAmount(order.amount)} ج.م",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isRefunded) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "الحالة: ${if (isRefunded) "مسترد (مضاف للرصيد)" else order.status.ifBlank { "مؤكد" }}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (order.items.isNotEmpty()) {
                                order.items.forEach { item ->
                                    Text(
                                        text = "• ${item.name} (${formatAmount(item.price)} ج.م) — ID الشحن: ${item.playerId.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            } else if (!order.replyText.isNullOrBlank()) {
                                Text(
                                    text = order.replyText.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (!order.refundReason.isNullOrBlank()) {
                                Text(
                                    text = "سبب الاسترداد: ${order.refundReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!order.time.isNullOrBlank()) {
                                Text(
                                    text = "الوقت: ${order.time}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!isRefunded) {
                                OutlinedButton(
                                    onClick = { onRequestRefund(order) },
                                    enabled = !refundBusy,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (refundBusy) "جاري الاسترداد..." else "استرداد الفاتورة وإضافتها للرصيد")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientLedgerEntryCard(
    entry: ClientLedgerItemDto,
    onConfirmDelayed: () -> Unit
) {
    val isExpiredPending = entry.status.equals("expired", ignoreCase = true) ||
        entry.status.equals("pending", ignoreCase = true) ||
        entry.status.equals("timed_out", ignoreCase = true)

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${entry.type.ifBlank { entry.source }} • ${entry.reqId}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val signPrefix = if (entry.sign == "-") "-" else "+"
                Text(
                    text = "$signPrefix${formatAmount(entry.amount)} ج.م",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (signPrefix == "-") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "الحالة: ${entry.status.ifBlank { "مسجل" }}${if (entry.delayedConfirmed == true) " (تأكيد متأخر)" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!entry.reason.isNullOrBlank()) {
                Text(
                    text = "السبب / الملاحظة: ${entry.reason}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (!entry.replyText.isNullOrBlank()) {
                Text(
                    text = entry.replyText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!entry.time.isNullOrBlank()) {
                Text(
                    text = entry.time.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isExpiredPending && entry.reqId.isNotBlank()) {
                Button(
                    onClick = onConfirmDelayed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    Text("تأكيد الإيداع المتأخر وإضافة الرصيد")
                }
            }
        }
    }
}

@Composable
private fun WalletConfigTab(
    currentWallet: WalletConfigDto,
    walletsMap: Map<String, String>,
    isSaving: Boolean,
    onSaveWallet: (String, String, String, String, Map<String, String>) -> Unit
) {
    var selectedProvider by remember(currentWallet.provider) {
        mutableStateOf(currentWallet.provider ?: "vodafone")
    }
    val individualInputs = remember(walletsMap) {
        mutableStateMapOf<String, String>().apply {
            PROVIDER_OPTIONS.forEach { opt ->
                put(opt.key, walletsMap[opt.key] ?: opt.defaultNumber)
            }
        }
    }
    var noteInput by remember(currentWallet.note) {
        mutableStateOf(currentWallet.note ?: "")
    }

    val activeOption = PROVIDER_OPTIONS.find { it.key == selectedProvider } ?: PROVIDER_OPTIONS.first()
    val activeNumber = individualInputs[selectedProvider] ?: activeOption.defaultNumber

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "التحكم في أرقام المحافظ (كل محفظة لوحدها)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "اختر المحفظة التي تريد تعديل رقمها، ثم احفظ ليتم تحديثها في الموقع والوركر والتطبيق.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    PROVIDER_OPTIONS.forEach { opt ->
                        val isSelected = selectedProvider == opt.key
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedProvider = opt.key },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = opt.label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = individualInputs[opt.key] ?: opt.defaultNumber,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    OutlinedTextField(
                        value = activeNumber,
                        onValueChange = { individualInputs[selectedProvider] = it },
                        label = { Text("رقم ${activeOption.label} (11 رقماً)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("ملاحظة تظهر للعميل (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSaveWallet(
                                activeOption.key,
                                activeOption.label,
                                activeNumber,
                                noteInput,
                                individualInputs.toMap()
                            )
                        },
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isSaving) "جاري الحفظ والمزامنة..." else "حفظ وتحديث ${activeOption.label}")
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomingMessagesTab(
    messages: List<IncomingMessagesEntity>,
    pendingDeposits: List<DepositsEntity>,
    onOpenManualMatch: (IncomingMessagesEntity) -> Unit,
    onScanSmsNow: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الرسائل والإشعارات الواردة (${messages.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = onScanSmsNow) {
                    Text("فحص صندوق SMS")
                }
            }
        }

        if (messages.isEmpty()) {
            item {
                Text(
                    text = "لم يتم التقاط رسائل مالية بعد.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp)
                )
            }
        } else {
            items(messages, key = { it.id }) { msg ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${msg.sourceType} • ${msg.senderOrPackage}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = msg.matchStatus,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (msg.matchStatus == "MATCHED") {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Text(text = msg.rawText, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "المبلغ: ${msg.extractedAmount?.let { formatAmount(it) + " ج.م" } ?: "—"} • المرسل: ${msg.extractedSenderPhone ?: "—"} • المرجع: ${msg.extractedReference ?: "—"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (msg.matchStatus != "MATCHED" && pendingDeposits.isNotEmpty()) {
                            TextButton(onClick = { onOpenManualMatch(msg) }) {
                                Text("مطابقة يدوية مع طلب معلق")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryAndAuditTab(
    historyDeposits: List<DepositsEntity>,
    auditLogs: List<AuditLogEntity>
) {
    var subTab by remember { mutableStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            TabRow(selectedTabIndex = subTab) {
                Tab(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    text = { Text("سجل الإيداعات (${historyDeposits.size})") }
                )
                Tab(
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    text = { Text("سجل العمليات (${auditLogs.size})") }
                )
            }
        }

        if (subTab == 0) {
            items(historyDeposits, key = { it.reqId }) { dep ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(dep.reqId, fontWeight = FontWeight.Bold)
                            Text("${formatAmount(dep.paidAmount)} ج.م", fontWeight = FontWeight.Bold)
                        }
                        Text("الحالة: ${dep.status} • بواسطة: ${dep.decidedBy ?: "—"}", style = MaterialTheme.typography.bodySmall)
                        Text("العميل: ${dep.username.ifBlank { dep.userId }}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            items(auditLogs, key = { it.id }) { log ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${log.action} • ${formatTimestamp(log.timestamp)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(log.details, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    autoRefresh: Boolean,
    autoApprove: Boolean,
    syncReport: com.sh7namax.control.data.DbSyncReport?,
    onToggleAutoRefresh: (Boolean) -> Unit,
    onToggleAutoApprove: (Boolean) -> Unit,
    onRunDbCheck: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onRequestSmsPermissions: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("إعدادات التشغيل والمزامنة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تحديث تلقائي للطلبات المعلقة", fontWeight = FontWeight.Medium)
                            Text("مزامنة دورية كل 8 ثوانٍ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = autoRefresh, onCheckedChange = onToggleAutoRefresh)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تأكيد تلقائي عند مطابقة الرسالة", fontWeight = FontWeight.Medium)
                            Text("تأكيد الإيداع آلياً عند تطابق المبلغ والمرسل", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = autoApprove, onCheckedChange = onToggleAutoApprove)
                    }

                    HorizontalDivider()

                    Button(onClick = onRunDbCheck, modifier = Modifier.fillMaxWidth()) {
                        Text("فحص قاعدة البيانات والمزامنة مع الوركر")
                    }

                    syncReport?.let { rep ->
                        Text(
                            text = rep.summaryMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedButton(onClick = onOpenNotificationListenerSettings, modifier = Modifier.fillMaxWidth()) {
                        Text("تفعيل صلاحية قراءة إشعارات التطبيقات")
                    }

                    OutlinedButton(onClick = onRequestSmsPermissions, modifier = Modifier.fillMaxWidth()) {
                        Text("منح صلاحيات رسائل SMS والإشعارات")
                    }
                }
            }
        }
    }
}

private fun formatAmount(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value)
    }
}

private fun formatTimestamp(millis: Long): String {
    if (millis <= 0L) return "—"
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))
    }.getOrDefault("—")
}
