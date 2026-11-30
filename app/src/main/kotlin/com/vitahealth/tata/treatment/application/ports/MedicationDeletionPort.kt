package com.vitahealth.tata.treatment.application.ports

import com.vitahealth.tata.shared.common.result.AppResult

/**
 * Removes a medication from the catalog. The backend pauses its active treatments and keeps
 * recorded intakes; a deleted medication cannot be reactivated.
 */
fun interface MedicationDeletionPort {
    suspend fun delete(caregiverId: String, medicationId: String): AppResult<Unit>
}
