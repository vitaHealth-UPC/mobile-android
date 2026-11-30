package com.vitahealth.tata.carelink.application.ports

import com.vitahealth.tata.carelink.application.inputs.NewAdultProfile
import com.vitahealth.tata.carelink.application.readmodels.CareLinkCode
import com.vitahealth.tata.carelink.application.readmodels.LinkedAdult
import com.vitahealth.tata.carelink.application.readmodels.ProfileLinkingCode
import com.vitahealth.tata.shared.common.result.AppResult

/** Provides the caregiver's adult profiles and their temporary linking codes. */
interface CaregiverProfilesRepository {
    suspend fun list(caregiverId: String): AppResult<List<LinkedAdult>>

    suspend fun register(caregiverId: String, profile: NewAdultProfile): AppResult<LinkedAdult>

    suspend fun linkingCode(caregiverId: String, adult: LinkedAdult): AppResult<ProfileLinkingCode>

    /** Stops caring for the adult; other caregivers and the history are unaffected. */
    suspend fun endLink(caregiverId: String, adult: LinkedAdult): AppResult<Unit> = unsupported()

    /** Single-use code so the adult can sign in on their own phone. */
    suspend fun adultAccessCode(caregiverId: String, adult: LinkedAdult): AppResult<CareLinkCode> =
        unsupported()

    /** Single-use invitation for another caregiver of the same adult. */
    suspend fun caregiverInvitation(
        caregiverId: String,
        adult: LinkedAdult,
    ): AppResult<CareLinkCode> = unsupported()

    /** Requests access to an already registered adult; the adult accepts or rejects it. */
    suspend fun joinAsCaregiver(caregiverId: String, code: String): AppResult<Unit> = unsupported()
}

private fun <T> unsupported(): AppResult<T> =
    AppResult.Failure("Operation not available", code = "UNSUPPORTED")
