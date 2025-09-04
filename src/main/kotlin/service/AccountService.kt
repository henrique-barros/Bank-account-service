package org.example.service

import org.example.exceptions.AccountDoesNotExistException
import org.example.model.Account
import org.example.repository.AccountRepository
import org.example.model.AccountPayload
import org.example.model.Transaction
import org.springframework.stereotype.Service

@Service
class AccountService(
    private val accountRepository: AccountRepository
) {
    fun createAccountIfNotExists(newAccountPayload: AccountPayload): Account {
        val account = accountRepository.getAccount(newAccountPayload.id)
        return account ?: accountRepository.createAccount(buildAccountBasedOnPayload(
            newAccountPayload)
        )
    }

    fun getAccount(accountId: String): Account {
        val account = accountRepository.getAccount(accountId)
        return account ?: throw AccountDoesNotExistException()
    }

    fun applyTransactionToAccount(transaction: Transaction): Account? {
        return accountRepository.applyTransaction(transaction)
    }

    private fun buildAccountBasedOnPayload(accountPayload: AccountPayload): Account {
        return Account(
            id = accountPayload.id,
            owner = accountPayload.owner,
            created_at = accountPayload.created_at,
            status = accountPayload.status
        )
    }

}