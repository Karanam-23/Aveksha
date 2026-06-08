package com.example.smartcctv.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import com.example.smartcctv.app.service.CameraForegroundService
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import com.example.smartcctv.app.ui.components.PulsingDot
import com.example.smartcctv.app.ui.components.pressScale
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaType
import com.example.smartcctv.app.ui.viewmodel.CameraViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.delay

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraScreen(
    roomCode: String,
    viewModel: CameraViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)
    val micPermission = rememberPermissionState(Manifest.permission.RECORD_AUDIO)
    
    BackHandler {
        onBack()
    }
    
    val isStreaming by viewModel.isStreaming.collectAsStateWithLifecycle()
    val isViewerConnected by viewModel.isViewerConnected.collectAsStateWithLifecycle()
    val isMotionDetected by viewModel.isMotionDetected.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val cameraInstance by viewModel.camera.collectAsStateWithLifecycle()

    // Start foreground service when screen opens AND both permissions are granted
    LaunchedEffect(
        cameraPermissionState.status.isGranted,
        micPermission.status.isGranted
    ) {
        if (cameraPermissionState.status.isGranted &&
            micPermission.status.isGranted) {
            val intent = Intent(context, com.example.smartcctv.app.service.CameraForegroundService::class.java).apply {
                action = com.example.smartcctv.app.service.CameraForegroundService.ACTION_START
                putExtra(com.example.smartcctv.app.service.CameraForegroundService.EXTRA_ROOM_CODE, roomCode)
                putExtra(com.example.smartcctv.app.service.CameraForegroundService.EXTRA_SERVER_URL, 
                    com.example.smartcctv.app.util.Constants.SERVER_URL)
            }
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        } else if (cameraPermissionState.status.isGranted && !micPermission.status.isGranted) {
            micPermission.launchPermissionRequest()
        }
    }
    
    var isCameraReady by remember { mutableStateOf(false) }
    var flashOn by remember { mutableStateOf(false) }

    // Synchronize local flashOn state with camera torch state
    LaunchedEffect(cameraInstance, lifecycleOwner) {
        cameraInstance?.cameraInfo?.torchState?.observe(lifecycleOwner) { state ->
            flashOn = state == androidx.camera.core.TorchState.ON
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
    ) {
        when {
            !cameraPermissionState.status.isGranted -> {
                PermissionState(launchPermissionRequest = { cameraPermissionState.launchPermissionRequest() })
            }
            !isCameraReady && errorMessage == null -> {
                LoadingState()
                // Transition to live streaming when camera is initialized
                LaunchedEffect(Unit) {
                    delay(1000) // Simulate initialization
                    isCameraReady = true
                }
            }
            errorMessage != null -> {
                ErrorState(
                    message = errorMessage ?: "Unknown error",
                    onRestart = { 
                        viewModel.stopEverything()
                        isCameraReady = false
                        // ViewModel should have a way to clear error or restart, 
                        // assuming stopEverything and re-triggering logic works.
                    }
                )
            }
            else -> {
                LiveStreamingState(
                    roomCode = roomCode,
                    isStreaming = isStreaming,
                    isViewerConnected = isViewerConnected,
                    isMotionDetected = isMotionDetected,
                    flashOn = flashOn,
                    onToggleFlash = {
                        val newState = !flashOn
                        viewModel.toggleFlash(newState)
                    },
                    onSwitchCamera = { viewModel.flipCamera() },
                    onBack = onBack,
                    content = {
                        AndroidView(
                            factory = { ctx ->
                                androidx.camera.view.PreviewView(ctx).apply {
                                    implementationMode = androidx.camera.view.PreviewView.ImplementationMode.COMPATIBLE
                                    scaleType = androidx.camera.view.PreviewView.ScaleType.FILL_CENTER
                                    viewModel.startCamera(ctx, lifecycleOwner, this)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                )
            }
        }
    }
}

@Composable
fun PermissionState(launchPermissionRequest: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF1C1C1E)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Videocam,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = AvekshaColors.Accent
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Camera Access Required",
            style = AvekshaType.title2,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Aveksha needs camera permission\nto begin streaming.",
            style = AvekshaType.callout,
            color = Color.White.copy(0.6f),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = launchPermissionRequest,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AvekshaColors.Accent),
            modifier = Modifier
                .width(220.dp)
                .height(52.dp)
                .pressScale()
        ) {
            Text(
                "Grant Access",
                style = AvekshaType.headline,
                color = Color.Black
            )
        }
    }
}

