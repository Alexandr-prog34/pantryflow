package com.pantryflow.adapters.out.kafka

import com.pantryflow.adapters.out.jpa.JpaDatabase

class JpaOutbox(
    private val db: JpaDatabase,
) {
    fun enqueue(
        topic: String,
        key: String,
        payload: ByteArray,
    ) {
        db
            .entityManager()
            .createNativeQuery(
                "INSERT INTO outbox (topic, message_key, payload) VALUES (:topic, :key, :payload)",
            ).setParameter("topic", topic)
            .setParameter("key", key)
            .setParameter("payload", payload)
            .executeUpdate()
    }

    internal fun pending(): List<OutboxMessage> =
        db.transaction {
            db
                .entityManager()
                .createNativeQuery(
                    "SELECT id, topic, message_key, payload FROM outbox ORDER BY id LIMIT 20",
                ).resultList
                .map { row ->
                    val values = row as Array<*>
                    OutboxMessage((values[0] as Number).toLong(), values[1] as String, values[2] as String, values[3] as ByteArray)
                }
        }

    internal fun remove(id: Long) =
        db.transaction {
            db
                .entityManager()
                .createNativeQuery("DELETE FROM outbox WHERE id = :id")
                .setParameter("id", id)
                .executeUpdate()
        }
}

internal data class OutboxMessage(
    val id: Long,
    val topic: String,
    val key: String,
    val payload: ByteArray,
)
