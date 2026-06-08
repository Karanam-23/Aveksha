package com.example.smartcctv.app.ui.theme

import androidx.compose.ui.graphics.Color

// Design decision: One accent color. Used sparingly.
// No neon. No gradients on UI elements.
// Depth comes from layered surfaces, not glows.

object AvekshaColors {

  // === LIGHT THEME ===
  val LightBackground     = Color(0xFFEEEEF3) // slightly deeper gray
  val LightSurface        = Color(0xFFFFFFFF) // pure white cards
  val LightSurface2       = Color(0xFFF2F2F7) // for inner elements
  val LightSurface3       = Color(0xFFE5E5EA) // for chips, pills
  val LightSurfaceVariant = Color(0xFFE0E0E0)
  val LightBorder         = Color(0xFFD1D1D6) // visible border
  val LightBorderStrong   = Color(0xFFAEAEB2) // for focused states
  val LightDivider        = Color(0xFFE5E5EA)

  val LightTextPrimary    = Color(0xFF1C1C1E)
  val LightTextSecondary  = Color(0xFF6C6C70)
  val LightTextTertiary   = Color(0xFFAEAEB2)
  val LightTextQuaternary = Color(0xFFC7C7CC)

  // === DARK THEME ===
  val DarkBackground      = Color(0xFF000000)
  val DarkSurface         = Color(0xFF1C1C1E)
  val DarkSurface2        = Color(0xFF2C2C2E)
  val DarkSurface3        = Color(0xFF3A3A3C)
  val DarkSurfaceVariant  = Color(0xFF3A3A3A)
  val DarkBorder          = Color(0xFF38383A)
  val DarkBorderStrong    = Color(0xFF48484A)
  val DarkDivider         = Color(0xFF38383A)

  val DarkTextPrimary     = Color(0xFFF2F2F7)
  val DarkTextSecondary   = Color(0xFF8E8E93)
  val DarkTextTertiary    = Color(0xFF48484A)
  val DarkTextQuaternary  = Color(0xFF3A3A3C)

  // === SEMANTIC — same in both themes ===
  val Accent              = Color(0xFF0A7CFF)
  val AccentLight         = Color(0xFFE8F2FF)
  val AccentDark          = Color(0xFF0056CC)

  val Success             = Color(0xFF34C759)
  val SuccessLight        = Color(0xFFE8F8EE)
  val SuccessDark         = Color(0xFF248A3D)

  val Warning             = Color(0xFFFF9F0A)
  val WarningLight        = Color(0xFFFFF3E0)

  val Danger              = Color(0xFFFF3B30)
  val DangerLight         = Color(0xFFFFEBEA)
  val DangerDark          = Color(0xFFD70015)

  val LiveRed             = Color(0xFFFF3B30)
  val Online              = Color(0xFF34C759)
  val Offline             = Color(0xFF8E8E93)
  val Connecting          = Color(0xFFFF9F0A)

  // Overlay
  val ScrimDark           = Color(0xCC000000)
  val ScrimLight          = Color(0x80000000)
  val ScrimMid            = Color(0x99000000)
}
