package com.sh7namax.control.data.api

import com.sh7namax.control.data.model.*
import retrofit2.http.*

interface WorkerApi {
    @GET("api/admin/pending-deposits")
    suspend fun pending(@Query("adminKey") key: String): PendingResponse

    @POST("api/admin/decide-deposit")
    suspend fun decide(@Body body: DecisionBody): ApiResult

    @POST("api/admin/wallet-config")
    suspend fun updateWallet(@Body body: WalletBody): ApiResult
}
