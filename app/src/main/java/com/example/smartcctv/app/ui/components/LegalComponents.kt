package com.example.smartcctv.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartcctv.app.ui.theme.AvekshaColorScheme
import com.example.smartcctv.app.ui.theme.AvekshaType

@Composable
fun LegalSection(
    title: String,
    body: String,
    colors: AvekshaColorScheme
) {
    Column(Modifier.padding(bottom = 24.dp)) {
        Text(
            title,
            style = AvekshaType.headline.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        )
        Spacer(Modifier.height(8.dp))
        Text(
            body,
            style = AvekshaType.callout.copy(
                color = colors.textSecondary,
                lineHeight = 24.sp
            )
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = colors.divider)
    }
}
