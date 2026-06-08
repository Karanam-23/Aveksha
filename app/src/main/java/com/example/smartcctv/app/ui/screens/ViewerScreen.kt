package com.example.smartcctv.app.ui.screens

import androidx.activity.compose.BackHandler
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.smartcctv.app.ui.components.PulsingDot
import com.example.smartcctv.app.ui.components.pressScale
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaType
import com.example.smartcctv.app.ui.viewmodel.StreamViewModel
import com.example.smartcctv.app.util.PushToTalkManager
import android.content.ContentValues
import android.os.Environment
import android.media.MediaScannerConnection
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ViewerScreen(
    roomCode: String,
    viewModel: StreamViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val micPermissionState = rememberPermissionState(android.Manifest.permission.RECORD_AUDIO)
    val storagePermissionState = if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
        rememberPermissionState(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
    } else null

    val streamState by viewModel.streamState.collectAsStateWithLifecycle()
    val motionAlert by viewModel.motionAlert.collectAsStateWithLifecycle()
    val remoteVideoTrack by viewModel.remoteVideoTrack.collectAsStateWithLifecycle()
    val currentFrame by viewModel.currentFrame.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()

    var showControls by remember { mutableStateOf(true) }
    var showFlash by remember { mutableStateOf(false) }
    var remoteFlashEnabled by remember { mutableStateOf(false) }
    var showRedFlash by remember { mutableStateOf(false) }

    var isPTTActive by remember { mutableStateOf(false) }
    var endPressed by remember { mutableStateOf(false) }

    // Single BackHandler
    BackHandler(enabled = !endPressed) {
        endPressed = true
        // Do NOT call viewModel.endSession() here as it might trigger a state change 
        // that clears the track before we even start the navigation
        onBack()
    }

    // Create EglBase once at screen level

    LaunchedEffect(roomCode) {
        viewModel.connect(roomCode)
    }

    LaunchedEffect(motionAlert) {
        if (motionAlert != null) {
            showRedFlash = true
            delay(300)
            showRedFlash = false
        }
    }

    // Hide system bars
    SideEffect {
        activity?.window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            WindowInsetsControllerCompat(window, window.decorView).let { controller ->
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { showControls = !showControls })
            }
    ) {
        // VIDEO LAYER - Always present in the tree to ensure early initialization
        AndroidView(
            factory = { ctx ->
                android.util.Log.d("AVEKSHA_VIEWER", "AndroidView: Factory creating SurfaceViewRenderer")
                SurfaceViewRenderer(ctx).apply {
                    viewModel.initRenderer(this, RendererCommon.ScalingType.SCALE_ASPECT_FIT)
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                android.util.Log.v("AVEKSHA_VIEWER", "AndroidView: Update called. View visibility: ${view.visibility}")
                // Ensure track is attached on update/recomposition if it arrived late
                viewModel.attachRenderer(view)
            }
        )

        // Loading/Fallback States
        val isStreaming = streamState is StreamViewModel.StreamState.Streaming
        if (!isStreaming) {
            if (currentFrame != null) {
                Image(
                    bitmap = currentFrame!!.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                ConnectingState(
                    roomCode = roomCode,
                    state = streamState
                )
            }
        }

        // Vignette overlay
        if (remoteVideoTrack != null || currentFrame != null) {
            Canvas(Modifier.fillMaxSize()) {
                val vignetteRadius = size.minDimension * 0.85f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.4f)
                        ),
                        center = Offset(size.width / 2, size.height / 2),
                        radius = vignetteRadius
                    )
                )
            }
        }

        // RED FLASH FOR MOTION
        AnimatedVisibility(
            visible = showRedFlash,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(300))
        ) {
            Box(Modifier.fillMaxSize().background(AvekshaColors.Danger.copy(alpha = 0.15f)))
        }

        // Scrims
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(0.6f), Color.Transparent)))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.6f))))
        )

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // TOP BAR
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 52.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Viewer",
                            style = AvekshaType.headline,
                            color = Color.White
                        )
                        Text(
                            text = "Room: $roomCode",
                            style = AvekshaType.mono.copy(fontSize = AvekshaType.caption2.fontSize),
                            color = Color.White.copy(0.7f)
                        )
                    }
                    if (streamState is StreamViewModel.StreamState.Streaming) {
                        LiveBadge(signalBars = 4)
                    } else {
                        ConnectingBadge()
                    }
                }

                // SNAPSHOT INDICATOR
                AnimatedVisibility(
                    visible = showFlash,
                    enter = fadeIn(tween(80)),
                    exit = fadeOut(tween(600)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 72.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = Color.Black.copy(0.75f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AvekshaColors.Success.copy(0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Check, null,
                                Modifier.size(14.dp), tint = AvekshaColors.Success
                            )
                            Text(
                                "Screenshot saved",
                                style = AvekshaType.caption1, color = Color.White
                            )
                        }
                    }
                }

                // MOTION ALERT TOAST
                AnimatedVisibility(
                    visible = motionAlert != null,
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 100.dp)
                        .padding(horizontal = 16.dp)
                ) {
                    motionAlert?.let { alert ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(0.8f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AvekshaColors.LiveRed.copy(0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                alert.snapshot?.let { base64 ->
                                    val bitmap = decodeBase64Bitmap(base64)
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(52.dp, 39.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Motion Detected",
                                        style = AvekshaType.headline,
                                        color = Color.White
                                    )
                                    Text(
                                        text = alert.labels,
                                        style = AvekshaType.caption2,
                                        color = Color.White.copy(0.7f)
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.clearAlert() },
                                    modifier = Modifier.pressScale()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear",
                                        tint = Color.White.copy(0.6f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // BOTTOM CONTROLS
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 32.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1. Snapshot
                    ViewerActionButton(
                        icon = Icons.Default.CameraAlt,
                        label = "Snapshot",
                        onClick = {
                            if (storagePermissionState != null && !storagePermissionState.status.isGranted) {
                                storagePermissionState.launchPermissionRequest()
                            } else {
                                val bmp = viewModel.captureScreenshot()
                                if (bmp != null) {
                                    scope.launch(Dispatchers.IO) {
                                        val filename = "Aveksha_${System.currentTimeMillis()}.jpg"
                                        val contentResolver = context.contentResolver

                                        try {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                val contentValues = ContentValues().apply {
                                                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                                                    put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                                                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Aveksha")
                                                }
                                                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                                                uri?.let {
                                                    contentResolver.openOutputStream(it)?.use { os ->
                                                        bmp.compress(Bitmap.CompressFormat.JPEG, 90, os)
                                                    }
                                                }
                                            } else {
                                                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Aveksha")
                                                if (!dir.exists()) dir.mkdirs()
                                                val file = File(dir, filename)
                                                FileOutputStream(file).use { os ->
                                                    bmp.compress(Bitmap.CompressFormat.JPEG, 90, os)
                                                }
                                                MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
                                            }
                                            withContext(Dispatchers.Main) {
                                                showFlash = true
                                                Toast.makeText(context, "Saved to gallery", Toast.LENGTH_SHORT).show()
                                                delay(2000)
                                                showFlash = false
                                            }
                                        } catch (e: Exception) {
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(context, "Failed to save: ${e.message}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                } else {
                                    Toast.makeText(context, "No frame available", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )

                    // 2. Hold Mic (PTT) — keep existing pointerInput logic
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(52.dp)
                                .background(
                                    if (isPTTActive) AvekshaColors.Danger
                                    else Color.White.copy(0.12f), CircleShape
                                )
                                .border(
                                    1.dp,
                                    if (isPTTActive) AvekshaColors.Danger
                                    else Color.White.copy(0.2f), CircleShape
                                )
                                .pointerInput(Unit) {
                                    detectTapGestures(onPress = {
                                        if (micPermissionState.status.isGranted) {
                                            isPTTActive = true
                                            viewModel.startMic(roomCode)
                                            tryAwaitRelease()
                                            isPTTActive = false
                                            viewModel.stopMic()
                                        } else {
                                            micPermissionState.launchPermissionRequest()
                                        }
                                    })
                                },
                            Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Mic, null,
                                Modifier.size(22.dp),
                                tint = Color.White
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (isPTTActive) "Talking..." else "Hold Mic",
                            style = AvekshaType.caption2,
                            color = Color.White.copy(0.6f)
                        )
                    }

                    // 3. END BUTTON — center, larger
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(AvekshaColors.LiveRed.copy(0.15f))
                                .border(1.5.dp, AvekshaColors.LiveRed, CircleShape)
                                .clickable(enabled = !endPressed) {
                                    if (!endPressed) {
                                        endPressed = true
                                        // The actual cleanup happens in AppNavigation's onBack
                                        onBack()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.CallEnd, "End",
                                tint = AvekshaColors.LiveRed,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "End", style = AvekshaType.caption2,
                            color = Color.White.copy(0.6f)
                        )
                    }

                    // 4. Flash
                    ViewerActionButton(
                        icon = if (remoteFlashEnabled)
                            Icons.Default.FlashOn else Icons.Default.FlashOff,
                        label = if (remoteFlashEnabled) "Flash On" else "Flash",
                        onClick = {
                            remoteFlashEnabled = !remoteFlashEnabled
                            viewModel.sendFlashControl(remoteFlashEnabled, roomCode)
                        }
                    )

                    // 5. Flip
                    ViewerActionButton(
                        icon = Icons.Default.FlipCameraAndroid,
                        label = "Flip",
                        onClick = { viewModel.sendFlipCamera() }
                    )
                }

            }
        }


    }
}

@Composable
fun ConnectingState(
    roomCode: String,
    state: StreamViewModel.StreamState
) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Subtle animated grid pattern
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridAlpha = 0.04f
            val gridSpacing = 40.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(
                    color = Color.White.copy(gridAlpha),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 0.5f
                )
                x += gridSpacing
            }
            var y = 0f
            while (y < size.height) {
                drawLine(
                    color = Color.White.copy(gridAlpha),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 0.5f
                )
                y += gridSpacing
            }
        }

        // Expanding rings from center
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            repeat(3) { i ->
                val scale by rememberInfiniteTransition()
                    .animateFloat(0.3f, 1.5f,
                        infiniteRepeatable(
                            tween(2400, i * 700, 
                                FastOutSlowInEasing),
                            RepeatMode.Restart))
                val alpha by rememberInfiniteTransition()
                    .animateFloat(0.6f, 0f,
                        infiniteRepeatable(
                            tween(2400, i * 700),
                            RepeatMode.Restart))
                Box(Modifier
                    .size(160.dp)
                    .graphicsLayer(scaleX = scale, scaleY = scale)
                    .border(1.dp, 
                        AvekshaColors.Accent.copy(alpha),
                        CircleShape))
            }
        }

        // Center content over rings:
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(AvekshaColors.Accent.copy(0.12f))
                    .border(1.dp, AvekshaColors.Accent.copy(0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Monitor, contentDescription = null, modifier = Modifier.size(30.dp), tint = AvekshaColors.Accent)
            }
            Spacer(modifier = Modifier.height(20.dp))
            
            val statusText = when(state) {
                is StreamViewModel.StreamState.Connecting -> "Connecting"
                is StreamViewModel.StreamState.Negotiating -> "Negotiating"
                is StreamViewModel.StreamState.Reconnecting -> "Reconnecting"
                is StreamViewModel.StreamState.Failed -> "Connection Failed"
                is StreamViewModel.StreamState.CameraOffline -> "Camera Offline"
                else -> "Connecting"
            }
            
            Text(
                statusText,
                style = AvekshaType.title3,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Room $roomCode",
                style = AvekshaType.mono.copy(color = Color.White.copy(0.5f))
            )
            Spacer(modifier = Modifier.height(4.dp))
            
            if (state is StreamViewModel.StreamState.Failed) {
                Text(
                    state.reason,
                    style = AvekshaType.caption1,
                    color = AvekshaColors.Warning,
                    modifier = Modifier.padding(horizontal = 40.dp)
                )
            } else {
                Text(
                    "Establishing secure connection...",
                    style = AvekshaType.caption1,
                    color = Color.White.copy(0.4f)
                )
            }
        }

        // Security label at bottom:
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 60.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = Color.White.copy(0.25f))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                "End-to-end encrypted",
                style = AvekshaType.caption2,
                color = Color.White.copy(0.3f)
            )
        }
    }
}

