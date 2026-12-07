package com.sh7namax.control.data.api

import android.content.Context
import com.google.gson.Gson
import com.sh7namax.control.data.model.*
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

private const val ADMIN_KEY = "SH7NA_APK_SECRET_2026"

class WorkerRepository(context: Context) {
    private val prefs = context.getSharedPreferences("wallet_admin_cache", Context.MODE_PRIVATE)
    private val gson = Gson()

    private val api: WorkerApi = Retrofit.Builder()
        .baseUrl("https://yellow-mouse-aca6.alkhdry108.workers.dev/")
        .client(
            OkHttpClient.Builder()
                .addInterceptor(Interceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("X-Admin-Key", ADMIN_KEY)
                            .build()
                    )
                })
                .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
                .build()
        )
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(WorkerApi::class.java)

    fun cached(): CachedSnapshot = try {
        gson.fromJson(prefs.getString("snapshot", null), CachedSnapshot::class.java) ?: CachedSnapshot()
    } catch (_: Exception) {
        CachedSnapshot()
    }

    private fun save(snapshot: CachedSnapshot) {
        prefs.edit().putString("snapshot", gson.toJson(snapshot)).apply()
    }

    suspend fun refresh(): CachedSnapshot {
        val response = api.pending(ADMIN_KEY)
        check(response.ok) { "تعذر تحميل البيانات" }
        val snapshot = CachedSnapshot(response.deposits, response.wallet ?: cached().wallet)
        save(snapshot)
        return snapshot
    }

    suspend fun decide(reqId: String, approve: Boolean): ApiResult = api.decide(
        DecisionBody(
            adminKey = ADMIN_KEY,
            reqId = reqId,
            decision = if (approve) "approve" else "reject"
        )
    )

    suspend fun updateWallet(provider: String, label: String, number: String, note: String): ApiResult =
        api.updateWallet(
            WalletBody(
                adminKey = ADMIN_KEY,
                provider = provider,
                providerLabel = label,
                walletNumber = number,
                note = note
            )
        )

    fun cache(snapshot: CachedSnapshot) = save(snapshot)
}
