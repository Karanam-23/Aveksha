package com.example.smartcctv.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.unit.Dp
import com.example.smartcctv.app.ui.components.AvekshaCard
import com.example.smartcctv.app.ui.components.PulsingDot
import com.example.smartcctv.app.ui.components.pressScale
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType
import com.example.smartcctv.app.ui.viewmodel.AlertsViewModel
import com.example.smartcctv.app.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.delay
import java.util.*

@Composable
fun LiveStatusCard(
    isStreaming: Boolean,
    roomCode: String,
    isLoadingCode: Boolean,
    modifier: Modifier = Modifier
) {
    val c = AvekshaTheme.colors

    // Breathing animation — subtle, calm, alive
    val infiniteTransition = rememberInfiniteTransition(
        label = "breathe")
    val breatheAlpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000,
                easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breatheAlpha"
    )

    // Status color
    val statusColor = when {
        isStreaming -> AvekshaColors.Danger
        roomCode.isNotEmpty() -> AvekshaColors.Success
        else -> AvekshaColors.Warning
    }

    val statusText = when {
        isStreaming -> "Streaming live"
        roomCode.isNotEmpty() -> "System armed"
        else -> "Setting up"
    }

    val statusDetail = when {
        isStreaming -> "Live feed active · Viewer monitoring"
        roomCode.isNotEmpty() ->
            "No motion detected · All secure"
        else -> "Generating secure room code..."
    }

    AvekshaCard(modifier = modifier) {
        Column(Modifier.padding(20.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Animated status dot with outer ring
                    Box(
                        Modifier.size(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Outer breathing ring
                        Box(
                            Modifier
                                .size(40.dp)
                                .background(
                                    statusColor.copy(
                                        alpha = 0.12f * breatheAlpha),
                                    CircleShape
                                )
                        )
                        // Middle ring
                        Box(
                            Modifier
                                .size(26.dp)
                                .background(
                                    statusColor.copy(alpha = 0.2f),
                                    CircleShape
                                )
                        )
                        // Inner solid dot
                        Box(
                            Modifier
                                .size(12.dp)
                                .background(statusColor, CircleShape)
                        )
                    }
                    Column {
                        Text(
                            statusText,
                            style = AvekshaType.title3.copy(color = c.textPrimary)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            statusDetail,
                            style = AvekshaType.footnote.copy(
                                color = c.textSecondary)
                        )
                    }
                }
                // Status badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp,
                        statusColor.copy(alpha = 0.3f))
                ) {
                    Text(
                        if (isStreaming) "LIVE"
                        else if (roomCode.isNotEmpty()) "ARMED"
                        else "SETUP",
                        style = AvekshaType.monoSmall.copy(
                            color = statusColor),
                        modifier = Modifier.padding(
                            horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = c.divider)
            Spacer(Modifier.height(16.dp))

            // Stats row with real data
            Row(Modifier.fillMaxWidth()) {
                StatusStat(
                    "Camera",
                    if (roomCode.isNotEmpty()) "Ready" else "—",
                    Icons.Default.Videocam,
                    Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .width(1.dp)
                        .height(32.dp)
                        .background(c.divider)
                )
                StatusStat(
                    "Room Code",
                    if (isLoadingCode) "Loading"
                    else roomCode.ifEmpty { "—" },
                    Icons.Default.VpnKey,
                    Modifier.weight(1f),
                    valueStyle = if (roomCode.isNotEmpty())
                        AvekshaType.monoSmall else AvekshaType.caption1
                )
                Box(
                    Modifier
                        .width(1.dp)
                        .height(32.dp)
                        .background(c.divider)
                )
                StatusStat(
                    "Encrypted",
                    "AES-256",
                    Icons.Default.Lock,
                    Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun HomeScreen(
    userEmail: String,
    onNavigateToCamera: (roomCode: String) -> Unit,
    onNavigateToViewer: () -> Unit,
    onNavigateToViewerStream: (roomCode: String) -> Unit,
    onSignOut: () -> Unit,
    onReconnectToLast: () -> Unit = {},
    onCopyCode: (String) -> Unit = {},
    onSeeAllActivity: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(),
    alertsViewModel: AlertsViewModel
) {
    val context = LocalContext.current
    val c = AvekshaTheme.colors
    val roomCode by viewModel.roomCode.collectAsStateWithLifecycle()
    val isLoadingCode by viewModel.isLoadingCode.collectAsStateWithLifecycle()
    val firstName = viewModel.userFirstName

    val lastRoomCode by viewModel.lastRoomCode.collectAsStateWithLifecycle()
    val lastConnectedTime by viewModel.lastConnectedTime.collectAsStateWithLifecycle()

    val recentAlerts by alertsViewModel.alerts.collectAsStateWithLifecycle()
    val isAlertsLoading by alertsViewModel.isLoading.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.loadConnectionData(context)
    }

    var contentVisible by remember {
        mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(100)
        contentVisible = true
    }

    val timeOfDay = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
        in 0..11 -> "morning"
        in 12..16 -> "afternoon"
        else -> "evening"
    }

    // val recentAlerts = emptyList<AlertMock>()

    Scaffold(
        containerColor = c.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // TOP BAR
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 56.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Good $timeOfDay,",
                            style = AvekshaType.callout,
                            color = c.textSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = firstName,
                            style = AvekshaType.title1,
                            color = c.textPrimary
                        )
                    }
                        // Avatar circle
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .pressScale()
                            .clip(CircleShape)
                            .background(AvekshaColors.Accent.copy(0.1f))
                            .clickable { /* onOpenProfile */ }
                            .padding(1.dp)
                            .background(Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Transparent,
                            shape = CircleShape,
                            border = androidx.compose.foundation.BorderStroke(1.dp, AvekshaColors.Accent.copy(0.2f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = firstName.firstOrNull()?.uppercase() ?: "A",
                                    style = AvekshaType.callout.copy(fontWeight = FontWeight.Bold),
                                    color = AvekshaColors.Accent
                                )
                            }
                        }
                    }
                }
            }

            // SECURITY STATUS CARD
            item {
                AnimatedVisibility(
                    visible = contentVisible,
                    enter = fadeIn(tween(400)) +
                            slideInVertically(tween(400)) { it / 8 }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                        LiveStatusCard(
                            isStreaming = false, // TODO: Get real streaming state
                            roomCode = roomCode,
                            isLoadingCode = isLoadingCode,
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        if (lastRoomCode.isNotEmpty() &&
                            lastRoomCode.uppercase() != roomCode.uppercase()) {
                            Spacer(Modifier.height(8.dp))
                            SectionHeader(
                                title = "Last Connected"
                            )
                            Spacer(Modifier.height(8.dp))

                            AvekshaCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                onClick = onReconnectToLast
                            ) {
                                Row(
                                    Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier
                                            .size(48.dp)
                                            .background(
                                                AvekshaColors.Accent.copy(0.1f),
                                                RoundedCornerShape(12.dp)
                                            )
                                            .border(
                                                1.dp,
                                                AvekshaColors.Accent.copy(0.2f),
                                                RoundedCornerShape(12.dp)
                                            ),
                                        Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Monitor,
                                            null,
                                            Modifier.size(24.dp),
                                            tint = AvekshaColors.Accent
                                        )
                                    }

                                    Spacer(Modifier.width(14.dp))

                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "Room $lastRoomCode",
                                            style = AvekshaType.headline.copy(color = c.textPrimary)
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            "Last active: ${viewModel.formatLastSeen(lastConnectedTime)}",
                                            style = AvekshaType.footnote.copy(color = c.textSecondary)
                                        )
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = AvekshaColors.Accent,
                                            modifier = Modifier.clickable {
                                                onReconnectToLast()
                                            }
                                        ) {
                                            Text(
                                                "Connect",
                                                style = AvekshaType.caption1.copy(
                                                    color = Color.Black,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                modifier = Modifier.padding(
                                                    horizontal = 12.dp,
                                                    vertical = 6.dp
                                                )
                                            )
                                        }
                                        Text(
                                            "Clear",
                                            style = AvekshaType.caption2.copy(color = c.textTertiary),
                                            modifier = Modifier.clickable {
                                                viewModel.clearLastConnection(context)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }

            // QUICK ACTIONS SECTION
            item {
                var actionsVisible by remember {
                    mutableStateOf(false) }
                LaunchedEffect(contentVisible) {
                    if (contentVisible) {
                        delay(150)
                        actionsVisible = true
                    }
                }
                AnimatedVisibility(
                    visible = actionsVisible,
                    enter = fadeIn(tween(350)) +
                            slideInVertically(tween(350)) { it / 8 }
                ) {
                    Column {
                        SectionHeader("Quick Actions")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Camera Mode card
                            AvekshaCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .pressScale(),
                                onClick = {
                                    if (roomCode.isNotEmpty()) onNavigateToCamera(roomCode)
                                }
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(AvekshaColors.Accent.copy(0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Videocam,
                                            contentDescription = null,
                                            modifier = Modifier.size(22.dp),
                                            tint = AvekshaColors.Accent
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Camera",
                                        style = AvekshaType.headline,
                                        color = c.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Stream from\nthis device",
                                        style = AvekshaType.caption1,
                                        color = c.textSecondary,
                                        lineHeight = 16.sp
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    if (isLoadingCode) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            color = AvekshaColors.Accent,
                                            strokeWidth = 1.5.dp
                                        )
                                    } else {
                                        Text(
                                            text = roomCode,
                                            style = AvekshaType.mono.copy(fontSize = 12.sp),
                                            color = AvekshaColors.Accent
                                        )
                                    }
                                }
                            }

                            // Viewer Mode card
                            AvekshaCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .pressScale(),
                                onClick = { onNavigateToViewer() }
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(AvekshaColors.Success.copy(0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Monitor,
                                            contentDescription = null,
                                            modifier = Modifier.size(22.dp),
                                            tint = AvekshaColors.Success
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Viewer",
                                        style = AvekshaType.headline,
                                        color = c.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Monitor a\ncamera remotely",
                                        style = AvekshaType.caption1,
                                        color = c.textSecondary,
                                        lineHeight = 16.sp
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Enter code →",
                                        style = AvekshaType.caption1.copy(fontWeight = FontWeight.SemiBold),
                                        color = AvekshaColors.Success
                                    )
                                }
                            }
                        }
                    }
                }

                var activityVisible by remember {
                    mutableStateOf(false) }
                LaunchedEffect(actionsVisible) {
                    if (actionsVisible) {
                        delay(120)
                        activityVisible = true
                    }
                }
                AnimatedVisibility(
                    visible = activityVisible,
                    enter = fadeIn(tween(300)) +
                            slideInVertically(tween(300)) { it / 8 }
                ) {
                    Column {
                        SectionHeader(
                            title = "Recent Activity",
                            action = "See all",
                            onAction = onSeeAllActivity
                        )
                        AvekshaCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                if (isAlertsLoading && recentAlerts.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(60.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            color = AvekshaColors.Accent,
                                            strokeWidth = 2.dp
                                        )
                                    }
                                } else if (recentAlerts.isEmpty()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(c.surface2),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Outlined.NotificationsNone,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = c.textTertiary
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = "No activity yet",
                                                style = AvekshaType.callout,
                                                color = c.textPrimary
                                            )
                                            Text(
                                                text = "Motion events will appear here",
                                                style = AvekshaType.footnote,
                                                color = c.textSecondary
                                            )
                                        }
                                    }
                                } else {
                                    recentAlerts.take(5).forEachIndexed { i, alert ->
                                        ActivityRow(alert)
                                        if (i < recentAlerts.take(5).size - 1) {
                                            HorizontalDivider(color = c.divider, modifier = Modifier.padding(vertical = 4.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(100.dp)) }
        }
    }
}

@Composable
fun StatusStat(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    valueStyle: TextStyle = AvekshaType.caption1
) {
    val c = AvekshaTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = c.textTertiary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = valueStyle.copy(fontWeight = FontWeight.SemiBold),
            color = c.textPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = AvekshaType.caption2,
            color = c.textTertiary
        )
    }
}

@Composable
fun ActivityRow(alert: AlertsViewModel.MotionAlertItem) {
    val c = AvekshaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(AvekshaColors.DangerLight),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.MotionPhotosAuto,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = AvekshaColors.Danger
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = alert.primaryLabel,
                style = AvekshaType.callout,
                color = c.textPrimary
            )
            Text(
                text = "${alert.formattedTime} · Room ${alert.roomCode}",
                style = AvekshaType.footnote,
                color = c.textSecondary
            )
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = c.textTertiary
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    action: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = AvekshaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = AvekshaType.overline,
            color = c.textTertiary
        )
        action?.let {
            Text(
                text = it,
                style = AvekshaType.footnote.copy(fontWeight = FontWeight.Medium),
                color = AvekshaColors.Accent,
                modifier = Modifier
                    .pressScale()
                    .clickable { onAction?.invoke() }
            )
        }
    }
}


// data class AlertMock(val formattedTime: String)
