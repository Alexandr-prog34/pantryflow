package com.pantryflow.application.service

import com.pantryflow.application.dto.AddBatchCommand
import com.pantryflow.application.dto.AddShoppingItemCommand
import com.pantryflow.application.dto.PurchaseCommand
import com.pantryflow.application.dto.ShoppingItemData
import com.pantryflow.application.event.PurchaseOutcome
import com.pantryflow.application.event.PurchaseRequestEvent
import com.pantryflow.application.event.PurchaseResultEvent
import com.pantryflow.application.mapper.toData
import com.pantryflow.application.port.inbound.ShoppingUseCase
import com.pantryflow.application.port.out.HouseholdDirectory
import com.pantryflow.application.port.out.ProductDirectory
import com.pantryflow.application.port.out.PurchaseRequests
import com.pantryflow.application.port.out.ShoppingRepository
import com.pantryflow.application.port.out.TransactionRunner
import com.pantryflow.domain.enums.ShoppingStatus
import com.pantryflow.domain.exception.Conflict
import com.pantryflow.domain.exception.NotFound
import com.pantryflow.domain.model.ShoppingItem
import com.pantryflow.domain.valueobject.BatchDates
import com.pantryflow.domain.valueobject.Quantity
import java.util.UUID

class ShoppingService(
    private val shopping: ShoppingRepository,
    private val products: ProductDirectory,
    private val households: HouseholdDirectory,
    private val requests: PurchaseRequests,
    private val transactions: TransactionRunner,
) : ShoppingUseCase {
    override fun add(command: AddShoppingItemCommand): ShoppingItemData {
        households.requireHousehold(command.householdId)
        products.requireProduct(command.householdId, command.productId)
        val quantity = Quantity.positive(command.quantity)
        return transactions.transaction {
            ShoppingItem(
                UUID.randomUUID(),
                command.householdId,
                command.productId,
                quantity,
                ShoppingStatus.OPEN,
            ).also(shopping::save).toData()
        }
    }

    override fun list(householdId: UUID): List<ShoppingItemData> {
        households.requireHousehold(householdId)
        return transactions.transaction { shopping.list(householdId).map { it.toData() } }
    }

    override fun get(
        householdId: UUID,
        itemId: UUID,
    ): ShoppingItemData {
        households.requireHousehold(householdId)
        return transactions.transaction {
            shopping.item(householdId, itemId)?.toData() ?: throw NotFound("Shopping item not found")
        }
    }

    override fun purchase(command: PurchaseCommand): ShoppingItemData {
        households.requireHousehold(command.householdId)
        BatchDates.fromInput(command.purchasedOn, command.expiresOn)
        return transactions.transaction {
            val item =
                shopping.lockItem(command.householdId, command.itemId)
                    ?: throw NotFound("Shopping item not found")
            when (item.status) {
                ShoppingStatus.PURCHASED -> throw Conflict("Shopping item is already purchased")
                ShoppingStatus.PENDING -> item.toData()
                ShoppingStatus.OPEN, ShoppingStatus.FAILED -> startPurchase(item, command).toData()
            }
        }
    }

    private fun startPurchase(
        item: ShoppingItem,
        command: PurchaseCommand,
    ): ShoppingItem {
        val purchaseId = UUID.randomUUID()
        val pending = item.copy(status = ShoppingStatus.PENDING, purchaseId = purchaseId, failure = null)
        shopping.update(pending)
        requests.enqueue(
            PurchaseRequestEvent(
                purchaseId,
                item.id,
                AddBatchCommand(
                    item.householdId,
                    item.productId,
                    item.quantity.value,
                    command.storage,
                    command.purchasedOn,
                    command.expiresOn,
                ),
            ),
        )
        return pending
    }

    fun completePurchase(result: PurchaseResultEvent) {
        transactions.transaction {
            val item = shopping.lockItem(result.householdId, result.itemId) ?: return@transaction
            if (item.status != ShoppingStatus.PENDING || item.purchaseId != result.purchaseId) return@transaction
            val completed =
                when (val outcome = result.outcome) {
                    is PurchaseOutcome.Applied -> item.copy(status = ShoppingStatus.PURCHASED, batchId = outcome.batchId)
                    is PurchaseOutcome.Rejected -> item.copy(status = ShoppingStatus.FAILED, failure = outcome.code)
                }
            shopping.update(completed)
        }
    }

    override fun delete(
        householdId: UUID,
        itemId: UUID,
    ) {
        households.requireHousehold(householdId)
        transactions.transaction {
            if (!shopping.deleteUnpurchased(householdId, itemId)) {
                if (shopping.item(householdId, itemId) == null) throw NotFound("Shopping item not found")
                throw Conflict("Pending or purchased item cannot be deleted")
            }
        }
    }
}
