package com.example.smartcctv.app.network

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.webrtc.*

enum class PeerConnectionMode { Camera, Viewer }

class WebRTCManager(
  private val context: Context
) {

  companion object {
    private const val TAG = "AVEKSHA_WEBRTC"
    private const val CAPTURE_INTERVAL_MS = 500L // 2 fps for screenshot buffer
  }

  private var eglBase: EglBase? = null
  val eglBaseContext: EglBase.Context?
    get() = eglBase?.eglBaseContext

  private var peerConnectionFactory: PeerConnectionFactory? = null
  private var peerConnection: PeerConnection? = null
  private var localVideoTrack: VideoTrack? = null
  private var localAudioTrack: AudioTrack? = null

  // VideoSource fed by CameraX frames
  private var cameraXVideoSource: VideoSource? = null
  private var cameraXVideoTrack: VideoTrack? = null

  // Session-level state tracking
  private var sessionId: String = ""
  private var isReleased = false
  private var isRemoteDescriptionSet = false
  private val pendingIceCandidates = mutableListOf<IceCandidate>()

  // Track current peer connection separately
  private var activePeerConnection: PeerConnection? = null

  // Screenshot support
  @Volatile
  var lastReceivedBitmap: Bitmap? = null
  private var yuvConverter: YuvConverter? = null
  private var lastRemoteCaptureTime = 0L

  // Callbacks
  var onIceCandidate: ((IceCandidate) -> Unit)? = null
  var onRemoteStreamAdded: ((VideoTrack) -> Unit)? = null
  var onConnectionStateChange: ((PeerConnection.IceConnectionState) -> Unit)? = null

  fun initialize() {
    Log.d(TAG, "Initializing WebRTC Factory")
    
    if (eglBase == null) {
      eglBase = EglBase.create()
    }

    val options = PeerConnectionFactory.InitializationOptions.builder(context)
      .setEnableInternalTracer(true)
      .createInitializationOptions()
    PeerConnectionFactory.initialize(options)

    val encoderFactory = DefaultVideoEncoderFactory(eglBase!!.eglBaseContext, true, true)
    val decoderFactory = DefaultVideoDecoderFactory(eglBase!!.eglBaseContext)

    yuvConverter = YuvConverter()

    peerConnectionFactory = PeerConnectionFactory.builder()
      .setVideoEncoderFactory(encoderFactory)
      .setVideoDecoderFactory(decoderFactory)
      .createPeerConnectionFactory()
  }

  fun resetForNewConnection(keepLocalTracks: Boolean = false) {
    val newSessionId = System.currentTimeMillis().toString()
    Log.d(TAG, "===== RESET FOR NEW SESSION: $newSessionId (keepLocalTracks=$keepLocalTracks) =====")

    // Step 1: Close previous peer connection only
    try {
      activePeerConnection?.close()
      activePeerConnection?.dispose()
      activePeerConnection = null
      peerConnection = null
      Log.d(TAG, "Old PeerConnection closed")
    } catch (e: Exception) {
      Log.w(TAG, "PC close error (ok to ignore): ${e.message}")
    }

    if (!keepLocalTracks) {
      // Step 2: Clear CameraX Video Source/Track
      // CRITICAL: On the camera side, we want to REUSE the EGL context and factory.
      // We only clear the tracks if they are truly no longer needed.
      cameraXVideoSource = null
      try {
        cameraXVideoTrack?.dispose()
        cameraXVideoTrack = null
        localVideoTrack?.dispose()
        localVideoTrack = null
        localAudioTrack?.dispose()
        localAudioTrack = null
        Log.d(TAG, "Local tracks and CameraX source cleared")
      } catch (e: Exception) {
        Log.w(TAG, "Cleanup error: ${e.message}")
      }
    } else {
      Log.d(TAG, "Keeping local tracks for reuse: videoTrack=${localVideoTrack != null}")
    }

    // Step 5: Clear ALL negotiation state
    isRemoteDescriptionSet = false
    pendingIceCandidates.clear()
    isReleased = false
    sessionId = newSessionId

    Log.d(TAG, "Reset complete. New session: $sessionId")
  }

  fun createPeerConnection(
    mode: PeerConnectionMode = PeerConnectionMode.Viewer
  ) {
    Log.d(TAG, "createPeerConnection() mode=$mode session=$sessionId")

    if (peerConnectionFactory == null) {
      Log.d(TAG, "Factory null — reinitializing")
      initialize()
    }

      val iceServers = listOf(

          // STUN servers
          PeerConnection.IceServer.builder(
              "stun:stun.l.google.com:19302"
          ).createIceServer(),

          PeerConnection.IceServer.builder(
              "stun:stun1.l.google.com:19302"
          ).createIceServer(),

          PeerConnection.IceServer.builder(
              "stun:stun2.l.google.com:19302"
          ).createIceServer(),

          // TURN servers (fixes black screen / ICE failure)
          PeerConnection.IceServer.builder(
              "turn:openrelay.metered.ca:80"
          )
              .setUsername("openrelayproject")
              .setPassword("openrelayproject")
              .createIceServer(),

          PeerConnection.IceServer.builder(
              "turn:openrelay.metered.ca:443"
          )
              .setUsername("openrelayproject")
              .setPassword("openrelayproject")
              .createIceServer(),

          PeerConnection.IceServer.builder(
              "turn:openrelay.metered.ca:443?transport=tcp"
          )
              .setUsername("openrelayproject")
              .setPassword("openrelayproject")
              .createIceServer()
      )
    val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
      sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
      continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
      bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
      rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
    }

    val observer = buildPeerConnectionObserver()

    activePeerConnection = peerConnectionFactory?.createPeerConnection(rtcConfig, observer)
    peerConnection = activePeerConnection

    if (peerConnection == null) {
      Log.e(TAG, "PeerConnection creation FAILED!")
      return
    }

    if (mode == PeerConnectionMode.Viewer) {
      peerConnection?.addTransceiver(
        MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
        RtpTransceiver.RtpTransceiverInit(
          RtpTransceiver.RtpTransceiverDirection.RECV_ONLY
        )
      )
      Log.d(TAG, "Viewer RECV_ONLY transceiver added")
    }

    Log.d(TAG, "PeerConnection created successfully")
  }

  fun addIceCandidate(candidate: IceCandidate) {
    if (isRemoteDescriptionSet) {
      val result = peerConnection?.addIceCandidate(candidate)
      Log.d(TAG, "ICE added immediately: ${candidate.sdpMid} result: $result")
    } else {
      pendingIceCandidates.add(candidate)
      Log.d(TAG, "ICE queued (no remote desc yet). Queue size: ${pendingIceCandidates.size}")
    }
  }

  fun setRemoteDescription(sdp: SessionDescription) {
    val currentSession = sessionId
    Log.d(TAG, "setRemoteDescription type=${sdp.type} session=$currentSession")

    peerConnection?.setRemoteDescription(
      object : SdpObserver {
        override fun onSetSuccess() {
          Log.d(TAG, "Remote description SET — draining ${pendingIceCandidates.size} ICE")
          isRemoteDescriptionSet = true
          pendingIceCandidates.forEach { candidate ->
            peerConnection?.addIceCandidate(candidate)
          }
          pendingIceCandidates.clear()
        }
        override fun onSetFailure(error: String) {
          Log.e(TAG, "setRemoteDescription FAILED: $error")
        }
        override fun onCreateSuccess(sdp: SessionDescription) {}
        override fun onCreateFailure(error: String) {}
      },
      sdp
    )
  }

  fun setLocalDescription(sdp: SessionDescription) {
    peerConnection?.setLocalDescription(
      object : SdpObserver {
        override fun onSetSuccess() {
          Log.d(TAG, "Local description set successfully")
        }
        override fun onSetFailure(error: String) {
          Log.e(TAG, "setLocalDescription failed: $error")
        }
        override fun onCreateSuccess(sdp: SessionDescription) {}
        override fun onCreateFailure(error: String) {}
      },
      sdp
    )
  }

  fun createOffer(
    onSuccess: (SessionDescription) -> Unit,
    onError: (String) -> Unit
  ) {
    val constraints = MediaConstraints().apply {
      mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
      mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
    }
    peerConnection?.createOffer(
      object : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription) {
          Log.d(TAG, "createOffer SUCCESS. SDP type: ${sdp.type}")
          Log.d(TAG, "SDP Content: ${sdp.description.take(100)}...")
          onSuccess(sdp)
        }
        override fun onCreateFailure(error: String) {
          Log.e(TAG, "createOffer FAILED: $error")
          onError(error)
        }
        override fun onSetSuccess() {}
        override fun onSetFailure(error: String) {}
      },
      constraints
    )
  }

  fun createAnswer(
    onSuccess: (SessionDescription) -> Unit,
    onError: (String) -> Unit
  ) {
    val constraints = MediaConstraints().apply {
      mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
    }
    peerConnection?.createAnswer(
      object : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription) {
          onSuccess(sdp)
        }
        override fun onCreateFailure(error: String) {
          onError(error)
        }
        override fun onSetSuccess() {}
        override fun onSetFailure(error: String) {}
      },
      constraints
    )
  }

  fun createCameraXVideoSource(): VideoSource? {
    val source = peerConnectionFactory
      ?.createVideoSource(false)
    cameraXVideoSource = source
    Log.d("AVEKSHA_WEBRTC", "CameraX VideoSource created")
    return source
  }

  fun addCameraXVideoTrack(): VideoTrack? {
    val source = cameraXVideoSource ?: run {
      Log.e("AVEKSHA_WEBRTC", "VideoSource is null!")
      return null
    }

    val track = peerConnectionFactory
      ?.createVideoTrack("video0", source)
    cameraXVideoTrack = track
    localVideoTrack = track

    track?.let {
      // Add to peer connection as SEND_ONLY
      peerConnection?.addTrack(it, listOf("stream0"))
      Log.d("AVEKSHA_WEBRTC", "CameraX VideoTrack added to PeerConnection track enabled: ${it.enabled()}")
    } ?: Log.e("AVEKSHA_WEBRTC", "VideoTrack creation failed!")

    return track
  }

  fun feedFrame(
    videoSource: VideoSource,
    bitmap: Bitmap,
    timestampNs: Long
  ) {
    try {
      val width = bitmap.width
      val height = bitmap.height

      // Convert bitmap to NV21 for WebRTC
      val argb = IntArray(width * height)
      bitmap.getPixels(argb, 0, width, 0, 0, width, height)

      val nv21 = convertArgbToNv21(argb, width, height)

      val buffer = NV21Buffer(nv21, width, height, null)
      val videoFrame = VideoFrame(buffer, 0, timestampNs)

      videoSource.capturerObserver.onFrameCaptured(videoFrame)

      videoFrame.release()

    } catch (e: Exception) {
      Log.e("AVEKSHA_WEBRTC", "feedFrame error: ${e.message}")
    }
  }

  private fun convertArgbToNv21(
    argb: IntArray,
    width: Int,
    height: Int
  ): ByteArray {
    val nv21Size = width * height * 3 / 2
    val nv21 = ByteArray(nv21Size)
    var yIndex = 0
    var uvIndex = width * height

    for (j in 0 until height) {
      for (i in 0 until width) {
        val pixel = argb[j * width + i]
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF

        // YUV conversion
        val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
        nv21[yIndex++] = y.coerceIn(0, 255).toByte()

        if (j % 2 == 0 && i % 2 == 0) {
          val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
          val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
          nv21[uvIndex++] = v.coerceIn(0, 255).toByte()
          nv21[uvIndex++] = u.coerceIn(0, 255).toByte()
        }
      }
    }
    return nv21
  }

  fun addLocalTrackToPeer() {
    val track = localVideoTrack
    if (track == null) {
      Log.e(TAG, "addLocalTrackToPeer: localVideoTrack is null!")
      return
    }
    
    val pc = peerConnection
    if (pc == null) {
      Log.e(TAG, "addLocalTrackToPeer: peerConnection is null!")
      return
    }

    val streamId = "stream0"
    val result = pc.addTrack(track, listOf(streamId))
    Log.d(TAG, "Successfully added track ${track.id()} to PeerConnection. Result sender ID: ${result?.id()}")
    Log.d(TAG, "PC Senders: ${pc.senders.size}, Transceivers: ${pc.transceivers.size}")
  }

  fun initSurfaceRenderer(renderer: SurfaceViewRenderer, scalingType: RendererCommon.ScalingType = RendererCommon.ScalingType.SCALE_ASPECT_FILL) {
    Log.d(TAG, "initSurfaceRenderer called with scaling: $scalingType")
    try {
      val eglContext = eglBase?.eglBaseContext
      if (eglContext == null) {
        Log.e(TAG, "Cannot init renderer: EglBaseContext is NULL")
        return
      }
      renderer.init(eglContext, null)
      renderer.setScalingType(scalingType)
      renderer.setEnableHardwareScaler(true)
      renderer.setMirror(false)
      Log.d(TAG, "SurfaceViewRenderer initialized successfully")
    } catch (e: Exception) {
      Log.e(TAG, "Failed to initialize SurfaceViewRenderer: ${e.message}")
    }
  }

  fun release() {
    if (isReleased) {
      Log.w(TAG, "release() called but already released")
      return
    }
    isReleased = true
    Log.d(TAG, "Releasing WebRTC resources")

    cameraXVideoSource = null
    try {
      cameraXVideoTrack?.dispose()
      cameraXVideoTrack = null
      localVideoTrack?.dispose()
      localVideoTrack = null
      localAudioTrack?.dispose()
      localAudioTrack = null
    } catch (e: Exception) {}

    try {
      activePeerConnection?.close()
      activePeerConnection?.dispose()
      activePeerConnection = null
      peerConnection = null
    } catch (e: Exception) {}

    try {
      peerConnectionFactory?.dispose()
      peerConnectionFactory = null
    } catch (e: Exception) {}

    try {
      yuvConverter?.release()
      yuvConverter = null
    } catch (e: Exception) {}

    try {
      eglBase?.release()
      eglBase = null
    } catch (e: Exception) {}

    pendingIceCandidates.clear()
    isRemoteDescriptionSet = false

    Log.d(TAG, "WebRTC fully released")
  }

  private fun videoFrameToBitmap(frame: VideoFrame): Bitmap? {
    val i420Buffer = frame.buffer.toI420() ?: return null
    val width = frame.rotatedWidth
    val height = frame.rotatedHeight

    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    val yBuffer = i420Buffer.dataY
    val uBuffer = i420Buffer.dataU
    val vBuffer = i420Buffer.dataV
    val yStride = i420Buffer.strideY
    val uStride = i420Buffer.strideU
    val vStride = i420Buffer.strideV

    val argb = IntArray(width * height)

    for (y in 0 until frame.buffer.height) {
        for (x in 0 until frame.buffer.width) {
            val yVal = (yBuffer.get(y * yStride + x).toInt() and 0xFF)
            val uVal = (uBuffer.get((y / 2) * uStride + (x / 2)).toInt() and 0xFF) - 128
            val vVal = (vBuffer.get((y / 2) * vStride + (x / 2)).toInt() and 0xFF) - 128

            var r = (yVal + 1.370705 * vVal).toInt()
            var g = (yVal - 0.337633 * uVal - 0.698001 * vVal).toInt()
            var b = (yVal + 1.732446 * uVal).toInt()

            r = r.coerceIn(0, 255)
            g = g.coerceIn(0, 255)
            b = b.coerceIn(0, 255)

            argb[y * frame.buffer.width + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    bitmap.setPixels(argb, 0, frame.buffer.width, 0, 0, frame.buffer.width, frame.buffer.height)

    // Handle rotation
    if (frame.rotation != 0) {
      val matrix = android.graphics.Matrix()
      matrix.postRotate(frame.rotation.toFloat())
      val rotatedBitmap = Bitmap.createBitmap(bitmap, 0, 0, frame.buffer.width, frame.buffer.height, matrix, true)
      bitmap.recycle()
      i420Buffer.release()
      return rotatedBitmap
    }

    i420Buffer.release()
    return bitmap
  }

  private fun buildPeerConnectionObserver(): PeerConnection.Observer {
    return object : PeerConnection.Observer {
      override fun onIceCandidate(candidate: IceCandidate) {
        Log.d(TAG, "My ICE candidate: ${candidate.sdpMid}")
        onIceCandidate?.invoke(candidate)
      }

      override fun onTrack(transceiver: RtpTransceiver) {
        val track = transceiver.receiver?.track()
        Log.d(TAG, "onTrack fired! kind=${track?.kind()} id=${track?.id()} enabled=${track?.enabled()}")
        if (track is VideoTrack) {
          Log.d(TAG, "REMOTE VIDEO TRACK RECEIVED via onTrack!")
          
          // Add sink for screenshot capture
          track.addSink { frame ->
            val now = System.currentTimeMillis()
            if (now - lastRemoteCaptureTime > CAPTURE_INTERVAL_MS) {
              lastRemoteCaptureTime = now
              try {
                // Optimization: retain frame while processing if we were moving to another thread
                // but since it's synchronous here, we just need to be fast.
                val bitmap = videoFrameToBitmap(frame)
                if (bitmap != null) {
                  lastReceivedBitmap = bitmap
                }
              } catch (e: Exception) {
                Log.e(TAG, "Error capturing frame for screenshot: ${e.message}")
              }
            }
          }

          Handler(Looper.getMainLooper()).post {
            onRemoteStreamAdded?.invoke(track)
          }
        }
      }

      override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
        Log.d(TAG, "ICE connection state changed to: $state")
        onConnectionStateChange?.invoke(state)
      }

      override fun onSignalingChange(state: PeerConnection.SignalingState) {
        Log.d(TAG, "Signaling state: $state")
      }

      override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {}
      override fun onIceCandidatesRemoved(candidates: Array<IceCandidate>) {}
      override fun onAddStream(stream: MediaStream) {
        Log.d(TAG, "onAddStream: ${stream.videoTracks.size} video tracks found")
        if (stream.videoTracks.isNotEmpty()) {
          val track = stream.videoTracks[0]
          Log.d(TAG, "REMOTE VIDEO TRACK RECEIVED via onAddStream! id=${track.id()}")
          
          // Add sink for screenshot capture
          track.addSink { frame ->
            val now = System.currentTimeMillis()
            if (now - lastRemoteCaptureTime > CAPTURE_INTERVAL_MS) {
              lastRemoteCaptureTime = now
              try {
                val bitmap = videoFrameToBitmap(frame)
                if (bitmap != null) {
                  lastReceivedBitmap = bitmap
                }
              } catch (e: Exception) {
                Log.e(TAG, "Error capturing frame for screenshot: ${e.message}")
              }
            }
          }

          Handler(Looper.getMainLooper()).post {
            onRemoteStreamAdded?.invoke(track)
          }
        }
      }
      override fun onRemoveStream(stream: MediaStream) {
        Log.d(TAG, "onRemoveStream")
      }
      override fun onDataChannel(channel: DataChannel) {}
      override fun onRenegotiationNeeded() {
        Log.d(TAG, "onRenegotiationNeeded")
      }

      override fun onAddTrack(receiver: RtpReceiver, streams: Array<MediaStream>) {
        val track = receiver.track()
        Log.d(TAG, "onAddTrack: kind=${track?.kind()} id=${track?.id()}")
        if (track is VideoTrack) {
          Log.d(TAG, "REMOTE VIDEO TRACK RECEIVED via onAddTrack!")

          // Add sink for screenshot capture
          track.addSink { frame ->
            val now = System.currentTimeMillis()
            if (now - lastRemoteCaptureTime > CAPTURE_INTERVAL_MS) {
              lastRemoteCaptureTime = now
              try {
                val bitmap = videoFrameToBitmap(frame)
                if (bitmap != null) {
                  lastReceivedBitmap = bitmap
                }
              } catch (e: Exception) {
                Log.e(TAG, "Error capturing frame for screenshot: ${e.message}")
              }
            }
          }

          Handler(Looper.getMainLooper()).post {
            onRemoteStreamAdded?.invoke(track)
          }
        }
      }
      override fun onConnectionChange(state: PeerConnection.PeerConnectionState) {
        Log.d(TAG, "Connection state: $state")
      }

      override fun onIceConnectionReceivingChange(b: Boolean) {}
    }
  }
}
