package com.example.smartcctv.app.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartcctv.app.network.PeerConnectionMode
import com.example.smartcctv.app.network.WebRTCManager
import com.example.smartcctv.app.util.ConnectionPreference
import com.example.smartcctv.app.util.Constants
import com.example.smartcctv.app.util.WebSocketStreamingService
import com.example.smartcctv.app.util.PushToTalkManager
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.webrtc.IceCandidate
import org.webrtc.PeerConnection
import org.webrtc.RendererCommon
import org.webrtc.SessionDescription
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import java.util.concurrent.atomic.AtomicBoolean

class StreamViewModel(application: Application) :
  AndroidViewModel(application) {

  companion object {
    private const val TAG = "AVEKSHA_STREAM"
    private const val CONNECTION_TIMEOUT_MS = 25000L
    private const val MAX_RECONNECT_ATTEMPTS = 3
  }

  sealed class StreamState {
    object Idle : StreamState()
    object Connecting : StreamState()
    object Negotiating : StreamState()
    object Streaming : StreamState()
    data class Failed(val reason: String) : StreamState()
    object CameraOffline : StreamState()
    object Reconnecting : StreamState()
  }

  private val _streamState = MutableStateFlow<StreamState>(StreamState.Idle)
  val streamState: StateFlow<StreamState> = _streamState

  private val _currentFrame = MutableStateFlow<Bitmap?>(null)
  val currentFrame: StateFlow<Bitmap?> = _currentFrame

  private val _motionAlert = MutableStateFlow<MotionAlertData?>(null)
  val motionAlert: StateFlow<MotionAlertData?> = _motionAlert

  data class MotionAlertData(
    val labels: String,
    val snapshot: String?,
    val timestamp: String
  )

  private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
  val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack

  val webRTCManager: WebRTCManager = WebRTCManager(application)
  var remoteSurfaceRenderer: SurfaceViewRenderer? = null
  private var pendingRemoteTrack: VideoTrack? = null

  private var signalingService: WebSocketStreamingService? = null
  private var pttManager: PushToTalkManager? = null
  private var currentRoomCode = ""
  private var reconnectAttempts = 0
  private var connectionTimeoutJob: Job? = null
  private var hasReceivedOffer = false
  private var isNavigatingAway = false
  private var connectionRole: String = "viewer"

  init {
    webRTCManager.initialize()
  }

  private val isEnding = AtomicBoolean(false)

  fun endSession() {
    if (!isEnding.compareAndSet(false, true)) return
    connectionTimeoutJob?.cancel()
    isNavigatingAway = true

    viewModelScope.launch(Dispatchers.IO) {
      try {
        signalingService?.disconnect()
      } catch (e: Exception) {
        Log.w(TAG, "Signaling disconnect: ${e.message}")
      }
      signalingService = null
      webRTCManager.resetForNewConnection()

      withContext(Dispatchers.Main) {
        _streamState.value = StreamState.Idle
        _remoteVideoTrack.value = null
        isEnding.set(false)
        isNavigatingAway = false
        // CLEAR PREFERENCE to prevent auto-reconnect loop on Home screen
        ConnectionPreference.clearConnection(getApplication())
      }
    }
  }

  fun hardReset() {
    Log.d(TAG, "===== HARD RESET STREAM VIEW MODEL =====")

    // Cancel all running jobs
    connectionTimeoutJob?.cancel()
    connectionTimeoutJob = null

    // Reset flags
    hasReceivedOffer = false
    reconnectAttempts = 0

    // Disconnect signaling
    try {
      signalingService?.disconnect()
      signalingService = null
    } catch (e: Exception) {
      Log.w(TAG, "Signaling disconnect: ${e.message}")
    }

    // Release WebRTC
    try {
      webRTCManager.release()
    } catch (e: Exception) {
      Log.w(TAG, "WebRTC release: ${e.message}")
    }

    // Reinitialize WebRTC manager for next use
    webRTCManager.initialize()

    // Clear observable state
    viewModelScope.launch(Dispatchers.Main) {
      _streamState.value = StreamState.Idle
      _currentFrame.value = null
      _motionAlert.value = null
      _remoteVideoTrack.value = null
    }

    Log.d(TAG, "Hard reset complete")
  }

  fun connect(roomCode: String) {
    val code = roomCode.uppercase().trim()

    if (code.isBlank()) {
      _streamState.value = StreamState.Failed("Invalid room code")
      return
    }

    if (currentRoomCode == code &&
      _streamState.value is StreamState.Streaming) {
      Log.w(TAG, "Already connected to $code — ignoring duplicate connect()")
      return
    }

    Log.d(TAG, "===== CONNECT CALLED room: $code =====")

    // Always start from a clean state
    currentRoomCode = code
    reconnectAttempts = 0

    // Cancel any existing timeout
    connectionTimeoutJob?.cancel()

    // Reset WebRTC state
    webRTCManager.resetForNewConnection()
    webRTCManager.createPeerConnection(PeerConnectionMode.Viewer)

    // Reset negotiation state
    hasReceivedOffer = false

    // Disconnect old signaling if exists
    signalingService?.disconnect()
    signalingService = null

    // Clear state
    _streamState.value = StreamState.Connecting
    _currentFrame.value = null
    _motionAlert.value = null

    Log.d(TAG, "Starting fresh connection to: $code")

    startSignaling()
  }

  private fun startSignaling() {
    Log.d(TAG, "startSignaling() room: $currentRoomCode")

    // Wire remote stream
    webRTCManager.onRemoteStreamAdded = { videoTrack ->
      Log.d(TAG, "REMOTE TRACK RECEIVED: id=${videoTrack.id()} kind=${videoTrack.kind()} state=${videoTrack.state()}")
      viewModelScope.launch(Dispatchers.Main) {
        videoTrack.setEnabled(true)
        _remoteVideoTrack.value = videoTrack
        _streamState.value = StreamState.Streaming
        val renderer = remoteSurfaceRenderer
        if (renderer != null) {
          videoTrack.addSink(renderer)
        } else {
          pendingRemoteTrack = videoTrack
        }
      }
    }

    // Wire ICE state
    webRTCManager.onConnectionStateChange = { state ->
      Log.d(TAG, "ICE Connection State: $state")
      viewModelScope.launch(Dispatchers.Main) {
        when (state) {
          PeerConnection.IceConnectionState.CONNECTED,
          PeerConnection.IceConnectionState.COMPLETED -> {
            connectionTimeoutJob?.cancel()
            Log.d(TAG, "ICE CONNECTED! Current track is: ${_remoteVideoTrack.value?.id() ?: "NONE"}")
            // Save this room as last successful connection
            viewModelScope.launch {
              ConnectionPreference.saveConnection(
                getApplication<Application>(),
                currentRoomCode,
                connectionRole
              )
              Log.d(TAG, "Saved last connection: $currentRoomCode ($connectionRole)")
            }
            // Fallback: If we have a track but UI is still Negotiating, switch to Streaming
            if (_remoteVideoTrack.value != null && _streamState.value != StreamState.Streaming) {
              Log.d(TAG, "ICE Connected and track exists. Forcing UI to Streaming.")
              _streamState.value = StreamState.Streaming
            }
          }
          PeerConnection.IceConnectionState.FAILED -> {
            if (hasReceivedOffer) {
              handleConnectionFailure("Network connection failed")
            }
          }
          PeerConnection.IceConnectionState.DISCONNECTED -> {
            if (_streamState.value is StreamState.Streaming) {
              Log.w(TAG, "ICE disconnected during stream")
              attemptReconnect()
            }
          }
          PeerConnection.IceConnectionState.CLOSED -> {
            Log.w(TAG, "ICE closed. Offer received: $hasReceivedOffer")
          }
          else -> {}
        }
      }
    }

    // Create fresh signaling service
    signalingService = WebSocketStreamingService(
      serverUrl = Constants.SERVER_URL,
      roomCode = currentRoomCode
    )

    // Wire offer
    signalingService!!.onOfferReceived = { offer ->
      if (!hasReceivedOffer) {
        hasReceivedOffer = true
        connectionTimeoutJob?.cancel()
        Log.d(TAG, "===== OFFER RECEIVED! SDP: ${offer.description.length} chars =====")
        viewModelScope.launch(Dispatchers.Main) {
          _streamState.value = StreamState.Negotiating
        }
        handleOffer(offer)
      } else {
        Log.w(TAG, "Duplicate offer — ignoring")
      }
    }

    // Wire ICE from camera
    signalingService!!.onIceCandidateReceived = { c ->
      Log.d(TAG, "ICE from camera: ${c.sdpMid}")
      webRTCManager.addIceCandidate(c)
    }

    // Send our ICE to camera
    webRTCManager.onIceCandidate = { candidate ->
      Log.d(TAG, "My ICE — sending to camera")
      signalingService?.sendIceCandidate(candidate, currentRoomCode)
    }

    // Camera offline
    signalingService!!.onCameraDisconnected = {
      Log.w(TAG, "Camera disconnected")
      viewModelScope.launch(Dispatchers.Main) {
        _streamState.value = StreamState.CameraOffline
        _currentFrame.value = null
      }
    }

    // Motion alerts
    signalingService!!.onMotionAlert = { labels, snapshot, timestamp ->
      if (!isNavigatingAway) {
        viewModelScope.launch(Dispatchers.Main) {
          _motionAlert.value = MotionAlertData(labels, snapshot, timestamp)
          delay(6000)
          if (_motionAlert.value?.timestamp == timestamp) {
            _motionAlert.value = null
          }
        }
      }
    }

    // Wire audio chunk
    signalingService!!.onAudioChunk = { bytes ->
      Log.d(TAG, "Viewer received audio chunk from camera: ${bytes.size} bytes")
      // Play it using some audio player or feed to WebRTC
      // For now we don't have a built-in player here, but we can add one if needed.
    }

    // Save FCM token for viewer
    viewModelScope.launch {

      val token =
        com.example.smartcctv.app.util.FcmPreference
          .getToken(getApplication())

      if (token != null) {

        Log.d(TAG, "Using saved FCM token: $token")

        signalingService?.saveFcmToken(
          currentRoomCode,
          token
        )
        val viewerUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        if (viewerUid != null) {
          signalingService?.sendViewerUid(currentRoomCode, viewerUid)
          Firebase.firestore.collection("rooms")
            .whereEqualTo("roomCode", currentRoomCode)
            .get()
            .addOnSuccessListener { snapshot ->
              if (!snapshot.isEmpty) {
                snapshot.documents[0].reference.update("viewerUid", viewerUid)
                Log.d(TAG, "[ROOM_OWNER] viewerUid saved: roomCode=$currentRoomCode uid=$viewerUid")
              }
            }
        }

      } else {

        com.google.firebase.messaging
          .FirebaseMessaging
          .getInstance()
          .token
          .addOnSuccessListener { newToken ->

            Log.d(TAG, "Generated new FCM token: $newToken")

            viewModelScope.launch {

              com.example.smartcctv.app.util
                .FcmPreference
                .saveToken(
                  getApplication(),
                  newToken
                )

              signalingService?.saveFcmToken(
                currentRoomCode,
                newToken
              )
              val viewerUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
              if (viewerUid != null) {
                signalingService?.sendViewerUid(currentRoomCode, viewerUid)
                Firebase.firestore.collection("rooms")
                  .whereEqualTo("roomCode", currentRoomCode)
                  .get()
                  .addOnSuccessListener { snapshot ->
                    if (!snapshot.isEmpty) {
                      snapshot.documents[0].reference.update("viewerUid", viewerUid)
                      Log.d(TAG, "[ROOM_OWNER] viewerUid saved: roomCode=$currentRoomCode uid=$viewerUid")
                    }
                  }
              }

              Log.d(
                TAG,
                "FCM token saved for room: $currentRoomCode"
              )
            }
          }
      }
    }

    // Connect — this must be last
    signalingService!!.connectAsViewer()
    Log.d(TAG, "connectAsViewer() called")

    // Send viewer UID after connection
    val viewerUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
    if (viewerUid != null) {
      Log.d(TAG, "[OWNERSHIP_DEBUG] Sending viewer UID: $viewerUid")
      signalingService?.sendViewerUid(currentRoomCode, viewerUid)
      
      // PERSIST VIEWER OWNERSHIP IN FIRESTORE
      Firebase.firestore.collection("rooms")
        .whereEqualTo("roomCode", currentRoomCode)
        .get()
        .addOnSuccessListener { snapshot ->
          if (!snapshot.isEmpty) {
            snapshot.documents[0].reference.update("viewerUid", viewerUid)
            Log.d(TAG, "[ROOM_OWNER] viewerUid saved: roomCode=$currentRoomCode uid=$viewerUid")
          }
        }

      // send again after slight delay to avoid socket race condition
      viewModelScope.launch {
        kotlinx.coroutines.delay(1000)
        signalingService?.sendViewerUid(currentRoomCode, viewerUid)
      }
    }
  }

  private fun handleOffer(offer: SessionDescription) {
    webRTCManager.setRemoteDescription(offer)

    webRTCManager.createAnswer(
      onSuccess = { answer ->
        Log.d(TAG, "Answer created — sending")
        webRTCManager.setLocalDescription(answer)
        signalingService?.sendAnswer(answer, currentRoomCode)
        Log.d(TAG, "Answer sent!")
      },
      onError = { error ->
        Log.e(TAG, "createAnswer failed: $error")
        handleConnectionFailure("Failed to establish connection")
      }
    )
  }

  private fun startConnectionTimeout() {
    connectionTimeoutJob?.cancel()
    connectionTimeoutJob = viewModelScope.launch {
      delay(CONNECTION_TIMEOUT_MS)
      if (_streamState.value is StreamState.Connecting ||
        _streamState.value is StreamState.Negotiating
      ) {
        Log.w(TAG, "Connection timeout!")
        handleConnectionFailure("Connection timed out. Is the camera device active?")
      }
    }
  }

  private fun handleConnectionFailure(reason: String) {
    Log.e(TAG, "Connection failed: $reason")
    viewModelScope.launch(Dispatchers.Main) {
      _streamState.value = StreamState.Failed(reason)
    }
  }

  fun cleanup(fullRelease: Boolean = false) {
    Log.d(TAG, "cleanup(fullRelease=$fullRelease) called")
    isNavigatingAway = true
    stopMic()

    connectionTimeoutJob?.cancel()
    connectionTimeoutJob = null

    viewModelScope.launch(Dispatchers.Main) {
      _streamState.value = StreamState.Idle
      _currentFrame.value = null
      _remoteVideoTrack.value = null
      remoteSurfaceRenderer = null
      pendingRemoteTrack = null
    }

    viewModelScope.launch(Dispatchers.IO) {
      try {
        signalingService?.disconnect()
        signalingService = null
      } catch (e: Exception) {}

      try {
        if (fullRelease) {
          webRTCManager.release()
        } else {
          webRTCManager.resetForNewConnection()
        }
      } catch (e: Exception) {}
    }
  }

  private fun attemptReconnect() {
    if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
      Log.e(TAG, "Max reconnect attempts reached")
      handleConnectionFailure("Unable to reconnect. Tap Retry.")
      return
    }
    reconnectAttempts++
    Log.d(TAG, "Reconnect attempt: $reconnectAttempts")

    viewModelScope.launch(Dispatchers.Main) {
      _streamState.value = StreamState.Reconnecting
    }
    viewModelScope.launch {
      delay(3000)
      connect(currentRoomCode)
    }
  }

  fun retry() {
    Log.d(TAG, "retry() called")
    connect(currentRoomCode)
  }

  private var lastAttachedTrack: VideoTrack? = null
  private var lastAttachedRenderer: SurfaceViewRenderer? = null

  fun initRenderer(renderer: SurfaceViewRenderer, scalingType: RendererCommon.ScalingType = RendererCommon.ScalingType.SCALE_ASPECT_FIT) {
    Log.d(TAG, "initRenderer called")
    remoteSurfaceRenderer = renderer
    webRTCManager.initSurfaceRenderer(renderer, scalingType)
    
    // Use attachRenderer to handle the linking logic consistently
    attachRenderer(renderer)
  }

  fun attachRenderer(renderer: SurfaceViewRenderer) {
    val currentTrack = _remoteVideoTrack.value
    
    if (currentTrack == null) {
      Log.v(TAG, "attachRenderer: No track available yet")
      remoteSurfaceRenderer = renderer
      return
    }

    if (lastAttachedTrack == currentTrack && lastAttachedRenderer == renderer) {
      // Already attached to this renderer
      return
    }

    Log.d(TAG, "Linking track ${currentTrack.id()} to renderer ${renderer.hashCode()}")
    
    // Remove from old renderer/track combo if it changed to prevent multi-sink issues
    try {
      lastAttachedTrack?.removeSink(lastAttachedRenderer)
    } catch (e: Exception) {
      Log.w(TAG, "Error removing old sink: ${e.message}")
    }

    try {
      currentTrack.addSink(renderer)
      lastAttachedTrack = currentTrack
      lastAttachedRenderer = renderer
      remoteSurfaceRenderer = renderer
      
      // Ensure track is enabled
      if (!currentTrack.enabled()) {
        currentTrack.setEnabled(true)
      }
    } catch (e: Exception) {
      Log.e(TAG, "Error adding sink to renderer: ${e.message}")
    }
  }

  fun clearAlert() {
    _motionAlert.value = null
  }

  fun sendFlashControl(enabled: Boolean, roomCode: String) {
    signalingService?.sendFlashControl(enabled, roomCode)
  }

  fun sendFlipCamera() {
    if (currentRoomCode.isBlank()) return
    signalingService?.sendFlipCamera(currentRoomCode)
  }

  fun captureScreenshot(): Bitmap? = webRTCManager.lastReceivedBitmap

  fun takeSnapshot(_context: android.content.Context, _bitmap: Bitmap) {
    // Logic to save snapshot, if needed, or it can be a NO-OP if handled in UI
    Log.d(TAG, "Snapshot requested")
  }

  fun startMic(roomCode: String) {
    Log.d(TAG, "Starting mic for PTT...")
    pttManager = PushToTalkManager { chunk ->
      signalingService?.sendAudioChunk(roomCode, chunk)
    }
    pttManager?.startRecording()
  }

  fun stopMic() {
    Log.d(TAG, "Stopping mic for PTT")
    pttManager?.stopRecording()
    pttManager = null
  }

  fun sendAudioChunk(chunk: ByteArray, roomCode: String) {
    signalingService?.sendAudioChunk(roomCode, chunk)
  }

  override fun onCleared() {
    super.onCleared()
    cleanup(fullRelease = true)
  }
}
