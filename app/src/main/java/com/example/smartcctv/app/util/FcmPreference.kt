package com.example.smartcctv.app.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.fcmDataStore: DataStore<Preferences> by preferencesDataStore(name = "fcm_prefs")

object FcmPreference {
    private val FCM_TOKEN = stringPreferencesKey("fcm_token")

    suspend fun saveToken(context: Context, token: String) {
        context.fcmDataStore.edit { preferences ->
            preferences[FCM_TOKEN] = token
        }
    }

    suspend fun getToken(context: Context): String? {
        return try {
            context.fcmDataStore.data.map { preferences ->
                preferences[FCM_TOKEN]
            }.first()
        } catch (e: IOException) {
            null
        }
    }
}
