package com.example.smartcctv.app.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.smartcctv.app.ui.components.AvekshaCard
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType
import com.example.smartcctv.app.ui.viewmodel.AlertsViewModel

@Composable
fun AlertDetailScreen(
    alert: AlertsViewModel.MotionAlertItem?,
    onBack: () -> Unit
) {
    val c = AvekshaTheme.colors

    Scaffold(
        containerColor = c.background
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp, 52.dp, 20.dp, 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Default.ArrowBack, null,
                        tint = c.textPrimary
                    )
                }
                Text(
                    "Motion Event",
                    style = AvekshaType.title2,
                    color = c.textPrimary
                )
            }

            if (alert == null) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(color = AvekshaColors.Accent)
                }
                return@Scaffold
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Snapshot image
                item {
                    val bitmap = alert.snapshotBase64?.let {
                        try {
                            val bytes = Base64.decode(it, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        } catch (e: Exception) {
                            null
                        }
                    }

                    AvekshaCard {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(12.dp, 12.dp, 0.dp, 0.dp))
                                .background(c.surface2)
                        ) {
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "Motion snapshot",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Column(
                                    Modifier.fillMaxSize(),
                                    Arrangement.Center,
                                    Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.ImageNotSupported,
                                        null,
                                        Modifier.size(40.dp),
                                        tint = c.textTertiary
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "No snapshot available",
                                        style = AvekshaType.caption1,
                                        color = c.textTertiary
                                    )
                                }
                            }
                        }
                    }
                }

                // Metadata
                item {
                    AvekshaCard {
                        Column(Modifier.padding(16.dp)) {
                            DetailRow("Detection", alert.primaryLabel)
                            DetailRow("Time", alert.formattedTime)
                            DetailRow("Confidence", "${alert.confidencePercent}%")
                            DetailRow("Room", alert.roomCode.ifBlank { "—" })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    val c = AvekshaTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = AvekshaType.callout,
            color = c.textSecondary
        )
        Text(
            value,
            style = AvekshaType.callout.copy(fontWeight = FontWeight.Medium),
            color = c.textPrimary
        )
    }
    HorizontalDivider(color = c.divider)
}
