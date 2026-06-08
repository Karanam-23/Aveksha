package com.example.smartcctv.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.example.smartcctv.app.ui.components.AvekshaCard
import com.example.smartcctv.app.ui.components.SectionHeader
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType

@Composable
fun AboutScreen(
  onBack: () -> Unit,
  onPrivacyPolicy: () -> Unit,
  onTerms: () -> Unit
) {
  val c = AvekshaTheme.colors
  val context = LocalContext.current
  val uriHandler = LocalUriHandler.current

  Scaffold(
    containerColor = c.background
  ) { padding ->
    LazyColumn(
      Modifier
        .fillMaxSize()
        .padding(padding),
      contentPadding = PaddingValues(
        top = 52.dp, bottom = 80.dp)
    ) {
      // Header
      item {
        Row(
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp,
              vertical = 8.dp),
          verticalAlignment =
            Alignment.CenterVertically
        ) {
          IconButton(onClick = onBack) {
            Icon(
              Icons.AutoMirrored.Filled.ArrowBack, null,
              tint = c.textPrimary)
          }
          Text(
            "About",
            style = AvekshaType.largeTitle,
            color = c.textPrimary
          )
        }
      }

      // App identity
      item {
        Column(
          Modifier
            .fillMaxWidth()
            .padding(top = 24.dp, bottom = 32.dp),
          horizontalAlignment =
            Alignment.CenterHorizontally
        ) {
          Box(
            Modifier
              .size(80.dp)
              .background(
                AvekshaColors.Accent.copy(0.1f),
                RoundedCornerShape(22.dp)
              )
              .border(
                1.dp,
                AvekshaColors.Accent.copy(0.25f),
                RoundedCornerShape(22.dp)
              ),
            Alignment.Center
          ) {
            Icon(
              Icons.Default.Shield,
              null,
              Modifier.size(40.dp),
              tint = AvekshaColors.Accent
            )
          }
          Spacer(Modifier.height(16.dp))
          Text(
            "Aveksha",
            style = AvekshaType.title1,
            color = c.textPrimary
          )
          Spacer(Modifier.height(4.dp))
          Text(
            "Remote Eyes. Real Protection.",
            style = AvekshaType.callout,
            color = c.textSecondary
          )
          Spacer(Modifier.height(8.dp))
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = c.surface2,
            border = BorderStroke(1.dp, c.border)
          ) {
            Text(
              "Version 1.0.0",
              style = AvekshaType.caption1.copy(
                color = c.textTertiary),
              modifier = Modifier.padding(
                horizontal = 12.dp, vertical = 6.dp)
            )
          }
        }
      }

      // Support section
      item {
        SectionHeader("SUPPORT")
        AvekshaCard(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
        ) {
          Column {
            AboutRow(
              icon = Icons.Default.Feedback,
              title = "Send Feedback",
              subtitle = "Help us improve Aveksha",
              onClick = {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                  data = Uri.parse("mailto:")
                  putExtra(Intent.EXTRA_EMAIL, arrayOf("support@aveksha.app"))
                  putExtra(Intent.EXTRA_SUBJECT, "Aveksha Feedback")
                }
                try {
                  context.startActivity(intent)
                } catch (e: Exception) {
                  Log.e("AVEKSHA_ABOUT", "No email app found")
                }
              }
            )
            HorizontalDivider(color = c.divider)
            AboutRow(
              icon = Icons.Default.Email,
              title = "Contact Support",
              subtitle = "support@aveksha.app",
              onClick = {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                  data = Uri.parse("mailto:support@aveksha.app")
                  putExtra(Intent.EXTRA_SUBJECT, "Aveksha Support Request")
                }
                try {
                  context.startActivity(intent)
                } catch (e: Exception) {
                  Log.e("AVEKSHA_ABOUT", "No email app found")
                }
              }
            )
            HorizontalDivider(color = c.divider)
            AboutRow(
              icon = Icons.Default.StarRate,
              title = "Rate Aveksha",
              subtitle = "Share your experience",
              onClick = {
                val packageName = context.packageName
                try {
                  uriHandler.openUri("market://details?id=$packageName")
                } catch (e: Exception) {
                  uriHandler.openUri("https://play.google.com/store/apps/details?id=$packageName")
                }
              }
            )
            HorizontalDivider(color = c.divider)
            AboutRow(
              icon = Icons.Default.Share,
              title = "Share with Friends",
              subtitle = "Recommend Aveksha",
              onClick = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, "Check out Aveksha — a smart surveillance app: https://aveksha.app")
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Aveksha"))
              }
            )
          }
        }
      }

      // Legal section
      item {
        Spacer(Modifier.height(24.dp))
        SectionHeader("LEGAL")
        AvekshaCard(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
        ) {
          Column {
            AboutRow(
              icon = Icons.Default.PrivacyTip,
              title = "Privacy Policy",
              onClick = onPrivacyPolicy
            )
            HorizontalDivider(color = c.divider)
            AboutRow(
              icon = Icons.Default.Gavel,
              title = "Terms of Service",
              onClick = onTerms
            )
          }
        }
      }

      // App info — minimal, clean
      item {
        Spacer(Modifier.height(32.dp))
        Column(
          Modifier.fillMaxWidth(),
          horizontalAlignment =
            Alignment.CenterHorizontally
        ) {
          Text(
            "© 2026 Aveksha",
            style = AvekshaType.caption1,
            color = c.textTertiary
          )
          Spacer(Modifier.height(4.dp))
          Text(
            "Made with care for your security",
            style = AvekshaType.caption2,
            color = c.textTertiary
          )
        }
      }
    }
  }
}

@Composable
fun AboutRow(
  icon: ImageVector,
  title: String,
  subtitle: String? = null,
  onClick: () -> Unit
) {
  val c = AvekshaTheme.colors
  Row(
    Modifier
      .fillMaxWidth()
      .clickable { onClick() }
      .padding(16.dp, 14.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      Modifier
        .size(36.dp)
        .background(c.surface2, CircleShape),
      Alignment.Center
    ) {
      Icon(icon, null,
        Modifier.size(18.dp),
        tint = AvekshaColors.Accent)
    }
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
      Text(title,
        style = AvekshaType.callout,
        color = c.textPrimary)
      subtitle?.let {
        Text(it,
          style = AvekshaType.caption1,
          color = c.textSecondary)
      }
    }
    Icon(
      Icons.Default.ChevronRight, null,
      Modifier.size(16.dp),
      tint = c.textTertiary)
  }
}
