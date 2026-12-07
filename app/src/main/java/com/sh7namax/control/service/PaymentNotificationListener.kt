package com.sh7namax.control.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.sh7namax.control.data.GatewayRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PaymentNotificationListener : NotificationListenerService() {

    private val job = SupervisorJob()
    private val scope = CoroutineScope(job + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val pkg = sbn.packageName.orEmpty()
        if (pkg.isBlank() || pkg == applicationContext.packageName) return

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()

        val combined = listOf(title, bigText.ifBlank { text })
            .filter { it.isNotBlank() }
            .joinToString(" - ")
            .trim()

        if (combined.isEmpty()) return

        val repo = GatewayRepository(applicationContext)
        scope.launch {
            repo.captureIncomingPayment(
                sourceType = "NOTIFICATION",
                senderOrPackage = pkg,
                rawText = combined,
                timestamp = sbn.postTime
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        job.cancel()
    }
}
