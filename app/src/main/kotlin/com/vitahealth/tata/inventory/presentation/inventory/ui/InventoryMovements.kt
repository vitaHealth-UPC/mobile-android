package com.vitahealth.tata.inventory.presentation.inventory.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vitahealth.tata.R
import com.vitahealth.tata.inventory.application.readmodels.InventoryStockReadModel
import com.vitahealth.tata.shared.presentation.designsystem.components.TataCard
import com.vitahealth.tata.shared.presentation.designsystem.theme.TataDeepNavy
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataAccentColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataMutedColor
import com.vitahealth.tata.shared.presentation.designsystem.theme.tataTextColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One line of the stock history: a receipt adds units, confirmed intakes of a day remove them. */
internal sealed interface InventoryMovement {
    val at: Instant

    data class Receipt(
        override val at: Instant,
        val quantity: Int,
        val lot: String?,
        val initial: Boolean,
    ) : InventoryMovement

    data class Consumption(override val at: Instant, val day: LocalDate, val units: Int) :
        InventoryMovement
}

/** Receipts and per-day consumptions, newest first. The first receipt is the initial stock. */
internal fun InventoryStockReadModel.movements(
    zone: ZoneId = ZoneId.systemDefault()
): List<InventoryMovement> {
    val firstReceipt = batches.minByOrNull { it.registeredAt }
    val receipts =
        batches.map {
            InventoryMovement.Receipt(it.registeredAt, it.quantity, it.lot, it === firstReceipt)
        }
    val consumptions =
        recentConsumptions
            .groupBy { it.atZone(zone).toLocalDate() }
            .map { (day, items) -> InventoryMovement.Consumption(items.max(), day, items.size) }
    return (receipts + consumptions).sortedByDescending { it.at }
}

@Composable
internal fun MovementsSection(stock: InventoryStockReadModel, unit: String) {
    val movements = stock.movements()
    if (movements.isEmpty()) return
    Spacer(Modifier.height(18.dp))
    InventoryText(
        stringResource(R.string.inventory_movements_title),
        15,
        tataTextColor(),
        FontWeight.SemiBold,
    )
    Spacer(Modifier.height(10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        movements.take(MAX_MOVEMENTS).forEach { MovementCard(it, unit) }
    }
}

@Composable
private fun MovementCard(movement: InventoryMovement, unit: String) {
    val title =
        when (movement) {
            is InventoryMovement.Receipt ->
                stringResource(
                    if (movement.initial) R.string.inventory_movement_initial
                    else R.string.inventory_movement_replenishment
                )
            is InventoryMovement.Consumption ->
                stringResource(R.string.inventory_movement_consumption)
        }
    val date = batchDateFormatter.format(movement.at)
    val units =
        when (movement) {
            is InventoryMovement.Receipt -> movement.quantity
            is InventoryMovement.Consumption -> movement.units
        }
    val amount =
        if (unit.isBlank()) stringResource(R.string.inventory_batch_summary_no_unit, units)
        else stringResource(R.string.inventory_batch_summary, units, unit)
    val signed = if (movement is InventoryMovement.Consumption) "\u2212$amount" else "+$amount"
    val lot = (movement as? InventoryMovement.Receipt)?.lot?.takeIf { it.isNotBlank() }
    val description = listOfNotNull(title, date, lot, signed).joinToString(", ")
    TataCard(
        modifier =
            Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                InventoryText(title, 14, tataTextColor(), FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                InventoryText(date, 12, tataMutedColor())
                lot?.let { InventoryText(it, 12, tataMutedColor()) }
            }
            Spacer(Modifier.width(12.dp))
            InventoryText(
                signed,
                15,
                if (movement is InventoryMovement.Consumption) tataMutedColor()
                else tataAccentColor(TataDeepNavy),
                FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp),
                textAlign = TextAlign.End,
            )
        }
    }
}

private const val MAX_MOVEMENTS = 10
