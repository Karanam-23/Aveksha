package com.example.smartcctv.app.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import com.example.smartcctv.app.network.WebRTCManager
import com.example.smartcctv.app.util.Constants
import com.example.smartcctv.app.util.WebSocketStreamingService
import com.example.smartcctv.app.util.toBitmap
import com.example.smartcctv.app.util.PersonDetector
import com.example.smartcctv.app.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming

    private val _isViewerConnected = MutableStateFlow(false)
    val isViewerConnected: StateFlow<Boolean> = _isViewerConnected

    private val _isMotionDetected = MutableStateFlow(false)
    val isMotionDetected: StateFlow<Boolean> = _isMotionDetected

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val _connectionState = MutableStateFlow(WebSocketStreamingService.ConnectionState.Disconnected)
    val connectionState = _connectionState

    private var webSocketService: WebSocketStreamingService? = null
    private var webRTCManager: WebRTCManager? = null
    private var pttManager: com.example.smartcctv.app.util.PushToTalkManager? = null
    private var webRTCVideoSource: VideoSource? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var roomCode = ""
    private var resolvedOwnerUid: String? = null
    private var remoteViewerUid: String? = null
    private var viewerFcmToken: String? = null
    private var isNavigatingAway = false

    private val videoRecorder = com.example.smartcctv.app.util.LocalVideoRecorder(application)
    private var isRecording = false

    private var cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
    private var isFrontCamera = false
    private var preview: Preview? = null
    private var analysis: ImageAnalysis? = null
    private var currentLifecycleOwner: LifecycleOwner? = null
    private var currentPreviewView: PreviewView? = null
    private var currentLocalRenderer: SurfaceViewRenderer? = null

    private val personDetector by lazy { PersonDetector(getApplication()) }

    // Motion detection state
    private var consecutiveMotionFrames = 0
    private var consecutivePersonFrames = 0
    private val requiredConsecutiveFrames = 2
    private var previousGrayPixels: IntArray? = null
    private var lastMotionTime = 0L
    private val motionCooldown = 10000L
    private var motionThreshold = 0.12f
    private val pixelThreshold = 65       // Per-pixel diff
    private val minimumActiveRegion = 0.03f // 3% contiguous
    private val globalBrightnessThreshold = 20f

    // Shake detection
    private var lastShakeTime = 0L

    private val shakeListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val net = Math.sqrt((x * x + y * y + z * z).toDouble()).toFloat()
            if (Math.abs(net - SensorManager.GRAVITY_EARTH) > 3.0f) {
                lastShakeTime = System.currentTimeMillis()
            }
        }
        override fun onAccuracyChanged(s: Sensor?, a: Int) {}
    }

    private var lastFrameTime = 0L
    private val frameInterval = 250L // 4 FPS for analysis
    private var lastInferenceTime = 0L

    private fun loadSettings() {
        val prefs = getApplication<Application>().getSharedPreferences("aveksha_settings", Context.MODE_PRIVATE)
        val sensitivityPref = prefs.getFloat("motion_sensitivity", 120.0f)
        // Convert to ratio (120.0 -> 0.12)
        motionThreshold = sensitivityPref / 1000f
    }

    init {
        // Register shake detection
        val sm = getApplication<Application>().getSystemService(SensorManager::class.java)
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        sm.registerListener(shakeListener, accel, SensorManager.SENSOR_DELAY_GAME)

        // Fix: Observe service state
        viewModelScope.launch {
            while(isActive) {
                com.example.smartcctv.app.service.CameraForegroundService.instance?.let { service ->
                    launch { service.isViewerConnected.collect { _isViewerConnected.value = it } }
                    launch { service.isMotionDetected.collect { _isMotionDetected.value = it } }
                    launch { 
                        while(isActive) {
                            _isStreaming.value = service.cameraInstance != null
                            _camera.value = service.cameraInstance
                            delay(1000)
                        }
                    }
                    return@launch
                }
                delay(500)
            }
        }

        // Test model loading immediately
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val testBitmap = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
                val result = personDetector.detectPerson(testBitmap)
                Log.d("AVEKSHA_YOLO", "Model test: detected=${result.personDetected} confidence=${result.confidence}")
                testBitmap.recycle()
            } catch (e: Exception) {
                Log.e("AVEKSHA_YOLO", "Model test FAILED: ${e.message}")
            }
        }
    }

    private var audioTrack: AudioTrack? = null

    private fun initAudioPlayback() {
        Log.d("AVEKSHA_PTT", "Initializing AudioTrack playback")
        val minBuf = AudioTrack.getMinBufferSize(
            16000,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(16000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        
        if (audioTrack?.state == AudioTrack.STATE_INITIALIZED) {
            audioTrack?.play()
            Log.d("AVEKSHA_PTT", "AudioTrack playing")
        } else {
            Log.e("AVEKSHA_PTT", "AudioTrack failed to initialize")
        }
    }

    fun initStreaming(roomCode: String) {
        this.roomCode = roomCode
        resolveOwnerUid()
        loadSettings()
        Log.d("AVEKSHA_CAM", "[CAM] initStreaming called, room: $roomCode")

        webRTCManager = WebRTCManager(getApplication())
        webRTCManager?.initialize()

        webSocketService = WebSocketStreamingService(Constants.SERVER_URL, roomCode)
        initAudioPlayback()

        webSocketService?.onPlayAudio = { bytes ->
            Log.d("AVEKSHA_PTT", "Camera received audio chunk: ${bytes.size} bytes")
            if (audioTrack == null || audioTrack?.state == AudioTrack.STATE_UNINITIALIZED) {
                initAudioPlayback()
            }
            try {
                audioTrack?.write(bytes, 0, bytes.size)
            } catch (e: Exception) {
                Log.e("AVEKSHA_PTT", "Error playing audio: ${e.message}")
            }
        }

        webSocketService?.onViewerConnected = {
            if (!isNavigatingAway) {
                Log.d("AVEKSHA_CAM", "[CAM] onViewerConnected callback fired!")
                viewModelScope.launch(Dispatchers.Main) {
                    _isViewerConnected.value = true
                    // No longer trigger offer here, wait for onCreateOfferRequested
                }
            }
        }

        webSocketService?.onCreateOfferRequested = {
            if (!isNavigatingAway) {
                Log.d("AVEKSHA_CAM", "[CAM] onCreateOfferRequested callback fired!")
                viewModelScope.launch(Dispatchers.Main) {
                    Log.d("AVEKSHA_CAM", "[CAM] Starting WebRTC offer creation (Authoritative)...")
                    startWebRTCOffer()
                }
            }
        }

        webSocketService?.onAnswerReceived = { answer ->
            Log.d("AVEKSHA_CAM", "[CAM] Answer received")
            webRTCManager?.setRemoteDescription(answer)
            Log.d("AVEKSHA_CAM", "[CAM] Remote description set")
        }

        webSocketService?.onIceCandidateReceived = { candidate ->
            Log.d("AVEKSHA_CAM", "[CAM] ICE candidate received from viewer")
            webRTCManager?.addIceCandidate(candidate)
        }

        webRTCManager?.onIceCandidate = { candidate ->
            Log.d("AVEKSHA_CAM", "[CAM] ICE candidate generated, sending to viewer")
            webSocketService?.sendIceCandidate(candidate, roomCode)
        }

        webSocketService?.onViewerFcmToken = { token ->
            viewerFcmToken = token
        }

        webSocketService?.onSetFlash = { enabled ->
            _camera.value?.cameraControl?.enableTorch(enabled)
            Log.d("AVEKSHA_FLASH", "Flash command received: $enabled")
        }

        webSocketService?.onFlipCamera = {
            if (!isNavigatingAway) {
                viewModelScope.launch(Dispatchers.Main) {
                    flipCamera()
                }
            }
        }

        webSocketService?.onViewerUidReceived = { uid ->
            remoteViewerUid = uid
            Log.d("AVEKSHA_CAM", "[MOTION_DEBUG] Viewer UID received: $remoteViewerUid")
        }

        Log.d("AVEKSHA_CAM", "[CAM] Callbacks wired. onViewerConnected set: ${webSocketService?.onViewerConnected != null}")

        viewModelScope.launch(Dispatchers.IO) {
            // Ping the server first to wake it up
            try {
                val url = java.net.URL(Constants.SERVER_URL)
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.requestMethod = "GET"
                val code = conn.responseCode
                Log.d("AVEKSHA_CAM", "Server ping: $code")
                conn.disconnect()
            } catch (e: Exception) {
                Log.d("AVEKSHA_CAM", "Server ping failed (normal): ${e.message}")
            }
            // Now start the socket
            webSocketService?.connectAsCamera()
        }

        viewModelScope.launch {
            webSocketService?.connectionState?.collect { state ->
                _connectionState.value = state
            }
        }
    }

    private fun resolveOwnerUid() {
        if (roomCode.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val snapshot = Firebase.firestore.collection("rooms")
                    .whereEqualTo("roomCode", roomCode)
                    .get()
                    .await()
                if (!snapshot.isEmpty) {
                    resolvedOwnerUid = snapshot.documents[0].getString("ownerUid")
                    Log.d("AVEKSHA_CAM", "[VM] ownerUid resolved from Firestore: $resolvedOwnerUid")
                }
            } catch (e: Exception) {
                Log.e("AVEKSHA_CAM", "[VM] Error resolving owner UID: ${e.message}")
            }
        }
    }

    private fun startWebRTCOffer() {
        Log.d("AVEKSHA_CAM", "[CAM] ===== STARTING OFFER CREATION =====")

        val manager = webRTCManager ?: run {
            Log.e("AVEKSHA_CAM", "[CAM] WebRTCManager is null")
            return
        }

        Log.d("AVEKSHA_CAM", "[CAM] Step 1: Reset WebRTC")
        manager.resetForNewConnection(keepLocalTracks = false)
        
        Log.d("AVEKSHA_CAM", "[CAM] Step 2: Create PeerConnection")
        manager.createPeerConnection(com.example.smartcctv.app.network.PeerConnectionMode.Camera)

        // Wire callbacks
        manager.onIceCandidate = { candidate ->
            Log.d("AVEKSHA_CAM", "[CAM] My ICE candidate generated — sending to viewer")
            webSocketService?.sendIceCandidate(candidate, roomCode)
        }
        webSocketService?.onAnswerReceived = { answer ->
            Log.d("AVEKSHA_CAM", "[CAM] Answer received! Setting remote description")
            manager.setRemoteDescription(answer)
        }
        webSocketService?.onIceCandidateReceived = { candidate ->
            Log.d("AVEKSHA_CAM", "[CAM] ICE from viewer received — adding")
            manager.addIceCandidate(candidate)
        }

        // Create VideoSource from WebRTC factory
        // Feed it CameraX frames — NO Camera2 capturer
        val videoSource = manager.createCameraXVideoSource()

        if (videoSource == null) {
            Log.e("AVEKSHA_CAM", "[CAM] VideoSource creation failed!")
            return
        }

        // Store so ImageAnalysis can feed it
        this.webRTCVideoSource = videoSource

        // Add track to peer connection
        manager.addCameraXVideoTrack()

        Log.d("AVEKSHA_CAM", "[CAM] Step 7: Creating offer")
        manager.createOffer(
            onSuccess = { offer ->
                Log.d("AVEKSHA_CAM", "[CAM] Offer created! SDP length: ${offer.description.length}")
                manager.setLocalDescription(offer)
                webSocketService?.sendOffer(offer)
                Log.d("AVEKSHA_CAM", "[CAM] Offer sent via socket!")
            },
            onError = { error ->
                Log.e("AVEKSHA_CAM", "[CAM] OFFER CREATION FAILED: $error")
            }
        )
    }

    private val _camera = MutableStateFlow<androidx.camera.core.Camera?>(null)
    val camera: StateFlow<androidx.camera.core.Camera?> = _camera

    fun startCamera(
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        localRenderer: SurfaceViewRenderer? = null
    ) {
        currentLifecycleOwner = lifecycleOwner
        currentPreviewView = previewView
        currentLocalRenderer = localRenderer

        // Fix: Pipe the SurfaceProvider to the ForegroundService instead of binding here
        viewModelScope.launch {
            while(isActive) {
                com.example.smartcctv.app.service.CameraForegroundService.instance?.let { service ->
                    service.setPreviewSurfaceProvider(previewView.surfaceProvider)
                    _isStreaming.value = true
                    _camera.value = service.cameraInstance
                    return@launch
                }
                delay(500)
            }
        }
    }

    private fun bindCameraUseCases(selector: CameraSelector): androidx.camera.core.Camera? {
        val context = getApplication<Application>().applicationContext
        val lifecycleOwner = currentLifecycleOwner ?: return null
        val previewView = currentPreviewView ?: return null
        
        try {
            preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            analysis = ImageAnalysis.Builder()
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            
            val executor = ContextCompat.getMainExecutor(context)
            analysis?.setAnalyzer(executor) { imageProxy ->
                try {
                    val now = System.currentTimeMillis()
                    if (now - lastFrameTime < frameInterval) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    lastFrameTime = now

                    val bitmap = imageProxy.toBitmap()
                    imageProxy.close() 

                    if (bitmap != null) {
                        // Feed CameraX frame to WebRTC
                        webRTCVideoSource?.let { source ->
                            val timestampNs = SystemClock.elapsedRealtimeNanos()
                            webRTCManager?.feedFrame(source, bitmap, timestampNs)
                        }

                        // Motion detection
                        detectMotion(bitmap)
                    }

                } catch (e: Exception) {
                    Log.e("AVEKSHA_CAM", "Analyzer error: ${e.message}")
                    imageProxy.close()
                }
            }

            cameraProvider?.unbindAll()
            val camera = cameraProvider?.bindToLifecycle(
                lifecycleOwner,
                selector,
                preview,
                analysis
            )

            currentLocalRenderer?.let {
                webRTCManager?.initSurfaceRenderer(it)
                webRTCManager?.addLocalTrackToPeer()
            }
            
            return camera
        } catch (e: Exception) {
            _errorMessage.value = "Binding failed: ${e.message}"
            return null
        }
    }

    private fun bindCamera(context: Context): androidx.camera.core.Camera? {
        return bindCameraUseCases(cameraSelector)
    }

    fun flipCamera() {
        com.example.smartcctv.app.service.CameraForegroundService.instance?.flipCamera()
    }

    fun toggleFlash(enabled: Boolean) {
        com.example.smartcctv.app.service.CameraForegroundService.instance?.cameraInstance?.cameraControl?.enableTorch(enabled)
    }

    private fun detectMotion(bitmap: Bitmap) {
        if (System.currentTimeMillis() - lastShakeTime < 1000L) {
            Log.d("AVEKSHA_MOTION", "Shake detected — skipping motion analysis")
            consecutiveMotionFrames = 0
            consecutivePersonFrames = 0
            return
        }

        viewModelScope.launch(Dispatchers.Default) {
            try {
                val width = 160
                val height = 120

                val scaled = Bitmap.createScaledBitmap(
                    bitmap, width, height, false)
                val pixels = IntArray(width * height)
                scaled.getPixels(pixels, 0, width, 0, 0,
                    width, height)
                scaled.recycle()

                // === IMPROVEMENT 1: Use only center region ===
                // Ignore top 15% (ceiling/sky — lighting changes)
                // Ignore bottom 5% (floor noise)
                val startRow = (height * 0.15).toInt()   // row 18
                val endRow = (height * 0.95).toInt()     // row 114

                // === IMPROVEMENT 2: Detect global brightness shift ===
                var totalBrightness = 0L
                val centerPixelCount = (endRow - startRow) * width
                for (y in startRow until endRow) {
                    for (x in 0 until width) {
                        val p = pixels[y * width + x]
                        totalBrightness += (
                                ((p shr 16) and 0xFF) +
                                        ((p shr 8) and 0xFF) +
                                        (p and 0xFF)) / 3
                    }
                }
                val avgBrightness = totalBrightness.toFloat() /
                        centerPixelCount

                // Convert to grayscale for center region only
                val grayPixels = IntArray(centerPixelCount)
                var idx = 0
                for (y in startRow until endRow) {
                    for (x in 0 until width) {
                        val p = pixels[y * width + x]
                        val r = (p shr 16) and 0xFF
                        val g = (p shr 8) and 0xFF
                        val b = p and 0xFF
                        grayPixels[idx++] =
                            (0.299 * r + 0.587 * g + 0.114 * b).toInt()
                    }
                }

                val prev = previousGrayPixels
                if (prev != null && prev.size == grayPixels.size) {

                    // === IMPROVEMENT 3: Check global brightness delta ===
                    // If >20 brightness change globally = lighting event
                    val prevAvgBrightness = prev.average().toFloat()
                    val brightnessDelta = Math.abs(
                        avgBrightness - prevAvgBrightness)
                    if (brightnessDelta > globalBrightnessThreshold) {
                        Log.d("AVEKSHA_MOTION",
                            "Global brightness shift detected " +
                                    "(delta: $brightnessDelta) — ignoring")
                        previousGrayPixels = grayPixels
                        consecutiveMotionFrames = 0
                        consecutivePersonFrames = 0
                        return@launch
                    }

                    // === Spatial Clustering Check ===
                    // Divide center region into 6x4 grid
                    val gridCols = 6
                    val gridRows = 4
                    val gridWidth = width / gridCols
                    val centerHeight = endRow - startRow
                    val gridHeight = centerHeight / gridRows
                    
                    val gridHits = Array(gridRows) { BooleanArray(gridCols) }
                    var changedPixels = 0

                    for (gy in 0 until gridRows) {
                        for (gx in 0 until gridCols) {
                            var cellChangedCount = 0
                            for (py in (gy * gridHeight) until ((gy + 1) * gridHeight)) {
                                for (px in (gx * gridWidth) until ((gx + 1) * gridWidth)) {
                                    val i = py * width + px
                                    if (Math.abs(grayPixels[i] - prev[i]) > pixelThreshold) {
                                        cellChangedCount++
                                        changedPixels++
                                    }
                                }
                            }
                            // If > 15% of cell changed, mark as hit
                            if (cellChangedCount > (gridWidth * gridHeight * 0.15)) {
                                gridHits[gy][gx] = true
                            }
                        }
                    }

                    // Check for at least 4 adjacent hits
                    var maxAdjacent = 0
                    for (gy in 0 until gridRows) {
                        for (gx in 0 until gridCols) {
                            if (gridHits[gy][gx]) {
                                var adjacent = 1
                                if (gx + 1 < gridCols && gridHits[gy][gx+1]) adjacent++
                                if (gy + 1 < gridRows && gridHits[gy+1][gx]) adjacent++
                                if (gx + 1 < gridCols && gy + 1 < gridRows && gridHits[gy+1][gx+1]) adjacent++
                                // Add more directions for better adjacency check if needed
                                maxAdjacent = Math.max(maxAdjacent, adjacent)
                            }
                        }
                    }

                    val changeRatio = changedPixels.toFloat() / centerPixelCount

                    if (changeRatio > 0.06f && maxAdjacent >= 2) {
                        consecutiveMotionFrames++
                        if (consecutiveMotionFrames >= 2) {
                            runPersonDetection(bitmap)
                        }
                    } else {
                        consecutiveMotionFrames = 0
                        consecutivePersonFrames = 0
                    }
                }

                previousGrayPixels = grayPixels

            } catch (e: Exception) {
                Log.e("AVEKSHA_MOTION", "Detection error: ${e.message}")
            }
        }
    }

    private fun runPersonDetection(bitmap: Bitmap) {
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val now = System.currentTimeMillis()
                if (now - lastMotionTime <= motionCooldown) return@launch

                val confidence: Float

                if (personDetector.isLoaded) {
                    if (now - lastInferenceTime < 400L) return@launch
                    lastInferenceTime = now

                    val result = personDetector.detectPerson(bitmap)
                    if (!result.personDetected || result.confidence < 0.65f) {
                        consecutivePersonFrames = 0
                        return@launch
                    }
                    consecutivePersonFrames++
                    confidence = result.confidence
                    Log.d("AVEKSHA_MOTION",
                        "YOLO person: ${consecutivePersonFrames}/$requiredConsecutiveFrames")
                    if (consecutivePersonFrames < requiredConsecutiveFrames) return@launch
                } else {
                    // YOLO not available — use frame diff as trigger directly
                    // consecutiveMotionFrames already >= 5 to reach here
                    Log.w("AVEKSHA_MOTION",
                        "YOLO unavailable — triggering on frame diff")
                    confidence = 0.5f  // unknown confidence
                }

                // Confirmed — fire alert
                lastMotionTime = now
                consecutiveMotionFrames = 0
                consecutivePersonFrames = 0

                Log.d("AVEKSHA_MOTION",
                    "MOTION CONFIRMED. Confidence: $confidence")

                withContext(Dispatchers.Main) {
                    _isMotionDetected.value = true
                }
                onPersonConfirmed(bitmap, confidence)

                if (!isRecording) {
                    isRecording = true
                    val path = videoRecorder.startRecording(roomCode)
                    viewModelScope.launch {
                        delay(30_000)
                        val filePath = videoRecorder.stopRecording()
                        isRecording = false
                        if (filePath != null) saveRecordingToFirestore(filePath)
                    }
                }

                delay(4000)
                withContext(Dispatchers.Main) {
                    _isMotionDetected.value = false
                }

            } catch (e: Exception) {
                Log.e("AVEKSHA_MOTION", "Detection error: ${e.message}")
            }
        }
    }

    private fun onPersonConfirmed(
        bitmap: Bitmap,
        confidence: Float
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // FETCH VIEWER UID FROM FIRESTORE (PERSISTENT OWNERSHIP)
                val roomSnapshot = Firebase.firestore.collection("rooms")
                    .whereEqualTo("roomCode", roomCode)
                    .get()
                    .await()

                val viewerUid = if (!roomSnapshot.isEmpty) {
                    roomSnapshot.documents[0].getString("viewerUid")
                } else null

                val cameraUid = FirebaseAuth.getInstance().currentUser?.uid
                val uid = viewerUid ?: remoteViewerUid ?: resolvedOwnerUid ?: cameraUid ?: return@launch

                Log.d("AVEKSHA_MOTION", "[MOTION_OWNER] roomCode=$roomCode viewerUid=$viewerUid remoteViewerUid=$remoteViewerUid cameraUid=$cameraUid ownerUidBeingWritten=$uid")

                // Create snapshot
                val snapshotStream = ByteArrayOutputStream()
                // Smaller snapshot for FCM (480x360 -> 160x120)
                val snapshotBitmap = Bitmap.createScaledBitmap(
                    bitmap, 160, 120, false)
                snapshotBitmap.compress(
                    Bitmap.CompressFormat.JPEG, 60, snapshotStream)
                val snapshotBase64 = Base64.encodeToString(
                    snapshotStream.toByteArray(), Base64.NO_WRAP)
                snapshotBitmap.recycle()

                // Full size snapshot for Firestore
                val fullSnapshotStream = ByteArrayOutputStream()
                val fullSnapshotBitmap = Bitmap.createScaledBitmap(
                    bitmap, 480, 360, false)
                fullSnapshotBitmap.compress(
                    Bitmap.CompressFormat.JPEG, 80, fullSnapshotStream)
                val fullSnapshotBase64 = Base64.encodeToString(
                    fullSnapshotStream.toByteArray(), Base64.NO_WRAP)
                fullSnapshotBitmap.recycle()

                val timestamp = System.currentTimeMillis()

                Log.d("AVEKSHA_MOTION", "[MOTION_EVENT_WRITE] ownerUid=$uid roomCode=$roomCode")

                // Save to Firestore
                val event = hashMapOf(
                    "roomCode" to roomCode,
                    "ownerUid" to uid,
                    "timestamp" to timestamp,
                    "confidence" to confidence.toDouble(),
                    "labels" to listOf("Person"),
                    "snapshotBase64" to fullSnapshotBase64
                )
                Firebase.firestore
                    .collection("motionEvents")
                    .add(event)
                    .addOnSuccessListener { docRef ->
                        Log.d("AVEKSHA_MOTION",
                            "Event saved: ${docRef.id}")
                    }
                    .addOnFailureListener { e ->
                        Log.e("AVEKSHA_MOTION",
                            "Save failed: ${e.message}")
                    }

                // Notify via socket
                webSocketService?.sendMotionEvent(
                    labels = "Person",
                    confidence = confidence,
                    snapshot = fullSnapshotBase64
                )

                if (viewerFcmToken.isNullOrBlank()) {
                    Log.w("AVEKSHA_FCM", "[CAM] No viewer FCM token — viewer may not be connected")
                    return@launch
                }

                Log.d("AVEKSHA_FCM", "[CAM] Sending FCM to viewer token: ${viewerFcmToken?.take(20)}...")

                // Send FCM notification
                sendFcmPushNotification(
                    fcmToken = viewerFcmToken!!,
                    confidence = confidence,
                    snapshotBase64 = snapshotBase64
                )

            } catch (e: Exception) {
                Log.e("AVEKSHA_MOTION",
                    "Motion save error: ${e.message}")
            }
        }
    }

    private fun saveRecordingToFirestore(filePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // FETCH VIEWER UID FROM FIRESTORE (PERSISTENT OWNERSHIP)
                val roomSnapshot = Firebase.firestore.collection("rooms")
                    .whereEqualTo("roomCode", roomCode)
                    .get()
                    .await()

                val viewerUid = if (!roomSnapshot.isEmpty) {
                    roomSnapshot.documents[0].getString("viewerUid")
                } else null

                val uid = viewerUid ?: remoteViewerUid ?: resolvedOwnerUid ?: FirebaseAuth.getInstance().currentUser?.uid ?: return@launch
                Log.d("AVEKSHA_MOTION", "[RECORDING_OWNER] viewerUid=$viewerUid roomCode=$roomCode ownerUidBeingWritten=$uid")
                Firebase.firestore.collection("recordings").add(
                    mapOf(
                        "ownerUid" to uid,
                        "filePath" to filePath,
                        "timestamp" to System.currentTimeMillis(),
                        "roomCode" to roomCode
                    )
                )
            } catch (e: Exception) {
                Log.e("AVEKSHA_MOTION", "Error saving recording: ${e.message}")
            }
        }
    }

    private fun sendFcmPushNotification(
        fcmToken: String,
        confidence: Float,
        snapshotBase64: String?
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Log.d("AVEKSHA_FCM", "[FCM] Sending notification to token: ${fcmToken.take(20)}...")

                val serverKey = BuildConfig.FCM_SERVER_KEY
                if (serverKey.isBlank()) {
                    Log.e("AVEKSHA_FCM", "[FCM] SERVER KEY IS EMPTY! Add FCM_SERVER_KEY to local.properties")
                    return@launch
                }

                val confidencePct = Math.round(confidence * 100)
                val payload = JSONObject().apply {
                    put("to", fcmToken)
                    put("priority", "high")
                    put("notification", JSONObject().apply {
                        put("title", "⚠️ Motion Detected")
                        put("body", "Person detected with ${confidencePct}% confidence at your Aveksha camera")
                        put("sound", "default")
                        put("android_channel_id", "motion_alerts")
                    })
                    put("data", JSONObject().apply {
                        put("type", "motion_alert")
                        put("roomCode", roomCode)
                        put("confidence", confidence.toString())
                    })
                }

                val url = java.net.URL("https://fcm.googleapis.com/fcm/send")
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "key=$serverKey")
                    connectTimeout = 10000
                    readTimeout = 10000
                    doOutput = true
                }

                conn.outputStream.bufferedWriter().use {
                    it.write(payload.toString())
                    it.flush()
                }

                val responseCode = conn.responseCode
                val responseBody = try {
                    if (responseCode in 200..299) {
                        conn.inputStream.bufferedReader().readText()
                    } else {
                        conn.errorStream?.bufferedReader()?.readText() ?: "no body"
                    }
                } catch (e: Exception) {
                    "Error reading body: ${e.message}"
                }

                Log.d("AVEKSHA_FCM", "[FCM] Response code: $responseCode")
                Log.d("AVEKSHA_FCM", "[FCM] Response body: $responseBody")

                try {
                    val responseJson = JSONObject(responseBody)
                    val success = responseJson.optInt("success", 0)
                    val failure = responseJson.optInt("failure", 0)
                    if (failure > 0) {
                        val results = responseJson.optJSONArray("results")
                        Log.e("AVEKSHA_FCM", "[FCM] DELIVERY FAILED: ${results?.toString()}")
                    } else if (success > 0) {
                        Log.d("AVEKSHA_FCM", "[FCM] Delivered successfully!")
                    }
                } catch (e: Exception) {
                    Log.w("AVEKSHA_FCM", "[FCM] Could not parse response: $responseBody")
                }

                conn.disconnect()

            } catch (e: Exception) {
                Log.e("AVEKSHA_FCM", "[FCM] HTTP error: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    fun stopStreaming() {
        isNavigatingAway = true
        // Do NOT disconnect socket or WebRTC here if they are managed by the service
        // webSocketService?.disconnect()
        // webRTCManager?.release()
        pttManager?.stopRecording()
        pttManager = null
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (e: Exception) {
            Log.e("AVEKSHA_CAM", "Error stopping audio player: ${e.message}")
        }
        audioTrack = null
        webRTCVideoSource = null
        _isStreaming.value = false
        _isViewerConnected.value = false
    }

    fun stopEverything() {
        stopStreaming()
    }

    override fun onCleared() {
        super.onCleared()
        val sm = getApplication<Application>().getSystemService(SensorManager::class.java)
        sm.unregisterListener(shakeListener)
        stopStreaming()
    }
}
