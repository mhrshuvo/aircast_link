package studio.aircast.link.data.api

import com.google.gson.annotations.SerializedName

data class User(
    val id: Int,
    val name: String,
    val email: String
)

data class AuthResponse(
    @SerializedName("access_token") val accessToken: String?,
    val token: String?,
    @SerializedName("token_type") val tokenType: String?,
    val user: User?
)

data class ErrorResponse(
    val message: String?,
    val errors: Map<String, List<String>>?
)

data class SocialRedirectResponse(
    @SerializedName("redirect_url") val redirectUrl: String?,
    val provider: String?
)
