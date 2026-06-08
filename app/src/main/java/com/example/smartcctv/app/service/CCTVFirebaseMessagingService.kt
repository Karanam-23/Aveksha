package com.example.smartcctv.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.smartcctv.app.MainActivity
import com.example.smartcctv.app.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.launch

class CCTVFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("AVEKSHA_FCM", "New FCM Token: $token")
        
        // Save token to DataStore
        kotlinx.coroutines.MainScope().launch {
            com.example.smartcctv.app.util.FcmPreference.saveToken(applicationContext, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        Log.d("AVEKSHA_FCM_SERVICE", "Message received on THIS device")
        Log.d("AVEKSHA_FCM_SERVICE", "From: ${message.from}")
        Log.d("AVEKSHA_FCM_SERVICE", "Notification: ${message.notification?.title} / ${message.notification?.body}")
        Log.d("AVEKSHA_FCM_SERVICE", "Data: ${message.data}")

        val type = message.data["type"]
        val title = message.notification?.title
            ?: message.data["title"]
            ?: "Motion Detected"
        val body = message.notification?.body
            ?: message.data["body"]
            ?: "Motion at your camera"
        val roomCode = message.data["roomCode"] ?: ""

        if (type == "motion_alert") {
            showNotification(title, body, roomCode)
        } else {
            // General notification handling
            showNotification(title, body, roomCode)
        }
    }

    private fun showNotification(
        title: String,
        body: String,
        roomCode: String
    ) {
        Log.d("AVEKSHA_FCM", "[FCM-RECEIVE] Showing notification for room: $roomCode")

        val channelId = "motion_alerts"
        createChannelIfNeeded(channelId)

        // Deep link intent to viewer screen
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("navigate_to", "main?roomCode=$roomCode")
            putExtra("room_code", roomCode)
        }

        val pendingIntent = PendingIntent.getActivity(
            this, System.currentTimeMillis().toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val notifId = System.currentTimeMillis().toInt()

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(this).notify(notifId, notification)
            Log.d("AVEKSHA_FCM", "[FCM-RECEIVE] Notification shown: $notifId")
        } else {
            Log.e("AVEKSHA_FCM", "[FCM-RECEIVE] POST_NOTIFICATIONS not granted!")
        }
    }

    private fun createChannelIfNeeded(channelId: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Motion Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Aveksha motion detection alerts"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500)
                setShowBadge(true)
                enableLights(true)
                lightColor = Color.RED
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }
}
