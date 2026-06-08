package com.example.smartcctv.app.util

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import org.webrtc.IceCandidate
import org.webrtc.SessionDescription
import java.io.ByteArrayOutputStream

class WebSocketStreamingService(
  private val serverUrl: String,
  val roomCode: String
) {
  companion object {
    private const val TAG = "AVEKSHA_WS"
  }

  private lateinit var socket: Socket
  private val _connectionState = MutableStateFlow(
    ConnectionState.Disconnected)
  val connectionState: StateFlow<ConnectionState> =
    _connectionState

  private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
  private var heartbeatJob: Job? = null

  private fun startHeartbeat() {
    heartbeatJob?.cancel()
    heartbeatJob = serviceScope.launch {
      while (isActive) {
        delay(25_000)
        if (::socket.isInitialized && socket.connected()) {
          socket.emit("ping-check")
        }
      }
    }
  }

  private fun stopHeartbeat() {
    heartbeatJob?.cancel()
    heartbeatJob = null
  }

  private var isConnecting = false
  private var connectionRole: String = ""

  enum class ConnectionState {
    Disconnected, Connecting, Connected, Error
  }

  // Callbacks
  var onViewerConnected: (() -> Unit)? = null
  var onViewerDisconnected: (() -> Unit)? = null
  var onCameraConnected: (() -> Unit)? = null
  var onCameraDisconnected: (() -> Unit)? = null
  var onOfferReceived: ((SessionDescription) -> Unit)? = null
  var onAnswerReceived: ((SessionDescription) -> Unit)? = null
  var onIceCandidateReceived: ((IceCandidate) -> Unit)? = null
  var onFrameReceived: ((String) -> Unit)? = null
  var onMotionAlert: ((String, String?, String) -> Unit)? = null
  var onViewerFcmToken: ((String) -> Unit)? = null
  var onCreateOfferRequested: (() -> Unit)? = null
  var onAudioChunk: ((ByteArray) -> Unit)? = null
  var onSetFlash: ((Boolean) -> Unit)? = null
  var onFlipCamera: (() -> Unit)? = null
  var onPlayAudio: ((ByteArray) -> Unit)? = null
  var onViewerUidReceived: ((String) -> Unit)? = null

  fun connectAsCamera() {
    if (isConnecting) {
      Log.w(TAG, "Already connecting — ignoring")
      return
    }

    if (::socket.isInitialized) {
      try {
        socket.off()
        socket.disconnect()
      } catch (e: Exception) {}
    }

    isConnecting = true
    connectionRole = "camera"
    _connectionState.value = ConnectionState.Connecting

    Log.d(TAG, "[CAM-WS] Creating new socket to: $serverUrl")

    val options = IO.Options().apply {
      transports = arrayOf("websocket")
      reconnection = true
      reconnectionAttempts = 10
      reconnectionDelay = 2000
      timeout = 20000
      forceNew = true
    }

    try {
      socket = IO.socket(serverUrl, options)
    } catch (e: Exception) {
      Log.e(TAG, "Camera socket creation failed: ${e.message}")
      _connectionState.value = ConnectionState.Error
      return
    }

    // All listeners BEFORE connect()

    socket.on(Socket.EVENT_CONNECT) { _ ->
      isConnecting = false
      _connectionState.value =
        ConnectionState.Connected
      Log.d(TAG, "[CAM-WS] Camera socket connected!")

      val joinData = JSONObject()
      joinData.put("roomCode", roomCode)
      joinData.put("role", "camera")
      socket.emit("join-room", joinData)
      Log.d(TAG, "[CAM-WS] join-room emitted: $roomCode")
      startHeartbeat()
    }

    socket.on(Socket.EVENT_DISCONNECT) { _ ->
      isConnecting = false
      _connectionState.value =
        ConnectionState.Disconnected
      Log.d(TAG, "[CAM-WS] Camera disconnected")
    }

    socket.on(Socket.EVENT_CONNECT_ERROR) { args ->
      isConnecting = false
      Log.e(TAG, "[CAM-WS] Error: ${args.getOrNull(0)}")
      _connectionState.value = ConnectionState.Error
    }

    // THE KEY EVENT — server triggers offer creation
    socket.on("create-offer") { _ ->
      Log.d(TAG, "[CAM-WS] create-offer received from server!")
      onCreateOfferRequested?.invoke()
    }

    socket.on("viewer-connected") { _ ->
      Log.d(TAG, "[CAM-WS] viewer-connected")
      onViewerConnected?.invoke()
    }

    socket.on("viewer-disconnected") { _ ->
      Log.d(TAG, "[CAM-WS] viewer-disconnected")
      onViewerDisconnected?.invoke()
    }

    socket.on("answer") { args ->
      try {
        val data = args[0] as JSONObject
        val sdp = SessionDescription(
          SessionDescription.Type.ANSWER,
          data.getString("sdp")
        )
        Log.d(TAG, "[CAM-WS] Answer received!")
        onAnswerReceived?.invoke(sdp)
      } catch (e: Exception) {
        Log.e(TAG, "[CAM-WS] Answer parse: ${e.message}")
      }
    }

    socket.on("ice-candidate") { args ->
      try {
        val data = args[0] as JSONObject
        val candidate = IceCandidate(
          data.getString("sdpMid"),
          data.getInt("sdpMLineIndex"),
          data.getString("candidate")
        )
        Log.d(TAG, "[CAM-WS] ICE from viewer: " +
          candidate.sdpMid)
        onIceCandidateReceived?.invoke(candidate)
      } catch (e: Exception) {
        Log.e(TAG, "[CAM-WS] ICE parse: ${e.message}")
      }
    }

    socket.on("viewer-fcm-token") { args ->
      try {
        val data = args[0] as JSONObject
        val token = data.getString("token")
        Log.d(TAG, "[CAM-WS] Got viewer FCM token")
        onViewerFcmToken?.invoke(token)
      } catch (e: Exception) {}
    }

    socket.on("viewer_uid") { args ->
      try {
        val data = args[0] as JSONObject
        val uid = data.getString("uid")
        Log.d(TAG, "[CAM-WS] Got viewer UID: $uid")
        onViewerUidReceived?.invoke(uid)
      } catch (e: Exception) {}
    }

    socket.on("set-flash") { args ->
      try {
        val data = args[0] as JSONObject
        val enabled = data.getBoolean("enabled")
        onSetFlash?.invoke(enabled)
      } catch (e: Exception) {}
    }

    socket.on("flip-camera") { _ ->
      Log.d(TAG, "[CAM-WS] flip-camera received")
      onFlipCamera?.invoke()
    }

    socket.on("play-audio") { args ->
      try {
        val obj = args[0] as JSONObject
        val bytes = android.util.Base64.decode(
          obj.getString("audioData"), 
          android.util.Base64.NO_WRAP)
        onPlayAudio?.invoke(bytes)
      } catch (e: Exception) { }
    }

    socket.connect()
    Log.d(TAG, "[CAM-WS] socket.connect() called")
  }

  fun connectAsViewer() {
    if (isConnecting) {
      Log.w(TAG, "Already connecting — ignoring duplicate call")
      return
    }

    // If socket exists from previous session, kill it
    if (::socket.isInitialized) {
      try {
        socket.off()
        socket.disconnect()
      } catch (e: Exception) {}
    }

    isConnecting = true
    connectionRole = "viewer"
    _connectionState.value = ConnectionState.Connecting

    Log.d(TAG, "[VIEWER-WS] Creating new socket to: $serverUrl")

    val options = IO.Options().apply {
      transports = arrayOf("websocket")
      reconnection = false  // We manage reconnect manually
      timeout = 20000
      forceNew = true       // Always create new socket
    }

    try {
      socket = IO.socket(serverUrl, options)
    } catch (e: Exception) {
      Log.e(TAG, "Socket creation failed: ${e.message}")
      _connectionState.value = ConnectionState.Error
      return
    }

    // === REGISTER ALL LISTENERS BEFORE connect() ===

    socket.on(Socket.EVENT_CONNECT) { _ ->
      isConnecting = false
      _connectionState.value =
        ConnectionState.Connected
      Log.d(TAG, "[VIEWER-WS] Socket connected!")

      // Join room as viewer
      val joinData = JSONObject()
      joinData.put("roomCode", roomCode)
      joinData.put("role", "viewer")
      socket.emit("join-room", joinData)
      Log.d(TAG, "[VIEWER-WS] join-room emitted: $roomCode")

      // Send FCM token
      FirebaseMessaging.getInstance().token
        .addOnSuccessListener { token ->
          val tokenData = JSONObject()
          tokenData.put("roomCode", roomCode)
          tokenData.put("token", token)
          socket.emit("save-fcm-token", tokenData)
          Log.d(TAG, "[VIEWER-WS] FCM token sent")
        }

      // Send viewer UID
      val viewerUid = FirebaseAuth.getInstance().currentUser?.uid
      if (viewerUid != null) {
        val uidData = JSONObject()
        uidData.put("roomCode", roomCode)
        uidData.put("uid", viewerUid)
        socket.emit("viewer_uid", uidData)
        Log.d(TAG, "[VIEWER-WS] viewer_uid emitted: $viewerUid")
      }

      startHeartbeat()
    }

    socket.on(Socket.EVENT_DISCONNECT) { _ ->
      isConnecting = false
      _connectionState.value =
        ConnectionState.Disconnected
      Log.d(TAG, "[VIEWER-WS] Socket disconnected")
    }

    socket.on(Socket.EVENT_CONNECT_ERROR) { args ->
      isConnecting = false
      val error = args.getOrNull(0)?.toString()
        ?: "unknown"
      Log.e(TAG, "[VIEWER-WS] Connect error: $error")
      _connectionState.value = ConnectionState.Error
    }

    socket.on("camera-connected") { _ ->
      Log.d(TAG, "[VIEWER-WS] camera-connected event")
      onCameraConnected?.invoke()
    }

    socket.on("camera-disconnected") { _ ->
      Log.d(TAG, "[VIEWER-WS] camera-disconnected event")
      onCameraDisconnected?.invoke()
    }

    socket.on("waiting-for-camera") { _ ->
      Log.d(TAG, "[VIEWER-WS] Waiting for camera to join")
    }

    socket.on("session-ended") { args ->
      Log.w(TAG, "[VIEWER-WS] Session ended by server")
      _connectionState.value =
        ConnectionState.Disconnected
    }

    // THE CRITICAL ONE
    socket.on("offer") { args ->
      Log.d(TAG, "[VIEWER-WS] OFFER EVENT RECEIVED!")
      try {
        val data = when (val arg = args[0]) {
          is JSONObject -> arg
          else -> {
            Log.e(TAG, "[VIEWER-WS] Offer arg is not JSONObject: " +
              "${arg?.javaClass?.name}")
            return@on
          }
        }
        val sdpStr = data.getString("sdp")
        if (sdpStr.isNullOrBlank()) {
          Log.e(TAG, "[VIEWER-WS] Offer SDP is empty!")
          return@on
        }
        val sdp = SessionDescription(
          SessionDescription.Type.OFFER, sdpStr)
        Log.d(TAG, "[VIEWER-WS] Offer parsed OK — " +
          "SDP length: ${sdpStr.length}")
        onOfferReceived?.invoke(sdp)
      } catch (e: Exception) {
        Log.e(TAG, "[VIEWER-WS] Offer parse error: ${e.message}")
        e.printStackTrace()
      }
    }

    socket.on("ice-candidate") { args ->
      try {
        val data = args[0] as JSONObject
        val candidate = IceCandidate(
          data.getString("sdpMid"),
          data.getInt("sdpMLineIndex"),
          data.getString("candidate")
        )
        Log.d(TAG, "[VIEWER-WS] ICE from camera: " +
          candidate.sdpMid)
        onIceCandidateReceived?.invoke(candidate)
      } catch (e: Exception) {
        Log.e(TAG, "[VIEWER-WS] ICE parse: ${e.message}")
      }
    }

    socket.on("frame") { args ->
      try {
        val frameData = when (val arg = args[0]) {
          is JSONObject -> arg.optString("frameData")
          is String -> arg
          else -> null
        }
        frameData?.let { onFrameReceived?.invoke(it) }
      } catch (e: Exception) {}
    }

    socket.on("motion-alert") { args ->
      try {
        val data = args[0] as JSONObject
        val labels = data.optString("labels", "Motion")
        val snapshot = data.optString("snapshot")
          .ifEmpty { null }
        val timestamp = data.optString("timestamp", "")
        onMotionAlert?.invoke(labels, snapshot, timestamp)
      } catch (e: Exception) {}
    }

    socket.on("play-audio") { args ->
      try {
        val data = args[0] as JSONObject
        val base64 = data.optString("audioData", data.optString("data"))
        val bytes = Base64.decode(base64, Base64.NO_WRAP)
        onAudioChunk?.invoke(bytes)
      } catch (e: Exception) {
        Log.e(TAG, "[WS] play-audio error: ${e.message}")
      }
    }

    // === Connect LAST — after all listeners ===
    socket.connect()
    Log.d(TAG, "[VIEWER-WS] socket.connect() called")
  }

  fun sendOffer(sdp: SessionDescription) {
    if (!::socket.isInitialized) {
      Log.e(TAG, "[WS-CAM] sendOffer: socket NOT initialized!")
      return
    }
    if (!socket.connected()) {
      Log.e(TAG, "[WS-CAM] sendOffer: socket NOT connected!")
      return
    }
    val data = JSONObject()
    data.put("roomCode", roomCode.uppercase())
    data.put("sdp", sdp.description)
    data.put("type", sdp.type.canonicalForm())
    socket.emit("offer", data)
    Log.d(TAG, "[WS-CAM] Offer emitted to server! Room: $roomCode SDP length: ${sdp.description.length}")
  }

  fun sendAnswer(sdp: SessionDescription, roomCode: String) {
    if (!::socket.isInitialized || !socket.connected()) {
      Log.e(TAG, "sendAnswer: socket not ready")
      return
    }
    val data = JSONObject()
    data.put("roomCode", roomCode)
    data.put("sdp", sdp.description)
    data.put("type", "answer")
    socket.emit("answer", data)
    Log.d(TAG, "Answer sent for room: $roomCode")
  }

  fun sendIceCandidate(
    candidate: IceCandidate,
    roomCode: String
  ) {
    if (!::socket.isInitialized || !socket.connected()) {
      return
    }
    val data = JSONObject()
    data.put("roomCode", roomCode)
    data.put("sdpMid", candidate.sdpMid)
    data.put("sdpMLineIndex", candidate.sdpMLineIndex)
    data.put("candidate", candidate.sdp)
    socket.emit("ice-candidate", data)
  }

  fun sendFrame(bitmap: Bitmap) {
    if (!::socket.isInitialized || !socket.connected()) {
      return
    }
    try {
      val scaled = Bitmap.createScaledBitmap(
        bitmap, 480, 360, false)
      val stream = ByteArrayOutputStream()
      scaled.compress(
        Bitmap.CompressFormat.JPEG, 35, stream)
      val base64 = Base64.encodeToString(
        stream.toByteArray(), Base64.NO_WRAP)
      val data = JSONObject()
      data.put("roomCode", roomCode)
      data.put("frameData", base64)
      socket.emit("frame", data)
    } catch (e: Exception) {
      Log.e(TAG, "sendFrame error: ${e.message}")
    }
  }

  fun sendMotionEvent(
    labels: String,
    confidence: Float,
    snapshot: String?
  ) {
    if (!::socket.isInitialized || !socket.connected()) {
      return
    }
    val data = JSONObject()
    data.put("roomCode", roomCode)
    data.put("labels", labels)
    data.put("confidence", confidence)
    data.put("timestamp",
      System.currentTimeMillis())
    snapshot?.let { data.put("snapshot", it) }
    socket.emit("motion-detected", data)
  }

  fun sendAudioChunk(roomCode: String, data: ByteArray) {
    if (!::socket.isInitialized || !socket.connected()) return
    socket.emit("audio-chunk", JSONObject().apply {
      put("roomCode", roomCode)
      put("audioData", android.util.Base64.encodeToString(
        data, android.util.Base64.NO_WRAP))
    })
  }

  fun sendFlashControl(enabled: Boolean, roomCode: String) {
    if (!::socket.isInitialized || !socket.connected()) return
    val data = JSONObject()
    data.put("roomCode", roomCode)
    data.put("enabled", enabled)
    socket.emit("flash-control", data)
  }

  fun sendFlipCamera(roomCode: String) {
    if (!::socket.isInitialized || !socket.connected()) return
    val data = JSONObject()
    data.put("roomCode", roomCode)
    socket.emit("flip-camera", data)
    Log.d(TAG, "[WS-VIEWER] Flip camera emitted for room: $roomCode")
  }

  fun saveFcmToken(roomCode: String, token: String) {
    if (!::socket.isInitialized || !socket.connected()) return
    val data = JSONObject()
    data.put("roomCode", roomCode)
    data.put("token", token)
    socket.emit("save-fcm-token", data)
    Log.d(TAG, "[WS] save-fcm-token emitted")
  }

  fun sendViewerUid(roomCode: String, uid: String) {
    if (!::socket.isInitialized || !socket.connected()) return
    val data = JSONObject()
    data.put("roomCode", roomCode)
    data.put("uid", uid)
    socket.emit("viewer_uid", data)
    Log.d(TAG, "[OWNERSHIP_DEBUG] Sending viewer UID: room=$roomCode uid=$uid")
  }

  fun disconnect() {
    Log.d(TAG, "disconnect() called — role: $connectionRole")

    isConnecting = false
    stopHeartbeat()

    try {
      if (::socket.isInitialized) {
        // Remove ALL listeners before disconnect
        // to prevent callbacks firing during shutdown
        socket.off()
        socket.disconnect()
        Log.d(TAG, "Socket disconnected and listeners cleared")
      }
    } catch (e: Exception) {
      Log.w(TAG, "Disconnect error: ${e.message}")
    }

    // Clear all callbacks
    onViewerConnected = null
    onViewerDisconnected = null
    onCameraConnected = null
    onCameraDisconnected = null
    onOfferReceived = null
    onAnswerReceived = null
    onIceCandidateReceived = null
    onFrameReceived = null
    onMotionAlert = null
    onViewerFcmToken = null
    onCreateOfferRequested = null
    onAudioChunk = null
    onSetFlash = null
    onFlipCamera = null
    onViewerUidReceived = null

    _connectionState.value =
      ConnectionState.Disconnected

    Log.d(TAG, "Service fully disconnected")
  }

  fun isConnected(): Boolean =
    ::socket.isInitialized && socket.connected()
}
