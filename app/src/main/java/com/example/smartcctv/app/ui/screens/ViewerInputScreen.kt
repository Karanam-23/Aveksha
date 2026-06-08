package com.example.smartcctv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.smartcctv.app.ui.components.pressScale
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType

@Composable
fun ViewerInputScreen(
    onJoinRoom: (String) -> Unit,
    onBack: () -> Unit,
    isLoading: Boolean = false,
    error: String? = null,
    onClearError: () -> Unit = {}
) {
    val c = AvekshaTheme.colors
    var codeChars by remember { mutableStateOf(List(6) { "" }) }
    val focusRequesters = remember { List(6) { FocusRequester() } }
    val keyboardController = LocalSoftwareKeyboardController.current

    val enteredCode = codeChars.joinToString("")
    val isComplete = enteredCode.length == 6 && codeChars.all { it.isNotEmpty() }
    
    val snackbarHostState = remember { SnackbarHostState() }
    
    LaunchedEffect(error) {
        error?.let {
            snackbarHostState.showSnackbar(it)
            onClearError()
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
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.pressScale()) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = c.textPrimary
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(32.dp))

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(AvekshaTheme.colors.surface3.copy(0.3f))
                    .border(1.dp, AvekshaTheme.colors.border.copy(0.2f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Monitor,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = AvekshaTheme.colors.textPrimary // Or Accent if we want it to pop
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Connect to Camera",
                style = AvekshaType.title2,
                color = c.textPrimary
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Enter the 6-character code from\nthe camera device",
                style = AvekshaType.callout.copy(fontFamily = FontFamily.Default),
                color = c.textSecondary
            )

            Spacer(modifier = Modifier.height(40.dp))

            Text(
                text = "ROOM CODE",
                style = AvekshaType.overline.copy(fontFamily = FontFamily.Default),
                color = c.textTertiary
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Optional: load last room code
            LaunchedEffect(Unit) {
                // If we want to pre-fill the boxes with last code
                // we'd need to convert the string back to List(6)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                codeChars.forEachIndexed { index, char ->
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surface)
                            .border(
                                width = if (char.isNotEmpty()) 1.5.dp else 1.dp,
                                color = if (char.isNotEmpty()) AvekshaTheme.colors.textPrimary else c.border,
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicTextField(
                            value = char,
                            onValueChange = { new ->
                                if (new.length <= 1) {
                                    val updated = codeChars.toMutableList()
                                    updated[index] = new.uppercase()
                                    codeChars = updated
                                    if (new.isNotEmpty() && index < 5) {
                                        focusRequesters[index + 1].requestFocus()
                                    } else if (new.isEmpty() && index > 0) {
                                        focusRequesters[index - 1].requestFocus()
                                    }
                                }
                            },
                            modifier = Modifier
                                .focusRequester(focusRequesters[index]),
                            textStyle = AvekshaType.monoLarge.copy(
                                color = c.textPrimary,
                                textAlign = TextAlign.Center
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = if (index < 5) ImeAction.Next else ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { keyboardController?.hide() }
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = { onJoinRoom(enteredCode) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .pressScale(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isComplete) AvekshaTheme.colors.textPrimary else c.surface3,
                    contentColor = if (isComplete) Color.White else c.textTertiary,
                    disabledContainerColor = c.surface3,
                    disabledContentColor = c.textTertiary
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp),
                enabled = isComplete && !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = if (isComplete) Color.White else c.textTertiary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Connect",
                        style = AvekshaType.headline.copy(
                            fontFamily = FontFamily.Default,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = c.textTertiary
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Encrypted connection",
                    style = AvekshaType.caption1.copy(fontFamily = FontFamily.Default),
                    color = c.textTertiary
                )
            }
        }
    }
}

// BasicTextField helper for OTP to avoid the full OutlinedTextField chrome
@Composable
fun BasicTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    textStyle: androidx.compose.ui.text.TextStyle = androidx.compose.ui.text.TextStyle.Default,
    singleLine: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = textStyle,
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        cursorBrush = androidx.compose.ui.graphics.SolidColor(AvekshaTheme.colors.textPrimary)
    )
}
