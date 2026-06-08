package com.example.smartcctv.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.platform.LocalContext
import com.example.smartcctv.app.ui.navigation.AppNavigation
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.ThemePreference
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

  private val navigateTo = mutableStateOf<String?>(null)
  private val roomCodeArg = mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    WindowCompat.setDecorFitsSystemWindows(
      window, false)
    
    createNotificationChannel()
    handleIntent(intent)
    requestNotificationPermission()
    
    setContent {
      val context = LocalContext.current
      val themeMode by ThemePreference
        .getTheme(context)
        .collectAsStateWithLifecycle(
          initialValue = 0)
      
      val isDark = when (themeMode) {
        1 -> false  // light
        2 -> true   // dark
        else -> isSystemInDarkTheme() // system
      }
      
      AvekshaTheme(isDark = isDark) {
        AppNavigation(
          themeMode = themeMode,
          onThemeChange = { mode ->
            lifecycleScope.launch {
              ThemePreference.setTheme(
                context, mode)
            }
          },
          initialNavigateTo = navigateTo.value,
          initialRoomCode = roomCodeArg.value,
          onNavigated = {
            navigateTo.value = null
            roomCodeArg.value = null
          }
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleIntent(intent)
  }

  private fun handleIntent(intent: Intent?) {
    intent?.let {
      if (it.hasExtra("navigate_to")) {
        val nav = it.getStringExtra("navigate_to")
        val room = it.getStringExtra("room_code") ?: it.getStringExtra("roomCode")
        
        android.util.Log.d("AVEKSHA_FCM", "[MAIN] Handling intent: nav=$nav, room=$room")
        navigateTo.value = nav
        roomCodeArg.value = room
      }
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        "motion_alerts",
        "Motion Alerts",
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = "Alerts when a person is detected"
        enableLights(true)
        lightColor = Color.RED
        enableVibration(true)
        vibrationPattern = longArrayOf(0, 500, 200, 500)
        setShowBadge(true)
      }
      val manager = getSystemService(NotificationManager::class.java)
      manager.createNotificationChannel(channel)
    }
  }

  private fun requestNotificationPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (ContextCompat.checkSelfPermission(
          this,
          Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED
      ) {
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
      }
    }
  }
}
