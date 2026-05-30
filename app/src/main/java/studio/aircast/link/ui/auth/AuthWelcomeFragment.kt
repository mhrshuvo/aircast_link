package studio.aircast.link.ui.auth

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import studio.aircast.link.MainActivity
import studio.aircast.link.R
import studio.aircast.link.data.AuthManager
import studio.aircast.link.databinding.FragmentAuthWelcomeBinding

class AuthWelcomeFragment : Fragment() {

    private var _binding: FragmentAuthWelcomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var authManager: AuthManager
    private var logoClickCount = 0
    private var lastLogoClickTime: Long = 0
    private lateinit var googleSignInClient: GoogleSignInClient
    private var callbackManager: CallbackManager? = null

    companion object {
        private const val RC_GOOGLE_SIGN_IN = 9001
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAuthWelcomeBinding.inflate(inflater, container, false)
        authManager = AuthManager.getInstance(requireContext())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Initialize Google Sign In Client
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
            .build()
        googleSignInClient = GoogleSignIn.getClient(requireActivity(), gso)

        // Initialize Facebook Callback Manager if real app ID exists
        val fbAppIdResId = resources.getIdentifier("facebook_app_id", "string", requireContext().packageName)
        val fbAppId = if (fbAppIdResId != 0) getString(fbAppIdResId) else ""
        val isFacebookSetup = fbAppIdResId != 0 && fbAppId.isNotEmpty() && fbAppId != "PLACEHOLDER_FB_APP_ID"

        if (isFacebookSetup) {
            callbackManager = CallbackManager.Factory.create()
            LoginManager.getInstance().registerCallback(callbackManager!!, object : FacebookCallback<LoginResult> {
                override fun onSuccess(result: LoginResult) {
                    val token = result.accessToken.token
                    verifyNativeToken("Facebook", token)
                }

                override fun onCancel() {
                    Toast.makeText(context, "Facebook Sign-In Canceled", Toast.LENGTH_SHORT).show()
                }

                override fun onError(error: FacebookException) {
                    Toast.makeText(context, "Facebook Sign-In Error: ${error.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            })
        }

        // Clicks for Email Sign-in / Registration
        binding.btnLoginEmail.setOnClickListener {
            findNavController().navigate(R.id.action_welcome_to_login)
        }

        binding.btnSignupEmail.setOnClickListener {
            findNavController().navigate(R.id.action_welcome_to_register)
        }

        // Click handlers for Social Logins
        binding.btnGoogle.setOnClickListener {
            triggerGoogleSignIn()
        }

        binding.btnFacebook.setOnClickListener {
            triggerFacebookSignIn()
        }

        // Hidden Developer Settings Option (Double tap logo to change Laravel API Base URL)
        binding.imgLogo.setOnClickListener {
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastLogoClickTime < 500) {
                logoClickCount++
            } else {
                logoClickCount = 1
            }
            lastLogoClickTime = currentTime

            if (logoClickCount == 2) {
                showBaseUrlConfigDialog()
                logoClickCount = 0
            }
        }

        // Footer links
        binding.txtTerms.setOnClickListener {
            Toast.makeText(context, "Terms of Use Clicked", Toast.LENGTH_SHORT).show()
        }
        binding.txtPrivacy.setOnClickListener {
            Toast.makeText(context, "Privacy Policy Clicked", Toast.LENGTH_SHORT).show()
        }
        binding.txtNotices.setOnClickListener {
            showBaseUrlConfigDialog() // Also make notices trigger URL settings for convenience
        }
    }

    private fun triggerGoogleSignIn() {
        val signInIntent = googleSignInClient.signInIntent
        startActivityForResult(signInIntent, RC_GOOGLE_SIGN_IN)
    }

    private fun triggerFacebookSignIn() {
        val fbAppIdResId = resources.getIdentifier("facebook_app_id", "string", requireContext().packageName)
        val fbAppId = if (fbAppIdResId != 0) getString(fbAppIdResId) else ""
        val isFacebookSetup = fbAppIdResId != 0 && fbAppId.isNotEmpty() && fbAppId != "PLACEHOLDER_FB_APP_ID"

        if (!isFacebookSetup) {
            val builder = AlertDialog.Builder(requireContext(), android.R.style.Theme_DeviceDefault_Dialog_Alert)
            builder.setTitle("Facebook Setup Required")
            builder.setMessage("To test real Facebook login, you need to replace 'PLACEHOLDER_FB_APP_ID' and 'PLACEHOLDER_FB_CLIENT_TOKEN' in your 'strings.xml' with your actual credentials from developers.facebook.com.\n\nChoose an option to proceed with testing:")
            
            builder.setPositiveButton("Send Debug Token") { dialog, _ ->
                dialog.dismiss()
                verifyNativeToken("Facebook", "debug_token_facebook")
            }
            
            builder.setNeutralButton("Enter Custom Token") { dialog, _ ->
                dialog.dismiss()
                showCustomTokenDialog("Facebook")
            }
            
            builder.setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            builder.show()
        } else {
            LoginManager.getInstance().logInWithReadPermissions(
                this,
                listOf("public_profile", "email")
            )
        }
    }

    private fun showCustomTokenDialog(provider: String) {
        val input = EditText(requireContext())
        input.hint = "Paste OAuth access token here"
        val container = LinearLayout(requireContext())
        container.orientation = LinearLayout.VERTICAL
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(48, 24, 48, 24)
        input.layoutParams = lp
        container.addView(input)

        AlertDialog.Builder(requireContext(), android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("$provider Custom Token")
            .setMessage("Enter the OAuth Access Token to verify on your Laravel backend:")
            .setView(container)
            .setPositiveButton("Verify") { _, _ ->
                val token = input.text.toString().trim()
                if (token.isNotEmpty()) {
                    verifyNativeToken(provider, token)
                } else {
                    Toast.makeText(context, "Token cannot be empty.", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        callbackManager?.onActivityResult(requestCode, resultCode, data)
        if (requestCode == RC_GOOGLE_SIGN_IN) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            try {
                val account = task.getResult(ApiException::class.java)
                if (account != null) {
                    fetchGoogleAccessToken(account)
                } else {
                    Toast.makeText(context, "Google Sign-In returned empty account data.", Toast.LENGTH_LONG).show()
                }
            } catch (e: ApiException) {
                val statusCode = e.statusCode
                val statusMessage = com.google.android.gms.common.api.CommonStatusCodes.getStatusCodeString(statusCode)
                
                // Mismatching SHA-1 fingerprint/Package Name configurations in the Google/Firebase Console (Code 10/12500)
                if (statusCode == 10 || statusCode == 12500 || statusCode == 7 || statusCode == 8) {
                    showDeveloperConfigAlert(
                        "Google Sign-In Error ($statusCode: $statusMessage)",
                        "This error is usually caused by mismatching SHA-1 fingerprint/Package Name configurations in the Google/Firebase Console.\n\nWould you like to bypass native sign-in and send 'debug_token_google' directly to your Laravel POST '/api/auth/google/verify' route?"
                    ) {
                        verifyNativeToken("Google", "debug_token_google")
                    }
                } else {
                    Toast.makeText(context, "Google Sign-In failed: $statusCode - $statusMessage", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun fetchGoogleAccessToken(account: com.google.android.gms.auth.api.signin.GoogleSignInAccount) {
        val context = requireContext()
        val email = account.email ?: ""
        Toast.makeText(context, "Fetching Google Access Token...", Toast.LENGTH_SHORT).show()

        Thread {
            try {
                val scope = "oauth2:https://www.googleapis.com/auth/userinfo.profile https://www.googleapis.com/auth/userinfo.email"
                val token = com.google.android.gms.auth.GoogleAuthUtil.getToken(
                    context,
                    account.account ?: android.accounts.Account(email, "com.google"),
                    scope
                )

                activity?.runOnUiThread {
                    verifyNativeToken("Google", token)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                activity?.runOnUiThread {
                    showDeveloperConfigAlert(
                        "Access Token Fetch Failed",
                        "Could not retrieve Google access token natively: ${e.localizedMessage}\n\nWould you like to bypass and verify using 'debug_token_google'?"
                    ) {
                        verifyNativeToken("Google", "debug_token_google")
                    }
                }
            }
        }.start()
    }

    private fun showDeveloperConfigAlert(title: String, message: String, onBypass: () -> Unit) {
        AlertDialog.Builder(requireContext(), android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Bypass / Verify Debug") { dialog, _ ->
                dialog.dismiss()
                onBypass()
            }
            .setNeutralButton("Enter Custom Token") { dialog, _ ->
                dialog.dismiss()
                showCustomTokenDialog("Google")
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun verifyNativeToken(provider: String, token: String) {
        val isGoogle = provider.equals("Google", ignoreCase = true)
        Toast.makeText(context, "Verifying $provider token with backend...", Toast.LENGTH_SHORT).show()

        val params = mapOf(
            "access_token" to token,
            "device_id" to authManager.getDeviceId(requireContext()),
            "device_type" to authManager.getDeviceType(),
            "fcm_token" to authManager.getFcmToken()
        )
        val call = if (isGoogle) {
            authManager.getApiService().verifyGoogle(params)
        } else {
            authManager.getApiService().verifyFacebook(params)
        }

        call.enqueue(object : retrofit2.Callback<studio.aircast.link.data.api.AuthResponse> {
            override fun onResponse(
                call: retrofit2.Call<studio.aircast.link.data.api.AuthResponse>,
                response: retrofit2.Response<studio.aircast.link.data.api.AuthResponse>
            ) {
                if (!isAdded) return

                if (response.isSuccessful) {
                    val authData = response.body()
                    val resultToken = authData?.accessToken ?: authData?.token
                    val user = authData?.user

                    if (resultToken != null && user != null) {
                        authManager.saveAuthToken(resultToken)
                        authManager.saveUser(user)

                        Toast.makeText(context, "Successfully logged in via $provider verification!", Toast.LENGTH_LONG).show()
                        startActivity(Intent(requireActivity(), MainActivity::class.java))
                        requireActivity().finish()
                    } else {
                        Toast.makeText(context, "Invalid payload response format from backend.", Toast.LENGTH_LONG).show()
                    }
                } else {
                    val code = response.code()
                    val errorMsg = response.errorBody()?.string() ?: ""
                    Toast.makeText(context, "$provider Verification failed (Code: $code): $errorMsg", Toast.LENGTH_LONG).show()
                }
            }

            override fun onFailure(
                call: retrofit2.Call<studio.aircast.link.data.api.AuthResponse>,
                t: Throwable
            ) {
                if (!isAdded) return
                Toast.makeText(context, "Connection failed: ${t.localizedMessage ?: "Check Laravel server"}", Toast.LENGTH_LONG).show()
            }
        })
    }

    private fun showBaseUrlConfigDialog() {
        val input = EditText(requireContext())
        input.setText(authManager.getBaseUrl())
        val container = LinearLayout(requireContext())
        container.orientation = LinearLayout.VERTICAL
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(48, 24, 48, 24)
        input.layoutParams = lp
        container.addView(input)

        AlertDialog.Builder(requireContext(), android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("API Config")
            .setMessage("Set the Laravel Backend API Base URL:")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                val newUrl = input.text.toString()
                if (newUrl.isNotBlank()) {
                    authManager.saveBaseUrl(newUrl)
                    Toast.makeText(context, "Base URL updated: ${authManager.getBaseUrl()}", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
