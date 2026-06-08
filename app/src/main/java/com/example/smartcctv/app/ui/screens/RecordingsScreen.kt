package com.example.smartcctv.app.ui.screens

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.smartcctv.app.ui.components.AvekshaCard
import com.example.smartcctv.app.ui.components.pressScale
import com.example.smartcctv.app.ui.components.shimmerEffect
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaColorScheme
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType
import com.example.smartcctv.app.ui.viewmodel.RecordingsViewModel

@Composable
fun RecordingsScreen(
    viewModel: RecordingsViewModel = viewModel(),
    onBack: () -> Unit
) {
    val c = AvekshaTheme.colors
    val records by viewModel.records.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    var selectedRecord by remember { mutableStateOf<RecordingsViewModel.MotionRecord?>(null) }
    var recordToDelete by remember { mutableStateOf<RecordingsViewModel.MotionRecord?>(null) }

    // Handle error - do NOT navigate away
    LaunchedEffect(error) {
        error?.let {
            Log.e("AVEKSHA_REC_SCREEN", "Error state: $it")
        }
    }

    Scaffold(
        containerColor = c.background
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 52.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.pressScale()) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = c.textPrimary
                    )
                }
                Text(
                    "Recordings",
                    style = AvekshaType.largeTitle,
                    color = c.textPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Content
            when {
                isLoading -> {
                    LazyColumn {
                        items(4) { ShimmerRecordingCard(c) }
                    }
                }

                error != null -> {
                    Box(
                        Modifier.fillMaxSize(),
                        Alignment.Center
                    ) {
                        Column(
                            Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.ErrorOutline,
                                null,
                                Modifier.size(48.dp),
                                tint = c.textTertiary
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                error!!,
                                style = AvekshaType.callout,
                                color = c.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            OutlinedButton(
                                onClick = { viewModel.loadRecords() }
                            ) {
                                Text("Try Again")
                            }
                        }
                    }
                }

                records.isEmpty() -> {
                    Box(
                        Modifier.fillMaxSize(),
                        Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(c.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.VideoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                    tint = c.textTertiary
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "No recordings yet",
                                style = AvekshaType.title3,
                                color = c.textSecondary
                            )
                            Text(
                                "Motion events will appear here",
                                style = AvekshaType.callout,
                                color = c.textTertiary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = records,
                            key = { it.id }
                        ) { record ->
                            RecordingCard(
                                record = record,
                                onView = { selectedRecord = record },
                                onDelete = { recordToDelete = record }
                            )
                        }
                    }
                }
            }
        }
    }

    // Fullscreen Snapshot/Video Dialog
    selectedRecord?.let { record ->
        Dialog(
            onDismissRequest = { selectedRecord = null }
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
            ) {
                if (record.videoPath != null) {
                    VideoPlayer(record.videoPath)
                } else {
                    record.snapshotBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Motion snapshot",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } ?: Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "No snapshot available",
                            style = AvekshaType.callout,
                            color = Color.White.copy(0.6f)
                        )
                    }
                }

                // Close button
                IconButton(
                    onClick = { selectedRecord = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .background(
                                Color.Black.copy(0.6f), CircleShape
                            )
                    ) {
                        Icon(
                            Icons.Default.Close, null,
                            Modifier.padding(6.dp).align(Alignment.Center),
                            tint = Color.White
                        )
                    }
                }

                // Metadata at bottom
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(0.8f)
                                )
                            )
                        )
                        .padding(12.dp)
                ) {
                    Column {
                        Text(
                            record.formattedTime,
                            style = AvekshaType.callout,
                            color = Color.White
                        )
                        Text(
                            "Confidence: ${record.confidencePercent}%" +
                                    (if (record.videoPath != null) " • Video Available" else ""),
                            style = AvekshaType.caption1,
                            color = Color.White.copy(0.7f)
                        )
                    }
                }
            }
        }
    }

    // Delete Confirmation Dialog
    recordToDelete?.let { record ->
        AlertDialog(
            containerColor = c.surface,
            shape = RoundedCornerShape(20.dp),
            onDismissRequest = { recordToDelete = null },
            title = {
                Text(
                    "Delete this event?",
                    style = AvekshaType.title3,
                    color = c.textPrimary
                )
            },
            text = {
                Text(
                    "This motion event will be permanently removed.",
                    style = AvekshaType.callout,
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteRecord(record.id)
                    recordToDelete = null
                }) {
                    Text(
                        "Delete",
                        style = AvekshaType.headline,
                        color = AvekshaColors.Danger
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { recordToDelete = null }) {
                    Text(
                        "Cancel",
                        style = AvekshaType.headline,
                        color = AvekshaColors.Accent
                    )
                }
            }
        )
    }
}

@Composable
fun RecordingCard(
    record: RecordingsViewModel.MotionRecord,
    onView: () -> Unit,
    onDelete: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val c = AvekshaTheme.colors
    AvekshaCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp),
        onClick = onView
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            // Thumbnail
            Box(
                Modifier
                    .size(72.dp, 54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.surface2)
            ) {
                record.snapshotBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } ?: Icon(
                    Icons.Default.MotionPhotosAuto,
                    null,
                    Modifier.size(24.dp).align(Alignment.Center),
                    tint = c.textTertiary
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    record.labels.firstOrNull()
                        ?.replaceFirstChar { it.uppercase() }
                        ?: "Motion Detected",
                    style = AvekshaType.callout.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = c.textPrimary
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    record.formattedTime,
                    style = AvekshaType.caption1,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = AvekshaColors.Danger.copy(0.1f)
                ) {
                    Text(
                        "${record.confidencePercent}% confidence",
                        style = AvekshaType.caption2.copy(
                            color = AvekshaColors.Danger
                        ),
                        modifier = Modifier.padding(
                            horizontal = 6.dp, vertical = 2.dp
                        )
                    )
                }
            }

            Column {
                IconButton(onClick = {
                    if (record.videoPath != null) {
                        try {
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                val file = java.io.File(record.videoPath)
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    file
                                )
                                setDataAndType(uri, "video/mp4")
                                flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                            }
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Log.e("AVEKSHA_REC", "Failed to play video: ${e.message}")
                            onView()
                        }
                    } else {
                        onView()
                    }
                }) {
                    Icon(
                        if (record.videoPath != null) Icons.Default.PlayArrow else Icons.Default.Visibility,
                        null,
                        tint = AvekshaColors.Accent
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete, null,
                        tint = c.textTertiary
                    )
                }
            }
        }
    }
}

@Composable
fun VideoPlayer(videoPath: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(videoPath))
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    AndroidView(
        factory = {
            PlayerView(it).apply {
                player = exoPlayer
                useController = true
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun ShimmerRecordingCard(c: AvekshaColorScheme) {
    AvekshaCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(72.dp, 54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .shimmerEffect()
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(Modifier.size(100.dp, 14.dp).shimmerEffect())
                Spacer(Modifier.height(8.dp))
                Box(Modifier.size(60.dp, 10.dp).shimmerEffect())
            }
        }
    }
}
