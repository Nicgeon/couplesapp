package com.couplesapp.models

import kotlinx.serialization.Serializable

@Serializable
data class PingResponse(val status: String, val message: String)

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val displayName: String? = null
)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class ResetPasswordRequest(
    val email: String,
    val code: String,
    val newPassword: String
)

@Serializable
data class AuthResponse(
    val token: String,
    val userId: String,
    val email: String
)

@Serializable
data class MeResponse(
    val userId: String,
    val email: String
)

@Serializable
data class InviteCodeResponse(
    val code: String,
    val expiresAt: String
)

@Serializable
data class JoinRequest(val code: String)

@Serializable
data class PartnerResponse(
    val partnerId: String,
    val email: String,
    val displayName: String? = null,
    val pairedAt: String,
    val anniversaryDate: String? = null
)

@Serializable
data class UpdateAnniversaryRequest(val date: String)

@Serializable
data class SetMoodRequest(val mood: String)

@Serializable
data class MoodResponse(
    val userId: String,
    val mood: String,
    val updatedAt: String
)

@Serializable
data class AccountResponse(
    val email: String,
    val displayName: String?,
    val notificationsEnabled: Boolean
)

@Serializable
data class UpdateProfileRequest(
    val displayName: String? = null,
    val notificationsEnabled: Boolean? = null
)

@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String
)

@Serializable
data class StatusResponse(val status: String)

@Serializable
data class ErrorResponse(val error: String)
