package com.example.smartcctv.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.smartcctv.app.ui.components.AvekshaCard
import com.example.smartcctv.app.ui.components.AvekshaSwitch
import com.example.smartcctv.app.ui.components.pressScale
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType
import com.example.smartcctv.app.ui.viewmodel.AuthViewModel
import com.example.smartcctv.app.ui.viewmodel.SettingsViewModel
import com.example.smartcctv.app.util.ConnectionPreference
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    authViewModel: AuthViewModel,
    themeMode: Int,
    onThemeChange: (Int) -> Unit,
    onLogout: () -> Unit,
    onBack: () -> Unit,
    isBiometricEnabled: Boolean,
    onBiometricToggle: (Boolean) -> Unit,
    deviceSupportsBiometric: Boolean
) {
    val c = AvekshaTheme.colors
    val userEmail = viewModel.userEmail
    val userName = viewModel.userDisplayName
    
    val notifMotion by viewModel.notifMotion.collectAsStateWithLifecycle()
    val notifStream by viewModel.notifStream.collectAsStateWithLifecycle()
    val logoutComplete by viewModel.logoutComplete.collectAsStateWithLifecycle()
    val roomCode by viewModel.roomCode.collectAsStateWithLifecycle()
    
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    
    var showLogoutDialog by remember { mutableStateOf(false) }

    LaunchedEffect(logoutComplete) {
        if (logoutComplete) onLogout()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                        .padding(horizontal = 20.dp)
                        .padding(top = 52.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(32.dp).pressScale()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.textPrimary)
                    }
                }
                Text(
                    text = "Settings",
                    style = AvekshaType.largeTitle,
                    color = c.textPrimary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
            }

            // APPEARANCE
            item { SectionHeader("Appearance") }
            item {
                AvekshaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Theme", style = AvekshaType.callout, color = c.textPrimary)
                        Spacer(modifier = Modifier.height(12.dp))
                        ThemeSegmentedControl(
                            selectedMode = themeMode,
                            onModeSelected = onThemeChange
                        )
                    }
                }
            }

            // ACCOUNT
            item { SectionHeader("Account") }
            item {
                SettingsCard {
                    SettingRow(
                        icon = Icons.Default.Person,
                        label = "Profile",
                        value = userName,
                        trailing = {
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = c.textQuaternary)
                        }
                    )
                    SettingsDivider()
                    SettingRow(
                        icon = Icons.Default.Shield,
                        label = "Encryption",
                        value = "AES-256",
                        valueStyle = AvekshaType.mono,
                        valueColor = c.textPrimary,
                        trailing = null
                    )
                }
            }

            // NOTIFICATIONS
            item { SectionHeader("Notifications") }
            item {
                SettingsCard {
                    SettingRowSwitch(
                        label = "Motion Alerts",
                        subtitle = "Get notified on motion detection",
                        checked = notifMotion,
                        onCheckedChange = viewModel::toggleNotifMotion
                    )
                    SettingsDivider()
                    SettingRowSwitch(
                        label = "Viewer Alerts",
                        subtitle = "When a viewer connects",
                        checked = notifStream,
                        onCheckedChange = viewModel::toggleNotifStream
                    )
                }
            }

            // SECURITY
            item { SectionHeader("Security") }
            item {
                val autoReconnect by ConnectionPreference.autoReconnect(context)
                    .collectAsStateWithLifecycle(initialValue = true)
                
                SettingsCard {
                    SettingRow(
                        label = "Room Code",
                        onClick = {
                            clipboardManager.setText(AnnotatedString(roomCode))
                            scope.launch {
                                snackbarHostState.showSnackbar("Room code copied")
                            }
                        },
                        trailing = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(roomCode, style = AvekshaType.mono, color = c.textTertiary)
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = "Copy",
                                    tint = c.textTertiary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    )
                    SettingsDivider()
                    SettingRowSwitch(
                        label = "Auto-reconnect",
                        subtitle = "Automatically resume last viewer session",
                        checked = autoReconnect,
                        onCheckedChange = { enabled ->
                            scope.launch {
                                ConnectionPreference.setAutoReconnect(context, enabled)
                            }
                        }
                    )
                }
            }

            // BIOMETRIC
            if (deviceSupportsBiometric) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsCard {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    Modifier
                                        .size(32.dp)
                                        .background(
                                            AvekshaColors.Accent.copy(0.1f),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Fingerprint,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = AvekshaColors.Accent
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        "Biometric Login",
                                        style = AvekshaType.callout.copy(
                                            color = c.textPrimary
                                        )
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "Sign in with fingerprint or face",
                                        style = AvekshaType.caption1.copy(
                                            color = c.textSecondary
                                        )
                                    )
                                }
                            }
                            AvekshaSwitch(
                                checked = isBiometricEnabled,
                                onCheckedChange = onBiometricToggle
                            )
                        }

                        if (isBiometricEnabled) {
                            HorizontalDivider(
                                color = c.divider,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = AvekshaColors.Accent
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Biometric login will appear on the sign-in screen after your next login.",
                                    style = AvekshaType.caption1.copy(
                                        color = c.textSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // SIGN OUT
            item {
                Box(modifier = Modifier.padding(20.dp).padding(top = 8.dp)) {
                    val containerColor = if (!AvekshaTheme.isDark) c.surface3 else c.surface
                    OutlinedButton(
                        onClick = { showLogoutDialog = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp).pressScale(),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, c.divider),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = containerColor,
                            contentColor = Color.Red
                        )
                    ) {
                        Text("Sign Out", style = AvekshaType.headline.copy(fontWeight = FontWeight.Bold), color = Color.Red)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(100.dp)) }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = c.surface,
            shape = RoundedCornerShape(20.dp),
            icon = {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(AvekshaColors.DangerLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = AvekshaColors.Danger, modifier = Modifier.size(24.dp))
                }
            },
            title = {
                Text(
                    "Sign out?",
                    style = AvekshaType.title3,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Text(
                    "You'll be asked to verify your identity when you return to Aveksha.",
                    style = AvekshaType.callout,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.logout(authViewModel) },
                    colors = ButtonDefaults.buttonColors(containerColor = AvekshaColors.Danger),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).pressScale(),
                    elevation = ButtonDefaults.buttonElevation(0.dp)
                ) {
                    Text("Sign Out", style = AvekshaType.headline, color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showLogoutDialog = false },
                    border = BorderStroke(1.dp, c.border),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).pressScale()
                ) {
                    Text("Cancel", style = AvekshaType.headline, color = c.textPrimary)
                }
            }
        )
    }
}

