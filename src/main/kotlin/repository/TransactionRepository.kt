package org.example.repository

import org.example.model.Transaction
import org.example.model.TransactionPayload
import org.springframework.stereotype.Repository
import java.util.concurrent.ConcurrentHashMap

@Repository
class TransactionRepository {
    private val transactions: ConcurrentHashMap<String, Transaction> = ConcurrentHashMap<String, Transaction>()

    public fun createTransaction(
        transaction: Transaction
    ): Transaction {
        transactions[transaction.id] = transaction
        return transaction
    }


}