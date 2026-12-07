package com.sh7namax.control.data.network

import com.google.gson.annotations.SerializedName

data class PendingDepositsResponse(
    @SerializedName("ok") val ok: Boolean? = null,
    @SerializedName("count") val count: Int? = null,
    @SerializedName("deposits") val deposits: List<DepositDto>? = null,
    @SerializedName("wallet") val wallet: WalletConfigDto? = null,
    @SerializedName("message") val message: String? = null
)

data class DepositDto(
    @SerializedName("reqId") val reqId: String = "",
    @SerializedName("userId") val userId: String? = "",
    @SerializedName("username") val username: String? = "",
    @SerializedName("senderWallet") val senderWallet: String? = "",
    @SerializedName("receivingWallet") val receivingWallet: String? = "",
    @SerializedName("method") val method: String? = "",
    @SerializedName("netAmount") val netAmount: Double? = 0.0,
    @SerializedName("paidAmount") val paidAmount: Double? = 0.0,
    @SerializedName("cashback") val cashback: Double? = 0.0,
    @SerializedName("status") val status: String? = "pending",
    @SerializedName("createdAt") val createdAt: Long? = null
)

data class WalletConfigDto(
    @SerializedName("provider") val provider: String? = "vodafone",
    @SerializedName("providerLabel") val providerLabel: String? = "فودافون كاش",
    @SerializedName("walletNumber") val walletNumber: String? = "",
    @SerializedName("note") val note: String? = ""
)

data class DecideDepositRequest(
    @SerializedName("action") val action: String = "admin_decide_deposit",
    @SerializedName("adminKey") val adminKey: String,
    @SerializedName("reqId") val reqId: String,
    @SerializedName("decision") val decision: String // "approve" or "reject"
)

data class UpdateWalletRequest(
    @SerializedName("action") val action: String = "update_wallet_config",
    @SerializedName("adminKey") val adminKey: String,
    @SerializedName("provider") val provider: String,
    @SerializedName("providerLabel") val providerLabel: String,
    @SerializedName("walletNumber") val walletNumber: String,
    @SerializedName("note") val note: String
)

data class IncomingPaymentMatchRequest(
    @SerializedName("action") val action: String = "ai_incoming_payment",
    @SerializedName("adminKey") val adminKey: String,
    @SerializedName("amount") val amount: Double,
    @SerializedName("sender") val sender: String?,
    @SerializedName("reference") val reference: String?,
    @SerializedName("rawText") val rawText: String
)

data class ApiActionResponse(
    @SerializedName("ok") val ok: Boolean? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("matchedReqId") val matchedReqId: String? = null
)
