package org.example.sqs

import org.example.model.AccountPayload

data class OpenAccountMessage(
    val account: AccountPayload,
)