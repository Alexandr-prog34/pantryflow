package com.pantryflow.application.mapper

import com.pantryflow.application.dto.BatchData
import com.pantryflow.application.dto.ProductData
import com.pantryflow.domain.model.Product
import com.pantryflow.domain.model.ProductBatch

fun Product.toData() = ProductData(id, householdId, name.value, category, unit, minimumQuantity.value, currentQuantity.value)

fun ProductBatch.toData() = BatchData(id, householdId, productId, quantity.value, storage, dates.purchasedOn, dates.expiresOn)
