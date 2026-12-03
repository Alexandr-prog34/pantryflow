package com.pantryflow.application.service

import com.pantryflow.application.event.PurchaseOutcome
import com.pantryflow.application.event.PurchaseRequestEvent
import com.pantryflow.application.event.PurchaseResultEvent
import com.pantryflow.application.port.out.ProcessedPurchases
import com.pantryflow.application.port.out.PurchaseResults
import com.pantryflow.application.port.out.TransactionRunner
import com.pantryflow.domain.enums.PurchaseFailure
import com.pantryflow.domain.exception.InvalidInput
import com.pantryflow.domain.exception.NotFound

class InventoryPurchaseService(
    private val inventory: InventoryService,
    private val processed: ProcessedPurchases,
    private val results: PurchaseResults,
    private val transactions: TransactionRunner,
) {
    fun applyPurchase(event: PurchaseRequestEvent) {
        transactions.transaction {
            if (!processed.claim(event.purchaseId)) return@transaction
            val outcome =
                try {
                    PurchaseOutcome.Applied(inventory.storeBatch(event.batch).id)
                } catch (_: NotFound) {
                    PurchaseOutcome.Rejected(PurchaseFailure.PRODUCT_NOT_FOUND)
                } catch (_: InvalidInput) {
                    PurchaseOutcome.Rejected(PurchaseFailure.INVALID_BATCH)
                }
            results.enqueue(PurchaseResultEvent(event.purchaseId, event.batch.householdId, event.itemId, outcome))
        }
    }
}
