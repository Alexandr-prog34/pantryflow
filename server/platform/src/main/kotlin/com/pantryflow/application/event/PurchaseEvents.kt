package com.pantryflow.application.event

import com.pantryflow.application.dto.AddBatchCommand
import com.pantryflow.domain.enums.PurchaseFailure
import java.util.UUID

data class PurchaseRequestEvent(
    val purchaseId: UUID,
    val itemId: UUID,
    val batch: AddBatchCommand,
)

data class PurchaseResultEvent(
    val purchaseId: UUID,
    val householdId: UUID,
    val itemId: UUID,
    val outcome: PurchaseOutcome,
)

sealed interface PurchaseOutcome {
    data class Applied(
        val batchId: UUID,
    ) : PurchaseOutcome

    data class Rejected(
        val code: PurchaseFailure,
    ) : PurchaseOutcome
}
