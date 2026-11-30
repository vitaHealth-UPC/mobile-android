package com.vitahealth.tata.inventory.presentation

import com.vitahealth.tata.inventory.application.readmodels.InventoryStockReadModel
import com.vitahealth.tata.inventory.domain.model.entities.InventoryBatch
import com.vitahealth.tata.inventory.domain.model.valueobjects.StockStatus
import com.vitahealth.tata.inventory.presentation.inventory.ui.InventoryMovement
import com.vitahealth.tata.inventory.presentation.inventory.ui.movements
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class InventoryMovementsTest {
    private val utc = ZoneOffset.UTC

    @Test
    fun receiptsAndDailyConsumptionsAreListedNewestFirst() {
        val stock =
            stock(
                batches =
                    listOf(
                        InventoryBatch("b1", 20, Instant.parse("2026-11-20T10:00:00Z")),
                        InventoryBatch("b2", 30, Instant.parse("2026-11-25T09:00:00Z"), "L-7"),
                    ),
                consumptions =
                    listOf(
                        Instant.parse("2026-11-26T20:00:00Z"),
                        Instant.parse("2026-11-26T08:00:00Z"),
                        Instant.parse("2026-11-24T08:00:00Z"),
                    ),
            )

        val movements = stock.movements(utc)

        assertEquals(
            listOf(
                InventoryMovement.Consumption(
                    Instant.parse("2026-11-26T20:00:00Z"),
                    LocalDate.of(2026, 11, 26),
                    2,
                ),
                InventoryMovement.Receipt(
                    Instant.parse("2026-11-25T09:00:00Z"),
                    30,
                    "L-7",
                    initial = false,
                ),
                InventoryMovement.Consumption(
                    Instant.parse("2026-11-24T08:00:00Z"),
                    LocalDate.of(2026, 11, 24),
                    1,
                ),
                InventoryMovement.Receipt(
                    Instant.parse("2026-11-20T10:00:00Z"),
                    20,
                    null,
                    initial = true,
                ),
            ),
            movements,
        )
    }

    @Test
    fun aSingleReceiptIsTheInitialStock() {
        val stock = stock(listOf(InventoryBatch("b1", 5, Instant.parse("2026-11-20T10:00:00Z"))))

        val receipt = stock.movements(utc).single() as InventoryMovement.Receipt

        assertEquals(true, receipt.initial)
    }

    private fun stock(batches: List<InventoryBatch>, consumptions: List<Instant> = emptyList()) =
        InventoryStockReadModel(
            medicationId = "med-1",
            remainingStock = 5,
            replenishmentThreshold = 2,
            status = StockStatus.fromLowStockFlag(false),
            batches = batches,
            createdAt = Instant.parse("2026-11-20T10:00:00Z"),
            updatedAt = Instant.parse("2026-11-26T20:00:00Z"),
            recentConsumptions = consumptions,
        )
}
