package com.pantryflow.application.service

import com.pantryflow.application.dto.AddBatchCommand
import com.pantryflow.application.dto.BatchData
import com.pantryflow.application.dto.CreateProductCommand
import com.pantryflow.application.dto.ProductData
import com.pantryflow.application.mapper.toData
import com.pantryflow.application.port.inbound.InventoryUseCase
import com.pantryflow.application.port.out.HouseholdDirectory
import com.pantryflow.application.port.out.InventoryRepository
import com.pantryflow.application.port.out.ProductDirectory
import com.pantryflow.application.port.out.TransactionRunner
import com.pantryflow.domain.exception.Conflict
import com.pantryflow.domain.exception.NotFound
import com.pantryflow.domain.exception.requireInput
import com.pantryflow.domain.model.Product
import com.pantryflow.domain.model.ProductBatch
import com.pantryflow.domain.valueobject.BatchDates
import com.pantryflow.domain.valueobject.ProductName
import com.pantryflow.domain.valueobject.Quantity
import java.math.BigDecimal
import java.util.UUID

class InventoryService(
    private val inventory: InventoryRepository,
    private val households: HouseholdDirectory,
    private val transactions: TransactionRunner,
) : InventoryUseCase,
    ProductDirectory {
    override fun createProduct(command: CreateProductCommand): ProductData {
        households.requireHousehold(command.householdId)
        val name = ProductName.of(command.name)
        val category = command.category?.trim()?.takeIf { it.isNotEmpty() }
        requireInput(category == null || category.length <= 80, "Category is too long")
        val minimumQuantity = Quantity.of(command.minimumQuantity)
        return transactions.transaction {
            Product(UUID.randomUUID(), command.householdId, name, category, command.unit, minimumQuantity)
                .also(inventory::saveProduct)
                .toData()
        }
    }

    override fun listProducts(householdId: UUID): List<ProductData> {
        households.requireHousehold(householdId)
        return transactions.transaction { inventory.listProducts(householdId).map { it.toData() } }
    }

    override fun lowStock(householdId: UUID): List<ProductData> =
        listProducts(householdId)
            .filter { it.currentQuantity < it.minimumQuantity }

    override fun requireProduct(
        householdId: UUID,
        productId: UUID,
    ) {
        transactions.transaction {
            if (inventory.product(householdId, productId) == null) throw NotFound("Product not found")
        }
    }

    override fun addBatch(command: AddBatchCommand): BatchData {
        households.requireHousehold(command.householdId)
        return transactions.transaction { storeBatch(command) }
    }

    internal fun storeBatch(command: AddBatchCommand): BatchData {
        requireProduct(command.householdId, command.productId)
        val quantity = Quantity.positive(command.quantity)
        val dates = BatchDates.fromInput(command.purchasedOn, command.expiresOn)
        return ProductBatch(UUID.randomUUID(), command.householdId, command.productId, quantity, command.storage, dates)
            .also(inventory::saveBatch)
            .toData()
    }

    override fun listBatches(
        householdId: UUID,
        productId: UUID,
    ): List<BatchData> {
        households.requireHousehold(householdId)
        return transactions.transaction {
            requireProduct(householdId, productId)
            inventory.listBatches(householdId, productId).map { it.toData() }
        }
    }

    override fun adjustBatch(
        householdId: UUID,
        batchId: UUID,
        delta: BigDecimal,
    ): BatchData {
        households.requireHousehold(householdId)
        Quantity.positive(delta.abs())
        return transactions.transaction {
            val changed =
                inventory.adjustBatch(householdId, batchId, delta)
                    ?: if (inventory.batch(householdId, batchId) == null) {
                        throw NotFound("Batch not found")
                    } else {
                        throw Conflict("Quantity must stay within the allowed range")
                    }
            changed.toData()
        }
    }
}
