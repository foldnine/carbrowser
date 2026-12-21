package dev.foldnine.carbrowser.media

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.car.app.connection.CarConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner

/**
 * Experimental, read-only observation of audio behaviour for web media.
 *
 * Platform notes:
 * - WebView plays media in its own renderer process and requests audio
 *   focus itself; the app does not control focus or resume playback.
 * - Android Auto connection is detected with the official CarConnection API
 *   (androidx.car.app). That is detection only; nothing is shown on the car.
 * - When connected to Android Auto, the phone's media audio is sent to the
 *   car like any app's audio.
 */
class MediaMonitor(private val context: Context, private val log: MediaEventLog) {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    var mediaRoute by mutableStateOf("—")
        private set
    var isCarConnected by mutableStateOf(false)
        private set
    var carConnection by mutableStateOf("Unknown")
        private set
    var activePlayers by mutableIntStateOf(0)
        private set

    private var initialDevicesReported = false

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refresh()
            // The first callback lists every existing device; don't log it as "added".
            if (!initialDevicesReported) {
                initialDevicesReported = true
                log.record(MediaEventLog.Source.ROUTE, "Media route at start: $mediaRoute")
                return
            }
            addedDevices.filter { it.isSink }.forEach {
                log.record(MediaEventLog.Source.ROUTE, "Output added: ${describe(it)} · route now $mediaRoute")
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refresh()
            removedDevices.filter { it.isSink }.forEach {
                log.record(MediaEventLog.Source.ROUTE, "Output removed: ${describe(it)} · route now $mediaRoute")
            }
        }
    }

    /** Reports this app's own active players (WebView media included, if attributed to the app). */
    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
            if (configs.size == activePlayers) return
            activePlayers = configs.size
            log.record(MediaEventLog.Source.AUDIO, "Active audio players in this app: ${configs.size}")
        }
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            log.record(
                MediaEventLog.Source.ROUTE,
                "Audio becoming noisy (headphones, Bluetooth or car disconnected). Players are expected to pause.",
            )
        }
    }

    // Created only on Android 12+ (the listener type doesn't exist before API 31).
    private var modeListener: AudioManager.OnModeChangedListener? = null

    fun start(owner: LifecycleOwner) {
        audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
        audioManager.registerAudioPlaybackCallback(playbackCallback, mainHandler)
        ContextCompat.registerReceiver(
            context,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val listener = AudioManager.OnModeChangedListener { mode ->
                log.record(MediaEventLog.Source.AUDIO, "Audio mode: ${modeName(mode)}")
            }
            audioManager.addOnModeChangedListener(context.mainExecutor, listener)
            modeListener = listener
        }

        CarConnection(context).type.observe(owner) { type ->
            isCarConnected = type == CarConnection.CONNECTION_TYPE_PROJECTION ||
                type == CarConnection.CONNECTION_TYPE_NATIVE
            carConnection = when (type) {
                CarConnection.CONNECTION_TYPE_NOT_CONNECTED -> "Not connected"
                CarConnection.CONNECTION_TYPE_PROJECTION -> "Android Auto"
                CarConnection.CONNECTION_TYPE_NATIVE -> "Android Automotive OS"
                else -> "Unknown ($type)"
            }
            log.record(MediaEventLog.Source.CAR, "Car connection: $carConnection")
            refresh()
        }
        refresh()
    }

    fun stop() {
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        audioManager.unregisterAudioPlaybackCallback(playbackCallback)
        runCatching { context.unregisterReceiver(noisyReceiver) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            modeListener?.let { audioManager.removeOnModeChangedListener(it) }
            modeListener = null
        }
    }

    fun refresh() {
        mediaRoute = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // The devices media audio would actually play on right now.
            val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
            audioManager.getAudioDevicesForAttributes(attributes)
                .joinToString { describe(it) }
                .ifEmpty { "None" }
        } else {
            "Available: " + audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).joinToString { describe(it) }
        }
    }

    private fun describe(device: AudioDeviceInfo): String {
        val name = device.productName?.toString().orEmpty()
        val type = typeName(device.type)
        return if (name.isBlank() || name == android.os.Build.MODEL) type else "$type \"$name\""
    }

    private fun typeName(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired headphones"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headset"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth call"
        AudioDeviceInfo.TYPE_BLE_HEADSET -> "Bluetooth LE headset"
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth LE speaker"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB device"
        AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB accessory"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB headset"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        AudioDeviceInfo.TYPE_BUS -> "Car bus"
        AudioDeviceInfo.TYPE_TELEPHONY -> "Telephony"
        else -> "Type $type"
    }

    private fun modeName(mode: Int): String = when (mode) {
        AudioManager.MODE_NORMAL -> "normal"
        AudioManager.MODE_RINGTONE -> "ringing"
        AudioManager.MODE_IN_CALL -> "in phone call"
        AudioManager.MODE_IN_COMMUNICATION -> "in VoIP call"
        AudioManager.MODE_CALL_SCREENING -> "call screening"
        else -> "mode $mode"
    }
}
