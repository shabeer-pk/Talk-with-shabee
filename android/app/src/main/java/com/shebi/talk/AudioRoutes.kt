@file:Suppress("DEPRECATION")

package com.shebi.talk

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

/** Speaker / earpiece / wired / Bluetooth switching for calls. */
object AudioRoutes {
    private fun am(ctx: Context) = ctx.getSystemService(AudioManager::class.java)

    fun begin(ctx: Context) {
        val a = am(ctx)
        a.mode = AudioManager.MODE_IN_COMMUNICATION
        val ids = available(ctx).map { it.first }
        set(ctx, when {
            "bluetooth" in ids -> "bluetooth"
            "wired" in ids -> "wired"
            else -> "speaker"
        })
    }

    fun end(ctx: Context) {
        val a = am(ctx)
        try {
            if (Build.VERSION.SDK_INT >= 31) a.clearCommunicationDevice()
            else { a.stopBluetoothSco(); a.isSpeakerphoneOn = false }
        } catch (e: Exception) { }
        a.mode = AudioManager.MODE_NORMAL
    }

    /** (id, label) of the outputs this phone can use right now. */
    private fun available(ctx: Context): List<Pair<String, String>> {
        val a = am(ctx)
        val out = mutableListOf<Pair<String, String>>()
        out += "speaker" to "Speaker"
        if (ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) out += "earpiece" to "Phone earpiece"
        if (Build.VERSION.SDK_INT >= 31) {
            val devs = try { a.availableCommunicationDevices } catch (e: Exception) { emptyList() }
            devs.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_USB_HEADSET }
                ?.let { out += "wired" to "Wired headset" }
            devs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_BLE_HEADSET }
                ?.let { out += "bluetooth" to ("Bluetooth: " + (it.productName?.toString() ?: "headset")) }
        } else {
            if (a.isWiredHeadsetOn) out += "wired" to "Wired headset"
            if (a.isBluetoothScoAvailableOffCall && a.isBluetoothScoOn.not() && hasBluetoothDevice(a)) out += "bluetooth" to "Bluetooth headset"
        }
        return out
    }

    private fun hasBluetoothDevice(a: AudioManager): Boolean =
        a.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }

    fun routesJson(ctx: Context): String {
        val arr = JSONArray()
        available(ctx).forEach { arr.put(JSONObject().put("id", it.first).put("label", it.second)) }
        return arr.toString()
    }

    fun set(ctx: Context, id: String) {
        val a = am(ctx)
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                val types = when (id) {
                    "speaker" -> listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
                    "earpiece" -> listOf(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)
                    "wired" -> listOf(AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET)
                    "bluetooth" -> listOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET)
                    else -> emptyList()
                }
                a.availableCommunicationDevices.firstOrNull { it.type in types }?.let { a.setCommunicationDevice(it) }
            } else {
                when (id) {
                    "speaker" -> { a.stopBluetoothSco(); a.isBluetoothScoOn = false; a.isSpeakerphoneOn = true }
                    "bluetooth" -> { a.isSpeakerphoneOn = false; a.startBluetoothSco(); a.isBluetoothScoOn = true }
                    else -> { a.stopBluetoothSco(); a.isBluetoothScoOn = false; a.isSpeakerphoneOn = false }
                }
            }
        } catch (e: Exception) { }
    }
}
