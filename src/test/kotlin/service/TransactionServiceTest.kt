package service

import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.example.exceptions.AccountDoesNotHaveEnoughFundsException
import org.example.model.Account
import org.example.model.AccountPayloadStatus
import org.example.model.Currency
import org.example.model.Transaction
import org.example.model.TransactionPayload
import org.example.model.TransactionStatus
import org.example.model.TransactionType
import org.example.repository.TransactionRepository
import org.example.service.AccountService
import org.example.service.TransactionService
import org.junit.jupiter.api.AfterEach
import java.time.LocalDateTime
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class TransactionServiceTest {
    private val accountService: AccountService = mockk<AccountService>()
    private val transactionRepository: TransactionRepository = mockk<TransactionRepository>()

    private val transactionService = TransactionService(accountService, transactionRepository)

    val account = Account(
        id = UUID.randomUUID().toString(),
        owner = UUID.randomUUID().toString(),
        created_at = "1651941947",
        status = AccountPayloadStatus.ENABLED,
        balances = mutableMapOf(
            Currency.BRL to 100
        )
    )

    val transactionPayload = TransactionPayload(
        type = TransactionType.DEBIT,
        amount = 50,
        currency = Currency.BRL,
        accountId = account.id
    )

    val transaction = Transaction(
        type = TransactionType.DEBIT,
        amount = 50,
        currency = Currency.BRL,
        accountId = account.id,
        timestamp = LocalDateTime.now(),
        status = TransactionStatus.SUCCEEDED,
        id = UUID.randomUUID().toString(),
    )

    @AfterEach
    fun tearDown() {
        clearAllMocks()
    }

    @Test
    fun `transaction should happen if type is debit and balance is higher than transaction amount`() {
        val accountId = account.id

        every {
            accountService.getAccount(accountId)
        } returns account

        every {
            transactionRepository.createTransaction(match {
                it.type == TransactionType.DEBIT &&
                        it.amount == transactionPayload.amount &&
                        it.currency == transactionPayload.currency &&
                        it.status == TransactionStatus.SUCCEEDED
            })
        } returns transaction

        every { accountService.applyTransactionToAccount(match {
            it.type == TransactionType.DEBIT &&
                    it.amount == 50 &&
                    it.accountId == accountId
        }) } returns account.copy(
            balances = mutableMapOf(
                Currency.BRL to 50
            )
        )

        val result = transactionService.authorizeTransaction(transactionPayload)

        assertEquals(result.second!!.balances[Currency.BRL], 50)

        verify(exactly = 1) { transactionRepository.createTransaction(any()) }
        verify(exactly = 1) { accountService.applyTransactionToAccount(any()) }
    }

    @Test
    fun `transaction should be denied if type is debit and balance is lower than transaction amount`() {
        val account = account.copy(
            balances = mutableMapOf(
                Currency.BRL to 49
            )
        )

        val accountId = account.id

        every {
            accountService.getAccount(accountId)
        } returns account

        every {
            transactionRepository.createTransaction(match {
                it.type == TransactionType.DEBIT &&
                        it.amount == transactionPayload.amount &&
                        it.currency == transactionPayload.currency &&
                        it.status == TransactionStatus.DENIED
            })
        } returns transaction

        every { accountService.applyTransactionToAccount(match {
            it.type == TransactionType.DEBIT &&
                    it.amount == 50 &&
                    it.accountId == accountId
        }) } throws AccountDoesNotHaveEnoughFundsException()

        val result = transactionService.authorizeTransaction(transactionPayload)

        assertEquals(result.second!!.balances[Currency.BRL], 49)
        assertEquals(result.first.status, TransactionStatus.DENIED)

        verify(exactly = 1) { accountService.getAccount(any()) }
        verify(exactly = 1) { transactionRepository.createTransaction(any()) }
        verify(exactly = 1) { accountService.applyTransactionToAccount(any()) }
    }

    @Test
    fun `transaction should be happen if type is credit`() {
        val transactionPayload = transactionPayload.copy(
            type = TransactionType.CREDIT
        )
        val accountId = account.id

        every {
            accountService.getAccount(accountId)
        } returns account

        every {
            transactionRepository.createTransaction(match {
                it.type == TransactionType.CREDIT &&
                        it.amount == transactionPayload.amount &&
                        it.currency == transactionPayload.currency &&
                        it.status == TransactionStatus.SUCCEEDED
            })
        } returns transaction

        every { accountService.applyTransactionToAccount(match {
            it.type == TransactionType.CREDIT &&
                    it.amount == 50 &&
                    it.accountId == accountId
        }) } returns account.copy(
            balances = mutableMapOf(
                Currency.BRL to 150
            )
        )

        val result = transactionService.authorizeTransaction(transactionPayload)

        assertEquals(result.second!!.balances[Currency.BRL], 150)
        assertEquals(result.first.status, TransactionStatus.SUCCEEDED)

        verify(exactly = 1) { transactionRepository.createTransaction(any()) }
        verify(exactly = 1) { accountService.applyTransactionToAccount(any()) }
    }

    @Test
    fun `transaction should be denied if account does not exist or is not created yet`() {
        val accountId = account.id

        every { accountService.applyTransactionToAccount(match {
            it.type == TransactionType.DEBIT &&
                    it.amount == 50 &&
                    it.accountId == accountId
        }) } throws IllegalArgumentException("")

        val result = transactionService.authorizeTransaction(transactionPayload)

        assertEquals(result.second, null)
        assertEquals(result.first.status, TransactionStatus.DENIED)

        verify(exactly = 1) { accountService.applyTransactionToAccount(any()) }
        verify(exactly = 0) { transactionRepository.createTransaction(any()) }
    }

    @Test
    fun `transaction should be happen if type is credit for a currency that the account does not have balance yet`() {
        val transactionPayload = transactionPayload.copy(
            type = TransactionType.CREDIT,
            currency = Currency.USD
        )
        val accountId = account.id

        every {
            accountService.getAccount(accountId)
        } returns account

        every {
            transactionRepository.createTransaction(match {
                it.type == TransactionType.CREDIT &&
                        it.amount == transactionPayload.amount &&
                        it.currency == transactionPayload.currency &&
                        it.status == TransactionStatus.SUCCEEDED
            })
        } returns transaction

        every { accountService.applyTransactionToAccount(match {
            it.type == TransactionType.CREDIT &&
                    it.amount == 50 &&
                    it.accountId == accountId &&
                    it.currency == Currency.USD
        }) } returns account.copy(
            balances = mutableMapOf(
                Currency.BRL to 100,
                Currency.USD to 50
            )
        )

        val result = transactionService.authorizeTransaction(transactionPayload)

        verify(exactly = 1) { accountService.applyTransactionToAccount(any()) }
        verify(exactly = 1) { transactionRepository.createTransaction(any()) }

        assertEquals(result.second!!.balances[Currency.USD], 50)
        assertEquals(result.second!!.balances[Currency.BRL], 100)
        assertEquals(result.first.status, TransactionStatus.SUCCEEDED)
    }
}