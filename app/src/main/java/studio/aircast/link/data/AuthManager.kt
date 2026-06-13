package studio.aircast.link.data

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import com.google.gson.Gson
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import studio.aircast.link.data.api.AuthApiService
import studio.aircast.link.data.api.User
import java.util.concurrent.TimeUnit
import studio.aircast.link.BuildConfig

class AuthManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private var apiService: AuthApiService? = null
    private var currentBaseUrl: String = ""

    private val userAgent: String by lazy {
        val packageManager = appContext.packageManager
        val packageName = appContext.packageName
        val appName = try {
            appContext.applicationInfo.loadLabel(packageManager).toString().replace(" ", "")
        } catch (e: Exception) {
            "AirCastLink"
        }
        val versionName = try {
            val packageInfo = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            packageInfo.versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }
        "$appName/$versionName (Android; SDK ${android.os.Build.VERSION.SDK_INT}; ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL})"
    }

    companion object {
        private const val PREFS_NAME = "aircast_link_prefs"
        private const val KEY_TOKEN = "auth_token"
        private const val KEY_USER = "auth_user"
        private const val KEY_BASE_URL = "api_base_url"
        
        // Configured to default to the Laravel dev server IP on the local Wi-Fi network
        private val DEFAULT_BASE_URL = BuildConfig.DEFAULT_BASE_URL

        @Volatile
        private var INSTANCE: AuthManager? = null

        fun getInstance(context: Context): AuthManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AuthManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    fun getBaseUrl(): String {
        return prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL
    }

    fun saveBaseUrl(url: String) {
        var formattedUrl = url.trim()
        if (!formattedUrl.startsWith("http://") && !formattedUrl.startsWith("https://")) {
            formattedUrl = "http://$formattedUrl"
        }
        if (!formattedUrl.endsWith("/")) {
            formattedUrl = "$formattedUrl/"
        }
        prefs.edit().putString(KEY_BASE_URL, formattedUrl).apply()
        // Reset cached Retrofit client so it gets rebuilt with the new URL
        apiService = null
    }

    fun getApiService(): AuthApiService {
        val baseUrl = getBaseUrl()
        if (apiService == null || currentBaseUrl != baseUrl) {
            currentBaseUrl = baseUrl
            val okHttpClient = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val original = chain.request()
                    val requestBuilder = original.newBuilder()
                        .header("User-Agent", userAgent)
                        .header("Accept", "application/json")
                    chain.proceed(requestBuilder.build())
                }
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(currentBaseUrl)
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()

            apiService = retrofit.create(AuthApiService::class.java)
        }
        return apiService!!
    }

    fun saveAuthToken(token: String) {
        prefs.edit().putString(KEY_TOKEN, token).apply()
    }

    fun getAuthToken(): String? {
        return prefs.getString(KEY_TOKEN, null)
    }

    fun isLoggedIn(): Boolean {
        return getAuthToken() != null
    }

    fun saveUser(user: User) {
        val json = gson.toJson(user)
        prefs.edit().putString(KEY_USER, json).apply()
    }

    fun getUser(): User? {
        val json = prefs.getString(KEY_USER, null) ?: return null
        return try {
            gson.fromJson(json, User::class.java)
        } catch (e: Exception) {
            null
        }
    }

    fun getDeviceId(context: Context): String {
        val androidId = android.provider.Settings.Secure.getString(
            context.contentResolver,
            android.provider.Settings.Secure.ANDROID_ID
        )
        if (!androidId.isNullOrEmpty()) {
            return androidId
        }
        var uuid = prefs.getString("device_uuid", null)
        if (uuid == null) {
            uuid = java.util.UUID.randomUUID().toString()
            prefs.edit().putString("device_uuid", uuid).apply()
        }
        return uuid
    }

    fun getDeviceType(): String {
        return "android"
    }

    fun getFcmToken(): String? {
        return prefs.getString("fcm_token", null)
    }

    fun saveFcmToken(token: String) {
        prefs.edit().putString("fcm_token", token).apply()
    }

    fun fetchFcmToken(context: Context) {
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val token = task.result
                    if (!token.isNullOrEmpty()) {
                        saveFcmToken(token)
                        android.util.Log.d("AuthManager", "Fetched FCM Token: $token")
                    }
                } else {
                    android.util.Log.w("AuthManager", "Fetching FCM registration token failed", task.exception)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun logout() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USER)
            .apply()
    }
}
