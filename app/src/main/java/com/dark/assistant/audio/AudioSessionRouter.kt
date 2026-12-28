package com.dark.assistant.audio

import android.content.Context
import android.media.*
import android.os.Build

class AudioSessionRouter(context: Context) {
    private val am = context.getSystemService(AudioManager::class.java)
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).build()

    fun start() {
        am.requestAudioFocus(focus)
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        val headsets = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
        )
        if (am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in headsets }) return
        if (Build.VERSION.SDK_INT >= 31) {
            am.availableCommunicationDevices
                .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                ?.let { am.setCommunicationDevice(it) }
        } else @Suppress("DEPRECATION") { am.isSpeakerphoneOn = true }
    }

    fun stop() {
        if (Build.VERSION.SDK_INT >= 31) am.clearCommunicationDevice()
        else @Suppress("DEPRECATION") { am.isSpeakerphoneOn = false }
        am.mode = AudioManager.MODE_NORMAL
        am.abandonAudioFocusRequest(focus)
    }
}
