package com.vitahealth.tata.inventory.infrastructure.remote

/** Payload for a one-time correction of the most recent inventory receipt. */
data class CorrectInventoryReceiptRequest(
    val quantity: Int,
    val lot: String?,
    val replenishmentThreshold: Int?,
)
