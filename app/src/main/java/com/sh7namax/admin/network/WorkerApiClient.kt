package com.sh7namax.admin.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * عميل الوركر للتطبيق.
 * الواجهة العامة (أسماء الدوال والمدخلات) مطابقة للنسخة القديمة،
 * والتغيير داخلي بس: الأكشنز والبيانات بقت متوافقة مع الوركر الجديد (yellow-mouse-aca6).
 */
class WorkerApiClient(
    private val workerUrlProvider: () -> String,
    private val adminKeyProvider: () -> String,
    private val siteUrlProvider: () -> String,
    private val deviceIdProvider: () -> String
) {
    private fun normalizedEndpoint(): String {
        val raw = workerUrlProvider().trim()
        return if (raw.endsWith("/")) raw.dropLast(1) else raw
    }

    private suspend fun getJson(queryString: String): JSONObject? = withContext(Dispatchers.IO) {
        val base = normalizedEndpoint()
        if (base.isBlank()) return@withContext null
        val sep = if (base.contains("?")) "&" else "?"
        val url = URL("$base$sep$queryString")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 10000
            setRequestProperty("Accept", "application/json")
            val key = adminKeyProvider().trim()
            if (key.isNotEmpty()) setRequestProperty("X-Admin-Key", key)
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(stream)).use { it.readText() }
            JSONObject(text)
        } catch (e: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun postJson(payload: JSONObject): JSONObject? = withContext(Dispatchers.IO) {
        val base = normalizedEndpoint()
        if (base.isBlank()) return@withContext null
        val key = adminKeyProvider().trim()
        val url = URL(base)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10000
            readTimeout = 10000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            if (key.isNotEmpty()) setRequestProperty("X-Admin-Key", key)
            setRequestProperty("X-Role", "apk")
            setRequestProperty("X-Device-Id", deviceIdProvider())
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(stream)).use { it.readText() }
            JSONObject(text)
        } catch (e: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    /** التحقق من المفتاح، وبيرجع الاتصال الثلاثي لو المفتاح صح */
    suspend fun sendHeartbeat(): TripleLinkStatus? {
        val res = postJson(JSONObject().apply { put("action", "admin_check") }) ?: return null
        if (!res.optBoolean("admin", false)) return null
        val now = System.currentTimeMillis()
        return TripleLinkStatus(
            allConnected = false,
            worker = TripleLinkEndpoint(online = true, lastSeen = now, deviceId = "cloudflare-worker"),
            apk = TripleLinkEndpoint(online = true, lastSeen = now, deviceId = deviceIdProvider())
        )
    }

    /** يجيب كل البيانات من الوركر (الطلبات والعملاء بتيجي بس لو المفتاح صح) */
    suspend fun fetchSnapshot(): AdminSnapshot {
        val dev = java.net.URLEncoder.encode(deviceIdProvider(), "UTF-8")
        val site = java.net.URLEncoder.encode(siteUrlProvider(), "UTF-8")
        val raw = getJson("ping=1&deviceId=$dev&siteUrl=$site")
            ?: return AdminSnapshot(ok = false, error = "تعذر الاتصال بالـ Worker")

        if (!raw.has("customers") || !raw.has("orders")) {
            return AdminSnapshot(ok = false, error = "المفتاح غير صحيح أو غير مضبوط على الـ Worker")
        }

        val cfg = parseSiteConfig(raw.optJSONObject("config"))
        val allOrders = parseOrders(raw.optJSONArray("orders"))
        val queue = allOrders.filter { it.status == "pending" }
        val ledger = allOrders.filter { it.status != "pending" }
        val accounts = parseAccounts(raw.optJSONArray("customers"))

        val client = raw.optJSONObject("client")
        val clientOnline = client?.optBoolean("online", false) ?: false
        val now = System.currentTimeMillis()
        val link = TripleLinkStatus(
            allConnected = clientOnline,
            client = TripleLinkEndpoint(
                online = clientOnline,
                lastSeen = client?.optLong("lastSeen", 0L) ?: 0L,
                siteUrl = client?.optString("siteUrl", "") ?: "",
                deviceId = client?.optString("deviceId", "") ?: ""
            ),
            worker = TripleLinkEndpoint(online = true, lastSeen = now, deviceId = "cloudflare-worker"),
            apk = TripleLinkEndpoint(online = true, lastSeen = now, deviceId = deviceIdProvider())
        )

        return AdminSnapshot(
            ok = true,
            config = cfg,
            accounts = accounts,
            ledger = ledger,
            queue = queue,
            link = link,
            bindings = parseBindings(raw.optJSONArray("bindings")),
            wallets = parseWallets(raw.optJSONObject("wallets"))
        )
    }

    /** حفظ الإعدادات والنسب (الوركر بيدمجها مع الموجود) */
    suspend fun updateConfig(config: SiteConfig): Boolean {
        val body = JSONObject().apply {
            put("action", "update_config")
            put("config", JSONObject().apply {
                put("siteName", config.siteName)
                put("supportPhone", config.supportPhone)
                put("supportWhatsApp", config.supportWhatsApp)
                put("requireStrictTripleLink", config.requireStrictTripleLink)
                put("rates", JSONObject().apply {
                    put("depositFeeRate", config.depositFeeRate)
                    put("carrierTopupFeeRate", config.carrierTopupFeeRate)
                    put("orderShippingFeeRate", config.orderShippingFeeRate)
                    put("cashbackRate", config.cashbackRate)
                    put("minDepositAmount", config.minDeposit)
                    put("maxDepositAmount", config.maxDeposit)
                })
            })
        }
        val res = postJson(body) ?: return false
        return res.optBoolean("ok", false)
    }

    /** قرار على طلب: confirmed يأكد، rejected يرفض */
    suspend fun resolveOrder(
        reqId: String,
        decision: String,
        replyText: String? = null,
        amount: Double? = null
    ): Boolean {
        val action = if (decision == "rejected") "reject_order" else "confirm_order"
        val body = JSONObject().apply {
            put("action", action)
            put("reqId", reqId)
            if (!replyText.isNullOrBlank()) put("replyText", replyText)
            if (action == "confirm_order" && amount != null && amount > 0.0) {
                put("amount", amount)
                put("net", amount)
                put("total", amount)
            }
        }
        val res = postJson(body) ?: return false
        return res.optBoolean("ok", false)
    }

    /** إضافة أو خصم من رصيد عميل */
    suspend fun adjustBalance(userId: String, mode: String, amount: Double, note: String = ""): Boolean {
        val delta = if (mode == "deduct") -amount else amount
        val body = JSONObject().apply {
            put("action", "adjust_balance")
            put("userId", userId)
            put("delta", delta)
            put("note", note)
        }
        val res = postJson(body) ?: return false
        return res.optBoolean("ok", false)
    }

    /** إنشاء حساب عميل جديد (بالرصيد الابتدائي) */
    suspend fun createAccount(username: String, password: String, initialBalance: Double = 0.0): Pair<Boolean, String> {
        val body = JSONObject().apply {
            put("action", "register")
            put("username", username)
            put("password", password)
            put("balance", initialBalance)
        }
        val res = postJson(body) ?: return false to "تعذر الاتصال بالـ Worker"
        return if (res.optBoolean("ok", false)) {
            val acc = res.optJSONObject("account")
            true to "تم إنشاء الحساب (${acc?.optString("userId") ?: ""})"
        } else {
            false to res.optString("error", "تعذر إنشاء الحساب")
        }
    }

    /** حفظ المحافظ (رقم كل محفظة) */
    suspend fun updateWallets(wallets: Map<String, String>): Boolean {
        val body = JSONObject().apply {
            put("action", "update_wallets")
            put("wallets", JSONObject().apply {
                wallets.forEach { (k, v) -> put(k, v.trim()) }
            })
        }
        val res = postJson(body) ?: return false
        return res.optBoolean("ok", false)
    }

    /** ربط موقع بمفتاح */
    suspend fun saveSiteBinding(siteUrl: String, label: String, adminKey: String, staffRole: String, permissions: List<String>): JSONObject? {
        val body = JSONObject().apply {
            put("action", "bind_site_keys")
            put("siteUrl", siteUrl)
            put("label", label)
            put("newKey", adminKey)
            put("staffRole", staffRole)
            put("permissions", JSONArray(permissions))
        }
        return postJson(body)
    }

    private fun parseWallets(obj: JSONObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val map = mutableMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.optString(k, "")
        }
        return map
    }

    private fun parseBindings(arr: JSONArray?): Map<String, SiteBindingInfo> {
        if (arr == null) return emptyMap()
        val map = mutableMapOf<String, SiteBindingInfo>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val perms = mutableListOf<String>()
            val pa = o.optJSONArray("permissions")
            if (pa != null) for (j in 0 until pa.length()) perms.add(pa.optString(j))
            if (perms.isEmpty()) perms.add("all")
            val url = o.optString("siteUrl", "")
            map[url] = SiteBindingInfo(
                siteUrl = url,
                label = o.optString("label", url),
                role = o.optString("role", "operator"),
                permissions = perms,
                adminKey = if (o.optBoolean("hasKey", false)) "••••" else "",
                updatedAt = 0L
            )
        }
        return map
    }

    private fun parseSiteConfig(obj: JSONObject?): SiteConfig {
        if (obj == null) return SiteConfig()
        val rates = obj.optJSONObject("rates") ?: JSONObject()
        return SiteConfig(
            siteName = obj.optString("siteName", "شحنة ماكس"),
            supportPhone = obj.optString("supportPhone", "01016951659"),
            supportWhatsApp = obj.optString("supportWhatsApp", "201016951659"),
            depositFeeRate = rates.optDouble("depositFeeRate", 0.02),
            carrierTopupFeeRate = rates.optDouble("carrierTopupFeeRate", 0.15),
            orderShippingFeeRate = rates.optDouble("orderShippingFeeRate", 0.01),
            cashbackRate = rates.optDouble("cashbackRate", 0.0025),
            minDeposit = rates.optDouble("minDepositAmount", 5.0),
            maxDeposit = rates.optDouble("maxDepositAmount", 10000.0),
            workerControlledCarrierBalance = true,
            requireStrictTripleLink = obj.optBoolean("requireStrictTripleLink", false)
        )
    }

    private fun parseAccounts(arr: JSONArray?): List<CustomerAccount> {
        if (arr == null) return emptyList()
        val list = mutableListOf<CustomerAccount>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                CustomerAccount(
                    userId = o.optString("userId", ""),
                    username = o.optString("username", ""),
                    balance = o.optDouble("balance", 0.0),
                    cashback = o.optDouble("cashback", 0.0),
                    createdAt = 0L
                )
            )
        }
        return list
    }

    /** بيحوّل تفاصيل الطلب (حتى لو متداخلة) لقائمة نصية واضحة */
    private fun flattenDetails(obj: JSONObject?, prefix: String = "", out: MutableMap<String, String> = mutableMapOf()): Map<String, String> {
        if (obj == null) return out
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val label = if (prefix.isEmpty()) k else "$prefix.$k"
            val v = obj.opt(k)
            when (v) {
                null -> {}
                is JSONObject -> flattenDetails(v, label, out)
                else -> if (v.toString().isNotBlank() && v != JSONObject.NULL) out[label] = v.toString()
            }
        }
        return out
    }

    private fun parseOrders(arr: JSONArray?): List<AdminOrderItem> {
        if (arr == null) return emptyList()
        val list = mutableListOf<AdminOrderItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val meta = o.optJSONObject("meta") ?: JSONObject()
            val details = flattenDetails(meta)
            list.add(
                AdminOrderItem(
                    reqId = o.optString("reqId", ""),
                    action = o.optString("action", ""),
                    type = o.optString("type", ""),
                    userId = o.optString("userId", ""),
                    username = o.optString("username", ""),
                    wallet = o.optString("wallet", ""),
                    method = o.optString("method", ""),
                    carrier = meta.optString("carrier", ""),
                    phone = meta.optString("phone", ""),
                    number = meta.optString("number", ""),
                    amount = o.optDouble("amount", 0.0),
                    net = o.optDouble("net", 0.0),
                    paid = o.optDouble("paid", 0.0),
                    status = o.optString("status", "pending"),
                    replyText = o.optString("replyText", ""),
                    time = o.optString("createdAt", ""),
                    details = details
                )
            )
        }
        return list
    }
}
