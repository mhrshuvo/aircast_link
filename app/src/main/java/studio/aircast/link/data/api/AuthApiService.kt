package studio.aircast.link.data.api

import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface AuthApiService {
    @POST("auth/login")
    fun login(@Body body: Map<String, String?>): Call<AuthResponse>

    @POST("auth/register")
    fun register(@Body body: Map<String, String?>): Call<AuthResponse>

    @POST("auth/google/verify")
    fun verifyGoogle(@Body body: Map<String, String?>): Call<AuthResponse>

    @POST("auth/facebook/verify")
    fun verifyFacebook(@Body body: Map<String, String?>): Call<AuthResponse>

    @GET("auth/google/redirect")
    fun getGoogleRedirect(): Call<SocialRedirectResponse>

    @GET("auth/facebook/redirect")
    fun getFacebookRedirect(): Call<SocialRedirectResponse>
}
