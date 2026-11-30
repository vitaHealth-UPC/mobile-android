package com.vitahealth.tata.identity.application.ports

import com.vitahealth.tata.shared.common.result.AppResult

/** The adult identified by a caregiver-issued sign-in code on this phone. */
data class AdultAccessGrant(
    val olderAdultId: String,
    val olderAdultName: String,
    /** True when the adult must enter the existing PIN; false when a PIN must be created. */
    val pinRegistered: Boolean,
)

/** Redeems the single-use code a caregiver issued so the adult can use their own phone. */
fun interface AdultAccessCodeRedemption {
    suspend fun redeem(code: String): AppResult<AdultAccessGrant>
}
