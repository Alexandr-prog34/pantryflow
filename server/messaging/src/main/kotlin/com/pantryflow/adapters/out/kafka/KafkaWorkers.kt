package com.pantryflow.adapters.out.kafka

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.common.serialization.ByteArrayDeserializer
import org.apache.kafka.common.serialization.ByteArraySerializer
import org.apache.kafka.common.serialization.StringDeserializer
import org.apache.kafka.common.serialization.StringSerializer
import org.slf4j.LoggerFactory
import java.time.Duration
import java.util.concurrent.TimeUnit

class KafkaWorkers(
    private val brokers: String,
    private val group: String,
    private val outbox: JpaOutbox,
) : AutoCloseable {
    private val log = LoggerFactory.getLogger(KafkaWorkers::class.java)
    private val job = SupervisorJob()
    private val scope = CoroutineScope(job + Dispatchers.IO)
    private val producer =
        KafkaProducer(
            mapOf(
                "bootstrap.servers" to brokers,
                "acks" to "all",
                "enable.idempotence" to true,
                "max.block.ms" to 3_000,
                "request.timeout.ms" to 3_000,
                "delivery.timeout.ms" to 6_000,
            ),
            StringSerializer(),
            ByteArraySerializer(),
        )

    fun start(
        topic: String,
        handle: (ByteArray) -> Unit,
    ) {
        scope.launch { publishOutbox() }
        scope.launch { consume(topic, handle) }
    }

    private suspend fun publishOutbox() {
        var backoff = 250L
        while (currentCoroutineContext().isActive) {
            try {
                for (event in outbox.pending()) {
                    if (!currentCoroutineContext().isActive) return
                    send(event.topic, event.key, event.payload)
                    outbox.remove(event.id)
                }
                backoff = 250
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log.warn("Cannot publish outbox for {}. Retrying in {} ms", group, backoff, error)
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(5_000)
                continue
            }
            delay(250)
        }
    }

    private suspend fun consume(
        topic: String,
        handle: (ByteArray) -> Unit,
    ) {
        var backoff = 250L
        while (currentCoroutineContext().isActive) {
            try {
                consumeUntilFailure(topic) { event ->
                    handle(event)
                    backoff = 250
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                log.warn("Cannot process {} for {}. Retrying in {} ms", topic, group, backoff, error)
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(5_000)
            }
        }
    }

    private suspend fun consumeUntilFailure(
        topic: String,
        handle: (ByteArray) -> Unit,
    ) {
        val consumer =
            KafkaConsumer(
                mapOf(
                    "bootstrap.servers" to brokers,
                    "group.id" to group,
                    "enable.auto.commit" to false,
                    "auto.offset.reset" to "earliest",
                    "max.poll.records" to 1,
                    "default.api.timeout.ms" to 4_000,
                ),
                StringDeserializer(),
                ByteArrayDeserializer(),
            )
        try {
            consumer.subscribe(listOf(topic))
            while (currentCoroutineContext().isActive) {
                for (record in consumer.poll(Duration.ofMillis(500))) {
                    if (!currentCoroutineContext().isActive) return
                    val payload = record.value()
                    try {
                        handle(payload ?: throw InvalidEvent(IllegalArgumentException("Empty payload")))
                    } catch (error: InvalidEvent) {
                        val key = "${record.topic()}:${record.partition()}:${record.offset()}"
                        log.error("Sending malformed Kafka event {} to the dead letter topic", key, error)
                        send("$topic.invalid", key, payload ?: byteArrayOf())
                    }
                    consumer.commitSync(Duration.ofSeconds(4))
                }
            }
        } finally {
            consumer.close(Duration.ofSeconds(2))
        }
    }

    private fun send(
        topic: String,
        key: String,
        payload: ByteArray,
    ) {
        producer.send(ProducerRecord(topic, key, payload)).get(7, TimeUnit.SECONDS)
    }

    override fun close() {
        runBlocking { job.cancelAndJoin() }
        producer.close(Duration.ofSeconds(2))
    }
}
