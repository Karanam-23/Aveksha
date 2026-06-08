package com.example.smartcctv.app.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.viewinterop.AndroidView
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType
import com.example.smartcctv.app.ui.viewmodel.ViewerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.webrtc.SurfaceViewRenderer

@Composable
fun ViewerStreamScreen(
    roomCode: String,
    viewModel: ViewerViewModel,
    onDisconnect: () -> Unit
) {
    val isConnected by viewModel.isConnected.collectAsStateWithLifecycle()
    val isReconnecting by viewModel.isReconnecting.collectAsStateWithLifecycle()
    val motionAlert by viewModel.motionAlert.collectAsStateWithLifecycle()
    val remoteVideoTrack by viewModel.remoteVideoTrack.collectAsStateWithLifecycle()
    
    val c = AvekshaTheme.colors
    val context = LocalContext.current
    var showControls by remember { mutableStateOf(true) }
    var showFlash by remember { mutableStateOf(false) }

    LaunchedEffect(roomCode) {
        viewModel.connect(roomCode)
    }

    LaunchedEffect(showControls) {
        if (showControls) {
            delay(5000)
            showControls = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.disconnect()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable { showControls = !showControls }
    ) {
        // Video layer
        if (remoteVideoTrack != null) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        viewModel.initRenderer(this)
                    }
                },
                update = { view ->
                    remoteVideoTrack?.let { track ->
                        // Re-attach if track changes or view updates
                        track.removeSink(view)
                        track.addSink(view)
                    }
                },
                onRelease = { view ->
                   remoteVideoTrack?.removeSink(view)
                   view.release()
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Loading / waiting state
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    color = AvekshaColors.Accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    if (isReconnecting) "Reconnecting..."
                    else "Waiting for camera...",
                    style = AvekshaType.body,
                    color = c.textSecondary
                )
            }
        }

        // Scrims
        Box(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(AvekshaColors.ScrimMid, Color.Transparent)
                    )
                )
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, AvekshaColors.ScrimMid)
                    )
                )
        )

        // Controls overlay
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200))
        ) {
            Box(Modifier.fillMaxSize()) {
                // Top bar
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp, 48.dp, 16.dp, 0.dp),
                    Arrangement.SpaceBetween,
                    Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = c.surface2.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, c.border)
                    ) {
                        Text(
                            "Room: $roomCode",
                            Modifier.padding(8.dp, 4.dp),
                            style = AvekshaType.mono,
                            color = c.textPrimary
                        )
                    }
                    if (isConnected && remoteVideoTrack != null) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = AvekshaColors.LiveRed.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, AvekshaColors.LiveRed)
                        ) {
                            Row(
                                Modifier.padding(8.dp, 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .background(AvekshaColors.LiveRed, CircleShape)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "LIVE",
                                    style = AvekshaType.mono,
                                    color = AvekshaColors.LiveRed
                                )
                            }
                        }
                    } else {
                        Text(
                            if (isReconnecting) "RECONNECTING..." else "CONNECTING...",
                            style = AvekshaType.mono,
                            color = AvekshaColors.Warning
                        )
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
                        border = BorderStroke(1.dp, AvekshaColors.Success.copy(0.4f))
                    ) {
                        Row(
                            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Check, null,
                                Modifier.size(14.dp),
                                tint = AvekshaColors.Success
                            )
                            Text(
                                "Screenshot saved",
                                style = AvekshaType.caption1,
                                color = Color.White
                            )
                        }
                    }
                }

                // Motion alert banner
                AnimatedVisibility(
                    visible = motionAlert != null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp, 0.dp, 16.dp, 120.dp),
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it }
                ) {
                    motionAlert?.let { alert ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.surface.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, AvekshaColors.Danger.copy(alpha = 0.5f))
                        ) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Snapshot thumbnail
                                alert.snapshot?.let { snap ->
                                    val bytes = Base64.decode(snap, Base64.DEFAULT)
                                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                    bmp?.let {
                                        Image(
                                            bitmap = it.asImageBitmap(),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(48.dp, 36.dp)
                                                .clip(RoundedCornerShape(6.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(Modifier.width(10.dp))
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Motion Detected",
                                        style = AvekshaType.headline,
                                        color = c.textPrimary
                                    )
                                    Text(
                                        alert.labels,
                                        style = AvekshaType.caption1,
                                        color = c.textSecondary
                                    )
                                }
                                IconButton(onClick = { viewModel.clearAlert() }) {
                                    Icon(
                                        Icons.Default.Close,
                                        null,
                                        tint = c.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom controls
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 40.dp, vertical = 40.dp),
                    Arrangement.SpaceEvenly,
                    Alignment.CenterVertically
                ) {
                    // Snapshot button
                    val scope = rememberCoroutineScope()
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(52.dp)
                                .background(c.surface2, CircleShape)
                                .border(1.dp, c.border, CircleShape)
                                .clickable {
                                    viewModel.takeSnapshot(context)
                                    scope.launch {
                                        showFlash = true
                                        delay(2000)
                                        showFlash = false
                                    }
                                },
                            Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.CameraAlt,
                                null,
                                Modifier.size(22.dp),
                                tint = c.textPrimary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Snapshot",
                            style = AvekshaType.footnote,
                            color = c.textTertiary
                        )
                    }

                    // Disconnect button
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(60.dp)
                                .background(AvekshaColors.Danger.copy(alpha = 0.1f), CircleShape)
                                .border(1.dp, AvekshaColors.Danger, CircleShape)
                                .clickable {
                                    viewModel.disconnect()
                                    onDisconnect()
                                },
                            Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.CallEnd,
                                null,
                                Modifier.size(26.dp),
                                tint = AvekshaColors.Danger
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Disconnect",
                            style = AvekshaType.footnote,
                            color = c.textTertiary
                        )
                    }

                    // Fullscreen placeholder
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(52.dp)
                                .background(c.surface2, CircleShape)
                                .border(1.dp, c.border, CircleShape),
                            Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Fullscreen,
                                null,
                                Modifier.size(22.dp),
                                tint = c.textPrimary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Fullscreen",
                            style = AvekshaType.footnote,
                            color = c.textTertiary
                        )
                    }
                }
            }
        }
    }
}
