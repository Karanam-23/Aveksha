package com.example.smartcctv.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType

@Composable
fun ViewerHomeScreen(
    isLoading: Boolean,
    error: String?,
    onConnectToCamera: (roomCode: String) -> Unit,
    onGoToSettings: () -> Unit
) {
    val c = AvekshaTheme.colors
    var code by remember { mutableStateOf(List(6) { "" }) }
    val focusRequesters = remember { List(6) { FocusRequester() } }
    val enteredCode = code.joinToString("")
    val isComplete = enteredCode.length == 6 && code.all { it.isNotEmpty() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(24.dp)
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 52.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "VIEWER MODE",
                    style = AvekshaType.overline,
                    color = AvekshaColors.Accent
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Aveksha",
                    style = AvekshaType.title1,
                    color = c.textPrimary
                )
            }
            IconButton(onClick = onGoToSettings) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = c.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Hero section
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(c.surface, CircleShape)
                    .border(1.dp, c.border, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Monitor,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = AvekshaColors.Accent
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Connect to Camera",
                style = AvekshaType.title2,
                color = c.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Enter the 6-character room code\nfrom the camera device",
                style = AvekshaType.callout,
                color = c.textSecondary,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(40.dp))

        // OTP code input
        Text(
            text = "ROOM CODE",
            style = AvekshaType.overline,
            color = c.textTertiary,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            code.forEachIndexed { index, char ->
                OutlinedTextField(
                    value = char,
                    onValueChange = { new ->
                        if (new.length <= 1) {
                            val updated = code.toMutableList()
                            updated[index] = new.uppercase()
                            code = updated
                            if (new.isNotEmpty() && index < 5) {
                                focusRequesters[index + 1].requestFocus()
                            }
                        }
                    },
                    modifier = Modifier
                        .width(46.dp)
                        .height(58.dp)
                        .padding(horizontal = 2.dp)
                        .focusRequester(focusRequesters[index]),
                    textStyle = AvekshaType.monoLarge.copy(
                        textAlign = TextAlign.Center,
                        color = c.textPrimary
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AvekshaColors.Accent,
                        unfocusedBorderColor = c.border,
                        cursorColor = AvekshaColors.Accent,
                        focusedContainerColor = c.surface,
                        unfocusedContainerColor = c.surface
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = if (index < 5) ImeAction.Next else ImeAction.Done
                    ),
                    shape = RoundedCornerShape(10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Connect button
        Button(
            onClick = { onConnectToCamera(enteredCode) },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(12.dp),
            enabled = isComplete && !isLoading,
            colors = ButtonDefaults.buttonColors(
                containerColor = AvekshaColors.Accent,
                contentColor = Color.White,
                disabledContainerColor = c.surface,
                disabledContentColor = c.textTertiary
            )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Connect to Camera",
                    style = AvekshaType.headline.copy(
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        if (isLoading) {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = AvekshaColors.Accent,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Connecting...",
                    style = AvekshaType.callout,
                    color = c.textSecondary
                )
            }
        }

        if (error != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                color = AvekshaColors.Danger.copy(alpha = 0.1f),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AvekshaColors.Danger.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = AvekshaColors.Danger
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = error,
                        style = AvekshaType.footnote,
                        color = AvekshaColors.Danger
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = c.textTertiary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "End-to-end encrypted connection",
                style = AvekshaType.caption2,
                color = c.textTertiary
            )
        }
    }
}
