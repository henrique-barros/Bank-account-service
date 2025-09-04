package org.example.model

enum class AccountPayloadStatus {
    ENABLED,
    DISABLED
}

data class AccountPayload(
    val id: String,
    val owner: String,
    val created_at: String,
    val status: AccountPayloadStatus,
)

data class Account(
    val id: String,
    val owner: String,
    val created_at: String,
    val status: AccountPayloadStatus,
    val balances: MutableMap<Currency, Int> = mutableMapOf()
)

data class AccountBalanceResponse(
    val amount: Int,
    val currency: Currency,
)

data class AccountResponse(
    val id: String,
    val balance: AccountBalanceResponse,
)