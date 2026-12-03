package com.pantryflow.application.port.out

import com.pantryflow.application.event.PurchaseRequestEvent
import com.pantryflow.application.event.PurchaseResultEvent
import java.util.UUID

fun interface PurchaseRequests {
    fun enqueue(event: PurchaseRequestEvent)
}

fun interface PurchaseResults {
    fun enqueue(event: PurchaseResultEvent)
}

fun interface ProcessedPurchases {
    fun claim(purchaseId: UUID): Boolean
}
