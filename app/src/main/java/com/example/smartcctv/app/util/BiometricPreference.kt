package com.example.smartcctv.app.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.biometricDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aveksha_biometric"
)

object BiometricPreference {

  private val BIOMETRIC_ENABLED =
    booleanPreferencesKey("biometric_enabled")

  // Whether user has previously logged in
  // (needed to show biometric option on login screen)
  private val HAS_LOGGED_IN_BEFORE =
    booleanPreferencesKey("has_logged_in")

  fun isBiometricEnabled(
    context: Context
  ): Flow<Boolean> =
    context.biometricDataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { it[BIOMETRIC_ENABLED] ?: false }

  fun hasLoggedInBefore(
    context: Context
  ): Flow<Boolean> =
    context.biometricDataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { it[HAS_LOGGED_IN_BEFORE] ?: false }

  suspend fun setBiometricEnabled(
    context: Context,
    enabled: Boolean
  ) {
    context.biometricDataStore.edit {
      it[BIOMETRIC_ENABLED] = enabled
    }
  }

  suspend fun markLoggedInBefore(
    context: Context
  ) {
    context.biometricDataStore.edit {
      it[HAS_LOGGED_IN_BEFORE] = true
    }
  }

  suspend fun clearAll(context: Context) {
    context.biometricDataStore.edit { it.clear() }
  }
}
