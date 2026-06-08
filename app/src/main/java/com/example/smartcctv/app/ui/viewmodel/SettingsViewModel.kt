package com.example.smartcctv.app.ui.viewmodel

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application)
  : AndroidViewModel(application) {

  private val auth = FirebaseAuth.getInstance()
  private val db = Firebase.firestore

  // Real user data from Firebase
  val userEmail = auth.currentUser?.email ?: ""
  val userDisplayName = auth.currentUser?.displayName
    ?: userEmail.substringBefore("@")
      .replaceFirstChar { it.uppercase() }

  // Notification preferences
  private val _notifMotion = MutableStateFlow(true)
  val notifMotion: StateFlow<Boolean> = _notifMotion

  private val _notifStream = MutableStateFlow(true)
  val notifStream: StateFlow<Boolean> = _notifStream

  private val _motionSensitivity = MutableStateFlow(20.0f)
  val motionSensitivity: StateFlow<Float> = _motionSensitivity

  private val _logoutComplete = 
    MutableStateFlow(false)
  val logoutComplete: StateFlow<Boolean> = 
    _logoutComplete

  private val _roomCode = MutableStateFlow("")
  val roomCode: StateFlow<String> = _roomCode

  private val _error = MutableStateFlow<String?>(null)
  val error: StateFlow<String?> = _error

  init {
      loadPreferences()
      loadRoomCodeFromFirestore()
  }

  private fun loadRoomCodeFromFirestore() {
      val uid = auth.currentUser?.uid ?: return
      db.collection("rooms")
          .document(uid)
          .get()
          .addOnSuccessListener { doc ->
              if (doc.exists()) {
                  _roomCode.value = doc.getString("roomCode") ?: ""
              }
          }
          .addOnFailureListener { e ->
              Log.e("AVEKSHA_SETTINGS", "Failed to load room code: ${e.message}")
          }
  }

  private fun loadPreferences() {
      val prefs = getApplication<Application>().getSharedPreferences("aveksha_settings", Context.MODE_PRIVATE)
      _notifMotion.value = prefs.getBoolean("notif_motion", true)
      _notifStream.value = prefs.getBoolean("notif_stream", true)
      _motionSensitivity.value = prefs.getFloat("motion_sensitivity", 20.0f)
  }

  fun toggleNotifMotion(on: Boolean) {
    _notifMotion.value = on
    savePreference("notif_motion", on)
  }

  fun toggleNotifStream(on: Boolean) {
    _notifStream.value = on
    savePreference("notif_stream", on)
  }

  fun updateMotionSensitivity(value: Float) {
      _motionSensitivity.value = value
      savePreference("motion_sensitivity", value)
  }

  private fun savePreference(key: String, value: Any) {
      val prefs = getApplication<Application>().getSharedPreferences("aveksha_settings", Context.MODE_PRIVATE)
      with(prefs.edit()) {
          when (value) {
              is Boolean -> putBoolean(key, value)
              is Float -> putFloat(key, value)
              is String -> putString(key, value)
          }
          apply()
      }
  }

  fun logout(authViewModel: AuthViewModel) {
    viewModelScope.launch {
      try {
        authViewModel.signOut(getApplication())
        _logoutComplete.value = true
      } catch (e: Exception) {
        _logoutComplete.value = true
      }
    }
  }
}
