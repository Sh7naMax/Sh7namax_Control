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
            val site = siteUrlProvider().trim()
            if (site.isNotEmpty()) setRequestProperty("X-Site-Url", site)
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(stream)).use { it.readText() }
            JSONObject(text)
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun postJson(payload: JSONObject): JSONObject? = withContext(Dispatchers.IO) {
        val base = normalizedEndpoint()
        if (base.isBlank()) return@withContext null
        payload.put("role", "apk")
        payload.put("deviceId", deviceIdProvider())
        val key = adminKeyProvider().trim()
        if (key.isNotEmpty() && !payload.has("adminKey")) payload.put("adminKey", key)
        val site = siteUrlProvider().trim()
        if (site.isNotEmpty() && !payload.has("siteUrl")) payload.put("siteUrl", site)

        val url = URL(base)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10000
            readTimeout = 10000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            if (key.isNotEmpty()) setRequestProperty("X-Admin-Key", key)
            if (site.isNotEmpty()) setRequestProperty("X-Site-Url", site)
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
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }

    suspend fun sendHeartbeat(): TripleLinkStatus? {
        val res = postJson(JSONObject().apply {
            put("action", "heartbeat")
            put("role", "apk")
        }) ?: return null
        return parseLinkStatus(res.optJSONObject("link"))
    }

    suspend fun fetchSnapshot(): AdminSnapshot {
        val dev = java.net.URLEncoder.encode(deviceIdProvider(), "UTF-8")
        val site = java.net.URLEncoder.encode(siteUrlProvider(), "UTF-8")
        val raw = getJson("action=apk_snapshot&ping=1&role=apk&deviceId=$dev&siteUrl=$site")
            ?: return AdminSnapshot(ok = false, error = "تعذر الاتصال بالـ Worker")

        if (!raw.optBoolean("ok", false)) {
            return AdminSnapshot(ok = false, error = raw.optString("error", "فشل جلب البيانات"))
        }

        val cfg = parseConfig(raw.optJSONObject("config"))
        val link = parseLinkStatus(raw.optJSONObject("link"))
        val accounts = parseAccounts(raw.optJSONArray("accounts"))
        val ledger = parseOrders(raw.optJSONArray("ledger"))
        val queue = parseOrders(raw.optJSONArray("queue"))
        val bindings = parseBindings(raw.optJSONObject("bindings"))

        return AdminSnapshot(
            ok = true,
            config = cfg,
            accounts = accounts,
            ledger = ledger,
            queue = queue,
            link = link,
            bindings = bindings
        )
    }

    suspend fun updateConfig(config: SiteConfig): Boolean {
        val body = JSONObject().apply {
            put("action", "apk_update_config")
            put("config", JSONObject().apply {
                put("siteName", config.siteName)
                put("supportPhone", config.supportPhone)
                put("supportWhatsApp", config.supportWhatsApp)
                put("depositFeeRate", config.depositFeeRate)
                put("carrierTopupFeeRate", config.carrierTopupFeeRate)
                put("orderShippingFeeRate", config.orderShippingFeeRate)
                put("cashbackRate", config.cashbackRate)
                put("minDeposit", config.minDeposit)
                put("maxDeposit", config.maxDeposit)
                put("workerControlledCarrierBalance", true)
                put("requireStrictTripleLink", config.requireStrictTripleLink)
            })
        }
        val res = postJson(body) ?: return false
        return res.optBoolean("ok", false)
    }

    suspend fun resolveOrder(
        reqId: String,
        decision: String,
        replyText: String? = null,
        amount: Double? = null
    ): Boolean {
        val body = JSONObject().apply {
            put("action", "apk_resolve_order")
            put("reqId", reqId)
            put("decision", decision)
            if (!replyText.isNullOrBlank()) put("replyText", replyText)
            if (amount != null && amount > 0.0) put("amount", amount)
        }
        val res = postJson(body) ?: return false
        return res.optBoolean("ok", false)
    }

    suspend fun adjustBalance(userId: String, mode: String, amount: Double, note: String = ""): Boolean {
        val body = JSONObject().apply {
            put("action", "apk_adjust_balance")
            put("userId", userId)
            put("mode", mode)
            put("amount", amount)
            put("note", note)
        }
        val res = postJson(body) ?: return false
        return res.optBoolean("ok", false)
    }

    suspend fun createAccount(username: String, password: String, initialBalance: Double = 0.0): Pair<Boolean, String> {
        val body = JSONObject().apply {
            put("action", "apk_create_account")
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

    private fun parseConfig(obj: JSONObject?): SiteConfig {
        if (obj == null) return SiteConfig()
        return SiteConfig(
            siteName = obj.optString("siteName", "شحنة ماكس"),
            supportPhone = obj.optString("supportPhone", "01016951659"),
            supportWhatsApp = obj.optString("supportWhatsApp", "201016951659"),
            depositFeeRate = obj.optDouble("depositFeeRate", 0.02),
            carrierTopupFeeRate = obj.optDouble("carrierTopupFeeRate", 0.15),
            orderShippingFeeRate = obj.optDouble("orderShippingFeeRate", 0.01),
            cashbackRate = obj.optDouble("cashbackRate", 0.0025),
            minDeposit = obj.optDouble("minDeposit", 5.0),
            maxDeposit = obj.optDouble("maxDeposit", 10000.0),
            workerControlledCarrierBalance = obj.optBoolean("workerControlledCarrierBalance", true),
            requireStrictTripleLink = obj.optBoolean("requireStrictTripleLink", false)
        )
    }

    private fun parseEndpoint(obj: JSONObject?, defaultOnline: Boolean = false): TripleLinkEndpoint {
        if (obj == null) return TripleLinkEndpoint(online = defaultOnline)
        return TripleLinkEndpoint(
            online = obj.optBoolean("online", defaultOnline),
            lastSeen = obj.optLong("lastSeen", 0L),
            siteUrl = obj.optString("siteUrl", ""),
            deviceId = obj.optString("deviceId", "")
        )
    }

    private fun parseLinkStatus(obj: JSONObject?): TripleLinkStatus {
        if (obj == null) return TripleLinkStatus()
        return TripleLinkStatus(
            allConnected = obj.optBoolean("allConnected", false),
            client = parseEndpoint(obj.optJSONObject("client"), false),
            worker = parseEndpoint(obj.optJSONObject("worker"), true),
            apk = parseEndpoint(obj.optJSONObject("apk"), false)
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
                    createdAt = o.optLong("createdAt", 0L)
                )
            )
        }
        return list
    }

    private fun parseOrders(arr: JSONArray?): List<AdminOrderItem> {
        if (arr == null) return emptyList()
        val list = mutableListOf<AdminOrderItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                AdminOrderItem(
                    reqId = o.optString("reqId", ""),
                    action = o.optString("action", ""),
                    type = o.optString("type", ""),
                    userId = o.optString("userId", ""),
                    username = o.optString("username", ""),
                    wallet = o.optString("wallet", ""),
                    method = o.optString("method", ""),
                    carrier = o.optString("carrier", ""),
                    phone = o.optString("phone", ""),
                    number = o.optString("number", ""),
                    amount = o.optDouble("amount", 0.0),
                    net = o.optDouble("net", 0.0),
                    paid = o.optDouble("paid", 0.0),
                    status = o.optString("status", ""),
                    replyText = o.optString("replyText", ""),
                    time = o.optString("time", "")
                )
            )
        }
        return list
    }

    private fun parseBindings(obj: JSONObject?): Map<String, SiteBindingInfo> {
        if (obj == null) return emptyMap()
        val map = mutableMapOf<String, SiteBindingInfo>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val o = obj.optJSONObject(k) ?: continue
            val permsArr = o.optJSONArray("permissions")
            val perms = mutableListOf<String>()
            if (permsArr != null) {
                for (i in 0 until permsArr.length()) {
                    perms.add(permsArr.optString(i))
                }
            }
            if (perms.isEmpty()) perms.add("all")
            map[k] = SiteBindingInfo(
                siteUrl = o.optString("siteUrl", k),
                label = o.optString("label", k),
                role = o.optString("role", "operator"),
                permissions = perms,
                adminKey = o.optString("adminKey", ""),
                updatedAt = o.optLong("updatedAt", 0L)
            )
        }
        return map
    }
}
