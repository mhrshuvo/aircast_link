package studio.aircast.link.ui.auth

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.gson.Gson
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import studio.aircast.link.MainActivity
import studio.aircast.link.R
import studio.aircast.link.data.AuthManager
import studio.aircast.link.data.api.AuthResponse
import studio.aircast.link.data.api.ErrorResponse
import studio.aircast.link.databinding.FragmentAuthRegisterBinding
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AuthRegisterFragment : Fragment() {

    private var _binding: FragmentAuthRegisterBinding? = null
    private val binding get() = _binding!!
    private lateinit var authManager: AuthManager
    private var isPasswordVisible = false
    private var isConfirmPasswordVisible = false

    private val textWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            validateForm()
        }
        override fun afterTextChanged(s: Editable?) {}
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAuthRegisterBinding.inflate(inflater, container, false)
        authManager = AuthManager.getInstance(requireContext())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Setup Underline Highlighting Focus Listeners
        setupFocusEffects()

        // Setup TextWatchers for validation
        binding.inputName.addTextChangedListener(textWatcher)
        binding.inputEmail.addTextChangedListener(textWatcher)
        binding.inputPassword.addTextChangedListener(textWatcher)
        binding.inputConfirmPassword.addTextChangedListener(textWatcher)

        // Password Toggle Visibility
        binding.inputPassword.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.btnTogglePassword.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnTogglePassword.setOnClickListener {
            isPasswordVisible = !isPasswordVisible
            if (isPasswordVisible) {
                binding.inputPassword.transformationMethod = HideReturnsTransformationMethod.getInstance()
                binding.btnTogglePassword.setImageResource(android.R.drawable.presence_offline)
            } else {
                binding.inputPassword.transformationMethod = PasswordTransformationMethod.getInstance()
                binding.btnTogglePassword.setImageResource(android.R.drawable.ic_menu_view)
            }
            binding.inputPassword.setSelection(binding.inputPassword.text.length)
        }

        // Confirm Password Toggle Visibility
        binding.inputConfirmPassword.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                binding.btnToggleConfirmPassword.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnToggleConfirmPassword.setOnClickListener {
            isConfirmPasswordVisible = !isConfirmPasswordVisible
            if (isConfirmPasswordVisible) {
                binding.inputConfirmPassword.transformationMethod = HideReturnsTransformationMethod.getInstance()
                binding.btnToggleConfirmPassword.setImageResource(android.R.drawable.presence_offline)
            } else {
                binding.inputConfirmPassword.transformationMethod = PasswordTransformationMethod.getInstance()
                binding.btnToggleConfirmPassword.setImageResource(android.R.drawable.ic_menu_view)
            }
            binding.inputConfirmPassword.setSelection(binding.inputConfirmPassword.text.length)
        }

        // Submit Button Initial State
        binding.btnSubmit.isEnabled = false

        // Back button navigation
        binding.btnBack.setOnClickListener {
            findNavController().navigateUp()
        }

        // Submit action
        binding.btnSubmit.setOnClickListener {
            performRegistration()
        }
    }

    private fun setupFocusEffects() {
        binding.inputName.setOnFocusChangeListener { _, hasFocus ->
            binding.lineName.setBackgroundColor(
                if (hasFocus) androidx.core.content.ContextCompat.getColor(requireContext(), android.R.color.white)
                else androidx.core.content.ContextCompat.getColor(requireContext(), R.color.purple_200)
            )
        }
        binding.inputEmail.setOnFocusChangeListener { _, hasFocus ->
            binding.lineEmail.setBackgroundColor(
                if (hasFocus) androidx.core.content.ContextCompat.getColor(requireContext(), android.R.color.white)
                else androidx.core.content.ContextCompat.getColor(requireContext(), R.color.purple_200)
            )
        }
        binding.inputPassword.setOnFocusChangeListener { _, hasFocus ->
            binding.linePassword.setBackgroundColor(
                if (hasFocus) androidx.core.content.ContextCompat.getColor(requireContext(), android.R.color.white)
                else androidx.core.content.ContextCompat.getColor(requireContext(), R.color.purple_200)
            )
        }
        binding.inputConfirmPassword.setOnFocusChangeListener { _, hasFocus ->
            binding.lineConfirmPassword.setBackgroundColor(
                if (hasFocus) androidx.core.content.ContextCompat.getColor(requireContext(), android.R.color.white)
                else androidx.core.content.ContextCompat.getColor(requireContext(), R.color.purple_200)
            )
        }
    }

    private fun validateForm() {
        val name = binding.inputName.text.toString().trim()
        val email = binding.inputEmail.text.toString().trim()
        val password = binding.inputPassword.text.toString().trim()
        val confirmPassword = binding.inputConfirmPassword.text.toString().trim()

        binding.btnSubmit.isEnabled = name.isNotEmpty() && email.isNotEmpty() && 
                password.isNotEmpty() && confirmPassword.isNotEmpty()
    }

    private fun performRegistration() {
        val name = binding.inputName.text.toString().trim()
        val email = binding.inputEmail.text.toString().trim()
        val password = binding.inputPassword.text.toString().trim()
        val confirmPassword = binding.inputConfirmPassword.text.toString().trim()

        // Inputs validation
        if (name.length < 2) {
            showError("Name must be at least 2 characters")
            return
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError("Please enter a valid email address")
            return
        }

        if (password.length < 8) {
            showError("Password must be at least 8 characters")
            return
        }

        if (password != confirmPassword) {
            showError("Passwords do not match")
            return
        }

        hideError()
        setLoadingState(true)

        val params = mapOf(
            "name" to name,
            "email" to email,
            "password" to password,
            "confirm_password" to confirmPassword,
            "device_id" to authManager.getDeviceId(requireContext()),
            "device_type" to authManager.getDeviceType(),
            "fcm_token" to authManager.getFcmToken()
        )

        authManager.getApiService().register(params).enqueue(object : Callback<AuthResponse> {
            override fun onResponse(call: Call<AuthResponse>, response: Response<AuthResponse>) {
                if (!isAdded) return
                setLoadingState(false)

                if (response.isSuccessful) {
                    val authData = response.body()
                    if (authData != null && authData.success) {
                        val token = authData.accessToken ?: authData.token
                        val user = authData.user

                        if (token != null && user != null) {
                            authManager.saveAuthToken(token)
                            authManager.saveUser(user)
                            Toast.makeText(context, "Registration successful! Welcome, ${user.name}!", Toast.LENGTH_LONG).show()

                            // Navigate to MainActivity and finish
                            startActivity(Intent(requireActivity(), MainActivity::class.java))
                            requireActivity().finish()
                        } else {
                            showError("Invalid server response format.")
                        }
                    } else {
                        showError(authData?.message ?: "Registration failed.")
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    android.util.Log.e("AuthRegister", "Registration failed. Code: ${response.code()}, Body: $errorBody")
                    try {
                        val errorResponse = Gson().fromJson(errorBody, ErrorResponse::class.java)
                        val validationMsg = errorResponse.errors?.values?.firstOrNull()?.firstOrNull()
                        showError(validationMsg ?: errorResponse.message ?: "Registration failed (Status code: ${response.code()})")
                    } catch (e: Exception) {
                        val snippet = if (errorBody != null && errorBody.length > 150) errorBody.substring(0, 150) + "..." else errorBody
                        showError("Registration failed: ${snippet ?: "Status code: ${response.code()}"}")
                    }
                }
            }

            override fun onFailure(call: Call<AuthResponse>, t: Throwable) {
                if (!isAdded) return
                setLoadingState(false)

                when (t) {
                    is ConnectException, is UnknownHostException -> {
                        showError("Could not connect to Laravel backend.\nBase URL: ${authManager.getBaseUrl()}\nEnsure server is running and device is on the same Wi-Fi.")
                    }
                    is SocketTimeoutException -> {
                        showError("Connection timed out. Check your backend status.")
                    }
                    else -> {
                        showError("Network error: ${t.localizedMessage ?: "Unknown error"}")
                    }
                }
            }
        })
    }

    private fun setLoadingState(isLoading: Boolean) {
        binding.progressLoader.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.btnSubmit.isEnabled = !isLoading
        binding.inputName.isEnabled = !isLoading
        binding.inputEmail.isEnabled = !isLoading
        binding.inputPassword.isEnabled = !isLoading
        binding.inputConfirmPassword.isEnabled = !isLoading
    }

    private fun showError(msg: String) {
        binding.txtError.text = msg
        binding.txtError.visibility = View.VISIBLE
    }

    private fun hideError() {
        binding.txtError.visibility = View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
