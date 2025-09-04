package org.example.repository

import org.example.exceptions.AccountDoesNotHaveEnoughFundsException
import org.example.model.Account
import org.example.model.AccountPayloadStatus
import org.example.model.Currency
import org.example.model.Transaction
import org.example.model.TransactionStatus
import org.example.model.TransactionType
import org.junit.jupiter.api.BeforeEach
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith
import java.time.LocalDateTime
import java.util.UUID

class AccountRepositoryTest {

    private lateinit var repo: AccountRepository
    private lateinit var baseAccount: Account

    @BeforeEach
    fun setUp() {
        repo = AccountRepository()
        baseAccount = Account(
            id = UUID.randomUUID().toString(),
            owner = UUID.randomUUID().toString(),
            created_at = "1651941947",
            status = AccountPayloadStatus.ENABLED,
            balances = mutableMapOf(Currency.BRL to 100)
        )
    }

    @Test
    fun `createAccount should insert and getAccount should return it`() {
        repo.createAccount(baseAccount)

        val got = repo.getAccount(baseAccount.id)

        assertEquals(baseAccount.id, got?.id)
        assertEquals(100, got?.balances?.get(Currency.BRL))
    }

    @Test
    fun `createAccount should be idempotent for same id`() {
        repo.createAccount(baseAccount)

        val mutated = baseAccount.copy(
            balances = mutableMapOf(Currency.BRL to 999)
        )
        repo.createAccount(mutated)

        val got = repo.getAccount(baseAccount.id)
        assertNotNull(got)
        assertEquals(100, got.balances[Currency.BRL]) // manteve o primeiro valor
    }

    @Test
    fun `applyTransaction CREDIT should increase existing currency`() {
        repo.createAccount(baseAccount)

        val tx = Transaction(
            type = TransactionType.CREDIT,
            amount = 50,
            currency = Currency.BRL,
            accountId = baseAccount.id,
            timestamp = LocalDateTime.now(),
            status = TransactionStatus.SUCCEEDED,
            id = UUID.randomUUID().toString(),
        )

        val updated = repo.applyTransaction(tx)
        val persisted = repo.getAccount(baseAccount.id)

        assertNotNull(persisted)
        assertEquals(150, persisted.balances[Currency.BRL])

        assertEquals(persisted, updated)
    }

    @Test
    fun `applyTransaction CREDIT should create new currency balance if absent`() {
        repo.createAccount(baseAccount)

        val tx = Transaction(
            type = TransactionType.CREDIT,
            amount = 40,
            currency = Currency.USD,        // moeda que não existia
            accountId = baseAccount.id,
            timestamp = LocalDateTime.now(),
            status = TransactionStatus.SUCCEEDED,
            id = UUID.randomUUID().toString(),
        )

        val updated = repo.applyTransaction(tx)
        val persisted = repo.getAccount(baseAccount.id)

        assertNotNull(persisted)
        assertEquals(100, persisted.balances[Currency.BRL]) // BRL intacto
        assertEquals(40, persisted.balances[Currency.USD])  // USD criado

        assertEquals(persisted, updated)
    }

    @Test
    fun `applyTransaction DEBIT with enough funds should decrease balance`() {
        repo.createAccount(baseAccount)

        val tx = Transaction(
            type = TransactionType.DEBIT,
            amount = 60,
            currency = Currency.BRL,
            accountId = baseAccount.id,
            timestamp = LocalDateTime.now(),
            status = TransactionStatus.SUCCEEDED,
            id = UUID.randomUUID().toString(),
        )

        val updated = repo.applyTransaction(tx)
        val persisted = repo.getAccount(baseAccount.id)

        assertNotNull(persisted)
        assertEquals(40, persisted.balances[Currency.BRL])

        assertEquals(persisted, updated)
    }

    @Test
    fun `applyTransaction DEBIT without funds should throw and not change balance`() {
        repo.createAccount(baseAccount)

        val tx = Transaction(
            type = TransactionType.DEBIT,
            amount = 101,
            currency = Currency.BRL,
            accountId = baseAccount.id,
            timestamp = LocalDateTime.now(),
            status = TransactionStatus.DENIED,
            id = UUID.randomUUID().toString(),
        )

        assertFailsWith<AccountDoesNotHaveEnoughFundsException> {
            repo.applyTransaction(tx)
        }

        val persisted = repo.getAccount(baseAccount.id)
        assertNotNull(persisted)
        assertEquals(100, persisted.balances[Currency.BRL])
    }

    @Test
    fun `applyTransaction for non existent account should throw IllegalArgumentException ACCOUNT_NOT_FOUND`() {
        val tx = Transaction(
            type = TransactionType.CREDIT,
            amount = 10,
            currency = Currency.BRL,
            accountId = "non-existent",
            timestamp = LocalDateTime.now(),
            status = TransactionStatus.DENIED,
            id = UUID.randomUUID().toString(),
        )

        val ex = assertFailsWith<IllegalArgumentException> {
            repo.applyTransaction(tx)
        }
        assertTrue(ex.message?.contains("ACCOUNT_NOT_FOUND") == true)
    }
}