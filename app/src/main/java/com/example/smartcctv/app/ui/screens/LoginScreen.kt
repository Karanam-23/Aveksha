package com.example.smartcctv.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType
import kotlinx.coroutines.delay

@Composable
fun LoginScreen(
    email: String,
    password: String,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSignIn: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onNavigateToRegister: () -> Unit,
    isLoading: Boolean,
    errorMessage: String?,
    onErrorShown: () -> Unit,
    showBiometricOption: Boolean = false,
    onBiometricLogin: () -> Unit = {},
    biometricError: String? = null,
    biometricFailed: Boolean = false,
    onBiometricErrorDismissed: () -> Unit = {}
) {
    val c = AvekshaTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }
    var showPass by remember { mutableStateOf(false) }

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onErrorShown()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = c.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(60.dp))

            // Brand mark
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(AvekshaColors.Accent, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Shield,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Aveksha",
                    style = AvekshaType.headline,
                    color = c.textPrimary
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Headline
            Text(
                text = "Sign in to\nyour account",
                style = AvekshaType.title2,
                color = c.textPrimary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Monitor your space from anywhere.",
                style = AvekshaType.callout,
                color = c.textSecondary
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Email field label
            Text(
                text = "Email",
                style = AvekshaType.footnote,
                color = c.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = email,
                onValueChange = onEmailChange,
                shape = RoundedCornerShape(12.dp),
                textStyle = AvekshaType.callout,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AvekshaColors.Accent,
                    unfocusedBorderColor = c.border,
                    focusedContainerColor = c.surface,
                    unfocusedContainerColor = c.surface,
                    cursorColor = AvekshaColors.Accent,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                ),
                leadingIcon = { Icon(Icons.Outlined.Email, null, modifier = Modifier.size(18.dp)) },
                placeholder = { Text("you@example.com", style = AvekshaType.callout) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Password field
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "Password",
                    style = AvekshaType.footnote,
                    color = c.textSecondary
                )
                Text(
                    text = "Forgot password?",
                    style = AvekshaType.footnote,
                    color = AvekshaColors.Accent,
                    modifier = Modifier.clickable { /* Handle forgot password */ }
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = password,
                onValueChange = onPasswordChange,
                shape = RoundedCornerShape(12.dp),
                textStyle = AvekshaType.callout,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AvekshaColors.Accent,
                    unfocusedBorderColor = c.border,
                    focusedContainerColor = c.surface,
                    unfocusedContainerColor = c.surface
                ),
                visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                leadingIcon = { Icon(Icons.Outlined.Lock, null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    IconButton(onClick = { showPass = !showPass }) {
                        Icon(
                            imageVector = if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = c.textTertiary
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Sign in button
            Button(
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AvekshaColors.Accent),
                elevation = ButtonDefaults.buttonElevation(0.dp),
                onClick = onSignIn
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text(
                        text = "Sign In",
                        style = AvekshaType.headline,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Divider
            Row(verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = c.divider)
                Text(
                    text = " or ",
                    style = AvekshaType.footnote,
                    color = c.textTertiary,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = c.divider)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Google button
            OutlinedButton(
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, c.border),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = c.surface),
                onClick = onGoogleSignIn
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AccountCircle, null, modifier = Modifier.size(20.dp), tint = c.textSecondary)
                    Text(
                        text = "Continue with Google",
                        style = AvekshaType.callout,
                        color = c.textPrimary
                    )
                }
            }

            if (showBiometricOption) {
                Spacer(Modifier.height(20.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    HorizontalDivider(
                        Modifier.weight(1f),
                        color = c.divider
                    )
                    Text(
                        "  or  ",
                        style = AvekshaType.footnote.copy(
                            color = c.textTertiary
                        )
                    )
                    HorizontalDivider(
                        Modifier.weight(1f),
                        color = c.divider
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Biometric button with press feedback
                var biometricButtonPressed by remember {
                    mutableStateOf(false) }
                val biometricButtonScale by animateFloatAsState(
                    targetValue = if (biometricButtonPressed)
                        0.96f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "biometricScale"
                )

                OutlinedButton(
                    onClick = {
                        biometricButtonPressed = true
                        onBiometricLogin()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .graphicsLayer(
                            scaleX = biometricButtonScale,
                            scaleY = biometricButtonScale
                        ),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        when {
                            biometricFailed ->
                                AvekshaColors.Danger.copy(alpha = 0.6f)
                            else ->
                                AvekshaColors.Accent.copy(alpha = 0.4f)
                        }
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = when {
                            biometricFailed ->
                                AvekshaColors.Danger.copy(alpha = 0.05f)
                            else ->
                                AvekshaColors.Accent.copy(alpha = 0.05f)
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = when {
                            biometricFailed -> AvekshaColors.Danger
                            else -> AvekshaColors.Accent
                        }
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = when {
                            biometricFailed -> "Try again"
                            else -> "Sign in with Biometrics"
                        },
                        style = AvekshaType.callout.copy(
                            fontWeight = FontWeight.Medium,
                            color = when {
                                biometricFailed -> AvekshaColors.Danger
                                else -> AvekshaColors.Accent
                            }
                        )
                    )
                }

                // Reset button pressed state
                LaunchedEffect(biometricButtonPressed) {
                    if (biometricButtonPressed) {
                        delay(200)
                        biometricButtonPressed = false
                    }
                }

                // Error message
                val displayError = biometricError
                    ?: if (biometricFailed)
                        "Fingerprint not recognized. Try again."
                    else null

                displayError?.let { error ->
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = if (biometricFailed)
                                AvekshaColors.Warning
                            else AvekshaColors.Danger
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            error,
                            style = AvekshaType.caption1.copy(
                                color = if (biometricFailed)
                                    AvekshaColors.Warning
                                else AvekshaColors.Danger
                            )
                        )
                    }
                    LaunchedEffect(error) {
                        delay(4000)
                        onBiometricErrorDismissed()
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Register link
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 40.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Don't have an account? ",
                    style = AvekshaType.callout,
                    color = c.textSecondary
                )
                Text(
                    text = "Create one",
                    style = AvekshaType.callout.copy(fontWeight = FontWeight.SemiBold),
                    color = AvekshaColors.Accent,
                    modifier = Modifier.clickable { onNavigateToRegister() }
                )
            }
        }
    }
}
