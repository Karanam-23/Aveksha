package com.example.smartcctv.app.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartcctv.app.util.BiometricPreference
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.example.smartcctv.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AuthViewModel : ViewModel() {
    private val auth = FirebaseAuth.getInstance()

    sealed class AuthState {
        object Idle : AuthState()
        object Loading : AuthState()
        data class Success(val uid: String) : AuthState()
        data class Error(val message: String) : AuthState()
    }

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState

    private val _signedOut = MutableStateFlow(false)
    val signedOut: StateFlow<Boolean> = _signedOut

    private val _biometricError = MutableStateFlow<String?>(null)
    val biometricError: StateFlow<String?> = _biometricError

    private val _biometricFailed = MutableStateFlow(false)
    val biometricFailed: StateFlow<Boolean> = _biometricFailed

    // Persistent auth state
    private val _isCheckingAuth = MutableStateFlow(true)
    val isCheckingAuth: StateFlow<Boolean> = _isCheckingAuth

    val isLoggedIn: Boolean
        get() = auth.currentUser != null

    val currentUserEmail: String
        get() = auth.currentUser?.email ?: ""

    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email

    private val _password = MutableStateFlow("")
    val password: StateFlow<String> = _password

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    fun onEmailChange(value: String) {
        _email.value = value
    }

    fun onPasswordChange(value: String) {
        _password.value = value
    }

    // Check on every app launch
    fun checkPersistedAuth() {
        viewModelScope.launch {
            _isCheckingAuth.value = true
            // Firebase persists tokens automatically.
            // Just check if user exists.
            val user = auth.currentUser
            if (user != null) {
                // Reload to verify token is still valid
                try {
                    user.reload().addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            _authState.value = AuthState.Success(user.uid)
                        } else {
                            // Token invalid — need fresh login
                            _authState.value = AuthState.Idle
                        }
                        _isCheckingAuth.value = false
                    }
                } catch (e: Exception) {
                    _authState.value = AuthState.Idle
                    _isCheckingAuth.value = false
                }
            } else {
                _authState.value = AuthState.Idle
                _isCheckingAuth.value = false
            }
        }
    }

    // Biometric auth helper
    fun canUseBiometric(context: Context): Boolean {
        val biometricManager = BiometricManager.from(context)
        return biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticateWithBiometric(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onFallback: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val biometricPrompt = BiometricPrompt(
            activity, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    val user = auth.currentUser
                    if (user != null) {
                        _authState.value = AuthState.Success(user.uid)
                        onSuccess()
                    } else {
                        onFallback()
                    }
                }
                override fun onAuthenticationError(
                    errorCode: Int, errString: CharSequence) {
                    onFallback()
                }
                override fun onAuthenticationFailed() {}
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Verify it's you")
            .setSubtitle("Aveksha — Quick access")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    fun signIn(context: Context) {
        val e = _email.value.trim()
        val p = _password.value
        if (e.isBlank() || p.isBlank()) {
            _errorMessage.value = "Enter email and password"
            return
        }
        _authState.value = AuthState.Loading
        auth.signInWithEmailAndPassword(e, p)
            .addOnSuccessListener { result ->
                onLoginSuccess(context)
                _authState.value = AuthState.Success(result.user?.uid ?: "")
            }
            .addOnFailureListener { ex ->
                _authState.value = AuthState.Idle
                _errorMessage.value = when {
                    ex.message?.contains("password", true) == true -> "Incorrect password"
                    ex.message?.contains("no user", true) == true -> "Account not found"
                    ex.message?.contains("email", true) == true -> "Invalid email format"
                    else -> "Sign in failed. Try again."
                }
            }
    }

    fun register(context: Context, name: String, confirmPassword: String) {
        val e = _email.value.trim()
        val p = _password.value
        if (e.isBlank() || p.isBlank() || name.isBlank()) {
            _errorMessage.value = "All fields are required"
            return
        }
        if (p != confirmPassword) {
            _errorMessage.value = "Passwords do not match"
            return
        }
        if (p.length < 6) {
            _errorMessage.value = "Password must be at least 6 characters"
            return
        }
        _authState.value = AuthState.Loading
        auth.createUserWithEmailAndPassword(e, p)
            .addOnSuccessListener { result ->
                val profileUpdates = UserProfileChangeRequest.Builder()
                    .setDisplayName(name)
                    .build()
                result.user?.updateProfile(profileUpdates)
                onLoginSuccess(context)
                _authState.value = AuthState.Success(result.user?.uid ?: "")
            }
            .addOnFailureListener { ex ->
                _authState.value = AuthState.Idle
                _errorMessage.value = if (ex.message?.contains("email", true) == true)
                    "Email already in use"
                else "Registration failed. Try again."
            }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            // We don't clear biometric preferences on sign out so that
            // the user can still use biometric login next time if they enabled it.
            auth.signOut()
            _authState.value = AuthState.Idle
            _email.value = ""
            _password.value = ""
            _signedOut.value = true
        }
    }

    fun consumeSignedOut() {
        _signedOut.value = false
    }

    fun onLoginSuccess(context: Context) {
        viewModelScope.launch {
            com.example.smartcctv.app.util.BiometricPreference.markLoggedInBefore(context)
        }
    }

    fun setBiometricSuccess(uid: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main) {
            _authState.value = AuthState.Success(uid)
        }
    }

    fun setBiometricError(message: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main) {
            _biometricError.value = message
            _biometricFailed.value = false
        }
    }

    fun setBiometricFailed() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main) {
            _biometricFailed.value = true
            _biometricError.value = null
        }
    }

    fun clearBiometricState() {
        _biometricError.value = null
        _biometricFailed.value = false
    }

    fun getGoogleSignInClient(
        context: Context
    ): GoogleSignInClient {
        val gso = GoogleSignInOptions.Builder(
            GoogleSignInOptions.DEFAULT_SIGN_IN
        )
            .requestIdToken(context.getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    fun handleGoogleSignInResult(
        context: Context,
        data: Intent?
    ) {
        _authState.value = AuthState.Loading
        val task = GoogleSignIn.getSignedInAccountFromIntent(data)
        try {
            val account = task.getResult(ApiException::class.java)
            val credential = GoogleAuthProvider.getCredential(account.idToken, null)

            auth.signInWithCredential(credential)
                .addOnSuccessListener { result ->
                    viewModelScope.launch {
                        BiometricPreference.markLoggedInBefore(context)
                    }
                    _authState.value = AuthState.Success(result.user?.uid ?: "")
                    Log.d("AVEKSHA_AUTH", "Google sign-in success")
                }
                .addOnFailureListener { e ->
                    _authState.value = AuthState.Idle
                    _errorMessage.value = "Google sign-in failed: ${e.message}"
                    Log.e("AVEKSHA_AUTH", "Google credential error: ${e.message}")
                }
        } catch (e: ApiException) {
            _authState.value = AuthState.Idle
            _errorMessage.value = when (e.statusCode) {
                GoogleSignInStatusCodes.SIGN_IN_CANCELLED -> null // user cancelled — no error shown
                GoogleSignInStatusCodes.NETWORK_ERROR -> "Network error. Check connection."
                GoogleSignInStatusCodes.SIGN_IN_CURRENTLY_IN_PROGRESS -> null // already signing in
                else -> "Google sign-in failed (${e.statusCode})"
            }
            Log.e("AVEKSHA_AUTH", "ApiException: ${e.statusCode} ${e.message}")
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }
}
