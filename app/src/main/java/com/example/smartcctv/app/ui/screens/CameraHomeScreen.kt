package com.example.smartcctv.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.smartcctv.app.ui.theme.*

@Composable
fun CameraHomeScreen(
    roomCode: String,
    isLoading: Boolean,
    isStreaming: Boolean,
    isViewerConnected: Boolean,
    onStartStreaming: () -> Unit,
    onCopyCode: () -> Unit,
    onGoToSettings: () -> Unit
) {
    val colors = AvekshaTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 16.dp, top = 64.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CAMERA MODE",
                    style = AvekshaType.overline,
                    color = AvekshaColors.Accent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Aveksha",
                    style = AvekshaType.title1,
                    color = colors.textPrimary
                )
            }
            IconButton(
                onClick = onGoToSettings,
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = colors.textSecondary
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings"
                )
            }
        }

        // Status chip
        Row(modifier = Modifier.padding(horizontal = 24.dp)) {
            val statusColor = if (isStreaming) AvekshaColors.LiveRed else AvekshaColors.Online
            val statusBg = if (isStreaming) {
                if (colors.isDark) AvekshaColors.LiveRed.copy(alpha = 0.15f) else AvekshaColors.DangerLight
            } else {
                if (colors.isDark) AvekshaColors.Online.copy(alpha = 0.15f) else AvekshaColors.SuccessLight
            }

            Surface(
                color = statusBg,
                shape = AvekshaShapes.pill,
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(statusColor, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isStreaming) "STREAMING LIVE" else "READY",
                        style = AvekshaType.mono,
                        color = statusColor
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(48.dp))

        // Room code section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "YOUR ROOM CODE",
                style = AvekshaType.overline,
                color = colors.textTertiary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))

            if (isLoading) {
                CircularProgressIndicator(
                    color = AvekshaColors.Accent,
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    roomCode.forEach { char ->
                        Surface(
                            color = colors.surface,
                            shape = AvekshaShapes.medium,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.size(width = 52.dp, height = 68.dp),
                            shadowElevation = if (colors.isDark) 0.dp else 1.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = char.toString(),
                                    style = AvekshaType.monoLarge,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Share this code with the viewer device",
                style = AvekshaType.subheadline,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = onCopyCode,
                shape = AvekshaShapes.medium,
                border = BorderStroke(1.dp, colors.border),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = colors.textSecondary
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Copy Code",
                    style = AvekshaType.callout
                )
            }
        }

        Spacer(modifier = Modifier.height(48.dp))

        // Viewer status
        Surface(
            color = colors.surface,
            shape = AvekshaShapes.large,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "VIEWER STATUS",
                        style = AvekshaType.overline,
                        color = colors.textTertiary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val indicatorColor = if (isViewerConnected) AvekshaColors.Online else AvekshaColors.Connecting
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(indicatorColor, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isViewerConnected) "Viewer Connected" else "Waiting for viewer...",
                            style = AvekshaType.headline,
                            color = if (isViewerConnected) colors.textPrimary else colors.textSecondary
                        )
                    }
                }
                
                if (isViewerConnected) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        tint = AvekshaColors.Online,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Start button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onStartStreaming,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = AvekshaShapes.medium,
                enabled = isViewerConnected,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AvekshaColors.Accent,
                    contentColor = Color.White,
                    disabledContainerColor = colors.surface3,
                    disabledContentColor = colors.textQuaternary
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp
                )
            ) {
                Text(
                    text = "Start Streaming",
                    style = AvekshaType.headline
                )
            }

            if (!isViewerConnected) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Waiting for a viewer to connect first...",
                    style = AvekshaType.footnote,
                    color = colors.textTertiary,
                    textAlign = TextAlign.Center
                )
            }
        }
        
        Spacer(modifier = Modifier.height(12.dp))
    }
}
