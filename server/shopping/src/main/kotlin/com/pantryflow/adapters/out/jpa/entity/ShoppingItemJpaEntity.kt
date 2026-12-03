package com.pantryflow.adapters.out.jpa.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

private val EMPTY_ID = UUID(0, 0)

@Entity
@Table(name = "shopping_items")
class ShoppingItemJpaEntity(
    @Id var id: UUID = EMPTY_ID,
    @Column(name = "household_id", nullable = false) var householdId: UUID = EMPTY_ID,
    @Column(name = "product_id", nullable = false) var productId: UUID = EMPTY_ID,
    @Column(nullable = false, precision = 12, scale = 3) var quantity: BigDecimal = BigDecimal.ZERO,
    @Column(nullable = false) var status: String = "",
    @Column(name = "purchase_id") var purchaseId: UUID? = null,
    @Column(name = "batch_id") var batchId: UUID? = null,
    @Column(name = "failure_code") var failureCode: String? = null,
    @Column(name = "purchased_at") var purchasedAt: Instant? = null,
)
