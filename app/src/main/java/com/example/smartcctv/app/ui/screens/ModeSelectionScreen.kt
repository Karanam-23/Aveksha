package com.example.smartcctv.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType
import androidx.compose.ui.text.font.FontFamily

@Composable
fun ModeSelectionScreen(
    onSelectCamera: () -> Unit,
    onSelectViewer: () -> Unit
) {
    val c = AvekshaTheme.colors
    var selectedMode by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = c.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(52.dp))

            Text(
                text = "AVEKSHA",
                style = AvekshaType.overline,
                color = AvekshaColors.Accent,
                letterSpacing = 3.sp,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "How would you like to\nuse this device?",
                style = AvekshaType.largeTitle,
                color = c.textPrimary,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
                lineHeight = 40.sp
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                text = "Remote Eyes. Real Protection.",
                style = AvekshaType.body,
                color = c.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            ModeCard(
                title = "Camera Device",
                subtitle = "This phone streams live video",
                icon = Icons.Default.Videocam,
                isSelected = selectedMode == "camera",
                onClick = { selectedMode = "camera" },
                bullets = listOf(
                    "Streams live video to viewers",
                    "Detects motion automatically",
                    "Runs in background when minimized",
                    "Share room code with viewers"
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            ModeCard(
                title = "Viewer Device",
                subtitle = "This phone monitors remotely",
                icon = Icons.Default.Monitor,
                isSelected = selectedMode == "viewer",
                onClick = { selectedMode = "viewer" },
                bullets = listOf(
                    "Watch live camera feeds",
                    "Receive instant motion alerts",
                    "Take snapshots remotely",
                    "View motion event history"
                )
            )

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = {
                    if (selectedMode == "camera") onSelectCamera()
                    else if (selectedMode == "viewer") onSelectViewer()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = selectedMode != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AvekshaColors.Accent,
                    contentColor = Color.White,
                    disabledContainerColor = c.surface,
                    disabledContentColor = c.textTertiary
                )
            ) {
                Text(
                    text = when (selectedMode) {
                        "camera" -> "Continue as Camera"
                        "viewer" -> "Continue as Viewer"
                        else -> "Select a mode"
                    },
                    style = AvekshaType.headline.copy(fontWeight = FontWeight.Bold)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = c.textTertiary,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "You can switch modes in Settings",
                    style = AvekshaType.caption1,
                    color = c.textTertiary
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun ModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    bullets: List<String>
) {
    val c = AvekshaTheme.colors
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) AvekshaColors.Accent else c.border,
        label = "borderColor"
    )
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) AvekshaColors.Accent.copy(alpha = 0.08f) else c.surface,
        label = "backgroundColor"
    )
    val iconBgColor by animateColorAsState(
        targetValue = if (isSelected) AvekshaColors.Accent.copy(alpha = 0.12f) else c.surface2,
        label = "iconBgColor"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isSelected) AvekshaColors.Accent else c.textSecondary,
        label = "iconTint"
    )
    val titleColor by animateColorAsState(
        targetValue = if (isSelected) c.textPrimary else c.textSecondary,
        label = "titleColor"
    )

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .border(BorderStroke(2.dp, borderColor), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp)),
        color = backgroundColor,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(iconBgColor)
                        .border(1.dp, borderColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(28.dp)
                    )
                }
                
                Spacer(modifier = Modifier.width(16.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = AvekshaType.title3,
                        color = titleColor,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = AvekshaType.footnote,
                        color = c.textSecondary
                    )
                }

                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = AvekshaColors.Accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            AnimatedVisibility(visible = isSelected) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = c.border)
                    Spacer(modifier = Modifier.height(16.dp))
                    bullets.forEach { bullet ->
                        BulletPoint(text = bullet)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun BulletPoint(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(AvekshaColors.Accent)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = AvekshaType.footnote,
            color = AvekshaTheme.colors.textSecondary
        )
    }
}
