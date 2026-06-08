package com.example.smartcctv.app.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class RoomViewModel : ViewModel() {
  private val db = Firebase.firestore
  private val auth = FirebaseAuth.getInstance()

  private val _roomCode = MutableStateFlow("")
  val roomCode: StateFlow<String> = _roomCode

  private val _isLoading = MutableStateFlow(true)
  val isLoading: StateFlow<Boolean> = _isLoading

  private val _error = MutableStateFlow<String?>(null)
  val error: StateFlow<String?> = _error

  init { loadOrGenerateRoomCode() }

  private fun loadOrGenerateRoomCode() {
    val uid = auth.currentUser?.uid ?: run {
      _error.value = "Not logged in"
      _isLoading.value = false
      return
    }
    viewModelScope.launch {
      try {
        val doc = db.collection("rooms")
          .document(uid).get().await()
        
        if (doc.exists()) {
          _roomCode.value = 
            doc.getString("roomCode") ?: generateCode()
        } else {
          val code = generateCode()
          db.collection("rooms").document(uid).set(
            mapOf(
              "roomCode" to code,
              "ownerUid" to uid,
              "ownerEmail" to 
                (auth.currentUser?.email ?: ""),
              "createdAt" to 
                FieldValue.serverTimestamp(),
              "viewerFcmToken" to ""
            )
          ).await()
          _roomCode.value = code
        }
      } catch (e: Exception) {
        _error.value = "Failed to load room code"
        Log.e("AVEKSHA_ROOM", e.message ?: "")
      } finally {
        _isLoading.value = false
      }
    }
  }

  private fun generateCode(): String {
    val timestamp = System.currentTimeMillis().toString(36).takeLast(3).uppercase()
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val random = (1..3).map { chars.random() }.joinToString("")
    return "$timestamp$random"
  }

  fun refreshCode() {
    _isLoading.value = true
    val uid = auth.currentUser?.uid ?: return
    viewModelScope.launch {
      try {
        val code = generateCode()
        db.collection("rooms").document(uid)
          .update("roomCode", code).await()
        _roomCode.value = code
      } catch (e: Exception) {
        _error.value = "Failed to refresh code"
      } finally {
        _isLoading.value = false
      }
    }
  }
}
