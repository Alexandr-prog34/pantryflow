package com.pantryflow.adapters.out.jpa.mapper

import com.pantryflow.adapters.out.jpa.entity.ShoppingItemJpaEntity
import com.pantryflow.domain.enums.PurchaseFailure
import com.pantryflow.domain.enums.ShoppingStatus
import com.pantryflow.domain.model.ShoppingItem
import com.pantryflow.domain.valueobject.Quantity
import java.time.Instant

fun ShoppingItemJpaEntity.toDomain() =
    ShoppingItem(
        id,
        householdId,
        productId,
        Quantity.positive(quantity),
        ShoppingStatus.valueOf(status),
        purchaseId,
        batchId,
        failureCode?.let(PurchaseFailure::valueOf),
    )

fun ShoppingItem.toJpa() =
    ShoppingItemJpaEntity(
        id,
        householdId,
        productId,
        quantity.value,
        status.name,
        purchaseId,
        batchId,
        failure?.name,
        if (status == ShoppingStatus.PURCHASED) Instant.now() else null,
    )
