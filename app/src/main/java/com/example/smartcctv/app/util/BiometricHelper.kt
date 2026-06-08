package com.example.smartcctv.app.util

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

class BiometricHelper(private val context: Context) {

  companion object {
    private const val TAG = "AvekshaBiometric"
  }

  // Check what the device can do
  fun getStatus(): BiometricStatus {
    val manager = BiometricManager.from(context)
    
    // First try BIOMETRIC_WEAK (fingerprint/face)
    val weakResult = manager.canAuthenticate(
      BiometricManager.Authenticators.BIOMETRIC_WEAK
    )
    
    return when (weakResult) {
      BiometricManager.BIOMETRIC_SUCCESS ->
        BiometricStatus.Available
      BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
        BiometricStatus.NotEnrolled
      BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
        BiometricStatus.NoHardware
      BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
        BiometricStatus.HardwareUnavailable
      BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
        BiometricStatus.SecurityUpdateRequired
      else -> BiometricStatus.Unknown
    }
  }

  fun isAvailable(): Boolean =
    getStatus() == BiometricStatus.Available

  // CRITICAL: activity must be a FragmentActivity
  // This is called from a composable — we get it
  // via LocalContext but must cast carefully
  fun showPrompt(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
    onError: (errorCode: Int, message: String) -> Unit,
    onFail: () -> Unit
  ) {
    Log.d(TAG, "showPrompt called on activity: " +
      activity.javaClass.simpleName)

    val executor = ContextCompat
      .getMainExecutor(activity)

    val callback = object :
      BiometricPrompt.AuthenticationCallback() {

      override fun onAuthenticationSucceeded(
        result: BiometricPrompt.AuthenticationResult
      ) {
        Log.d(TAG, "Authentication succeeded")
        onSuccess()
      }

      override fun onAuthenticationError(
        errorCode: Int,
        errString: CharSequence
      ) {
        Log.d(TAG, "Auth error $errorCode: $errString")
        onError(errorCode, errString.toString())
      }

      override fun onAuthenticationFailed() {
        Log.d(TAG, "Authentication failed (bad biometric)")
        onFail()
      }
    }

    val biometricPrompt = BiometricPrompt(
      activity,  // MUST be FragmentActivity
      executor,
      callback
    )

    // IMPORTANT: Do NOT use DEVICE_CREDENTIAL here
    // on Android 10 and below — it causes the prompt
    // to silently fail. Use BIOMETRIC_WEAK only.
    val promptInfo = BiometricPrompt.PromptInfo
      .Builder()
      .setTitle("Sign in to Aveksha")
      .setSubtitle("Confirm your identity")
      .setDescription(
        "Use your fingerprint or face to continue"
      )
      .setNegativeButtonText("Use password instead")
      // DO NOT call setAllowedAuthenticators here
      // when using setNegativeButtonText
      // They are mutually exclusive for BIOMETRIC_WEAK
      .build()

    Log.d(TAG, "Calling authenticate()...")
    biometricPrompt.authenticate(promptInfo)
  }

  fun debugStatus(): String {
    val manager = BiometricManager.from(context)
    val status = manager.canAuthenticate(
      BiometricManager.Authenticators.BIOMETRIC_WEAK
    )
    return buildString {
      appendLine("=== Biometric Debug ===")
      appendLine("Status code: $status")
      appendLine("Status name: ${
        when(status) {
          BiometricManager.BIOMETRIC_SUCCESS -> 
            "SUCCESS"
          BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> 
            "NO_HARDWARE"
          BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> 
            "HW_UNAVAILABLE"
          BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> 
            "NONE_ENROLLED"
          BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED ->
            "SECURITY_UPDATE_REQUIRED"
          else -> "UNKNOWN($status)"
        }
      }")
      appendLine("Is available: ${isAvailable()}")
      appendLine("Android SDK: ${Build.VERSION.SDK_INT}")
    }
  }
}

enum class BiometricStatus {
  Available,
  NotEnrolled,
  NoHardware,
  HardwareUnavailable,
  SecurityUpdateRequired,
  Unknown
}
