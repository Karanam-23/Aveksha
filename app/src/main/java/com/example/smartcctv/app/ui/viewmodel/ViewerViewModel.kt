package com.example.smartcctv.app.ui.viewmodel

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartcctv.app.network.WebRTCManager
import com.example.smartcctv.app.util.Constants
import com.example.smartcctv.app.util.WebSocketStreamingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.webrtc.*
import java.text.SimpleDateFormat
import java.util.*

class ViewerViewModel(application: Application) : AndroidViewModel(application) {

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected

    private val _isReconnecting = MutableStateFlow(false)
    val isReconnecting: StateFlow<Boolean> = _isReconnecting

    private val _motionAlert = MutableStateFlow<MotionAlertData?>(null)
    val motionAlert: StateFlow<MotionAlertData?> = _motionAlert

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack

    data class MotionAlertData(
        val labels: String,
        val snapshot: String?,
        val timestamp: String
    )

    private var webSocketService: WebSocketStreamingService? = null
    private var webRTCManager: WebRTCManager? = null
    private var roomCode = ""
    private var reconnectAttempts = 0
    private val maxReconnectAttempts = 5

    fun connect(roomCode: String) {
        this.roomCode = roomCode
        reconnectAttempts = 0
        initConnection()
    }

    private fun initConnection() {
        webSocketService?.disconnect()
        webRTCManager?.release()

        webRTCManager = WebRTCManager(getApplication())
        webRTCManager?.initialize()

        webSocketService = WebSocketStreamingService(Constants.SERVER_URL, roomCode)
        
        webSocketService?.onCameraConnected = {
            Log.d("AVEKSHA_VIEWER", "Camera joined, waiting for offer")
        }

        webSocketService?.onOfferReceived = { sdp ->
            handleWebRTCOffer(sdp)
        }

        webSocketService?.onIceCandidateReceived = { candidate ->
            webRTCManager?.addIceCandidate(candidate)
        }

        webRTCManager?.onIceCandidate = { candidate ->
            webSocketService?.sendIceCandidate(candidate, roomCode)
        }

        webRTCManager?.onRemoteStreamAdded = { track ->
            Log.d("AVEKSHA_VIEWER", "Remote video track received: ${track.id()}")

            _remoteVideoTrack.value = track

            currentRenderer?.let { renderer ->
                Log.d("AVEKSHA_VIEWER", "Attaching track to renderer")
                try {
                    track.setEnabled(true)
                    track.addSink(renderer)
                } catch (e: Exception) {
                    Log.e("AVEKSHA_VIEWER", "Renderer attach failed: ${e.message}")
                }
            }
        }

        webRTCManager?.onConnectionStateChange = { state ->
            if (state == PeerConnection.IceConnectionState.DISCONNECTED || 
                state == PeerConnection.IceConnectionState.FAILED) {
                attemptReconnect()
            }
        }

        viewModelScope.launch {
            webSocketService?.connectionState?.collect { state ->
                when (state) {
                    WebSocketStreamingService.ConnectionState.Connected -> {
                        _isConnected.value = true
                        _isReconnecting.value = false
                        reconnectAttempts = 0
                    }
                    WebSocketStreamingService.ConnectionState.Disconnected -> {
                        _isConnected.value = false
                    }
                    WebSocketStreamingService.ConnectionState.Error -> {
                        _isConnected.value = false
                        attemptReconnect()
                    }
                    else -> {}
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            // Ping the server first to wake it up
            try {
                val url = java.net.URL(Constants.SERVER_URL)
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.requestMethod = "GET"
                val code = conn.responseCode
                Log.d("AVEKSHA_VIEWER", "Server ping: $code")
                conn.disconnect()
            } catch (e: Exception) {
                Log.d("AVEKSHA_VIEWER", "Server ping failed (normal): ${e.message}")
            }
            // Now start the socket
            webSocketService?.connectAsViewer()
        }
    }

    private fun handleWebRTCOffer(sdp: SessionDescription) {
        webRTCManager?.createPeerConnection(com.example.smartcctv.app.network.PeerConnectionMode.Viewer)
        webRTCManager?.setRemoteDescription(sdp)
        webRTCManager?.createAnswer(
            onSuccess = { answerSdp ->
                webRTCManager?.setLocalDescription(answerSdp)
                webSocketService?.sendAnswer(answerSdp, roomCode)
            },
            onError = { error ->
                Log.e("AVEKSHA_VIEWER", "Answer error: $error")
            }
        )
    }

    private fun attemptReconnect() {
        if (reconnectAttempts >= maxReconnectAttempts || _isReconnecting.value) return
        reconnectAttempts++
        _isReconnecting.value = true
        viewModelScope.launch {
            delay(5000)
            initConnection()
        }
    }

    private var currentRenderer: SurfaceViewRenderer? = null

    fun initRenderer(renderer: SurfaceViewRenderer) {
        Log.d("AVEKSHA_VIEWER", "initRenderer called")
        webRTCManager?.initSurfaceRenderer(renderer)
        currentRenderer = renderer
        
        // If we already have a track, attach it now
        _remoteVideoTrack.value?.let { track ->
            Log.d("AVEKSHA_VIEWER", "Attaching existing track to renderer")

            try {
                track.setEnabled(true)
                track.addSink(renderer)
            } catch (e: Exception) {
                Log.e("AVEKSHA_VIEWER", "Track attach failed: ${e.message}")
            }
        }
    }

    fun takeSnapshot(context: Context) {
        // Snapshot from WebRTC is a bit more complex, typically requires a sink or 
        // grabbing the last frame. For now, let's log the attempt.
        Log.d("AVEKSHA_VIEWER", "Snapshot requested")
    }

    fun clearAlert() {
        _motionAlert.value = null
    }

    fun disconnect() {
        webSocketService?.disconnect()
        webRTCManager?.release()
        _isConnected.value = false
        _remoteVideoTrack.value = null
        currentRenderer = null
    }

    override fun onCleared() {
        super.onCleared()
        disconnect()
    }
}
