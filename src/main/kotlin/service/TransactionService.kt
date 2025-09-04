package org.example.service

import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.Timer
import org.example.exceptions.AccountDoesNotHaveEnoughFundsException
import org.example.model.Account
import org.example.model.Transaction
import org.example.model.TransactionPayload
import org.example.model.TransactionStatus
import org.example.repository.TransactionRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.LocalDateTime
import java.util.UUID

@Service
class TransactionService(
    private val accountService: AccountService,
    private val transactionRepository: TransactionRepository,
    private val meterRegistry: MeterRegistry,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun authorizeTransaction(transactionPayload: TransactionPayload): Pair<Transaction, Account?> {
        val sample = Timer.start(meterRegistry)
        var finalStatus = TransactionStatus.DENIED

        try {
            log.info("transaction_authorize start accountId={} type={} amount={} currency={}",
                transactionPayload.accountId, transactionPayload.type, transactionPayload.amount, transactionPayload.currency)
            val transaction = buildTransaction(
                transactionPayload,
                TransactionStatus.SUCCEEDED,
            )

            val updatedAccount = accountService.applyTransactionToAccount(transaction)

            transactionRepository.createTransaction(
                transaction
            )

            finalStatus = TransactionStatus.SUCCEEDED
            meterRegistry.counter(
                "transactions_total",
                "status", "SUCCEEDED",
                "type", transactionPayload.type.name,
                "currency", transactionPayload.currency.name
            ).increment()

            log.info("transaction_authorize done status=SUCCEEDED accountId={} newBalance={}",
                transactionPayload.accountId, updatedAccount?.balances?.get(transactionPayload.currency))

            return Pair(transaction, updatedAccount)
        } catch (e: AccountDoesNotHaveEnoughFundsException) {
            val transaction = buildTransaction(
                transactionPayload,
                TransactionStatus.DENIED,
                "Not enough funds"
            )

            transactionRepository.createTransaction(
                transaction
            )

            val account = accountService.getAccount(transaction.accountId)

            finalStatus = TransactionStatus.DENIED
            meterRegistry.counter(
                "transactions_total",
                "status", "DENIED",
                "reason", "INSUFFICIENT_FUNDS",
                "type", transactionPayload.type.name,
                "currency", transactionPayload.currency.name
            ).increment()

            log.warn("transaction_authorize denied reason=INSUFFICIENT_FUNDS accountId={} balance={} amount={} currency={}",
                transactionPayload.accountId,
                account.balances[transactionPayload.currency], transactionPayload.amount, transactionPayload.currency)

            return Pair(transaction, account)
        } catch (e: IllegalArgumentException) {
            val transaction = buildTransaction(
                transactionPayload,
                TransactionStatus.DENIED,
                "Account does not exist"
            )

            finalStatus = TransactionStatus.DENIED
            meterRegistry.counter(
                "transactions_total",
                "status", "DENIED",
                "reason", "ACCOUNT_NOT_FOUND",
                "type", transactionPayload.type.name,
                "currency", transactionPayload.currency.name
            ).increment()

            log.warn("transaction_authorize denied reason=ACCOUNT_NOT_FOUND accountId={} type={} amount={} currency={}",
                transactionPayload.accountId, transactionPayload.type, transactionPayload.amount, transactionPayload.currency)

            return Pair(transaction, null)
        } finally {
            sample.stop(
                meterRegistry.timer(
                    "transaction_authorize_duration",
                    "status", finalStatus.name,
                    "type", transactionPayload.type.name,
                    "currency", transactionPayload.currency.name
                )
            )
        }
    }

    fun subtractAmountFromBalance(balance: Int?, amount: Int): Int {
        (balance ?: 0).let {
            if (it < amount) {
                throw AccountDoesNotHaveEnoughFundsException()
            } else {
                return it - amount
            }
        }
    }

    fun addAmountToBalance(balance: Int?, amount: Int): Int {
        return amount + (balance ?: 0)
    }

    fun buildTransaction(
        transactionPayload: TransactionPayload,
        status: TransactionStatus,
        reason: String? = null
    ): Transaction {
        return Transaction(
            amount = transactionPayload.amount,
            accountId = transactionPayload.accountId,
            type = transactionPayload.type,
            currency = transactionPayload.currency,
            status = status,
            denialReason = reason,
            timestamp = LocalDateTime.now(),
            id = UUID.randomUUID().toString(),
        )
    }
}