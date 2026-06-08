package com.example.smartcctv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MotionPhotosAuto
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.smartcctv.app.ui.components.AvekshaCard
import com.example.smartcctv.app.ui.components.pressScale
import com.example.smartcctv.app.ui.components.shimmerEffect
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType
import com.example.smartcctv.app.ui.viewmodel.AlertsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    viewModel: AlertsViewModel = viewModel(),
    onAlertTap: (AlertsViewModel.MotionAlertItem) -> Unit
) {
    val c = AvekshaTheme.colors
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    var selectedFilter by remember { mutableStateOf("All") }

    Scaffold(
        containerColor = c.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 52.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Activity",
                        style = AvekshaType.largeTitle,
                        color = c.textPrimary
                    )
                    if (alerts.isNotEmpty()) {
                        TextButton(
                            onClick = { viewModel.clearAll() },
                            modifier = Modifier.pressScale()
                        ) {
                            Text(
                                "Clear all",
                                style = AvekshaType.footnote,
                                color = AvekshaColors.Danger
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All", "Today").forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            modifier = Modifier.pressScale(),
                            label = { Text(filter, style = AvekshaType.footnote) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AvekshaColors.Accent.copy(alpha = 0.1f),
                                selectedLabelColor = AvekshaColors.Accent,
                                containerColor = c.surface,
                                labelColor = c.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedFilter == filter,
                                selectedBorderColor = AvekshaColors.Accent.copy(0.3f),
                                borderColor = c.border
                            ),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }
            }

            if (isLoading) {
                // Shimmer placeholders
                items(5) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp)
                            .height(72.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .shimmerEffect(c.isDark)
                    )
                }
            } else if (alerts.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 80.dp, bottom = 48.dp, start = 48.dp, end = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(c.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.NotificationsNone,
                                contentDescription = null,
                                modifier = Modifier.size(30.dp),
                                tint = c.textTertiary
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "No activity yet",
                            style = AvekshaType.title3,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Motion events from your camera\nwill appear here",
                            style = AvekshaType.callout,
                            color = c.textTertiary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                val filteredAlerts = when (selectedFilter) {
                    "Today" -> alerts.filter { it.dateGroup == "TODAY" }
                    else -> alerts
                }

                filteredAlerts.groupBy { it.dateGroup }.forEach { (dateGroup, groupAlerts) ->
                    item {
                        Text(
                            dateGroup.uppercase(),
                            style = AvekshaType.overline,
                            color = c.textTertiary,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp)
                        )
                    }

                    item {
                        AvekshaCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        ) {
                            Column {
                                groupAlerts.forEachIndexed { i, alert ->
                                    AlertRow(alert = alert, c = c, onClick = { onAlertTap(alert) })
                                    if (i < groupAlerts.size - 1) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                            color = c.divider
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(100.dp)) }
        }
    }
}

@Composable
fun AlertRow(
    alert: AlertsViewModel.MotionAlertItem, 
    c: com.example.smartcctv.app.ui.theme.AvekshaColorScheme,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(AvekshaColors.Danger.copy(0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.MotionPhotosAuto,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = AvekshaColors.Danger
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                alert.primaryLabel,
                style = AvekshaType.callout.copy(fontWeight = FontWeight.SemiBold),
                color = c.textPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                alert.formattedTime,
                style = AvekshaType.monoSmall,
                color = c.textSecondary
            )
        }
        Text(
            "${alert.confidencePercent}%",
            style = AvekshaType.monoSmall,
            color = if (alert.confidencePercent > 80) AvekshaColors.Success else AvekshaColors.Accent
        )
    }
}
