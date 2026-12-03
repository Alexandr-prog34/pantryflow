package com.pantryflow.application.mapper

import com.pantryflow.application.dto.ShoppingItemData
import com.pantryflow.domain.model.ShoppingItem

fun ShoppingItem.toData() = ShoppingItemData(id, householdId, productId, quantity.value, status, purchaseId, batchId, failure)
