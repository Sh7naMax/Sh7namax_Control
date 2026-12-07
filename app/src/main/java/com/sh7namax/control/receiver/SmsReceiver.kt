package com.sh7namax.control.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.sh7namax.control.data.GatewayRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val groupedBySender = messages.groupBy { it.originatingAddress.orEmpty() }
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val repo = GatewayRepository(context)

        scope.launch {
            try {
                for ((sender, parts) in groupedBySender) {
                    val fullBody = parts.joinToString(separator = "") { it.messageBody.orEmpty() }.trim()
                    val timestamp = parts.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()
                    if (fullBody.isNotEmpty()) {
                        repo.captureIncomingPayment(
                            sourceType = "SMS",
                            senderOrPackage = sender.ifBlank { "SMS_SENDER" },
                            rawText = fullBody,
                            timestamp = timestamp
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
