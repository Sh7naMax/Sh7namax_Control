package com.sh7namax.control

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sh7namax.control.data.db.AuditLogEntity
import com.sh7namax.control.data.db.DepositsEntity
import com.sh7namax.control.data.db.IncomingMessagesEntity
import com.sh7namax.control.ui.GatewayViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BgDark = Color(0xFF0A0A0A)
private val CardDark = Color(0xFF141414)
private val CardElevated = Color(0xFF1C1C1C)
private val GoldPrimary = Color(0xFFD4AF37)
private val GoldSoft = Color(0xFFF3D97A)
private val BorderGold = Color(0xFF3A3012)
private val TextLight = Color(0xFFF7F7F7)
private val TextMuted = Color(0xFFA6A6A6)
private val SuccessGreen = Color(0xFF2ECC71)
private val DangerRed = Color(0xFFE74C3C)

private val Sh7naGoldColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = Color.Black,
    secondary = GoldSoft,
    background = BgDark,
    onBackground = TextLight,
    surface = CardDark,
    onSurface = TextLight,
    surfaceVariant = CardElevated,
    onSurfaceVariant = TextMuted,
    outline = BorderGold
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = Sh7naGoldColorScheme) {
                    Sh7naMaxGatewayScreen()
                }
            }
        }
    }
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
    return flat.contains(context.packageName)
}

private fun formatTimestamp(millis: Long): String {
    val sdf = SimpleDateFormat("dd/MM HH:mm:ss", Locale("ar"))
    return sdf.format(Date(millis))
}

private fun formatMoney(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        "${amount.toInt()} ج.م"
    } else {
        String.format(Locale.US, "%.2f ج.م", amount)
    }
}

