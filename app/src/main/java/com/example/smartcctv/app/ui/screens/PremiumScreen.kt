package com.example.smartcctv.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType

@Composable
fun PremiumScreen() {
    val c = AvekshaTheme.colors
    Scaffold(
        containerColor = c.background
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(top = 52.dp, bottom = 20.dp)
            ) {
                Text(
                    text = "Premium",
                    style = AvekshaType.largeTitle,
                    color = c.textPrimary
                )
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Coming soon",
                    style = AvekshaType.callout.copy(fontFamily = FontFamily.Default),
                    color = c.textSecondary
                )
            }
        }
    }
}
