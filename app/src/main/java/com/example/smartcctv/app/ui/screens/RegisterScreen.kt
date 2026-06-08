package com.example.smartcctv.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType

@Composable
fun RegisterScreen(
    email: String,
    password: String,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onRegister: (name: String, confirm: String) -> Unit,
    onNavigateToLogin: () -> Unit,
    isLoading: Boolean,
    errorMessage: String?,
    onErrorShown: () -> Unit
) {
    val c = AvekshaTheme.colors
    var fullName by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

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
            Spacer(modifier = Modifier.height(52.dp))

            IconButton(
                onClick = onNavigateToLogin,
                modifier = Modifier.offset(x = (-12).dp)
            ) {
                Icon(
                    Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = c.textPrimary
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Create\nyour account",
                style = AvekshaType.largeTitle,
                color = c.textPrimary
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Join Aveksha and secure your space.",
                style = AvekshaType.callout,
                color = c.textSecondary
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Name field
            FieldLabel("Full Name")
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = avekshaTextFieldColors(),
                placeholder = { Text("John Doe") },
                leadingIcon = { Icon(Icons.Outlined.Person, null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Email field
            FieldLabel("Email")
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = email,
                onValueChange = onEmailChange,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = avekshaTextFieldColors(),
                placeholder = { Text("you@example.com") },
                leadingIcon = { Icon(Icons.Outlined.Email, null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Password field
            FieldLabel("Password")
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = password,
                onValueChange = onPasswordChange,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                shape = RoundedCornerShape(12.dp),
                colors = avekshaTextFieldColors(),
                leadingIcon = { Icon(Icons.Outlined.Lock, null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = c.textTertiary
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next)
            )

            // Password strength
            Spacer(modifier = Modifier.height(8.dp))
            val strength = when {
                password.isEmpty() -> 0
                password.length >= 8 && password.any { it.isDigit() } && password.any { !it.isLetterOrDigit() } -> 3
                password.length >= 6 && password.any { it.isDigit() } -> 2
                password.length >= 4 -> 1
                else -> 1
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                repeat(3) { i ->
                    val color = if (i < strength) when (strength) {
                        1 -> AvekshaColors.Danger
                        2 -> AvekshaColors.Warning
                        else -> AvekshaColors.Success
                    } else c.surface3

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(animateColorAsState(color, tween(250)).value)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            if (password.isNotEmpty()) {
                Text(
                    text = when (strength) {
                        1 -> "Weak — add numbers and symbols"
                        2 -> "Medium — add a symbol"
                        else -> "Strong"
                    },
                    style = AvekshaType.caption1,
                    color = when (strength) {
                        1 -> AvekshaColors.Danger
                        2 -> AvekshaColors.Warning
                        else -> AvekshaColors.Success
                    },
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Confirm Password field
            FieldLabel("Confirm Password")
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                shape = RoundedCornerShape(12.dp),
                colors = avekshaTextFieldColors(),
                leadingIcon = { Icon(Icons.Outlined.Lock, null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                        Icon(
                            imageVector = if (confirmPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = c.textTertiary
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AvekshaColors.Accent),
                elevation = ButtonDefaults.buttonElevation(0.dp),
                onClick = { onRegister(fullName, confirmPassword) }
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Create Account",
                        style = AvekshaType.headline,
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 40.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Already have an account? ",
                    style = AvekshaType.callout,
                    color = c.textSecondary
                )
                Text(
                    text = "Sign in",
                    style = AvekshaType.callout.copy(fontWeight = FontWeight.SemiBold),
                    color = AvekshaColors.Accent,
                    modifier = Modifier.clickable { onNavigateToLogin() }
                )
            }
        }
    }
}

@Composable
fun FieldLabel(text: String) {
    Text(
        text = text,
        style = AvekshaType.footnote.copy(fontWeight = FontWeight.Medium),
        color = AvekshaTheme.colors.textSecondary
    )
}

@Composable
fun avekshaTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AvekshaColors.Accent,
    unfocusedBorderColor = AvekshaTheme.colors.border,
    focusedContainerColor = AvekshaTheme.colors.surface,
    unfocusedContainerColor = AvekshaTheme.colors.surface,
    cursorColor = AvekshaColors.Accent,
    focusedTextColor = AvekshaTheme.colors.textPrimary,
    unfocusedTextColor = AvekshaTheme.colors.textPrimary,
    focusedLeadingIconColor = AvekshaColors.Accent,
    unfocusedLeadingIconColor = AvekshaTheme.colors.textTertiary,
    focusedPlaceholderColor = AvekshaTheme.colors.textTertiary,
    unfocusedPlaceholderColor = AvekshaTheme.colors.textTertiary
)
