package com.example.smartcctv.app.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.ui.draw.shadow
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType

enum class ButtonVariant {
    Primary,  // NeonGreen bg, black text
    Ghost,    // transparent, border, white text
    Danger    // AlertRed dim bg, red text/border
}

// Primary action button
@Composable
fun AvekshaButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  isLoading: Boolean = false,
  icon: ImageVector? = null,
  variant: ButtonVariant = ButtonVariant.Primary
) {
  val bgColor = when {
    !enabled -> AvekshaTheme.colors.surface3
    variant == ButtonVariant.Primary -> 
      AvekshaColors.Accent
    variant == ButtonVariant.Ghost -> 
      Color.Transparent
    variant == ButtonVariant.Danger -> 
      AvekshaColors.Danger.copy(alpha = 0.1f)
    else -> AvekshaColors.Accent
  }
  val textColor = when {
    !enabled -> AvekshaTheme.colors.textTertiary
    variant == ButtonVariant.Primary -> 
      Color.White
    variant == ButtonVariant.Ghost -> 
      AvekshaTheme.colors.textPrimary
    variant == ButtonVariant.Danger -> 
      AvekshaColors.Danger
    else -> Color.White
  }
  val borderColor = when (variant) {
    ButtonVariant.Ghost -> AvekshaTheme.colors.border
    ButtonVariant.Danger -> 
      AvekshaColors.Danger.copy(alpha = 0.4f)
    else -> Color.Transparent
  }

  Box(
    modifier = modifier
      .height(52.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(bgColor)
      .border(1.dp, borderColor, 
        RoundedCornerShape(14.dp))
      .clickable(enabled = enabled && !isLoading,
        onClick = onClick),
    contentAlignment = Alignment.Center
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        color = if (variant == ButtonVariant.Primary)
          Color.White else AvekshaColors.Accent,
        strokeWidth = 2.dp
      )
    } else {
      Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
      ) {
        icon?.let {
          Icon(it, null,
            Modifier.size(18.dp),
            tint = textColor)
          Spacer(Modifier.width(8.dp))
        }
        Text(text,
          style = AvekshaType.headline.copy(
            color = textColor))
      }
    }
  }
}

// Status badge/chip
@Composable
fun StatusChip(
  text: String,
  color: Color,
  modifier: Modifier = Modifier,
  isPulsing: Boolean = false
) {
  val bgColor = color.copy(alpha = 0.15f)
  val borderColor = color.copy(alpha = 0.4f)
  
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = bgColor,
    border = BorderStroke(1.dp, borderColor)
  ) {
    Row(
      modifier = Modifier.padding(
        horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      if (isPulsing) {
        PulsingDot(color = color, size = 6.dp)
      } else {
        Box(Modifier.size(6.dp)
          .background(color, CircleShape))
      }
      Text(text,
        style = AvekshaType.mono.copy(
          color = color,
          fontSize = 10.sp))
    }
  }
}

// Pulsing dot animation
@Composable
fun PulsingDot(
  color: Color,
  modifier: Modifier = Modifier,
  size: Dp = 8.dp
) {
  val infiniteTransition = 
    rememberInfiniteTransition(label = "pulse")
  val scale by infiniteTransition.animateFloat(
    initialValue = 1f,
    targetValue = 1.6f,
    animationSpec = infiniteRepeatable(
      animation = tween(800, 
        easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "scale"
  )
  val alpha by infiniteTransition.animateFloat(
    initialValue = 1f,
    targetValue = 0.3f,
    animationSpec = infiniteRepeatable(
      animation = tween(800,
        easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "alpha"
  )
  Box(modifier = modifier.size(size),
    contentAlignment = Alignment.Center) {
    Box(Modifier
      .size(size)
      .graphicsLayer(scaleX = scale, scaleY = scale,
        alpha = alpha * 0.4f)
      .background(color, CircleShape))
    Box(Modifier.size(size * 0.6f)
      .background(color, CircleShape))
  }
}

// Section header
@Composable
fun SectionHeader(
  title: String,
  action: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier.fillMaxWidth()
      .padding(horizontal = 20.dp,
        vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(title.uppercase(),
      style = AvekshaType.overline.copy(
        color = AvekshaTheme.colors.textTertiary,
        letterSpacing = 1.2.sp))
    action?.let {
      Text(it,
        style = AvekshaType.subheadline.copy(
          color = AvekshaColors.Accent),
        modifier = Modifier.clickable { 
          onAction?.invoke() })
    }
  }
}

// Empty state
@Composable
fun AvekshaEmptyState(
  icon: ImageVector,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  actionText: String? = null,
  onAction: (() -> Unit)? = null
) {
  Column(
    modifier = modifier.padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Box(
      Modifier.size(72.dp)
        .background(AvekshaTheme.colors.surface2, CircleShape)
        .border(1.dp, AvekshaTheme.colors.border, CircleShape),
      contentAlignment = Alignment.Center
    ) {
      Icon(icon, null,
        Modifier.size(32.dp),
        tint = AvekshaTheme.colors.textTertiary)
    }
    Spacer(Modifier.height(20.dp))
    Text(title,
      style = AvekshaType.title2.copy(
        color = AvekshaTheme.colors.textSecondary),
      textAlign = TextAlign.Center)
    Spacer(Modifier.height(8.dp))
    Text(subtitle,
      style = AvekshaType.body.copy(
        color = AvekshaTheme.colors.textTertiary),
      textAlign = TextAlign.Center)
    actionText?.let {
      Spacer(Modifier.height(24.dp))
      AvekshaButton(
        text = it,
        onClick = { onAction?.invoke() },
        variant = ButtonVariant.Ghost,
        modifier = Modifier.width(200.dp)
      )
    }
  }
}

// Card container
@Composable
fun AvekshaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = AvekshaTheme.colors

    Surface(
        modifier = modifier
            .then(
                if (c.cardShadowAlpha > 0f)
                    Modifier.shadow(
                        elevation = c.cardElevation,
                        shape = RoundedCornerShape(16.dp),
                        ambientColor = Color.Black.copy(alpha = c.cardShadowAlpha),
                        spotColor = Color.Black.copy(alpha = c.cardShadowAlpha)
                    )
                else Modifier
            )
            .then(
                if (onClick != null)
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = AvekshaTheme.colors.textPrimary.copy(alpha = 0.1f))
                    ) { onClick() }
                else Modifier
            ),
        shape = RoundedCornerShape(16.dp),
        color = c.surface,
        border = if (c.isDark) BorderStroke(1.dp, c.border) else null
    ) {
        Column(content = content)
    }
}

@Composable
fun AvekshaSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = AvekshaTheme.colors.accent,      // #0A7CFF
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = AvekshaTheme.colors.surfaceVariant,
            uncheckedBorderColor = AvekshaTheme.colors.outline
        )
    )
}

