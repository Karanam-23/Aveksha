package com.example.smartcctv.app.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.*

class RecordingsViewModel(
  application: Application
) : AndroidViewModel(application) {

  private val db = Firebase.firestore
  private val auth = FirebaseAuth.getInstance()

  data class MotionRecord(
    val id: String = "",
    val timestamp: Long = 0L,
    val confidence: Double = 0.0,
    val labels: List<String> = emptyList(),
    val snapshotBase64: String? = null,
    val roomCode: String = "",
    val videoPath: String? = null
  ) {
    val formattedTime: String get() {
      return try {
        SimpleDateFormat(
          "dd MMM yyyy, HH:mm:ss",
          Locale.getDefault()
        ).format(Date(timestamp))
      } catch (e: Exception) {
        "Unknown time"
      }
    }

    val confidencePercent: Int get() =
      (confidence * 100).toInt().coerceIn(0, 100)

    val snapshotBitmap: Bitmap? get() {
      val base64 = snapshotBase64 ?: return null
      return try {
        val bytes = Base64.decode(
          base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(
          bytes, 0, bytes.size)
      } catch (e: Exception) {
        null
      }
    }
  }

  private val _records =
    MutableStateFlow<List<MotionRecord>>(emptyList())
  val records: StateFlow<List<MotionRecord>> = _records

  private val _isLoading = MutableStateFlow(true)
  val isLoading: StateFlow<Boolean> = _isLoading

  private val _error =
    MutableStateFlow<String?>(null)
  val error: StateFlow<String?> = _error

  init {
    loadRecords()
  }

  fun loadRecords() {
    val uid = auth.currentUser?.uid
    if (uid == null) {
      Log.w("AVEKSHA_REC", "No user logged in")
      _isLoading.value = false
      _error.value = "Please sign in to view recordings"
      return
    }

    _isLoading.value = true
    _error.value = null

    Log.d("AVEKSHA_REC", "Loading recordings for uid: $uid")

    // Simple query — no composite index needed
    // Just order by timestamp, filter client-side if needed
    db.collection("motionEvents")
      .orderBy("timestamp",
        Query.Direction.DESCENDING)
      .limit(50)
      .get()
      .addOnSuccessListener { snapshot ->
        Log.d("AVEKSHA_REC",
          "Query returned ${snapshot.size()} docs")

        _records.value = snapshot.documents
          .mapNotNull { doc ->
            try {
              // Client-side filtering to avoid index requirement for now
              val docUid = doc.getString("ownerUid")
              if (docUid != null && docUid != uid) return@mapNotNull null

              MotionRecord(
                id = doc.id,
                timestamp = doc.getLong("timestamp")
                  ?: 0L,
                confidence = doc.getDouble("confidence")
                  ?: 0.0,
                labels = (doc.get("labels") as? List<*>)
                  ?.filterIsInstance<String>()
                  ?: listOf("Motion"),
                snapshotBase64 = doc.getString(
                  "snapshotBase64"),
                roomCode = doc.getString("roomCode")
                  ?: "",
                videoPath = doc.getString("videoPath")
              )
            } catch (e: Exception) {
              Log.e("AVEKSHA_REC",
                "Doc parse error: ${e.message}")
              null
            }
          }
        _isLoading.value = false
        Log.d("AVEKSHA_REC",
          "Loaded ${_records.value.size} records")
      }
      .addOnFailureListener { e ->
        Log.e("AVEKSHA_REC",
          "Load failed: ${e.message}")
        _isLoading.value = false
        _error.value = when {
          e.message?.contains("FAILED_PRECONDITION") == true ->
            "Setting up database index. Try again in a minute."
          e.message?.contains("PERMISSION_DENIED") == true ->
            "Access denied. Please sign in again."
          else -> "Failed to load recordings."
        }
      }
  }

  fun deleteRecord(id: String) {
    if (id.isBlank()) return

    Log.d("AVEKSHA_REC", "Deleting record: $id")
    db.collection("motionEvents")
      .document(id)
      .delete()
      .addOnSuccessListener {
        _records.value = _records.value
          .filter { it.id != id }
        Log.d("AVEKSHA_REC", "Deleted: $id")
      }
      .addOnFailureListener { e ->
        Log.e("AVEKSHA_REC",
          "Delete failed: ${e.message}")
        _error.value = "Could not delete recording"
      }
  }
}