@Composable
fun ThemeSegmentedControl(
    selectedMode: Int,
    onModeSelected: (Int) -> Unit
) {
    val c = AvekshaTheme.colors
    val options = listOf("System", "Light", "Dark")
    
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = c.surface2,
        border = BorderStroke(1.dp, c.border)
    ) {
        Row(Modifier.padding(4.dp)) {
            options.forEachIndexed { index, option ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (selectedMode == index) c.surface else Color.Transparent
                        )
                        .pressScale()
                        .clickable { onModeSelected(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(option, style = AvekshaType.subheadline.copy(
                        fontWeight = if (selectedMode == index) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedMode == index) c.textPrimary else c.textTertiary
                    ))
                }
            }
        }
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = AvekshaType.overline,
        color = AvekshaTheme.colors.textTertiary,
        modifier = Modifier.padding(horizontal = 24.dp).padding(top = 24.dp, bottom = 8.dp)
    )
}

@Composable
fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    AvekshaCard(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        content = content
    )
}

@Composable
fun SettingRow(
    icon: ImageVector? = null,
    label: String,
    subtitle: String? = null,
    value: String? = null,
    valueStyle: androidx.compose.ui.text.TextStyle = AvekshaType.callout,
    valueColor: Color = AvekshaTheme.colors.textTertiary,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    val c = AvekshaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.pressScale().clickable(onClick = onClick) else Modifier)
            .padding(16.dp, 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon?.let {
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).background(c.surface2),
                contentAlignment = Alignment.Center
            ) {
                Icon(it, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.textSecondary)
            }
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = AvekshaType.callout, color = c.textPrimary)
            subtitle?.let { Text(it, style = AvekshaType.footnote, color = c.textSecondary) }
        }
        value?.let {
            Text(it, style = valueStyle, color = valueColor, modifier = Modifier.padding(horizontal = 8.dp))
        }
        trailing?.invoke()
    }
}

@Composable
fun SettingRowSwitch(
    label: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = AvekshaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp, 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = AvekshaType.callout, color = c.textPrimary)
            subtitle?.let { Text(it, style = AvekshaType.footnote, color = c.textSecondary) }
        }
        AvekshaSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
fun SettingsDivider() {
    HorizontalDivider(color = AvekshaTheme.colors.divider, modifier = Modifier.padding(horizontal = 16.dp))
}
