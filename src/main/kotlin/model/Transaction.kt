package org.example.model

import java.time.LocalDateTime

enum class TransactionType {
    CREDIT,
    DEBIT
}

enum class Currency {
    BRL,
    USD
}

enum class TransactionStatus {
    SUCCEEDED,
    DENIED,
}

data class TransactionPayload (
    val type: TransactionType,
    // in cents
    val amount: Int,
    val currency: Currency,
    val accountId: String,
)

data class Transaction (
    val type: TransactionType,
    // in cents
    val amount: Int,
    val currency: Currency,
    val accountId: String,
    val timestamp: LocalDateTime,
    val status: TransactionStatus,
    val denialReason: String? = null,
    val id: String,
)

data class TransactionAmountResponse(
    val value: Int,
    val currency: Currency,
)

data class TransactionResponse(
    val id: String,
    val type: TransactionType,
    val amount: TransactionAmountResponse,
    val status: TransactionStatus,
    val timestamp: LocalDateTime,
)

data class TransactionAndAccountResponse(
    val account: AccountResponse? = null,
    val transaction: TransactionResponse
)