package com.sh7namax.control.ui.screen

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sh7namax.control.data.model.Deposit
import com.sh7namax.control.ui.viewmodel.AdminViewModel
import kotlinx.coroutines.delay
import java.util.Locale

private val providers = listOf(
    "vodafone" to "فودافون كاش",
    "instapay" to "إنستاباي",
    "orange" to "أورانج كاش",
    "etisalat" to "اتصالات كاش",
    "we" to "وي باي"
)

private fun providerCode(v: String) = if (v == "vf_cash") "vodafone" else v

@Composable
fun AdminScreen(vm: AdminViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            "إدارة التحويلات",
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            if (state.autoRefresh) "التحديث التلقائي نشط · كل ٨ ثوانٍ" else "التحديث التلقائي متوقف",
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f),
                            fontSize = 12.sp
                        )
                    }
                    Row {
                        IconButton(onClick = vm::refresh) {
                            Icon(Icons.Default.Refresh, "تحديث", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = vm::toggleAuto) {
                            Icon(
                                if (state.autoRefresh) Icons.Default.Pause else Icons.Default.PlayArrow,
                                "تبديل التحديث",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                if (state.offline) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = .16f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "أنت غير متصل — يتم عرض آخر بيانات محفوظة",
                            Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("طلبات الإيداع المعلقة", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(Modifier.width(10.dp))
                    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(20.dp)) {
                        Text(
                            "${state.deposits.size}",
                            Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            if (state.deposits.isEmpty()) {
                item {
                    Text(
                        if (state.refreshing) "جارٍ تحميل الطلبات…" else "لا توجد طلبات معلقة",
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f)
                    )
                }
            }
            items(state.deposits, key = { it.reqId }) { deposit ->
                DepositCard(deposit, state.loading.contains(deposit.reqId), onDecision = { vm.decide(deposit, it) })
            }
            item {
                WalletEditor(state.wallet, state.loading.contains("wallet"), vm::updateWallet)
            }
        }
    }
}

@Composable
private fun CopyValue(value: String, content: @Composable RowScope.() -> Unit) {
    val clipboard = LocalClipboardManager.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        content()
        IconButton(onClick = { clipboard.setText(AnnotatedString(value)) }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.ContentCopy, "نسخ", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun DepositCard(d: Deposit, busy: Boolean, onDecision: (Boolean) -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(d.expiresAt) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val remaining = ((d.expiresAt - now).coerceAtLeast(0) / 1000)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                CopyValue(d.reqId) {
                    Text(d.reqId, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Surface(
                    color = if (remaining > 0) MaterialTheme.colorScheme.primary.copy(alpha = .15f) else MaterialTheme.colorScheme.error.copy(alpha = .15f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        if (d.expiresAt > 0) String.format(Locale.US, "%02d:%02d", remaining / 60, remaining % 60)
                        else "وقت الإنشاء: ${d.createdAt}",
                        Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        fontSize = 12.sp
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                CopyValue(d.senderWallet) {
                    Text("${d.senderWallet}  ·  ${methodLabel(d.method)}", fontWeight = FontWeight.Medium)
                }
            }
            Text(
                String.format(Locale.US, "%.2f EGP", d.paid),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(String.format(Locale.US, "الصافي: %.2f EGP", d.net), color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f))
            Text("المستخدم: ${d.username}   ·   المعرف: ${d.userId}", fontSize = 13.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onDecision(true) },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color(0xFF168653))
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("تأكيد")
                }
                Button(
                    onClick = { onDecision(false) },
                    enabled = !busy,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color(0xFFB3263E))
                ) {
                    Text("رفض")
                }
            }
        }
    }
}

private fun methodLabel(method: String) = when (providerCode(method)) {
    "vodafone" -> "فودافون كاش"
    "instapay" -> "إنستاباي"
    "orange" -> "أورانج كاش"
    "etisalat" -> "اتصالات كاش"
    "we" -> "وي باي"
    else -> method
}

@Composable
private fun WalletEditor(
    wallet: com.sh7namax.control.data.model.WalletConfig,
    busy: Boolean,
    onSave: (String, String, String, String) -> Unit
) {
    var provider by remember(wallet.provider) { mutableStateOf(providerCode(wallet.provider)) }
    var label by remember(wallet.providerLabel) { mutableStateOf(wallet.providerLabel) }
    var number by remember(wallet.walletNumber) { mutableStateOf(wallet.walletNumber) }
    var note by remember(wallet.note) { mutableStateOf(wallet.note) }
    var expanded by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    val valid = Regex("^01[0125]\\d{8}$").matches(number)

    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("إعدادات محفظة الاستقبال", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("الحالية: ${wallet.providerLabel} · ${wallet.walletNumber}", color = MaterialTheme.colorScheme.primary)
            if (wallet.note.isNotBlank()) {
                Text(wallet.note, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f), fontSize = 13.sp)
            }
            Box {
                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("${providers.firstOrNull { it.first == provider }?.second ?: provider}  ▾")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    providers.forEach { (code, text) ->
                        DropdownMenuItem(
                            text = { Text(text) },
                            onClick = {
                                provider = code
                                label = text
                                expanded = false
                            }
                        )
                    }
                }
            }
            OutlinedTextField(label, { label = it }, Modifier.fillMaxWidth(), label = { Text("اسم المزود") }, singleLine = true)
            OutlinedTextField(
                number,
                { number = it.filter(Char::isDigit).take(11); touched = true },
                Modifier.fillMaxWidth(),
                label = { Text("رقم المحفظة") },
                placeholder = { Text("010XXXXXXXX") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                isError = touched && !valid,
                supportingText = { if (touched && !valid) Text("أدخل رقمًا مصريًا صحيحًا من 11 رقمًا") }
            )
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("ملاحظة (اختياري)") }, minLines = 2)
            Button(onClick = { onSave(provider, label, number, note) }, enabled = !busy && valid, modifier = Modifier.fillMaxWidth()) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("حفظ إعدادات المحفظة")
            }
        }
    }
}
