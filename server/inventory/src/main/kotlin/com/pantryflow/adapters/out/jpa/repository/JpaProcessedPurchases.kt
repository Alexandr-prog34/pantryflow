package com.pantryflow.adapters.out.jpa.repository

import com.pantryflow.adapters.out.jpa.JpaDatabase
import com.pantryflow.application.port.out.ProcessedPurchases
import java.util.UUID

class JpaProcessedPurchases(
    private val db: JpaDatabase,
) : ProcessedPurchases {
    override fun claim(purchaseId: UUID): Boolean =
        db
            .entityManager()
            .createNativeQuery(
                "INSERT INTO processed_purchases (id) VALUES (:id) ON CONFLICT (id) DO NOTHING",
            ).setParameter("id", purchaseId)
            .executeUpdate() == 1
}
