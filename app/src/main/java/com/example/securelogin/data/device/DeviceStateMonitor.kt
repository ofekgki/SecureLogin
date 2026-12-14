package com.example.securelogin.data.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.securelogin.domain.model.RingerState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

data class BrightnessReading(val percent: Int, val automatic: Boolean)

/** Read-only system state (ringer, brightness, battery). Nothing here changes device settings. */
class DeviceStateMonitor(context: Context) {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)

    fun ringerMode(): Flow<RingerState> = callbackFlow {
        fun current() = when (audio.ringerMode) {
            AudioManager.RINGER_MODE_VIBRATE -> RingerState.VIBRATE
            AudioManager.RINGER_MODE_SILENT -> RingerState.SILENT
            else -> RingerState.NORMAL
        }
        trySend(current())
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(current())
            }
        }
        ContextCompat.registerReceiver(
            app, receiver, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        awaitClose { app.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    /**
     * SCREEN_BRIGHTNESS is 0..255. With adaptive brightness on, the value is still reported
     * but may lag what the user sees, so the mode is passed along for the UI to explain.
     */
    fun brightness(): Flow<BrightnessReading> = callbackFlow {
        val resolver = app.contentResolver
        fun current(): BrightnessReading {
            val raw = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 0)
            val mode = Settings.System.getInt(
                resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
            )
            return BrightnessReading(
                percent = (raw.coerceIn(0, 255) * 100f / 255f).roundToInt(),
                automatic = mode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
            )
        }
        trySend(current())
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(current())
            }
        }
        resolver.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false, observer)
        resolver.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE), false, observer)
        awaitClose { resolver.unregisterContentObserver(observer) }
    }.distinctUntilChanged()

    /** Current battery percentage (0..100), or null if it can't be read. */
    fun batteryPercent(): Int? {
        // The sticky broadcast is what the status bar shows; BatteryManager is the fallback.
        val intent = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) return (level * 100f / scale).roundToInt().coerceIn(0, 100)
        val capacity = app.getSystemService(BatteryManager::class.java)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return capacity.takeIf { it in 0..100 }
    }
}
