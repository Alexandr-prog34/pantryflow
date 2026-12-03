package com.pantryflow.adapters.out.kafka

import com.google.protobuf.InvalidProtocolBufferException
import com.pantryflow.application.dto.AddBatchCommand
import com.pantryflow.application.event.PurchaseOutcome
import com.pantryflow.application.event.PurchaseRequestEvent
import com.pantryflow.application.event.PurchaseResultEvent
import com.pantryflow.application.port.out.PurchaseRequests
import com.pantryflow.application.port.out.PurchaseResults
import com.pantryflow.contracts.PurchaseRequested
import com.pantryflow.contracts.PurchaseResolved
import com.pantryflow.domain.enums.PurchaseFailure
import com.pantryflow.domain.enums.Storage
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

const val PURCHASE_REQUESTS = "pantryflow.purchase-requested.v1"
const val PURCHASE_RESULTS = "pantryflow.purchase-resolved.v1"

class PurchaseOutbox(
    private val outbox: JpaOutbox,
) : PurchaseRequests,
    PurchaseResults {
    override fun enqueue(event: PurchaseRequestEvent) {
        val batch = event.batch
        val message =
            PurchaseRequested
                .newBuilder()
                .setPurchaseId(event.purchaseId.toString())
                .setHouseholdId(batch.householdId.toString())
                .setItemId(event.itemId.toString())
                .setProductId(batch.productId.toString())
                .setQuantity(batch.quantity.toPlainString())
                .setStorage(batch.storage.name)
        batch.purchasedOn?.let { message.setPurchasedOn(it.toString()) }
        batch.expiresOn?.let { message.setExpiresOn(it.toString()) }
        outbox.enqueue(PURCHASE_REQUESTS, event.itemId.toString(), message.build().toByteArray())
    }

    override fun enqueue(event: PurchaseResultEvent) {
        val message =
            PurchaseResolved
                .newBuilder()
                .setPurchaseId(event.purchaseId.toString())
                .setHouseholdId(event.householdId.toString())
                .setItemId(event.itemId.toString())
        when (val outcome = event.outcome) {
            is PurchaseOutcome.Applied -> message.setBatchId(outcome.batchId.toString())
            is PurchaseOutcome.Rejected -> message.setFailureCode(outcome.code.name)
        }
        outbox.enqueue(PURCHASE_RESULTS, event.itemId.toString(), message.build().toByteArray())
    }
}

fun readPurchaseRequest(data: ByteArray): PurchaseRequestEvent =
    decode {
        val event = PurchaseRequested.parseFrom(data)
        PurchaseRequestEvent(
            UUID.fromString(event.purchaseId),
            UUID.fromString(event.itemId),
            AddBatchCommand(
                UUID.fromString(event.householdId),
                UUID.fromString(event.productId),
                event.quantity.toBigDecimal(),
                Storage.valueOf(event.storage),
                if (event.hasPurchasedOn()) LocalDate.parse(event.purchasedOn) else null,
                if (event.hasExpiresOn()) LocalDate.parse(event.expiresOn) else null,
            ),
        )
    }

fun readPurchaseResult(data: ByteArray): PurchaseResultEvent =
    decode {
        val event = PurchaseResolved.parseFrom(data)
        val outcome =
            when {
                event.hasBatchId() -> PurchaseOutcome.Applied(UUID.fromString(event.batchId))
                event.hasFailureCode() -> PurchaseOutcome.Rejected(PurchaseFailure.valueOf(event.failureCode))
                else -> throw IllegalArgumentException("Purchase result has no outcome")
            }
        PurchaseResultEvent(
            UUID.fromString(event.purchaseId),
            UUID.fromString(event.householdId),
            UUID.fromString(event.itemId),
            outcome,
        )
    }

internal class InvalidEvent(
    cause: Exception,
) : RuntimeException(cause)

private fun <T> decode(block: () -> T): T =
    try {
        block()
    } catch (error: InvalidProtocolBufferException) {
        throw InvalidEvent(error)
    } catch (error: IllegalArgumentException) {
        throw InvalidEvent(error)
    } catch (error: DateTimeParseException) {
        throw InvalidEvent(error)
    }
