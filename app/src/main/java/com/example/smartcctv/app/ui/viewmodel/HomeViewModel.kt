package com.example.smartcctv.app.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartcctv.app.util.ConnectionPreference
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class HomeViewModel : ViewModel() {
    private val db = Firebase.firestore
    private val auth = FirebaseAuth.getInstance()

    private val _roomCode = MutableStateFlow("")
    val roomCode: StateFlow<String> = _roomCode

    private val _isLoadingCode = MutableStateFlow(true)
    val isLoadingCode: StateFlow<Boolean> = _isLoadingCode

    private val _lastRoomCode = MutableStateFlow("")
    val lastRoomCode: StateFlow<String> = _lastRoomCode

    private val _lastRole = MutableStateFlow("")
    val lastRole: StateFlow<String> = _lastRole

    private val _lastConnectedTime = MutableStateFlow(0L)
    val lastConnectedTime: StateFlow<Long> = _lastConnectedTime

    val userEmail: String
        get() = auth.currentUser?.email ?: ""
    
    val userFirstName: String
        get() = (auth.currentUser?.displayName
            ?: userEmail.substringBefore("@"))
            .replaceFirstChar { it.uppercase() }

    init {
        loadRoomCode()
    }

    private fun loadRoomCode() {
        val uid = auth.currentUser?.uid ?: run {
            _isLoadingCode.value = false
            return
        }
        
        viewModelScope.launch {
            _isLoadingCode.value = true
            try {
                val task = db.collection("rooms")
                    .document(uid)
                    .get()
                
                task.addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        _roomCode.value = doc.getString("roomCode") ?: ""
                        Log.d("AVEKSHA_HOME", "Room code loaded: ${_roomCode.value}")
                    } else {
                        val code = generateCode()
                        db.collection("rooms")
                            .document(uid)
                            .set(hashMapOf(
                                "roomCode" to code,
                                "ownerUid" to uid,
                                "ownerEmail" to userEmail,
                                "createdAt" to FieldValue.serverTimestamp()
                            ))
                            .addOnSuccessListener {
                                _roomCode.value = code
                                Log.d("AVEKSHA_HOME", "New room code: $code")
                            }
                            .addOnFailureListener { e ->
                                Log.e("AVEKSHA_HOME", "Save failed: ${e.message}")
                            }
                    }
                    _isLoadingCode.value = false
                }
                .addOnFailureListener { e ->
                    Log.e("AVEKSHA_HOME", "Load failed: ${e.message}")
                    _isLoadingCode.value = false
                }
                
            } catch (e: Exception) {
                Log.e("AVEKSHA_HOME", "Exception: ${e.message}")
                _isLoadingCode.value = false
            }
        }
    }

    fun loadConnectionData(context: Context) {
        viewModelScope.launch {
            ConnectionPreference.lastRoomCode(context).collect { _lastRoomCode.value = it }
        }
        viewModelScope.launch {
            ConnectionPreference.lastRole(context).collect { _lastRole.value = it }
        }
        viewModelScope.launch {
            ConnectionPreference.lastConnectedTime(context).collect { _lastConnectedTime.value = it }
        }
    }

    fun clearLastConnection(context: Context) {
        viewModelScope.launch {
            ConnectionPreference.clearConnection(context)
        }
    }

    fun formatLastSeen(timestamp: Long): String {
        if (timestamp == 0L) return ""
        val diff = System.currentTimeMillis() - timestamp
        return when {
            diff < 60000 -> "Just now"
            diff < 3600000 -> "${diff / 60000}m ago"
            diff < 86400000 -> "${diff / 3600000}h ago"
            else -> SimpleDateFormat(
                "dd MMM, HH:mm",
                Locale.getDefault()
            ).format(Date(timestamp))
        }
    }

    private fun generateCode(): String {
        val timestamp = System.currentTimeMillis().toString(36).takeLast(3).uppercase()
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = (1..3).map { chars.random() }.joinToString("")
        return "$timestamp$random"
    }
}
