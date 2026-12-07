package com.sh7namax.control.data.model

data class Deposit(
    val reqId: String = "",
    val userId: String = "",
    val username: String = "",
    val senderWallet: String = "",
    val receivingWallet: String = "",
    val method: String = "",
    val net: Double = 0.0,
    val paid: Double = 0.0,
    val cashback: Double = 0.0,
    val status: String = "pending",
    val createdAt: Long = 0L,
    val expiresAt: Long = 0L
)

data class WalletConfig(
    val provider: String = "vodafone",
    val providerLabel: String = "فودافون كاش",
    val walletNumber: String = "",
    val note: String = "",
    val updatedAt: String = ""
)

data class PendingResponse(
    val ok: Boolean = false,
    val count: Int = 0,
    val deposits: List<Deposit> = emptyList(),
    val wallet: WalletConfig? = null
)

data class ApiResult(
    val ok: Boolean = false,
    val reqId: String? = null,
    val status: String? = null,
    val reply: String? = null,
    val wallet: WalletConfig? = null
)

data class DecisionBody(
    val action: String = "admin_decide_deposit",
    val adminKey: String,
    val reqId: String,
    val decision: String
)

data class WalletBody(
    val action: String = "update_wallet_config",
    val adminKey: String,
    val provider: String,
    val providerLabel: String,
    val walletNumber: String,
    val note: String
)

data class CachedSnapshot(
    val deposits: List<Deposit> = emptyList(),
    val wallet: WalletConfig = WalletConfig()
)
