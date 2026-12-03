package com.pantryflow.domain.valueobject

import com.pantryflow.domain.exception.requireInput
import java.time.LocalDate

data class BatchDates(
    val purchasedOn: LocalDate?,
    val expiresOn: LocalDate?,
) {
    init {
        requireInput(
            purchasedOn == null || expiresOn == null || !expiresOn.isBefore(purchasedOn),
            "Expiry date cannot precede purchase date",
        )
    }

    companion object {
        fun fromInput(
            purchasedOn: LocalDate?,
            expiresOn: LocalDate?,
        ): BatchDates {
            requireInput(
                (purchasedOn == null || purchasedOn.year in 1..9999) &&
                    (expiresOn == null || expiresOn.year in 1..9999),
                "Dates must have a year between 0001 and 9999",
            )
            return BatchDates(purchasedOn, expiresOn)
        }
    }
}
