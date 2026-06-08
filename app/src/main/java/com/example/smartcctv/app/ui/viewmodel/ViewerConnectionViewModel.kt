package com.example.smartcctv.app.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ViewerConnectionViewModel(application: android.app.Application) : androidx.lifecycle.AndroidViewModel(application) {
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _validatedRoom = MutableStateFlow<String?>(null)
    val validatedRoom: StateFlow<String?> = _validatedRoom

    private val _roomCodeInput = MutableStateFlow("")
    val roomCodeInput: StateFlow<String> = _roomCodeInput

    fun onRoomCodeChange(newCode: String) {
        _roomCodeInput.value = newCode.uppercase().take(6)
    }

    fun loadLastRoomCode() {
        viewModelScope.launch {
            val lastCode = com.example.smartcctv.app.util.ConnectionPreference.lastRoomCode(getApplication()).first()
            if (lastCode.isNotEmpty()) {
                _roomCodeInput.value = lastCode
            }
        }
    }

    fun resetState() {
        _validatedRoom.value = null
        _isLoading.value = false
        _error.value = null
        Log.d("AVEKSHA_VIEWER_CONN", "State reset")
    }

    fun connectToRoom(enteredCode: String) {
        val code = enteredCode.uppercase().trim()

        if (code.length != 6) {
            _error.value = "Enter a valid 6-character code"
            return
        }

        _isLoading.value = true
        _error.value = null

        Log.d("AVEKSHA_VIEWER_CONN", "Validating room code: $code")

        // Set a manual timeout — Firestore can hang
        val timeoutJob = viewModelScope.launch {
            delay(10000) // 10 second timeout
            if (_isLoading.value) {
                Log.e("AVEKSHA_VIEWER_CONN", "Room validation TIMED OUT for: $code")
                _isLoading.value = false
                _error.value = "Connection timed out. Is the camera active?"
            }
        }

        Firebase.firestore
            .collection("rooms")
            .whereEqualTo("roomCode", code)
            .limit(1)
            .get()
            .addOnSuccessListener { snapshot ->
                timeoutJob.cancel()
                Log.d("AVEKSHA_VIEWER_CONN", "Query result: ${snapshot.size()} docs")

                if (snapshot.isEmpty) {
                    _isLoading.value = false
                    _error.value = "Room not found. Check the code and try again."
                    Log.w("AVEKSHA_VIEWER_CONN", "No room found for code: $code")
                } else {
                    val roomDoc = snapshot.documents[0]
                    val roomCode = roomDoc.getString("roomCode") ?: code
                    val viewerUid = FirebaseAuth.getInstance().currentUser?.uid

                    Log.d("AVEKSHA_VIEWER_CONN", "[ROOM_OWNER] viewerUid saved: roomCode=$roomCode uid=$viewerUid")

                    // PERSIST VIEWER OWNERSHIP IN FIRESTORE
                    roomDoc.reference.update("viewerUid", viewerUid)

                    Log.d("AVEKSHA_VIEWER_CONN", "Room found! Code: $roomCode Navigating...")
                    _isLoading.value = false
                    _validatedRoom.value = roomCode
                }
            }
            .addOnFailureListener { e ->
                timeoutJob.cancel()
                _isLoading.value = false
                Log.e("AVEKSHA_VIEWER_CONN", "Firestore error: ${e.message}")
                _error.value = when {
                    e.message?.contains("PERMISSION_DENIED") == true ->
                        "Access denied. Please sign in again."
                    e.message?.contains("UNAVAILABLE") == true ->
                        "Network error. Check your connection."
                    else -> "Connection failed. Try again."
                }
            }
    }

    fun clearError() {
        _error.value = null
    }
}
