package com.sh7namax.control.data.network

import com.google.gson.annotations.SerializedName

data class PendingDepositsResponse(
    @SerializedName("ok") val ok: Boolean? = null,
    @SerializedName("count") val count: Int? = null,
    @SerializedName("deposits") val deposits: List<DepositDto>? = null,
    @SerializedName("wallet") val wallet: WalletConfigDto? = null,
    @SerializedName("wallets") val wallets: Map<String, String>? = null,
    @SerializedName("message") val message: String? = null
)

data class DepositDto(
    @SerializedName("reqId") val reqId: String = "",
    @SerializedName("userId") val userId: String? = "",
    @SerializedName("username") val username: String? = "",
    @SerializedName("senderWallet") val senderWallet: String? = "",
    @SerializedName("receivingWallet") val receivingWallet: String? = "",
    @SerializedName("method") val method: String? = "vodafone",
    @SerializedName("net") val net: Double? = null,
    @SerializedName("paid") val paid: Double? = null,
    @SerializedName("netAmount") val netAmount: Double? = null,
    @SerializedName("paidAmount") val paidAmount: Double? = null,
    @SerializedName("cashback") val cashback: Double? = 0.0,
    @SerializedName("status") val status: String? = "pending",
    @SerializedName("createdAt") val createdAt: Long? = null,
    @SerializedName("expiresAt") val expiresAt: Long? = null
) {
    fun resolvedNet(): Double = net ?: netAmount ?: 0.0
    fun resolvedPaid(): Double = paid ?: paidAmount ?: 0.0
}

data class WalletConfigDto(
    @SerializedName("provider") val provider: String? = "vodafone",
    @SerializedName("providerLabel") val providerLabel: String? = "فودافون كاش",
    @SerializedName("walletNumber") val walletNumber: String? = "01016594873",
    @SerializedName("note") val note: String? = "",
    @SerializedName("wallets") val wallets: Map<String, String>? = null,
    @SerializedName("updatedAt") val updatedAt: String? = null
)

data class DecideDepositRequest(
    @SerializedName("action") val action: String = "admin_decide_deposit",
    @SerializedName("adminKey") val adminKey: String,
    @SerializedName("reqId") val reqId: String,
    @SerializedName("decision") val decision: String, // "approve" or "reject"
    @SerializedName("reason") val reason: String? = null
)

data class UpdateWalletRequest(
    @SerializedName("action") val action: String = "update_wallet_config",
    @SerializedName("adminKey") val adminKey: String,
    @SerializedName("provider") val provider: String,
    @SerializedName("providerLabel") val providerLabel: String,
    @SerializedName("walletNumber") val walletNumber: String,
    @SerializedName("note") val note: String,
    @SerializedName("wallets") val wallets: Map<String, String>? = null
)

data class IncomingPaymentMatchRequest(
    @SerializedName("action") val action: String = "ai_incoming_payment",
    @SerializedName("adminKey") val adminKey: String,
    @SerializedName("amount") val amount: Double,
    @SerializedName("sender") val sender: String?,
    @SerializedName("reference") val reference: String?,
    @SerializedName("rawText") val rawText: String
)

data class RefundOrderRequest(
    @SerializedName("action") val action: String = "admin_refund_order",
    @SerializedName("adminKey") val adminKey: String,
    @SerializedName("userId") val userId: String,
    @SerializedName("orderReqId") val orderReqId: String,
    @SerializedName("amount") val amount: Double? = null,
    @SerializedName("reason") val reason: String
)

data class AdjustBalanceRequest(
    @SerializedName("action") val action: String = "admin_adjust_balance",
    @SerializedName("adminKey") val adminKey: String,
    @SerializedName("userId") val userId: String,
    @SerializedName("delta") val delta: Double,
    @SerializedName("reason") val reason: String
)

data class OrderLineItemDto(
    @SerializedName("game") val game: String? = null,
    @SerializedName("name") val name: String = "",
    @SerializedName("price") val price: Double = 0.0,
    @SerializedName("id") val playerId: String = "",
    @SerializedName("playerName") val playerName: String? = null
)

data class ClientOrderDto(
    @SerializedName("reqId") val reqId: String = "",
    @SerializedName("userId") val userId: String = "",
    @SerializedName("amount") val amount: Double = 0.0,
    @SerializedName("subtotal") val subtotal: Double = 0.0,
    @SerializedName("shippingFee") val shippingFee: Double = 0.0,
    @SerializedName("items") val items: List<OrderLineItemDto> = emptyList(),
    @SerializedName("status") val status: String = "confirmed",
    @SerializedName("replyText") val replyText: String? = null,
    @SerializedName("refundReason") val refundReason: String? = null,
    @SerializedName("time") val time: String? = null,
    @SerializedName("createdAt") val createdAt: Long = 0L
)

data class ClientLedgerItemDto(
    @SerializedName("reqId") val reqId: String = "",
    @SerializedName("refOrderId") val refOrderId: String? = null,
    @SerializedName("userId") val userId: String = "",
    @SerializedName("source") val source: String = "",
    @SerializedName("type") val type: String = "",
    @SerializedName("sign") val sign: String = "+",
    @SerializedName("amount") val amount: Double = 0.0,
    @SerializedName("net") val net: Double? = null,
    @SerializedName("paid") val paid: Double? = null,
    @SerializedName("cashback") val cashback: Double? = null,
    @SerializedName("wallet") val wallet: String? = null,
    @SerializedName("method") val method: String? = null,
    @SerializedName("status") val status: String = "",
    @SerializedName("replyText") val replyText: String? = null,
    @SerializedName("reason") val reason: String? = null,
    @SerializedName("delayedConfirmed") val delayedConfirmed: Boolean? = null,
    @SerializedName("time") val time: String? = null
)

data class ClientOverviewDto(
    @SerializedName("userId") val userId: String = "",
    @SerializedName("username") val username: String = "",
    @SerializedName("balance") val balance: Double = 0.0,
    @SerializedName("cashback") val cashback: Double = 0.0,
    @SerializedName("updatedAt") val updatedAt: Long = 0L,
    @SerializedName("ledger") val ledger: List<ClientLedgerItemDto> = emptyList(),
    @SerializedName("orders") val orders: List<ClientOrderDto> = emptyList()
)

data class ClientsOverviewResponse(
    @SerializedName("ok") val ok: Boolean? = null,
    @SerializedName("count") val count: Int? = null,
    @SerializedName("clients") val clients: List<ClientOverviewDto>? = null,
    @SerializedName("message") val message: String? = null
)

data class ApiActionResponse(
    @SerializedName("ok") val ok: Boolean? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("matchedReqId") val matchedReqId: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("reply") val reply: String? = null,
    @SerializedName("wallet") val wallet: WalletConfigDto? = null,
    @SerializedName("wallets") val wallets: Map<String, String>? = null
)