@Composable
fun LiveBadge(signalBars: Int) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(AvekshaColors.LiveRed.copy(0.2f))
            .border(1.dp, AvekshaColors.LiveRed.copy(0.5f), RoundedCornerShape(100.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PulsingDot(color = AvekshaColors.LiveRed, size = 6.dp)
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = "LIVE", style = AvekshaType.overline, color = AvekshaColors.LiveRed)
        
        Spacer(modifier = Modifier.width(8.dp))
        
        // Signal bars
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(4) { i ->
                val barHeight = (8 + i * 4).dp
                val isActive = i < signalBars
                Box(
                    Modifier
                        .width(3.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(
                            if (isActive) AvekshaColors.Success else Color.White.copy(0.2f)
                        )
                )
            }
        }
    }
}

@Composable
fun ConnectingBadge() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(Color.White.copy(0.1f))
            .border(1.dp, Color.White.copy(0.2f), RoundedCornerShape(100.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color.White.copy(0.5f)))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = "CONNECTING", style = AvekshaType.overline, color = Color.White.copy(0.6f))
    }
}

@Composable
fun ViewerActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .pressScale()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color.White.copy(0.12f))
                .border(1.dp, Color.White.copy(0.2f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(text = label, style = AvekshaType.caption2, color = Color.White.copy(0.6f))
    }
}

fun decodeBase64Bitmap(base64Str: String): Bitmap? {
    return try {
        val bytes = Base64.decode(base64Str, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (e: Exception) {
        null
    }
}
