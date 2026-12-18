package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "monitor_settings")

data class MonitorSettings(
  val keepScreenOn: Boolean = true,
  val motionAlertSound: Boolean = true,
  val autoSnapshotOnMotion: Boolean = true,
  val motionSensitivity: Float = 0.65f,
  val showOsdOverlay: Boolean = true,
  val darkTheme: Boolean = true,
  val quadLayout: Boolean = true,
)

class MonitorPreferencesRepository(private val context: Context) {

  private object Keys {
    val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    val MOTION_ALERT_SOUND = booleanPreferencesKey("motion_alert_sound")
    val AUTO_SNAPSHOT_ON_MOTION = booleanPreferencesKey("auto_snapshot_on_motion")
    val MOTION_SENSITIVITY = floatPreferencesKey("motion_sensitivity")
    val SHOW_OSD_OVERLAY = booleanPreferencesKey("show_osd_overlay")
    val DARK_THEME = booleanPreferencesKey("dark_theme")
    val QUAD_LAYOUT = booleanPreferencesKey("quad_layout")
  }

  val settingsFlow: Flow<MonitorSettings> = context.dataStore.data.map { prefs ->
    MonitorSettings(
      keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
      motionAlertSound = prefs[Keys.MOTION_ALERT_SOUND] ?: true,
      autoSnapshotOnMotion = prefs[Keys.AUTO_SNAPSHOT_ON_MOTION] ?: true,
      motionSensitivity = prefs[Keys.MOTION_SENSITIVITY] ?: 0.65f,
      showOsdOverlay = prefs[Keys.SHOW_OSD_OVERLAY] ?: true,
      darkTheme = prefs[Keys.DARK_THEME] ?: true,
      quadLayout = prefs[Keys.QUAD_LAYOUT] ?: true,
    )
  }

  suspend fun setKeepScreenOn(enabled: Boolean) {
    context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
  }

  suspend fun setMotionAlertSound(enabled: Boolean) {
    context.dataStore.edit { it[Keys.MOTION_ALERT_SOUND] = enabled }
  }

  suspend fun setAutoSnapshotOnMotion(enabled: Boolean) {
    context.dataStore.edit { it[Keys.AUTO_SNAPSHOT_ON_MOTION] = enabled }
  }

  suspend fun setMotionSensitivity(sensitivity: Float) {
    context.dataStore.edit { it[Keys.MOTION_SENSITIVITY] = sensitivity.coerceIn(0.1f, 1.0f) }
  }

  suspend fun setShowOsdOverlay(enabled: Boolean) {
    context.dataStore.edit { it[Keys.SHOW_OSD_OVERLAY] = enabled }
  }

  suspend fun setDarkTheme(enabled: Boolean) {
    context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
  }

  suspend fun setQuadLayout(quad: Boolean) {
    context.dataStore.edit { it[Keys.QUAD_LAYOUT] = quad }
  }
}
