package com.example.smartcctv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartcctv.app.ui.components.AvekshaCard
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType

data class FeatureCard(
    val icon: ImageVector,
    val title: String,
    val description: String,
    val color: Color,
    val isAvailable: Boolean = true
)

@Composable
fun ExploreScreen() {
    val features = listOf(
        FeatureCard(
            Icons.Default.Psychology,
            "AI Motion Detection",
            "Intelligent detection using ML Kit",
            AvekshaColors.Accent
        ),
        FeatureCard(
            Icons.Default.QrCode,
            "QR Pairing",
            "Scan to connect devices instantly",
            AvekshaColors.Accent,
            isAvailable = false
        ),
        FeatureCard(
            Icons.Default.Group,
            "Trust Circle",
            "Share access with family members",
            AvekshaColors.Warning,
            isAvailable = false
        ),
        FeatureCard(
            Icons.Default.Nightlight,
            "Night Mode",
            "Enhanced visibility in low light",
            AvekshaColors.Accent,
            isAvailable = false
        ),
        FeatureCard(
            Icons.Default.Cloud,
            "Cloud Backup",
            "Auto-upload incident recordings",
            AvekshaColors.Accent,
            isAvailable = false
        ),
        FeatureCard(
            Icons.Default.Notifications,
            "Smart Alerts",
            "Instant push notifications",
            AvekshaColors.Danger
        )
    )

    val c = AvekshaTheme.colors

    Scaffold(
        containerColor = c.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 52.dp, bottom = 8.dp)
            ) {
                Text(
                    text = "EXPLORE",
                    style = AvekshaType.overline,
                    color = AvekshaColors.Accent
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Smart Features",
                    style = AvekshaType.largeTitle,
                    color = c.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Discover what Aveksha can do",
                    style = AvekshaType.callout,
                    color = c.textSecondary
                )
            }

            // Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(features) { feature ->
                    AvekshaCard(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(feature.color.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = feature.icon,
                                        contentDescription = null,
                                        tint = feature.color,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (!feature.isAvailable) {
                                    Surface(
                                        color = c.surface2,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "SOON",
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            style = AvekshaType.monoSmall,
                                            color = c.textTertiary
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = feature.title,
                                style = AvekshaType.headline,
                                color = c.textPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = feature.description,
                                style = AvekshaType.footnote,
                                color = c.textSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}
