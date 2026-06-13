package studio.aircast.link.data.api

import com.google.gson.annotations.SerializedName

data class User(
    val id: Int,
    val name: String,
    val email: String,
    val plan: String?,
    @SerializedName("plan_expires_at") val planExpiresAt: String?,
    @SerializedName("plan_gateway") val planGateway: String?,
    @SerializedName("google_id") val googleId: String?,
    @SerializedName("facebook_id") val facebookId: String?,
    @SerializedName("has_google") val hasGoogle: Boolean?,
    @SerializedName("has_facebook") val hasFacebook: Boolean?
)

data class AuthData(
    val token: String?,
    val user: User?
)

data class AuthResponse(
    val success: Boolean,
    val code: Int,
    val message: String?,
    val data: AuthData?
) {
    val token: String? get() = data?.token
    val user: User? get() = data?.user
    val accessToken: String? get() = data?.token
}

data class ErrorResponse(
    val message: String?,
    val errors: Map<String, List<String>>?
)

data class SocialRedirectResponse(
    @SerializedName("redirect_url") val redirectUrl: String?,
    val provider: String?
)

