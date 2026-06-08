package com.example.smartcctv.app.service

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Base64
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.smartcctv.app.MainActivity
import com.example.smartcctv.app.R
import com.example.smartcctv.app.network.PeerConnectionMode
import com.example.smartcctv.app.network.WebRTCManager
import com.example.smartcctv.app.util.Constants
import com.example.smartcctv.app.util.LocalVideoRecorder
import com.example.smartcctv.app.util.PersonDetector
import com.example.smartcctv.app.util.PushToTalkManager
import com.example.smartcctv.app.util.WebSocketStreamingService
import com.example.smartcctv.app.util.toBitmap
import com.example.smartcctv.app.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import org.webrtc.VideoSource
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class CameraForegroundService : LifecycleService(), SensorEventListener {

    companion object {
        private const val TAG = "AVEKSHA_SERVICE"
        private const val NOTIFICATION_ID = 101
        private const val CHANNEL_ID = "aveksha_camera"
        
        const val ACTION_START = "aveksha.action.START_CAMERA"
        const val ACTION_STOP = "aveksha.action.STOP_CAMERA"
        const val EXTRA_ROOM_CODE = "aveksha.extra.ROOM_CODE"
        const val EXTRA_SERVER_URL = "aveksha.extra.SERVER_URL"

        @Volatile
        var instance: CameraForegroundService? = null
            private set
    }

    private var wakeLock: PowerManager.WakeLock? = null
    private var webSocketService: WebSocketStreamingService? = null
    private var webRTCManager: WebRTCManager? = null
    private var webRTCVideoSource: VideoSource? = null
    private var roomCode: String = ""
    private var serverUrl: String = ""
    private var resolvedOwnerUid: String? = null
    private var remoteViewerUid: String? = null

    val isViewerConnected = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isMotionDetected = kotlinx.coroutines.flow.MutableStateFlow(false)

    private var camera: androidx.camera.core.Camera? = null
    val cameraInstance get() = camera
    private var preview: Preview? = null
    private var currentSurfaceProvider: androidx.camera.core.Preview.SurfaceProvider? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private val analysisExecutor = Executors.newSingleThreadExecutor()

    private var lastFrameTime = 0L
    private val frameInterval = 83L // ~12 FPS

    // Motion Detection Variables
    private var consecutivePersonFrames = 0
    private val requiredConsecutiveFrames = 2
    private var previousGrayPixels: IntArray? = null
    private var lastMotionTime = 0L
    private val motionCooldown = 10000L
    private var motionThreshold = 0.12f
    private val pixelThreshold = 65
    private var viewerFcmToken: String? = null

    // Shake detection
    private val sensorManager by lazy { getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    private var lastShakeTime = 0L
    private val shakeThreshold = 3.0f

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val acceleration = Math.sqrt((x * x + y * y + z * z).toDouble()).toFloat()
            if (Math.abs(acceleration - SensorManager.GRAVITY_EARTH) > shakeThreshold) {
                lastShakeTime = System.currentTimeMillis()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private var lastInferenceTime = 0L
    private var lastDetectionTime = 0L
    private val detectionInterval = 250L // 4 FPS for motion detection

    private val personDetector by lazy { PersonDetector(applicationContext) }
    private val videoRecorder by lazy { LocalVideoRecorder(applicationContext) }
    private var pttManager: PushToTalkManager? = null
    private var audioTrack: android.media.AudioTrack? = null
    private var smartFlashJob: Job? = null
    private var heartbeatJob: Job? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF ->
                    Log.d(TAG, "[SERVICE] Screen OFF — stream should continue")
                Intent.ACTION_SCREEN_ON ->
                    Log.d(TAG, "[SERVICE] Screen ON — stream status: active")
                Intent.ACTION_USER_PRESENT ->
                    Log.d(TAG, "[SERVICE] Device unlocked")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        Log.d(TAG, "Service onCreate")
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(screenReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        
        val pm = getSystemService(PowerManager::class.java)
        if (wakeLock == null) {
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "Aveksha::CameraWakeLock"
            )
            wakeLock?.acquire(4 * 60 * 60 * 1000L) // 4 hours max
            Log.d(TAG, "[SERVICE] WakeLock acquired")
        }

        when (intent?.action) {
            ACTION_START -> {
                roomCode = intent.getStringExtra(EXTRA_ROOM_CODE) ?: ""
                serverUrl = intent.getStringExtra(EXTRA_SERVER_URL) ?: Constants.SERVER_URL
                startForegroundService()
            }
            ACTION_STOP -> {
                stopForegroundService()
            }
        }
        
        return START_STICKY
    }

    private fun startForegroundService() {
        Log.d(TAG, "Starting foreground service for room: $roomCode")
        
        val hasCamera = ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val hasMic = ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        
        if (!hasCamera || !hasMic) {
            Log.e(TAG, "Cannot start CameraForegroundService: Permissions missing (Camera: $hasCamera, Mic: $hasMic)")
            stopSelf()
            return
        }

        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }

        loadSettings()
        // acquireWakeLock() moved to onStartCommand for better reliability
        createNotificationChannel()
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }

        initWebRTCAndSignaling()
        startCamera()
        startHeartbeat()
        resolveOwnerUid()
    }

    private fun resolveOwnerUid() {
        if (roomCode.isBlank()) return
        serviceScope.launch(Dispatchers.IO) {
            try {
                val snapshot = Firebase.firestore.collection("rooms")
                    .whereEqualTo("roomCode", roomCode)
                    .get()
                    .await()
                if (!snapshot.isEmpty) {
                    resolvedOwnerUid = snapshot.documents[0].getString("ownerUid")
                    Log.d(TAG, "[SERVICE] ownerUid resolved from Firestore: $resolvedOwnerUid")
                } else {
                    Log.e(TAG, "[SERVICE] Failed to resolve owner UID: Room not found for code $roomCode")
                }
            } catch (e: Exception) {
                Log.e(TAG, "[SERVICE] Error resolving owner UID: ${e.message}")
            }
        }
    }

    private fun acquireWakeLock() {
        // Handled in onStartCommand
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = serviceScope.launch {
            var seconds = 0
            while (isActive) {
                delay(30000)
                seconds += 30
                val minutes = seconds / 60
                updateNotification("Room: $roomCode • ${minutes}m active")
            }
        }
    }

    private fun updateNotification(contentText: String) {
        val notification = buildNotification(contentText)
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "AVEKSHA Camera Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the camera stream active in the background"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(contentText: String = "Active"): Notification {
        val stopIntent = Intent(this, CameraForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 0, stopIntent, PendingIntent.FLAG_IMMUTABLE
        )

        val mainIntent = Intent(this, MainActivity::class.java)
        val mainPendingIntent = PendingIntent.getActivity(
            this, 0, mainIntent, PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("AVEKSHA Surveillance Active")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setContentIntent(mainPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPendingIntent)
            .build()
    }

    private fun initWebRTCAndSignaling() {
        webRTCManager = WebRTCManager(applicationContext).apply {
            initialize()
        }

        webSocketService = WebSocketStreamingService(serverUrl, roomCode)
        
        pttManager = PushToTalkManager(
            onSendChunk = { chunk ->
                webSocketService?.sendAudioChunk(roomCode, chunk)
            }
        )

        initAudioPlayback()

        webSocketService?.onPlayAudio = { bytes ->
            Log.d("AVEKSHA_PTT", "Service received audio chunk: ${bytes.size} bytes")
            if (audioTrack == null || audioTrack?.state == android.media.AudioTrack.STATE_UNINITIALIZED) {
                initAudioPlayback()
            }
            try {
                val amplified = applyGain(bytes, 2.5f) // Apply 2.5x digital gain
                audioTrack?.write(amplified, 0, amplified.size)
            } catch (e: Exception) {
                Log.e("AVEKSHA_PTT", "Service audio play error: ${e.message}")
            }
        }

        webSocketService?.onAudioChunk = { bytes ->
            Log.d("AVEKSHA_PTT", "Service received onAudioChunk: ${bytes.size} bytes")
            if (audioTrack == null || audioTrack?.state == android.media.AudioTrack.STATE_UNINITIALIZED) {
                initAudioPlayback()
            }
            try {
                val amplified = applyGain(bytes, 2.5f)
                audioTrack?.write(amplified, 0, amplified.size)
            } catch (e: Exception) {
                Log.e("AVEKSHA_PTT", "Service audio play error: ${e.message}")
            }
        }

        webSocketService?.onCreateOfferRequested = {
            Log.d(TAG, "create-offer requested by server")
            serviceScope.launch {
                startWebRTCOffer()
            }
        }

        webSocketService?.onViewerConnected = {
            Log.d(TAG, "Viewer connected, starting offer")
            isViewerConnected.value = true
            serviceScope.launch {
                startWebRTCOffer()
            }
        }

        webSocketService?.onViewerDisconnected = {
            Log.d(TAG, "Viewer disconnected")
            isViewerConnected.value = false
        }

        webSocketService?.onIceCandidateReceived = { candidate ->
            webRTCManager?.addIceCandidate(candidate)
        }

        webRTCManager?.onIceCandidate = { candidate ->
            webSocketService?.sendIceCandidate(candidate, roomCode)
        }

        webSocketService?.onAnswerReceived = { answer ->
            webRTCManager?.setRemoteDescription(answer)
        }

        webSocketService?.onViewerFcmToken = { token ->
            viewerFcmToken = token
        }

        webSocketService?.onSetFlash = { enabled ->
            serviceScope.launch(Dispatchers.Main) {
                camera?.cameraControl?.enableTorch(enabled)
            }
            Log.d("AVEKSHA_FLASH", "Flash command received: $enabled")
        }

        webSocketService?.onFlipCamera = {
            Log.d(TAG, "Flip camera command received from socket")
            flipCamera()
        }

        webSocketService?.onViewerUidReceived = { uid ->
            remoteViewerUid = uid
            Log.d(TAG, "[MOTION_DEBUG] Viewer UID received: $remoteViewerUid")
        }

        serviceScope.launch(Dispatchers.IO) {
            webSocketService?.connectAsCamera()
        }
    }

    private fun applyGain(pcmData: ByteArray, gain: Float): ByteArray {
        val shortArray = java.nio.ShortBuffer.allocate(pcmData.size / 2)
        java.nio.ByteBuffer.wrap(pcmData).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shortArray.array())
        
        for (i in 0 until shortArray.capacity()) {
            val sample = shortArray[i].toFloat() * gain
            shortArray.put(i, sample.coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat()).toInt().toShort())
        }
        
        val outBytes = ByteArray(pcmData.size)
        java.nio.ByteBuffer.wrap(outBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(shortArray.array())
        return outBytes
    }

    private fun initAudioPlayback() {
        Log.d("AVEKSHA_PTT", "Service initializing AudioTrack")

        // Force maximum volume for voice calls
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        val maxVol = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_VOICE_CALL)
        audioManager.setStreamVolume(android.media.AudioManager.STREAM_VOICE_CALL, maxVol, 0)

        val minBuf = android.media.AudioTrack.getMinBufferSize(
            16000,
            android.media.AudioFormat.CHANNEL_OUT_MONO,
            android.media.AudioFormat.ENCODING_PCM_16BIT
        )
        audioTrack = android.media.AudioTrack.Builder()
            .setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                android.media.AudioFormat.Builder()
                    .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(16000)
                    .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(android.media.AudioTrack.MODE_STREAM)
            .build()
        
        if (audioTrack?.state == android.media.AudioTrack.STATE_INITIALIZED) {
            audioTrack?.play()
            Log.d("AVEKSHA_PTT", "Service AudioTrack playing at max volume")
        } else {
            Log.e("AVEKSHA_PTT", "Service AudioTrack init FAILED")
        }
    }

    private fun startWebRTCOffer() {
        Log.d(TAG, "[CAM] ===== STARTING BACKGROUND WEBRTC OFFER =====")
        val manager = webRTCManager ?: return
        
        manager.resetForNewConnection(keepLocalTracks = false)
        manager.createPeerConnection(PeerConnectionMode.Camera)
        
        // Create VideoSource from WebRTC factory
        val videoSource = manager.createCameraXVideoSource()
        if (videoSource == null) {
            Log.e(TAG, "[CAM] VideoSource creation failed!")
            return
        }

        // Store so ImageAnalysis can feed it
        this.webRTCVideoSource = videoSource

        // Add track to peer connection
        manager.addCameraXVideoTrack()
        
        manager.createOffer(
            onSuccess = { offer ->
                Log.d(TAG, "[CAM] Offer created, setting local description and sending")
                manager.setLocalDescription(offer)
                webSocketService?.sendOffer(offer)
            },
            onError = { Log.e(TAG, "[CAM] Offer error: $it") }
        )
    }

    fun setPreviewSurfaceProvider(surfaceProvider: androidx.camera.core.Preview.SurfaceProvider) {
        currentSurfaceProvider = surfaceProvider
        serviceScope.launch {
            preview?.setSurfaceProvider(surfaceProvider)
        }
    }

    private var isFrontCamera = false

    fun flipCamera() {
        isFrontCamera = !isFrontCamera
        startCamera()
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            preview = Preview.Builder().build()
            currentSurfaceProvider?.let {
                preview?.setSurfaceProvider(it)
            }

            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .build()

            imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                val now = System.currentTimeMillis()
                if (now - lastFrameTime >= frameInterval) {
                    lastFrameTime = now
                    val bitmap = imageProxy.toBitmap()
                    if (bitmap != null) {
                        // Feed CameraX frame to WebRTC
                        webRTCVideoSource?.let { source ->
                            val timestampNs = SystemClock.elapsedRealtimeNanos()
                            webRTCManager?.feedFrame(source, bitmap, timestampNs)
                        }

                        webSocketService?.sendFrame(bitmap)
                        detectMotion(bitmap)
                    }
                }
                imageProxy.close()
            }

            try {
                cameraProvider.unbindAll()
                
                val selector = if (isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                // Use ProcessLifecycleOwner for true background persistence
                camera = cameraProvider.bindToLifecycle(
                    ProcessLifecycleOwner.get(),
                    selector,
                    preview,
                    imageAnalysis
                )
                Log.d(TAG, "Camera bound to ProcessLifecycleOwner for background streaming. Front: $isFrontCamera")
            } catch (e: Exception) {
                Log.e(TAG, "Camera binding failed", e)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun loadSettings() {
        val prefs = getSharedPreferences("aveksha_settings", Context.MODE_PRIVATE)
        val sensitivityPercent = prefs.getFloat("motion_sensitivity", 60.0f)
        motionThreshold = sensitivityPercent / 1500f
        Log.d(TAG, "Loaded motion sensitivity: $motionThreshold ($sensitivityPercent%)")
    }

    private fun detectMotion(bitmap: Bitmap) {
        if (System.currentTimeMillis() - lastShakeTime < 800) {
            consecutivePersonFrames = 0
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastDetectionTime < detectionInterval) return
        lastDetectionTime = now

        serviceScope.launch(Dispatchers.Default) {
            try {
                val width = 160
                val height = 120
                val scaled = Bitmap.createScaledBitmap(bitmap, width, height, false)
                val pixels = IntArray(width * height)
                scaled.getPixels(pixels, 0, width, 0, 0, width, height)
                scaled.recycle()

                val startRow = (height * 0.15).toInt()   
                val endRow = (height * 0.95).toInt()     
                val centerPixelCount = (endRow - startRow) * width

                var totalBrightness = 0L
                for (y in startRow until endRow) {
                    for (x in 0 until width) {
                        val p = pixels[y * width + x]
                        totalBrightness += (((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)) / 3
                    }
                }
                val avgBrightness = totalBrightness.toFloat() / centerPixelCount

                val grayPixels = IntArray(centerPixelCount)
                var idx = 0
                for (y in startRow until endRow) {
                    for (x in 0 until width) {
                        val p = pixels[y * width + x]
                        val r = (p shr 16) and 0xFF
                        val g = (p shr 8) and 0xFF
                        val b = p and 0xFF
                        grayPixels[idx++] = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
                    }
                }

                val prev = previousGrayPixels
                if (prev != null && prev.size == grayPixels.size) {
                    val prevAvgBrightness = prev.average().toFloat()
                    val brightnessDelta = Math.abs(avgBrightness - prevAvgBrightness)
                    if (brightnessDelta > 20f) {
                        Log.d(TAG, "Global brightness shift detected ($brightnessDelta) — ignoring")
                        previousGrayPixels = grayPixels
                        consecutivePersonFrames = 0
                        return@launch
                    }

                    // Spatial clustering check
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
                            if (cellChangedCount > (gridWidth * gridHeight * 0.15)) {
                                gridHits[gy][gx] = true
                            }
                        }
                    }

                    var maxAdjacent = 0
                    for (gy in 0 until gridRows) {
                        for (gx in 0 until gridCols) {
                            if (gridHits[gy][gx]) {
                                var adjacent = 1
                                if (gx + 1 < gridCols && gridHits[gy][gx+1]) adjacent++
                                if (gy + 1 < gridRows && gridHits[gy+1][gx]) adjacent++
                                if (gx + 1 < gridCols && gy + 1 < gridRows && gridHits[gy+1][gx+1]) adjacent++
                                maxAdjacent = Math.max(maxAdjacent, adjacent)
                            }
                        }
                    }

                    val changeRatio = changedPixels.toFloat() / centerPixelCount
                    if (changeRatio > motionThreshold && maxAdjacent >= 4) {
                        runPersonDetection(bitmap)
                    } else {
                        consecutivePersonFrames = 0
                    }
                }
                previousGrayPixels = grayPixels
            } catch (e: Exception) {
                Log.e(TAG, "Detection error: ${e.message}")
            }
        }
    }

    private fun runPersonDetection(bitmap: Bitmap) {
        if (!personDetector.isLoaded) {
            Log.w(TAG, "YOLO not ready — skipping detection")
            consecutivePersonFrames = 0
            return
        }

        // --- Battery-aware throttling ---
        val batteryLevel = getBatteryLevel()
        val minInferenceInterval = when {
            batteryLevel > 0 && batteryLevel < 20 -> 1000L // 1 FPS if very low battery
            batteryLevel > 0 && batteryLevel < 50 -> 500L  // 2 FPS if medium battery
            else -> 300L                                   // ~3.3 FPS normally
        }

        val now = System.currentTimeMillis()
        if (now - lastInferenceTime < minInferenceInterval) {
            return
        }
        lastInferenceTime = now

        val result = personDetector.detectPerson(bitmap)
        if (result.personDetected && result.confidence > 0.40f) {
            consecutivePersonFrames++
            Log.d(TAG, "Person detected in background! Frame count: $consecutivePersonFrames/5")

            if (consecutivePersonFrames >= requiredConsecutiveFrames) {
                val now = System.currentTimeMillis()
                if (now - lastMotionTime > motionCooldown) {
                    lastMotionTime = now
                    consecutivePersonFrames = 0
                    
                    val brightness = detectBrightness(bitmap)
                    if (brightness < 40.0f) triggerSmartFlash()
                    onMotionConfirmed(bitmap, result.confidence, "Person")
                }
            }
        } else {
            consecutivePersonFrames = 0
        }
    }

    private fun triggerSmartFlash() {
        smartFlashJob?.cancel()
        camera?.cameraControl?.enableTorch(true)
        smartFlashJob = serviceScope.launch {
            delay(30000)
            camera?.cameraControl?.enableTorch(false)
            smartFlashJob = null
        }
    }

    private fun detectBrightness(bitmap: Bitmap): Float {
        val scaled = Bitmap.createScaledBitmap(bitmap, 32, 32, false)
        var totalBrightness = 0L
        for (x in 0 until scaled.width) {
            for (y in 0 until scaled.height) {
                val pixel = scaled.getPixel(x, y)
                totalBrightness += (((pixel shr 16) and 0xFF) + ((pixel shr 8) and 0xFF) + (pixel and 0xFF)) / 3
            }
        }
        val brightness = totalBrightness.toFloat() / (32 * 32)
        scaled.recycle()
        return brightness
    }

    private fun getBatteryLevel(): Int {
        val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { ifilter ->
            applicationContext.registerReceiver(null, ifilter)
        }
        val level: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level != -1 && scale != -1) (level * 100 / scale.toFloat()).toInt() else -1
    }

    private fun onMotionConfirmed(bitmap: Bitmap, confidence: Float, label: String) {
        serviceScope.launch(Dispatchers.IO) {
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
                val ownerUid = viewerUid ?: remoteViewerUid ?: resolvedOwnerUid ?: cameraUid ?: return@launch

                Log.d(TAG, "[MOTION_OWNER] roomCode=$roomCode viewerUid=$viewerUid remoteViewerUid=$remoteViewerUid cameraUid=$cameraUid ownerUidBeingWritten=$ownerUid")

                // ... rest of processing ...
                val snapshotStream = ByteArrayOutputStream()
                val snapshotBitmap = Bitmap.createScaledBitmap(bitmap, 160, 120, false)
                snapshotBitmap.compress(Bitmap.CompressFormat.JPEG, 60, snapshotStream)
                val snapshotBase64 = Base64.encodeToString(snapshotStream.toByteArray(), Base64.NO_WRAP)
                snapshotBitmap.recycle()

                val fullSnapshotStream = ByteArrayOutputStream()
                val fullSnapshotBitmap = Bitmap.createScaledBitmap(bitmap, 480, 360, false)
                fullSnapshotBitmap.compress(Bitmap.CompressFormat.JPEG, 80, fullSnapshotStream)
                val fullSnapshotBase64 = Base64.encodeToString(fullSnapshotStream.toByteArray(), Base64.NO_WRAP)
                fullSnapshotBitmap.recycle()

                val motionEventRef = Firebase.firestore.collection("motionEvents").document()
                val eventId = motionEventRef.id
                
                Log.d(TAG, "[MOTION_EVENT_WRITE] ownerUid=$ownerUid roomCode=$roomCode")
                
                val event = hashMapOf(
                    "roomCode" to roomCode,
                    "ownerUid" to ownerUid,
                    "timestamp" to System.currentTimeMillis(),
                    "confidence" to confidence.toDouble(),
                    "labels" to listOf(label),
                    "snapshotBase64" to fullSnapshotBase64
                )
                motionEventRef.set(event)
                webSocketService?.sendMotionEvent(label, confidence, fullSnapshotBase64)
                isMotionDetected.value = true
                serviceScope.launch {
                    delay(4000)
                    isMotionDetected.value = false
                }
                
                if (viewerFcmToken.isNullOrBlank()) {
                    Log.w("AVEKSHA_FCM", "[CAM] No viewer FCM token — viewer may not be connected")
                } else {
                    Log.d("AVEKSHA_FCM", "[CAM] Sending FCM to viewer token: ${viewerFcmToken?.take(20)}...")
                    sendFcmPushNotification(viewerFcmToken ?: "", confidence, snapshotBase64)
                }

                if (!videoRecorder.isRecording) {
                    serviceScope.launch(Dispatchers.Main) {
                        val path = videoRecorder.startRecording(roomCode)
                        if (path != null) {
                            Log.d(TAG, "Recording started: $path")
                            // Stop after 30 seconds
                            delay(30_000)
                            val finalPath = videoRecorder.stopRecording()
                            if (finalPath != null) {
                                saveRecordingMetadata(finalPath, eventId)
                            }
                        }
                    }
                }
            } catch (e: Exception) { Log.e(TAG, "Motion error: ${e.message}") }
        }
    }

    private fun saveRecordingMetadata(filePath: String, eventId: String) {
        serviceScope.launch(Dispatchers.IO) {
            try {
                // FETCH VIEWER UID FROM FIRESTORE (PERSISTENT OWNERSHIP)
                val roomSnapshot = Firebase.firestore.collection("rooms")
                    .whereEqualTo("roomCode", roomCode)
                    .get()
                    .await()

                val viewerUid = if (!roomSnapshot.isEmpty) {
                    roomSnapshot.documents[0].getString("viewerUid")
                } else null

                val ownerUid = viewerUid ?: remoteViewerUid ?: resolvedOwnerUid ?: FirebaseAuth.getInstance().currentUser?.uid ?: return@launch

                Log.d(TAG, "[RECORDING_OWNER] viewerUid=$viewerUid roomCode=$roomCode ownerUidBeingWritten=$ownerUid motionEventId=$eventId")

                Firebase.firestore
                    .collection("motionEvents")
                    .document(eventId)
                    .update("videoPath", filePath)

                val metadata = hashMapOf(
                    "ownerUid" to ownerUid,
                    "filePath" to filePath,
                    "timestamp" to System.currentTimeMillis(),
                    "roomCode" to roomCode,
                    "motionEventId" to eventId
                )

                Firebase.firestore
                    .collection("recordings")
                    .add(metadata)
            } catch (e: Exception) {
                Log.e(TAG, "Error saving recording metadata: ${e.message}")
            }
        }
    }

    private fun sendFcmPushNotification(fcmToken: String, confidence: Float, snapshotBase64: String?) {


        serviceScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "[FCM] Sending notification to token: ${fcmToken.take(10)}...")
                val serverKey = BuildConfig.FCM_SERVER_KEY
                if (serverKey.isBlank()) {
                    Log.e(TAG, "[FCM] SERVER KEY IS EMPTY!")
                    return@launch
                }

                val payload = JSONObject().apply {
                    put("to", fcmToken)
                    put("priority", "high")
                    put("notification", JSONObject().apply {
                        put("title", "\u26A0 Person Detected")
                        put("body", "Human activity detected \u2022 ${SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())}")
                        put("sound", "default")
                        put("click_action", "OPEN_VIEWER")
                    })
                    put("data", JSONObject().apply {
                        put("type", "person_detected")
                        put("roomCode", roomCode)
                        put("confidence", confidence.toString())
                        // Don't send snapshot in FCM if too large (> 4KB limit for some devices)
                    })
                }
                val conn = java.net.URL("https://fcm.googleapis.com/fcm/send").openConnection() as java.net.HttpURLConnection
                conn.apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "key=$serverKey")
                    doOutput = true
                    connectTimeout = 5000
                }
                conn.outputStream.bufferedWriter().use { it.write(payload.toString()); it.flush() }
                
                val responseCode = conn.responseCode
                Log.d(TAG, "[FCM] Response: $responseCode")
                if (responseCode != 200) {
                    val error = conn.errorStream?.bufferedReader()?.readText()
                    Log.e(TAG, "[FCM] Error body: $error")
                }
                conn.disconnect()
            } catch (e: Exception) { Log.e(TAG, "[FCM] Request error: ${e.message}") }
        }
    }

    private fun stopForegroundService() {
        cleanup()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            stopForeground(true)
        }
        stopSelf()
    }

    private fun cleanup() {
        instance = null
        serviceScope.cancel()
        sensorManager.unregisterListener(this)
        heartbeatJob?.cancel()
        personDetector.close()
        videoRecorder.release()
        pttManager?.stopRecording()
        audioTrack?.stop()
        audioTrack?.release()
        audioTrack = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        webSocketService?.disconnect()
        webRTCManager?.release()
        webRTCVideoSource = null
        analysisExecutor.shutdown()
        try { unregisterReceiver(screenReceiver) } catch (e: Exception) {}
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            try {
                cameraProviderFuture.get().unbindAll()
            } catch (e: Exception) {
                Log.e(TAG, "Unbind error: ${e.message}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Do NOT call stopSelf() - service should persist even if app is swiped away
        Log.d(TAG, "[SERVICE] App removed from recents — continuing")
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanup()
    }
}
