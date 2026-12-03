package com.pantryflow.adapters.out.jpa.repository

import com.pantryflow.adapters.out.jpa.JpaDatabase
import com.pantryflow.adapters.out.jpa.entity.ShoppingItemJpaEntity
import com.pantryflow.adapters.out.jpa.mapper.toDomain
import com.pantryflow.adapters.out.jpa.mapper.toJpa
import com.pantryflow.application.port.out.ShoppingRepository
import com.pantryflow.domain.model.ShoppingItem
import jakarta.persistence.LockModeType
import java.util.UUID

class JpaShoppingRepository(
    private val db: JpaDatabase,
) : ShoppingRepository {
    override fun save(item: ShoppingItem) {
        db.entityManager().persist(item.toJpa())
    }

    override fun list(householdId: UUID): List<ShoppingItem> =
        db
            .entityManager()
            .createQuery(
                "select i from ShoppingItemJpaEntity i where i.householdId = :householdId order by i.id",
                ShoppingItemJpaEntity::class.java,
            ).setParameter("householdId", householdId)
            .resultList
            .map { it.toDomain() }

    override fun item(
        householdId: UUID,
        itemId: UUID,
    ): ShoppingItem? =
        db
            .entityManager()
            .find(ShoppingItemJpaEntity::class.java, itemId)
            ?.takeIf { it.householdId == householdId }
            ?.toDomain()

    override fun lockItem(
        householdId: UUID,
        itemId: UUID,
    ): ShoppingItem? =
        db
            .entityManager()
            .createQuery(
                "select i from ShoppingItemJpaEntity i where i.householdId = :householdId and i.id = :itemId",
                ShoppingItemJpaEntity::class.java,
            ).setParameter("householdId", householdId)
            .setParameter("itemId", itemId)
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .resultList
            .firstOrNull()
            ?.toDomain()

    override fun update(item: ShoppingItem) {
        db.entityManager().merge(item.toJpa())
    }

    override fun deleteUnpurchased(
        householdId: UUID,
        itemId: UUID,
    ): Boolean {
        val manager = db.entityManager()
        val deleted =
            manager
                .createNativeQuery(
                    "DELETE FROM shopping_items WHERE household_id = :householdId " +
                        "AND id = :itemId AND status IN ('OPEN', 'FAILED')",
                ).setParameter("householdId", householdId)
                .setParameter("itemId", itemId)
                .executeUpdate() == 1
        if (deleted) manager.clear()
        return deleted
    }
}
