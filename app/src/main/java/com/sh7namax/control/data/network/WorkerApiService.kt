package com.sh7namax.control.data.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface WorkerApiService {

    @GET("api/admin/pending-deposits")
    suspend fun getPendingDeposits(
        @Query("adminKey") adminKey: String = WorkerConfig.ADMIN_KEY,
        @Header("X-Admin-Key") headerKey: String = WorkerConfig.ADMIN_KEY
    ): PendingDepositsResponse

    @GET("api/admin/clients-overview")
    suspend fun getClientsOverview(
        @Query("adminKey") adminKey: String = WorkerConfig.ADMIN_KEY,
        @Header("X-Admin-Key") headerKey: String = WorkerConfig.ADMIN_KEY
    ): ClientsOverviewResponse

    @POST("api/admin/decide-deposit")
    suspend fun decideDeposit(
        @Body body: DecideDepositRequest,
        @Header("X-Admin-Key") headerKey: String = WorkerConfig.ADMIN_KEY
    ): ApiActionResponse

    @POST("api/admin/wallet-config")
    suspend fun updateWalletConfig(
        @Body body: UpdateWalletRequest,
        @Header("X-Admin-Key") headerKey: String = WorkerConfig.ADMIN_KEY
    ): ApiActionResponse

    @POST("api/apk/incoming-payment")
    suspend fun sendIncomingPaymentMatch(
        @Body body: IncomingPaymentMatchRequest,
        @Header("X-Admin-Key") headerKey: String = WorkerConfig.ADMIN_KEY
    ): ApiActionResponse

    @POST("/")
    suspend fun refundClientOrder(
        @Body body: RefundOrderRequest,
        @Header("X-Admin-Key") headerKey: String = WorkerConfig.ADMIN_KEY
    ): ApiActionResponse

    @POST("/")
    suspend fun adjustClientBalance(
        @Body body: AdjustBalanceRequest,
        @Header("X-Admin-Key") headerKey: String = WorkerConfig.ADMIN_KEY
    ): ApiActionResponse
}

object WorkerConfig {
    const val BASE_URL = "https://yellow-mouse-aca6.alkhdry108.workers.dev/"
    const val ADMIN_KEY = "SH7NA_APK_SECRET_2026"
}

object NetworkClient {
    val api: WorkerApiService by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }

        val okHttp = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl(WorkerConfig.BASE_URL)
            .client(okHttp)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WorkerApiService::class.java)
    }
}
