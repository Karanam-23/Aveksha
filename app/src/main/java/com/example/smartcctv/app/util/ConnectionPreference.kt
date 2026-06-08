package com.example.smartcctv.app.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.connectionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aveksha_connection"
)

object ConnectionPreference {

  private val LAST_ROOM_CODE =
    stringPreferencesKey("last_room_code")
  private val LAST_ROLE =
    stringPreferencesKey("last_role")
  private val LAST_CONNECTED_TIME =
    longPreferencesKey("last_connected_time")
  private val AUTO_RECONNECT =
    booleanPreferencesKey("auto_reconnect")

  fun lastRoomCode(context: Context): Flow<String> =
    context.connectionDataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { it[LAST_ROOM_CODE] ?: "" }

  fun lastRole(context: Context): Flow<String> =
    context.connectionDataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { it[LAST_ROLE] ?: "" }

  fun lastConnectedTime(context: Context): Flow<Long> =
    context.connectionDataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { it[LAST_CONNECTED_TIME] ?: 0L }

  fun autoReconnect(context: Context): Flow<Boolean> =
    context.connectionDataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { it[AUTO_RECONNECT] ?: true }

  suspend fun saveConnection(
    context: Context,
    roomCode: String,
    role: String
  ) {
    context.connectionDataStore.edit {
      it[LAST_ROOM_CODE] = roomCode.uppercase()
      it[LAST_ROLE] = role
      it[LAST_CONNECTED_TIME] =
        System.currentTimeMillis()
    }
  }

  suspend fun clearConnection(context: Context) {
    context.connectionDataStore.edit {
      it.remove(LAST_ROOM_CODE)
      it.remove(LAST_ROLE)
      it.remove(LAST_CONNECTED_TIME)
    }
  }

  suspend fun setAutoReconnect(
    context: Context,
    enabled: Boolean
  ) {
    context.connectionDataStore.edit {
      it[AUTO_RECONNECT] = enabled
    }
  }
}
