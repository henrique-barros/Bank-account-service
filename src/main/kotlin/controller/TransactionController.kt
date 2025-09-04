package org.example.controller

import org.example.model.Account
import org.example.model.AccountBalanceResponse
import org.example.model.AccountResponse
import org.example.model.Transaction
import org.example.model.TransactionAmountResponse
import org.example.model.TransactionAndAccountResponse
import org.example.model.TransactionPayload
import org.example.model.TransactionResponse
import org.example.service.TransactionService
import org.slf4j.LoggerFactory
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
class TransactionController(
    private val transactionService: TransactionService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @PostMapping("/transaction")
    fun authorizeTransaction(@RequestBody transactionPayload: TransactionPayload): TransactionAndAccountResponse {
        log.info("http_transaction_request accountId={} type={} amount={} currency={}",
            transactionPayload.accountId, transactionPayload.type, transactionPayload.amount, transactionPayload.currency)

        val result = transactionService.authorizeTransaction(transactionPayload)
        val resp = buildResponse(result)

        log.info("http_transaction_request accountId={} status={} balance={}",
            transactionPayload.accountId,
            resp.transaction.status,
            resp.account?.balance?.amount)

        return resp
    }

    private fun buildResponse(transactionAndAccount: Pair<Transaction, Account?>): TransactionAndAccountResponse {
        val transaction = transactionAndAccount.first
        val account = transactionAndAccount.second
        return TransactionAndAccountResponse(
            transaction = TransactionResponse(
                id = transaction.id,
                type = transaction.type,
                amount = TransactionAmountResponse(
                    value = transaction.amount,
                    currency = transaction.currency
                ),
                status = transaction.status,
                timestamp = transaction.timestamp
            ),
            account = account?.let {
                AccountResponse(
                    id = it.id,
                    balance = AccountBalanceResponse(
                        amount = it.balances[transaction.currency] ?: 0,
                        currency = transaction.currency
                    )
                )
            }
        )
    }
}