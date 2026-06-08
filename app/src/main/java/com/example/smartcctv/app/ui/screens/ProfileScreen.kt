package com.example.smartcctv.app.ui.screens

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.smartcctv.app.ui.components.AvekshaCard
import com.example.smartcctv.app.ui.theme.AvekshaColors
import com.example.smartcctv.app.ui.theme.AvekshaTheme
import com.example.smartcctv.app.ui.theme.AvekshaType
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun ProfileScreen(
  onBack: () -> Unit
) {
  val c = AvekshaTheme.colors
  val auth = FirebaseAuth.getInstance()
  val user = auth.currentUser

  var displayName by remember {
    mutableStateOf(
      user?.displayName
        ?: user?.email?.substringBefore("@")
          ?.replaceFirstChar { it.uppercase() }
        ?: "User"
    )
  }
  var isEditing by remember {
    mutableStateOf(false) }
  var isSaving by remember {
    mutableStateOf(false) }
  var saveMessage by remember {
    mutableStateOf<String?>(null) }

  val snackbarHostState = remember {
    SnackbarHostState() }

  LaunchedEffect(saveMessage) {
    saveMessage?.let {
      snackbarHostState.showSnackbar(it)
      saveMessage = null
    }
  }

  Scaffold(
    containerColor = c.background,
    snackbarHost = {
      SnackbarHost(snackbarHostState)
    }
  ) { padding ->
    LazyColumn(
      Modifier
        .fillMaxSize()
        .padding(padding)
    ) {
      // Header
      item {
        Row(
          Modifier
            .fillMaxWidth()
            .padding(20.dp, 52.dp, 20.dp, 0.dp),
          verticalAlignment =
            Alignment.CenterVertically
        ) {
          IconButton(onClick = onBack) {
            Icon(
              Icons.AutoMirrored.Filled.ArrowBack, null,
              tint = c.textPrimary)
          }
          Text(
            "Profile",
            style = AvekshaType.largeTitle,
            color = c.textPrimary,
            modifier = Modifier.weight(1f)
          )
          if (!isEditing) {
            TextButton(
              onClick = { isEditing = true }
            ) {
              Text(
                "Edit",
                color = AvekshaColors.Accent
              )
            }
          }
        }
      }

      // Avatar + name
      item {
        Column(
          Modifier
            .fillMaxWidth()
            .padding(top = 32.dp),
          horizontalAlignment =
            Alignment.CenterHorizontally
        ) {
          Box(
            Modifier
              .size(88.dp)
              .background(
                AvekshaColors.Accent.copy(0.15f),
                CircleShape
              )
              .border(
                2.dp,
                AvekshaColors.Accent.copy(0.3f),
                CircleShape
              ),
            Alignment.Center
          ) {
            Text(
              displayName.firstOrNull()
                ?.uppercase() ?: "?",
              style = AvekshaType.largeTitle.copy(
                color = AvekshaColors.Accent)
            )
          }

          Spacer(Modifier.height(16.dp))

          if (isEditing) {
            OutlinedTextField(
              value = displayName,
              onValueChange = { displayName = it },
              label = { Text("Display Name") },
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
              singleLine = true,
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor =
                  AvekshaColors.Accent,
                unfocusedBorderColor = c.border,
                focusedLabelColor =
                  AvekshaColors.Accent,
                focusedTextColor = c.textPrimary,
                unfocusedTextColor = c.textPrimary
              )
            )
          } else {
            Text(
              displayName,
              style = AvekshaType.title2,
              color = c.textPrimary
            )
          }

          Spacer(Modifier.height(4.dp))

          Text(
            user?.email ?: "",
            style = AvekshaType.callout,
            color = c.textSecondary
          )
        }
      }

      // Save / Cancel buttons when editing
      if (isEditing) {
        item {
          Row(
            Modifier
              .fillMaxWidth()
              .padding(20.dp, 16.dp),
            horizontalArrangement =
              Arrangement.spacedBy(12.dp)
          ) {
            OutlinedButton(
              onClick = {
                isEditing = false
                // Reset to original
                displayName = user?.displayName
                  ?: user?.email
                    ?.substringBefore("@")
                    ?.replaceFirstChar {
                      it.uppercase() }
                  ?: "User"
              },
              modifier = Modifier.weight(1f),
              border = BorderStroke(
                1.dp, c.border)
            ) {
              Text("Cancel",
                color = c.textSecondary)
            }

            Button(
              onClick = {
                isSaving = true
                val profileUpdates =
                  UserProfileChangeRequest
                    .Builder()
                    .setDisplayName(displayName.trim())
                    .build()
                user?.updateProfile(profileUpdates)
                  ?.addOnSuccessListener {
                    isSaving = false
                    isEditing = false
                    saveMessage = "Profile updated"
                    Log.d("AVEKSHA_PROFILE",
                      "Name updated: $displayName")
                  }
                  ?.addOnFailureListener { e ->
                    isSaving = false
                    saveMessage =
                      "Update failed: ${e.message}"
                  }
              },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.buttonColors(
                containerColor = AvekshaColors.Accent
              ),
              enabled = displayName.isNotBlank() &&
                !isSaving
            ) {
              if (isSaving) {
                CircularProgressIndicator(
                  Modifier.size(18.dp),
                  color = Color.Black,
                  strokeWidth = 2.dp
                )
              } else {
                Text("Save",
                  color = Color.Black)
              }
            }
          }
        }
      }

      // Account info card
      item {
        Spacer(Modifier.height(24.dp))
        AvekshaCard(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
        ) {
          Column(Modifier.padding(16.dp)) {
            ProfileInfoRow(
              "Email", user?.email ?: "—")
            HorizontalDivider(color = c.divider)
            ProfileInfoRow(
              "Account",
              "Free Plan")
            HorizontalDivider(color = c.divider)
            ProfileInfoRow(
              "Member since",
              user?.metadata?.creationTimestamp
                ?.let {
                  SimpleDateFormat(
                    "MMM yyyy",
                    Locale.getDefault()
                  ).format(Date(it))
                } ?: "—"
            )
          }
        }
      }

      item { Spacer(Modifier.height(80.dp)) }
    }
  }
}

@Composable
fun ProfileInfoRow(label: String, value: String) {
  val c = AvekshaTheme.colors
  Row(
    Modifier
      .fillMaxWidth()
      .padding(vertical = 12.dp),
    Arrangement.SpaceBetween,
    Alignment.CenterVertically
  ) {
    Text(label,
      style = AvekshaType.callout,
      color = c.textSecondary)
    Text(value,
      style = AvekshaType.callout.copy(
        fontWeight = FontWeight.Medium),
      color = c.textPrimary)
  }
}
