// SqsConsumer.kt
package org.example.sqs

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import io.micrometer.core.instrument.MeterRegistry
import org.example.exceptions.CantParseMessageException
import org.example.service.AccountService
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import software.amazon.awssdk.services.sqs.SqsClient
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest
import java.util.concurrent.ThreadLocalRandom
import org.slf4j.LoggerFactory
import java.util.concurrent.TimeUnit

@EnableScheduling
@Component
open class SqsConsumer(
    private val sqs: SqsClient,
    @Value("\${app.sqs.queueUrl}") private val queueUrl: String,
    @Value("\${app.sqs.waitSeconds}") private val waitSeconds: Int,
    @Value("\${app.sqs.maxMessages}") private val maxMessages: Int,
    private val objectMapper: ObjectMapper,
    private val accountService: AccountService,
    private val meterRegistry: MeterRegistry
) {
    companion object {
        private val log = LoggerFactory.getLogger(SqsConsumer::class.java)
    }

    private val mapper = jacksonObjectMapper()


    private val metricsProcessed = meterRegistry.counter("sqs_messages_processed_total")
    private val metricsErrors = meterRegistry.counter("sqs_processing_errors_total")
    private val timer = meterRegistry.timer("sqs_message_process_duration")

    @Scheduled(fixedDelay = 1000)
    fun poll() {
        val req = ReceiveMessageRequest.builder()
            .queueUrl(queueUrl)
            .waitTimeSeconds(waitSeconds)
            .maxNumberOfMessages(maxMessages)
            .visibilityTimeout(30)
            .build()

        val resp = retryWithJitter { sqs.receiveMessage(req) }
        resp.messages().forEach { msg ->
            try {
                val body = msg.body()
                log.info("msg_received messageId={} receiptHandle={}", msg.messageId(), msg.receiptHandle())

                val started = System.nanoTime()
                val payload = parseOpenAccount(body)
                accountService.createAccountIfNotExists(
                    payload.account,
                )

                retryWithJitter {
                    sqs.deleteMessage { it.queueUrl(queueUrl).receiptHandle(msg.receiptHandle()) }
                }
                metricsProcessed.increment()
                timer.record(System.nanoTime() - started, TimeUnit.NANOSECONDS)
            } catch (e: Exception) {
                metricsErrors.increment()
                log.error("Error parsing message messageId={}", msg.messageId())
                saveToDeadLetter("Can't process message", msg.body(), e)
                e.printStackTrace()
            }
        }
    }

    private fun <T> retryWithJitter(
        attempts: Int = 5,
        baseDelayMs: Long = 200,
        maxDelayMs: Long = 2_000,
        block: () -> T
    ): T {
        var delay = baseDelayMs
        repeat(attempts - 1) {
            try { return block() } catch (e: Exception) {
                val sleep = ThreadLocalRandom.current().nextLong(0, delay + 1)
                Thread.sleep(sleep)
                delay = minOf(delay * 2, maxDelayMs)
            }
        }
        return block()
    }

    private fun saveToDeadLetter(reason: String, body: String, exception: Exception) {
        // Send dead letter to a DLQ
    }

    private fun parseOpenAccount(body: String): OpenAccountMessage {
        return objectMapper.readValue(body, OpenAccountMessage::class.java)
    }
}