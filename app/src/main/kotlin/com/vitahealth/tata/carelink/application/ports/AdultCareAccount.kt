package com.vitahealth.tata.carelink.application.ports

import com.vitahealth.tata.shared.common.result.AppResult
import java.time.Instant

/** Another caregiver waiting for the signed-in adult to accept or reject them. */
data class CaregiverRequest(
    val careLinkId: String,
    val caregiverName: String,
    val requestedAt: Instant?,
)

/** Decisions only the signed-in adult can make about their own care relationships. */
interface AdultCareAccount {
    suspend fun caregiverRequests(olderAdultId: String): AppResult<List<CaregiverRequest>>

    suspend fun decide(olderAdultId: String, careLinkId: String, accepted: Boolean): AppResult<Unit>

    /** Ends every relationship and the PIN; the caller then signs this phone out. */
    suspend fun removeAccount(olderAdultId: String): AppResult<Unit>
}
