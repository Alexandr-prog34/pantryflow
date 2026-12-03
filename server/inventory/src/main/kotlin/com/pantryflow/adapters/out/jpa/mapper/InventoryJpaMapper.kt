package com.pantryflow.adapters.out.jpa.mapper

import com.pantryflow.adapters.out.jpa.entity.ProductBatchJpaEntity
import com.pantryflow.adapters.out.jpa.entity.ProductJpaEntity
import com.pantryflow.domain.enums.Storage
import com.pantryflow.domain.enums.UnitOfMeasure
import com.pantryflow.domain.model.Product
import com.pantryflow.domain.model.ProductBatch
import com.pantryflow.domain.valueobject.BatchDates
import com.pantryflow.domain.valueobject.ProductName
import com.pantryflow.domain.valueobject.Quantity
import java.math.BigDecimal

fun ProductJpaEntity.toDomain(currentQuantity: BigDecimal) =
    Product(
        id,
        householdId,
        ProductName.of(name),
        category,
        UnitOfMeasure.valueOf(unit),
        Quantity.of(minimumQuantity),
        Quantity.total(currentQuantity),
    )

fun Product.toJpa() = ProductJpaEntity(id, householdId, name.value, category, unit.name, minimumQuantity.value)

fun ProductBatchJpaEntity.toDomain() =
    ProductBatch(
        id,
        householdId,
        productId,
        Quantity.of(quantity),
        Storage.valueOf(storage),
        BatchDates(purchasedOn, expiresOn),
    )

fun ProductBatch.toJpa() =
    ProductBatchJpaEntity(
        id,
        householdId,
        productId,
        quantity.value,
        storage.name,
        dates.purchasedOn,
        dates.expiresOn,
    )
