package com.example.smartcctv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.smartcctv.app.ui.components.AvekshaCard
import com.example.smartcctv.app.ui.components.pressScale
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType

@Composable
fun MoreScreen(
    userEmail: String,
    onNavigateToProfile: () -> Unit,
    onNavigateToRecordings: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onSignOut: () -> Unit
) {
    val c = AvekshaTheme.colors

    Scaffold(
        containerColor = c.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item {
                Text(
                    "More",
                    style = AvekshaType.largeTitle,
                    color = c.textPrimary,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 52.dp, bottom = 24.dp)
                )
            }

            // Profile Card
            item {
                AvekshaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    onClick = { onNavigateToProfile() }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(AvekshaColors.Accent.copy(0.1f))
                                .border(1.dp, AvekshaColors.Accent.copy(0.2f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                userEmail.firstOrNull()?.uppercase() ?: "U",
                                style = AvekshaType.title3.copy(fontWeight = FontWeight.Bold),
                                color = AvekshaColors.Accent
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                userEmail.substringBefore("@").replaceFirstChar { it.uppercase() },
                                style = AvekshaType.headline,
                                color = c.textPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                userEmail,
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
            }

            item { Spacer(Modifier.height(24.dp)) }

            // Options Grid
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MoreOption(
                            icon = Icons.Default.VideoLibrary,
                            label = "Recordings",
                            textColor = c.textPrimary,
                            bgColor = AvekshaColors.Accent.copy(0.1f),
                            onClick = onNavigateToRecordings,
                            modifier = Modifier.weight(1f)
                        )
                        MoreOption(
                            icon = Icons.Default.Settings,
                            label = "Settings",
                            textColor = c.textPrimary,
                            bgColor = AvekshaColors.Accent.copy(0.1f),
                            onClick = onNavigateToSettings,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MoreOption(
                            icon = Icons.Default.Info,
                            label = "About",
                            textColor = c.textPrimary,
                            bgColor = AvekshaColors.Accent.copy(0.1f),
                            onClick = onNavigateToAbout,
                            modifier = Modifier.weight(1f)
                        )
                        MoreOption(
                            icon = Icons.Default.HelpOutline,
                            label = "Help",
                            textColor = c.textPrimary,
                            bgColor = AvekshaColors.Accent.copy(0.1f),
                            onClick = {},
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }

            // Trust Badge
            item {
                AvekshaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = AvekshaColors.Success
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Secured by Aveksha",
                                style = AvekshaType.callout.copy(fontWeight = FontWeight.SemiBold),
                                color = c.textPrimary
                            )
                            Text(
                                "AES-256 encryption · End-to-end",
                                style = AvekshaType.monoSmall,
                                color = c.textSecondary
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(24.dp))
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Text(
                        "Sign Out",
                        style = AvekshaType.callout.copy(fontWeight = FontWeight.SemiBold),
                        color = AvekshaColors.Danger
                    )
                }
            }

            item { Spacer(Modifier.height(100.dp)) }
        }
    }
}

@Composable
fun MoreOption(
    icon: ImageVector,
    label: String,
    textColor: Color,
    bgColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AvekshaTheme.colors
    AvekshaCard(
        modifier = modifier,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = AvekshaColors.Accent
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                label,
                style = AvekshaType.callout,
                color = textColor
            )
        }
    }
}