@Composable
fun Sh7naMaxGatewayScreen(vm: GatewayViewModel = viewModel()) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val pending by vm.pendingDeposits.collectAsState()
    val history by vm.historyDeposits.collectAsState()
    val messages by vm.incomingMessages.collectAsState()
    val logs by vm.auditLogs.collectAsState()
    val wallet by vm.walletState.collectAsState()
    val isRefreshing by vm.isRefreshing.collectAsState()
    val autoRefresh by vm.autoRefreshEnabled.collectAsState()
    val autoApprove by vm.autoApproveEnabled.collectAsState()
    val processingIds by vm.processingIds.collectAsState()
    val isSavingWallet by vm.isSavingWallet.collectAsState()
    val feedback by vm.feedbackMessage.collectAsState()
    val syncReport by vm.syncReport.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var notifAccessGranted by remember { mutableStateOf(isNotificationListenerEnabled(context)) }
    var smsPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        )
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = (result[Manifest.permission.RECEIVE_SMS] == true) &&
            (result[Manifest.permission.READ_SMS] == true)
        smsPermissionGranted = granted
        if (granted) {
            vm.scanRecentSmsInbox(context.contentResolver)
        }
    }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearFeedback()
        }
    }

    LaunchedEffect(selectedTab) {
        notifAccessGranted = isNotificationListenerEnabled(context)
    }

    Scaffold(
        containerColor = BgDark,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardDark)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "شحنة ماكس • بوابة الإيداعات",
                            color = GoldPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "محفظة الاستقبال: ${wallet.walletNumber.orEmpty().ifBlank { "غير محددة" }} (${wallet.providerLabel ?: "محفظة"})",
                            color = TextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { vm.runDbAndSyncCheck() },
                            enabled = !isRefreshing
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = "فحص قاعدة البيانات والمزامنة",
                                tint = GoldSoft
                            )
                        }
                        IconButton(
                            onClick = { vm.refreshNow(silent = false) },
                            enabled = !isRefreshing
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = GoldPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "تحديث الآن",
                                    tint = GoldPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        text = if (notifAccessGranted) "إشعارات: مفعّل" else "إشعارات: مطلوب إذن",
                        active = notifAccessGranted,
                        modifier = Modifier.weight(1f)
                    )
                    StatusBadge(
                        text = if (smsPermissionGranted) "SMS: مفعّل" else "SMS: مطلوب إذن",
                        active = smsPermissionGranted,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = CardDark,
                tonalElevation = 4.dp,
                border = BorderStroke(1.dp, BorderGold)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    BottomNavItem(
                        label = "المعلقة (${pending.size})",
                        selected = selectedTab == 0,
                        icon = Icons.Rounded.PendingActions,
                        onClick = { selectedTab = 0 }
                    )
                    BottomNavItem(
                        label = "الرسائل (${messages.size})",
                        selected = selectedTab == 1,
                        icon = Icons.Rounded.Message,
                        onClick = { selectedTab = 1 }
                    )
                    BottomNavItem(
                        label = "السجل",
                        selected = selectedTab == 2,
                        icon = Icons.Rounded.History,
                        onClick = { selectedTab = 2 }
                    )
                    BottomNavItem(
                        label = "المحفظة",
                        selected = selectedTab == 3,
                        icon = Icons.Rounded.AccountBalanceWallet,
                        onClick = { selectedTab = 3 }
                    )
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
                0 -> PendingDepositsTab(
                    deposits = pending,
                    processingIds = processingIds,
                    autoRefresh = autoRefresh,
                    syncReport = syncReport?.summaryMessage,
                    onToggleAutoRefresh = { vm.setAutoRefresh(it) },
                    onApprove = { vm.decideDeposit(it, true) },
                    onReject = { vm.decideDeposit(it, false) }
                )

                1 -> IncomingMessagesTab(
                    messages = messages,
                    pendingDeposits = pending,
                    autoApprove = autoApprove,
                    smsPermissionGranted = smsPermissionGranted,
                    notifAccessGranted = notifAccessGranted,
                    onToggleAutoApprove = { vm.setAutoApprove(it) },
                    onRequestSmsPermission = {
                        smsPermissionLauncher.launch(
                            arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
                        )
                    },
                    onScanSms = { vm.scanRecentSmsInbox(context.contentResolver) },
                    onOpenNotifSettings = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onManualMatch = { msg, dep -> vm.manualMatchMessage(msg, dep) }
                )

                2 -> HistoryAndLogsTab(
                    history = history,
                    logs = logs
                )

                3 -> WalletSettingsTab(
                    currentProvider = wallet.provider ?: "vodafone",
                    currentLabel = wallet.providerLabel ?: "فودافون كاش",
                    currentNumber = wallet.walletNumber ?: "",
                    currentNote = wallet.note ?: "",
                    isSaving = isSavingWallet,
                    onSaveWallet = { prov, lbl, num, note ->
                        vm.updateWallet(prov, lbl, num, note)
                    }
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(text: String, active: Boolean, modifier: Modifier = Modifier) {
    val color = if (active) SuccessGreen else DangerRed
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val tint = if (selected) GoldPrimary else TextMuted
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(
                color = if (selected) GoldPrimary.copy(alpha = 0.14f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        }
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PendingDepositsTab(
    deposits: List<DepositsEntity>,
    processingIds: Set<String>,
    autoRefresh: Boolean,
    syncReport: String?,
    onToggleAutoRefresh: (Boolean) -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                border = BorderStroke(1.dp, BorderGold),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = GoldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "تحديث تلقائي كل 8 ثوانٍ",
                            color = TextLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Switch(
                        checked = autoRefresh,
                        onCheckedChange = onToggleAutoRefresh,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = GoldPrimary
                        )
                    )
                }
            }
        }

        if (syncReport != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardElevated),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = syncReport,
                        color = GoldSoft,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        if (deposits.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "لا توجد طلبات إيداع معلقة حالياً",
                    subtitle = "أي طلب إيداع جديد هيظهر هنا تلقائياً وممكن تأكيده أو رفضه أو مطابقته بالرسائل."
                )
            }
        } else {
            items(deposits, key = { it.reqId }) { item ->
                val isBusy = processingIds.contains(item.reqId)
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardDark),
                    border = BorderStroke(1.dp, BorderGold),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "طلب #${item.reqId}",
                                color = GoldPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = formatMoney(item.paidAmount),
                                color = TextLight,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "المستخدم: ${item.username.ifBlank { item.userId.ifBlank { "غير معروف" } }}",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "رقم المحفظة المرسل: ${item.senderWallet.ifBlank { "غير مسجل" }}",
                            color = TextLight,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "الوسيلة: ${item.method.ifBlank { "محفظة" }} • الصافي: ${formatMoney(item.netAmount)}",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "الوقت: ${formatTimestamp(item.createdAt)}",
                            color = TextMuted,
                            fontSize = 11.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onApprove(item.reqId) },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SuccessGreen,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("تأكيد", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = { onReject(item.reqId) },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, DangerRed),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("رفض", fontWeight = FontWeight.Bold)
                            }
                        }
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
    autoApprove: Boolean,
    smsPermissionGranted: Boolean,
    notifAccessGranted: Boolean,
    onToggleAutoApprove: (Boolean) -> Unit,
    onRequestSmsPermission: () -> Unit,
    onScanSms: () -> Unit,
    onOpenNotifSettings: () -> Unit,
    onManualMatch: (IncomingMessagesEntity, DepositsEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                border = BorderStroke(1.dp, BorderGold),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = GoldPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "تأكيد تلقائي عند مطابقة الرسالة",
                                color = TextLight,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Switch(
                            checked = autoApprove,
                            onCheckedChange = onToggleAutoApprove,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = GoldPrimary
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!smsPermissionGranted) {
                            Button(
                                onClick = onRequestSmsPermission,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    contentColor = Color.Black
                                )
                            ) {
                                Text("إذن SMS", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onScanSms,
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, GoldPrimary),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldSoft)
                            ) {
                                Text("فحص صندوق SMS", fontSize = 12.sp)
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenNotifSettings,
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, if (notifAccessGranted) SuccessGreen else GoldPrimary),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (notifAccessGranted) SuccessGreen else GoldSoft
                            )
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إذن الإشعارات", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        if (messages.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "لا توجد رسائل أو إشعارات مالية ملتقطة بعد",
                    subtitle = "بمجرد وصول رسالة تحويل أو إشعار محفظة، هيظهر هنا مع استخراج المبلغ والرقم والمرجع."
                )
            }
        } else {
            items(messages, key = { it.id }) { msg ->
                val statusColor = when (msg.matchStatus) {
                    "MATCHED" -> SuccessGreen
                    "IGNORED" -> TextMuted
                    else -> GoldSoft
                }
                val candidateDeposit = pendingDeposits.firstOrNull { dep ->
                    msg.extractedAmount != null && kotlin.math.abs(dep.paidAmount - msg.extractedAmount) < 0.01
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = CardDark),
                    border = BorderStroke(1.dp, BorderGold),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "[${msg.sourceType}] ${msg.senderOrPackage}",
                                color = GoldPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = msg.matchStatus,
                                color = statusColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = msg.rawText,
                            color = TextLight,
                            fontSize = 13.sp
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "المبلغ: ${msg.extractedAmount?.let { formatMoney(it) } ?: "غير محدد"} • الرقم: ${msg.extractedSenderPhone ?: "غير محدد"} • المرجع: ${msg.extractedReference ?: "لا يوجد"}",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                        if (msg.matchedReqId != null) {
                            Text(
                                text = "مطابق للطلب: #${msg.matchedReqId}",
                                color = SuccessGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (msg.matchStatus == "UNMATCHED" && candidateDeposit != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { onManualMatch(msg, candidateDeposit) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "مطابقة وتأكيد مع الطلب #${candidateDeposit.reqId}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryAndLogsTab(
    history: List<DepositsEntity>,
    logs: List<AuditLogEntity>
) {
    var mode by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = mode == 0,
                    onClick = { mode = 0 },
                    label = { Text("الطلبات المنفذة (${history.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldPrimary,
                        selectedLabelColor = Color.Black
                    )
                )
                FilterChip(
                    selected = mode == 1,
                    onClick = { mode = 1 },
                    label = { Text("سجل العمليات (${logs.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldPrimary,
                        selectedLabelColor = Color.Black
                    )
                )
            }
        }

        if (mode == 0) {
            if (history.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "لا توجد طلبات مؤكدة أو مرفوضة بعد",
                        subtitle = "الطلبات اللي هتأكدها أو ترفضها هتظهر هنا مع طريقة التنفيذ والوقت."
                    )
                }
            } else {
                items(history, key = { it.reqId }) { dep ->
                    val isConfirmed = dep.status.equals("confirmed", ignoreCase = true)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardDark),
                        border = BorderStroke(1.dp, BorderGold),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "طلب #${dep.reqId} • ${formatMoney(dep.paidAmount)}",
                                    color = TextLight,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isConfirmed) "مؤكد" else "مرفوض",
                                    color = if (isConfirmed) SuccessGreen else DangerRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "بواسطة: ${dep.decidedBy ?: "يدوي"} • ${formatTimestamp(dep.decidedAt ?: dep.createdAt)}",
                                color = TextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        } else {
            if (logs.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "سجل العمليات فارغ حالياً",
                        subtitle = "كل عملية مزامنة أو تأكيد أو رفض أو تحديث محفظة بتتسجل هنا."
                    )
                }
            } else {
                items(logs, key = { it.id }) { log ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardDark),
                        border = BorderStroke(1.dp, BorderGold),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = log.action,
                                    color = GoldPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = formatTimestamp(log.timestamp),
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = log.details,
                                color = TextLight,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletSettingsTab(
    currentProvider: String,
    currentLabel: String,
    currentNumber: String,
    currentNote: String,
    isSaving: Boolean,
    onSaveWallet: (String, String, String, String) -> Unit
) {
    val providers = listOf(
        Triple("vodafone", "فودافون كاش", "Vodafone Cash"),
        Triple("instapay", "إنستا باي", "InstaPay"),
        Triple("orange", "أورنج كاش", "Orange Cash"),
        Triple("etisalat", "اتصالات كاش", "Etisalat Cash")
    )

    var selectedProvider by remember(currentProvider) { mutableStateOf(currentProvider) }
    var selectedLabel by remember(currentLabel) { mutableStateOf(currentLabel) }
    var walletNumber by remember(currentNumber) { mutableStateOf(currentNumber) }
    var note by remember(currentNote) { mutableStateOf(currentNote) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardDark),
                border = BorderStroke(1.dp, BorderGold),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = GoldPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "إعدادات محفظة الاستقبال",
                            color = GoldPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "اختر نوع المحفظة:",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        providers.take(2).forEach { (code, arLabel, _) ->
                            FilterChip(
                                selected = selectedProvider == code,
                                onClick = {
                                    selectedProvider = code
                                    selectedLabel = arLabel
                                },
                                label = { Text(arLabel, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldPrimary,
                                    selectedLabelColor = Color.Black
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        providers.drop(2).forEach { (code, arLabel, _) ->
                            FilterChip(
                                selected = selectedProvider == code,
                                onClick = {
                                    selectedProvider = code
                                    selectedLabel = arLabel
                                },
                                label = { Text(arLabel, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldPrimary,
                                    selectedLabelColor = Color.Black
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = walletNumber,
                        onValueChange = { walletNumber = it },
                        label = { Text("رقم المحفظة (11 رقم يبدأ بـ 010/011/012/015)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = BorderGold,
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight,
                            focusedLabelColor = GoldPrimary,
                            unfocusedLabelColor = TextMuted
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("ملاحظة إضافية (اختياري)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = GoldPrimary,
                            unfocusedBorderColor = BorderGold,
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight,
                            focusedLabelColor = GoldPrimary,
                            unfocusedLabelColor = TextMuted
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = { onSaveWallet(selectedProvider, selectedLabel, walletNumber, note) },
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.Black,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("حفظ ومزامنة المحفظة", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStateCard(title: String, subtitle: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardDark),
        border = BorderStroke(1.dp, BorderGold),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                color = GoldSoft,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                color = TextMuted,
                fontSize = 13.sp
            )
        }
    }
}
