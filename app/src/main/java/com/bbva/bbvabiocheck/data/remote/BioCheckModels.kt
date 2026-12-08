package com.bbva.bbvabiocheck.data.remote

data class CustomerLookupResponse(
    val fullName: String = "",
    val partyAuthenticationId: String = "",
    val biometricIds: List<String> = emptyList()
)

data class RetrieveBiometricResponse(
    val partyAuthenticationId: String = "",
    val biometricId: String = "",
    val biometricType: String = "",
    val enrollmentDate: String = "",
    val expiresOn: String = "",
    val status: String = "",
    val daysToExpire: Int = 0,
    val expiringSoon: Boolean = false
)

enum class BiometricVisualStatus {
    ACTIVE,
    EXPIRING_SOON,
    EXPIRED,
    REVOKED,
    UNKNOWN
}

data class BiometricRecordUi(
    val typeLabel: String,
    val typeCode: String,
    val enrollmentDateFormatted: String,
    val expiresOnFormatted: String,
    val daysToExpire: Int,
    val visualStatus: BiometricVisualStatus
)

sealed interface AuthResult {
    data class Success(val idToken: String, val username: String) : AuthResult
    data class Error(val message: String) : AuthResult
}

sealed interface LookupResult {
    data class Success(val customerName: String, val records: List<BiometricRecordUi>) : LookupResult
    data object SessionExpired : LookupResult
    data class Error(val message: String) : LookupResult
}
