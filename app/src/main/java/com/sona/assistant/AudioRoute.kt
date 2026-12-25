package com.sona.assistant

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log

/**
 * Sends Sona's voice to a connected Bluetooth headset when one is on.
 * Android 12+ uses setCommunicationDevice. Older phones use Bluetooth SCO.
 */
object AudioRoute {
    private const val TAG = "SonaAudioRoute"
    private var users = 0
    /** True only when Sona itself moved the sound to the headset. */
    private var routed = false

    private fun manager(c: Context): AudioManager? = try {
        c.getSystemService(AudioManager::class.java)
    } catch (e: Exception) {
        null
    }

    private fun bluetoothDevice(am: AudioManager): AudioDeviceInfo? {
        val devices = try {
            am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        } catch (e: Exception) {
            return null
        }
        return devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
            ?: devices.firstOrNull {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }
    }

    private fun bluetoothConnected(am: AudioManager): Boolean = try {
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
        }
    } catch (e: Exception) {
        false
    }

    /** Routes voice input and output to the headset while Sona uses the microphone or speaks. */
    @SuppressLint("MissingPermission")
    fun start(c: Context) {
        users++
        if (users > 1) return
        val am = manager(c) ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val device = bluetoothDevice(am) ?: return
                routed = am.setCommunicationDevice(device)
            } else {
                @Suppress("DEPRECATION")
                if (am.isBluetoothScoAvailableOffCall && bluetoothConnected(am)) {
                    @Suppress("DEPRECATION")
                    am.startBluetoothSco()
                    routed = true
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "bluetooth route failed", e)
        }
    }

    /** Returns the sound to the phone after Sona stops using the microphone and voice. */
    @SuppressLint("MissingPermission")
    fun stop(c: Context) {
        if (users > 0) users--
        if (users > 0) return
        // Leave the headset alone when Sona did not switch it on.
        if (!routed) return
        routed = false
        val am = manager(c) ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.stopBluetoothSco()
            }
        } catch (e: Exception) {
            Log.w(TAG, "bluetooth route release failed", e)
        }
    }
}