@Composable
fun LoadingState() {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Subtle animated grid pattern — like a tech overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridAlpha = 0.04f
            val gridSpacing = 40.dp.toPx()
            // Draw subtle vertical lines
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
            // Draw subtle horizontal lines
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

        // Center content:
        Column(
            modifier = Modifier.fillMaxSize().padding(40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Expanding ring animation
            val infiniteTransition = rememberInfiniteTransition()
            Box(contentAlignment = Alignment.Center) {
                repeat(3) { i ->
                    val scale by infiniteTransition.animateFloat(
                        initialValue = 0.5f,
                        targetValue = 1.2f,
                        animationSpec = infiniteRepeatable(
                            tween(2000, delayMillis = i * 600,
                                easing = FastOutSlowInEasing),
                            RepeatMode.Restart)
                    )
                    val ringAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.5f,
                        targetValue = 0f,
                        animationSpec = infiniteRepeatable(
                            tween(2000, delayMillis = i * 600),
                            RepeatMode.Restart)
                    )
                    Box(
                        Modifier
                            .size(100.dp)
                            .graphicsLayer(scaleX = scale, scaleY = scale)
                            .border(1.dp, 
                                AvekshaColors.Accent.copy(ringAlpha),
                                CircleShape))
                }
                
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(AvekshaColors.Accent.copy(0.15f))
                        .border(1.dp, AvekshaColors.Accent.copy(0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = AvekshaColors.Accent
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "initializing Camera",
                style = AvekshaType.title3,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Preparing secure stream...",
                style = AvekshaType.callout,
                color = Color.White.copy(0.5f)
            )
        }
    }
}

@Composable
fun ErrorState(message: String, onRestart: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF1C1C1E)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.VideocamOff,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = Color.White.copy(0.3f)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Camera stopped",
            style = AvekshaType.title2,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = AvekshaType.callout,
            color = Color.White.copy(0.5f),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onRestart,
            modifier = Modifier
                .width(180.dp)
                .height(48.dp)
                .pressScale(),
            colors = ButtonDefaults.buttonColors(containerColor = AvekshaColors.Accent),
            shape = RoundedCornerShape(12.dp),
            elevation = ButtonDefaults.buttonElevation(0.dp)
        ) {
            Text("Start Again", style = AvekshaType.headline, color = Color.White)
        }
    }
}

@Composable
fun StreamQualityBar(
    label: String, 
    quality: Float
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label, 
            style = AvekshaType.caption2.copy(letterSpacing = 1.sp),
            color = Color.White.copy(0.4f)
        )
        // Quality bar
        Box(
            Modifier
                .width(48.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(0.15f))
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(quality)
                    .background(
                        when {
                            quality > 0.7f -> AvekshaColors.Success
                            quality > 0.4f -> AvekshaColors.Warning
                            else -> AvekshaColors.Danger
                        }
                    )
            )
        }
    }
}

