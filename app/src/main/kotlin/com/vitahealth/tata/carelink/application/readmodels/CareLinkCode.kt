package com.vitahealth.tata.carelink.application.readmodels

import java.time.Instant

/**
 * A single-use code issued for an existing relationship: the adult's sign-in code for a phone, or
 * an invitation for another caregiver. Both are valid for 24 hours.
 */
data class CareLinkCode(val careLinkId: String, val code: String, val expiresAt: Instant)
