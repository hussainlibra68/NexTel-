package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.calibrationStore: DataStore<Preferences> by preferencesDataStore(name = "nexvue_calibration")

data class DeviceCalibrationState(
    val mmPerPixelAtRefDistance: Double = 0.145,
    val referenceCardCalibrated: Boolean = false,
    val externalMacroAccessory: Boolean = false,
    val workingDistanceCm: Int = 35,
    val deviceModelLabel: String = android.os.Build.MODEL ?: "Android Device",
    val lastCalibratedEpochMs: Long = 0L
)

class CalibrationDataStore(context: Context) {
    private val store = context.applicationContext.calibrationStore

    private object Keys {
        val MM_PER_PX = doublePreferencesKey("mm_per_px")
        val CARD_CALIBRATED = booleanPreferencesKey("card_calibrated")
        val EXTERNAL_MACRO = booleanPreferencesKey("external_macro")
        val WORKING_DIST_CM = longPreferencesKey("working_dist_cm")
        val LAST_CALIBRATED_MS = longPreferencesKey("last_calibrated_ms")
        val DEVICE_MODEL = stringPreferencesKey("device_model")
    }

    val calibrationFlow: Flow<DeviceCalibrationState> = store.data.map { prefs ->
        DeviceCalibrationState(
            mmPerPixelAtRefDistance = prefs[Keys.MM_PER_PX] ?: 0.145,
            referenceCardCalibrated = prefs[Keys.CARD_CALIBRATED] ?: false,
            externalMacroAccessory = prefs[Keys.EXTERNAL_MACRO] ?: false,
            workingDistanceCm = (prefs[Keys.WORKING_DIST_CM] ?: 35L).toInt(),
            deviceModelLabel = prefs[Keys.DEVICE_MODEL] ?: (android.os.Build.MODEL ?: "Android Device"),
            lastCalibratedEpochMs = prefs[Keys.LAST_CALIBRATED_MS] ?: 0L
        )
    }

    suspend fun saveReferenceCardCalibration(
        mmPerPixel: Double,
        workingDistanceCm: Int,
        externalMacro: Boolean
    ) {
        store.edit { prefs ->
            prefs[Keys.MM_PER_PX] = mmPerPixel.coerceIn(0.02, 1.0)
            prefs[Keys.CARD_CALIBRATED] = true
            prefs[Keys.EXTERNAL_MACRO] = externalMacro
            prefs[Keys.WORKING_DIST_CM] = workingDistanceCm.toLong()
            prefs[Keys.LAST_CALIBRATED_MS] = System.currentTimeMillis()
            prefs[Keys.DEVICE_MODEL] = android.os.Build.MODEL ?: "Android Device"
        }
    }

    suspend fun setExternalMacroAccessory(enabled: Boolean) {
        store.edit { prefs ->
            prefs[Keys.EXTERNAL_MACRO] = enabled
        }
    }

    suspend fun resetCalibration() {
        store.edit { prefs ->
            prefs.clear()
        }
    }
}