@Composable
fun LiveStreamingState(
    roomCode: String,
    isStreaming: Boolean,
    isViewerConnected: Boolean,
    isMotionDetected: Boolean,
    flashOn: Boolean,
    onToggleFlash: () -> Unit,
    onSwitchCamera: () -> Unit,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    var controlsVisible by remember { mutableStateOf(true) }
    
    LaunchedEffect(controlsVisible) {
        if (controlsVisible) {
            delay(5000)
            controlsVisible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { controlsVisible = !controlsVisible }
    ) {
        // BASE LAYER
        content()

        // Scan-line effect overlay
        Canvas(Modifier.fillMaxSize()) {
            val lineAlpha = 0.015f // very subtle
            var scanY = 0f
            while (scanY < size.height) {
                drawLine(
                    color = Color.Black.copy(lineAlpha),
                    start = Offset(0f, scanY),
                    end = Offset(size.width, scanY),
                    strokeWidth = 1f
                )
                scanY += 3f // every 3 pixels
            }
        }

        // TOP SCRIM
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xCC000000),
                        1f to Color(0x00000000)
                    )
                )
        )

        // BOTTOM SCRIM
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x00000000),
                        1f to Color(0xE6000000)
                    )
                )
        )

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(300))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // TOP CONTROL BAR
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 52.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Back button
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .pressScale()
                            .clip(CircleShape)
                            .background(Color.White.copy(0.15f))
                            .border(1.dp, Color.White.copy(0.25f), CircleShape)
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color.White)
                    }

                    // Camera info
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Aveksha Camera", style = AvekshaType.headline, color = Color.White)
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Pulsing recording dot
                            val recAlpha by rememberInfiniteTransition()
                                .animateFloat(
                                    initialValue = 1f,
                                    targetValue = 0.2f,
                                    animationSpec = infiniteRepeatable(
                                        tween(1000), RepeatMode.Reverse
                                    )
                                )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(AvekshaColors.Danger.copy(recAlpha))
                            )
                            Text("REC", style = AvekshaType.monoSmall, color = Color.White.copy(0.8f))
                            Text("·", style = AvekshaType.monoSmall, color = Color.White.copy(0.6f))
                            Text(roomCode, style = AvekshaType.monoSmall, color = Color.White.copy(0.6f))
                        }
                    }

                    // Live badge
                    if (isStreaming) {
                        CameraLiveBadge()
                    } else {
                        StatusPill("STANDBY", Color.White.copy(0.4f))
                    }
                }

                // VIEWER CONNECTION STATUS
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 112.dp, end = 16.dp)
                ) {
                    if (isViewerConnected) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = AvekshaColors.Success.copy(0.15f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                AvekshaColors.Success.copy(0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(AvekshaColors.Success)
                                )
                                Text(
                                    text = "Viewer Connected",
                                    style = AvekshaType.caption1,
                                    color = AvekshaColors.Success
                                )
                            }
                        }
                    }
                }

                // MOTION DETECTED BANNER
                AnimatedVisibility(
                    visible = isMotionDetected,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 110.dp),
                    enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { -it / 2 },
                    exit = fadeOut(tween(300)) + slideOutVertically(tween(300)) { -it / 2 }
                ) {
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = AvekshaColors.Danger.copy(0.9f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AvekshaColors.Danger)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PulsingDot(Color.White, size = 6.dp)
                            Text(
                                text = "Motion detected",
                                style = AvekshaType.subheadline.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                        }
                    }
                }

                // Stream quality indicators
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 20.dp, bottom = 130.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Hidden debug metrics
                }

                // METRICS ROW — Hidden for production
                /*
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 120.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricPill("FPS · 12")
                    MetricPill("480p")
                    MetricPill("32ms") // Signal strength placeholder
                }
                */

                // GLASS CONTROL DOCK
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to Color(0x99000000)
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 48.dp)
                            .padding(bottom = 40.dp)
                            .align(Alignment.BottomCenter),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CameraControlButton(
                            icon = Icons.Default.FlipCameraAndroid,
                            label = "Flip",
                            onClick = onSwitchCamera
                        )

                        // STOP button
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .pressScale()
                                    .clip(CircleShape)
                                    .background(AvekshaColors.Danger)
                                    .border(2.dp, AvekshaColors.Danger.copy(0.4f), CircleShape)
                                    .clickable {
                                        val intent = Intent(context, CameraForegroundService::class.java).apply {
                                            action = CameraForegroundService.ACTION_STOP
                                        }
                                        context.startService(intent)
                                        onBack()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isStreaming) {
                                    val pulse by rememberInfiniteTransition().animateFloat(
                                        initialValue = 1f,
                                        targetValue = 1.2f,
                                        animationSpec = infiniteRepeatable(tween(1000), RepeatMode.Reverse)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer(scaleX = pulse, scaleY = pulse)
                                            .border(1.5.dp, AvekshaColors.Danger.copy(0.25f), CircleShape)
                                    )
                                }
                                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(28.dp), tint = Color.White)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Stop", style = AvekshaType.caption2, color = Color.White.copy(0.6f))
                        }

                        CameraControlButton(
                            icon = if (flashOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            label = if (flashOn) "Flash On" else "Flash",
                            onClick = onToggleFlash
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CameraControlButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .pressScale()
                .clip(CircleShape)
                .background(Color.White.copy(0.12f))
                .border(1.dp, Color.White.copy(0.2f), CircleShape)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = Color.White)
        }
        Text(label, style = AvekshaType.caption2, color = Color.White.copy(0.5f))
    }
}

@Composable
fun CameraLiveBadge() {
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = AvekshaColors.Danger.copy(0.15f),
        border = androidx.compose.foundation.BorderStroke(1.dp, AvekshaColors.Danger.copy(0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PulsingDot(color = AvekshaColors.Danger, size = 6.dp)
            Text("LIVE", style = AvekshaType.monoSmall, color = AvekshaColors.Danger)
        }
    }
}

@Composable
fun StatusPill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = Color.White.copy(0.1f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
            Text(text, style = AvekshaType.monoSmall, color = color)
        }
    }
}

@Composable
fun MetricPill(text: String) {
    Surface(
        shape = RoundedCornerShape(100.dp),
        color = Color.White.copy(0.1f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(0.15f))
    ) {
        Text(
            text = text,
            style = AvekshaType.caption1,
            color = Color.White.copy(0.7f),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
