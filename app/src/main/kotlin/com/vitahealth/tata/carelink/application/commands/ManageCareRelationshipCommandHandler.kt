package com.vitahealth.tata.carelink.application.commands

import com.vitahealth.tata.carelink.application.ports.CaregiverProfilesRepository
import com.vitahealth.tata.carelink.application.readmodels.CareLinkCode
import com.vitahealth.tata.carelink.application.readmodels.LinkedAdult
import com.vitahealth.tata.shared.common.result.AppResult

/**
 * Commands on an existing relationship: ending it, issuing the adult's phone code, inviting a
 * co-caregiver and joining an already registered adult. Each validates its references first.
 */
class ManageCareRelationshipCommandHandler(private val repository: CaregiverProfilesRepository) {
    suspend fun end(caregiverId: String, adult: LinkedAdult): AppResult<Unit> =
        withLink(caregiverId, adult) { repository.endLink(caregiverId, adult) }

    suspend fun adultAccessCode(caregiverId: String, adult: LinkedAdult): AppResult<CareLinkCode> =
        withLink(caregiverId, adult) { repository.adultAccessCode(caregiverId, adult) }

    suspend fun inviteCaregiver(caregiverId: String, adult: LinkedAdult): AppResult<CareLinkCode> =
        withLink(caregiverId, adult) { repository.caregiverInvitation(caregiverId, adult) }

    suspend fun join(caregiverId: String, code: String): AppResult<Unit> {
        if (caregiverId.isBlank()) return invalid()
        if (code.isBlank()) return AppResult.Failure("Code required", code = "JOIN_CODE_REQUIRED")
        return repository.joinAsCaregiver(caregiverId, code)
    }

    private suspend fun <T> withLink(
        caregiverId: String,
        adult: LinkedAdult,
        call: suspend () -> AppResult<T>,
    ): AppResult<T> =
        if (caregiverId.isBlank() || adult.careLinkId.isNullOrBlank()) invalid() else call()

    private fun invalid() =
        AppResult.Failure("Relationship not identified", code = "CARE_RELATIONSHIP_REQUIRED")
}
