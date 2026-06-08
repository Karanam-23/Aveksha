package com.example.smartcctv.app.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class AlertsViewModel : ViewModel() {

    private val db = Firebase.firestore
    private val auth = FirebaseAuth.getInstance()

    data class MotionAlertItem(
        val id: String = "",
        val labels: List<String> = emptyList(),
        val timestamp: Long = 0L,
        val roomCode: String = "",
        val confidence: Double = 0.0,
        val snapshotBase64: String? = null
    ) {
        val formattedTime: String get() {
            val diff = System.currentTimeMillis() - timestamp
            return when {
                diff < 60_000 -> "Just now"
                diff < 3_600_000 -> "${diff / 60_000}m ago"
                diff < 86_400_000 -> "${diff / 3_600_000}h ago"
                else -> SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(timestamp))
            }
        }

        val dateGroup: String get() {
            val diff = System.currentTimeMillis() - timestamp
            return when {
                diff < 86_400_000 -> "TODAY"
                diff < 172_800_000 -> "YESTERDAY"
                else -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(timestamp))
            }
        }

        val primaryLabel: String get() =
            labels.firstOrNull()?.replaceFirstChar { it.uppercase() } ?: "Motion Detected"

        val confidencePercent: Int get() = (confidence * 100).toInt().coerceIn(0, 100)
    }

    private val _alerts = MutableStateFlow<List<MotionAlertItem>>(emptyList())
    val alerts: StateFlow<List<MotionAlertItem>> = _alerts

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    init {
        startListening()
    }

    private var listenerRegistration: com.google.firebase.firestore.ListenerRegistration? = null

    fun startListening() {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            Log.w("AVEKSHA_ALERTS", "Cannot start listening: No user logged in")
            _isLoading.value = false
            return
        }
        
        _isLoading.value = true
        _error.value = null

        Log.d("AVEKSHA_ALERTS", "Starting real-time alert listener for $uid")

        listenerRegistration?.remove()
        
        listenerRegistration = db.collection("motionEvents")
            .whereEqualTo("ownerUid", uid)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e("AVEKSHA_ALERTS", "Listen failed: ${e.message}")
                    _isLoading.value = false
                    _error.value = when {
                        e.message?.contains("FAILED_PRECONDITION") == true -> "Index building. Try again in a moment."
                        else -> "Failed to load activity"
                    }
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    Log.d("AVEKSHA_ALERTS", "Got snapshot with ${snapshot.size()} alerts")
                    _alerts.value = snapshot.documents.mapNotNull { doc ->
                        try {
                            MotionAlertItem(
                                id = doc.id,
                                labels = (doc.get("labels") as? List<*>)?.filterIsInstance<String>() ?: listOf("Motion"),
                                timestamp = doc.getLong("timestamp") ?: 0L,
                                roomCode = doc.getString("roomCode") ?: "",
                                confidence = doc.getDouble("confidence") ?: 0.0,
                                snapshotBase64 = doc.getString("snapshotBase64")
                            )
                        } catch (e: Exception) {
                            Log.e("AVEKSHA_ALERTS", "Parse error: ${e.message}")
                            null
                        }
                    }
                }
                _isLoading.value = false
            }
    }

    override fun onCleared() {
        super.onCleared()
        listenerRegistration?.remove()
    }

    fun loadAlerts() {
        // Keeping this for compatibility or manual refresh if needed, but using real-time now
        startListening()
    }

    fun clearAll() {
        val uid = auth.currentUser?.uid ?: return
        
        Log.d("AVEKSHA_ALERTS", "[CLEAR_ALL] Starting permanent deletion for ownerUid=$uid")
        
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1. Fetch all motionEvents for this owner
                val motionEvents = db.collection("motionEvents")
                    .whereEqualTo("ownerUid", uid)
                    .get()
                    .await()
                
                // 2. Fetch all recordings for this owner
                val recordings = db.collection("recordings")
                    .whereEqualTo("ownerUid", uid)
                    .get()
                    .await()
                
                val allDocs = motionEvents.documents + recordings.documents
                Log.d("AVEKSHA_ALERTS", "[CLEAR_ALL] Found ${motionEvents.size()} events and ${recordings.size()} recordings to delete")

                if (allDocs.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        _alerts.value = emptyList()
                    }
                    return@launch
                }

                // Delete in chunks of 500 (Firestore batch limit)
                allDocs.chunked(500).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
                
                Log.d("AVEKSHA_ALERTS", "[CLEAR_ALL] Firestore delete success (total ${allDocs.size} docs)")
                
                withContext(Dispatchers.Main) {
                    _alerts.value = emptyList()
                }
            } catch (e: Exception) {
                Log.e("AVEKSHA_ALERTS", "[CLEAR_ALL] Delete failed: ${e.message}")
                withContext(Dispatchers.Main) {
                    _error.value = "Failed to clear history"
                }
            }
        }
    }
}
