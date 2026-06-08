package com.example.smartcctv.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaType
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
  onNavigationReady: (destination: String) -> Unit
) {
  // Animate logo entrance
  var logoVisible by remember { 
    mutableStateOf(false) }
  
  LaunchedEffect(Unit) {
    logoVisible = true
    delay(1800)
    
    // Check auth state SILENTLY — no UI prompts here
    val user = FirebaseAuth.getInstance().currentUser
    if (user != null) {
      // User is logged in — go to home directly
      // Biometric check happens on Login screen
      // if they choose to use it next time
      onNavigationReady("main")
    } else {
      onNavigationReady("login")
    }
  }

  Box(
    Modifier
      .fillMaxSize()
      .background(Color(0xFF000000)),
    contentAlignment = Alignment.Center
  ) {
    AnimatedVisibility(
      visible = logoVisible,
      enter = fadeIn(tween(600)) + scaleIn(
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium
        ),
        initialScale = 0.85f
      )
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Box(
          Modifier
            .size(80.dp)
            .background(
              Color(0xFF1C1C1E),
              RoundedCornerShape(22.dp)
            )
            .border(
              1.dp,
              AvekshaColors.Accent.copy(alpha = 0.3f),
              RoundedCornerShape(22.dp)
            ),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            Icons.Default.Shield,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = AvekshaColors.Accent
          )
        }
        Spacer(Modifier.height(20.dp))
        Text(
          "Aveksha",
          style = AvekshaType.title1.copy(
            color = Color.White
          )
        )
        Spacer(Modifier.height(6.dp))
        Text(
          "Remote Eyes. Real Protection.",
          style = AvekshaType.footnote.copy(
            color = Color.White.copy(alpha = 0.4f)
          )
        )
      }
    }

    // Loading indicator at bottom only
    AnimatedVisibility(
      visible = logoVisible,
      enter = fadeIn(tween(800, delayMillis = 400)),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 72.dp)
    ) {
      LinearProgressIndicator(
        modifier = Modifier
          .width(48.dp)
          .height(2.dp)
          .clip(RoundedCornerShape(1.dp)),
        color = AvekshaColors.Accent,
        trackColor = AvekshaColors.Accent.copy(0.2f)
      )
    }
  }
}
