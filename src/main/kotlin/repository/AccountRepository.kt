package org.example.repository

import org.example.exceptions.AccountDoesNotHaveEnoughFundsException
import org.example.model.Account
import org.example.model.AccountPayload
import org.example.model.Transaction
import org.example.model.TransactionType
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.util.concurrent.ConcurrentHashMap


@Repository
class AccountRepository {
    private val accounts: ConcurrentHashMap<String, Account> = ConcurrentHashMap<String, Account>()
    private val log = LoggerFactory.getLogger(javaClass)

    fun getAccount(id: String): Account? {
        return accounts.get(id)
    }

    fun createAccount(account: Account): Account {
        val prev = accounts.putIfAbsent(account.id, account)
        if (prev == null) {
            log.info("account_created id={} owner={}", account.id, account.owner)
            return account
        } else {
            log.debug("account_exists id={}", account.id)
            return prev
        }
    }

    fun applyTransaction(transaction: Transaction): Account? {
        log.debug("apply_transaction accountId={} type={} amount={} currency={}",
            transaction.accountId, transaction.type, transaction.amount, transaction.currency)
        accounts.compute(transaction.accountId) { _, current ->
            requireNotNull(current) { "ACCOUNT_NOT_FOUND" }
            val balances = current.balances.toMutableMap()
            val old = balances.getOrDefault(transaction.currency, 0)
            val newBal = if (transaction.type == TransactionType.DEBIT) old - transaction.amount else old + transaction.amount
            if (transaction.type == TransactionType.DEBIT && newBal < 0) {
                log.warn("insufficient_funds accountId={} balance={} amount={} currency={}",
                    transaction.accountId, old, transaction.amount, transaction.currency)
                throw AccountDoesNotHaveEnoughFundsException()
            }
            val updated = current.copy(balances = balances.apply { put(transaction.currency, newBal) })
            log.debug("balance_updated accountId={} currency={} old={} new={}",
                transaction.accountId, transaction.currency, old, newBal)
            updated
        }

        return getAccount(transaction.accountId)
    }
}