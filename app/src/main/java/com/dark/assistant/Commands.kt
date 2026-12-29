package com.dark.assistant

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.provider.Settings

fun battery(c: Context) = c.getSystemService(BatteryManager::class.java)
    .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

private fun torch(c: Context, on: Boolean): Boolean = runCatching {
    val m = c.getSystemService(CameraManager::class.java)
    val id = m.cameraIdList.first {
        m.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    }
    m.setTorchMode(id, on)
}.isSuccess

private fun open(c: Context, i: Intent) =
    runCatching { c.startActivity(i) }.isSuccess

fun runCommand(c: Context, input: String): String {
    val t = input.trim().lowercase().removePrefix("hey dark").removePrefix("ok dark").trim(' ', ',')
    return when {
        "torch" in t || "flashlight" in t -> {
            val on = "off" !in t
            if (torch(c, on)) "Flashlight ${if (on) "on" else "off"}" else "Flashlight unavailable"
        }
        "battery" in t -> "Battery is ${battery(c)} percent"
        "wifi" in t || "wi-fi" in t ->
            if (open(c, Intent(Settings.ACTION_WIFI_SETTINGS))) "Opening Wi-Fi settings" else "Could not open settings"
        "bluetooth" in t ->
            if (open(c, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) "Opening Bluetooth settings" else "Could not open settings"
        t.startsWith("open ") -> {
            val name = t.removePrefix("open ")
            val pm = c.packageManager
            val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            val app = apps.firstOrNull { it.loadLabel(pm).toString().equals(name, true) }
            val launch = app?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
            if (launch != null && open(c, launch)) "Opening $name" else "I couldn't find $name"
        }
        else -> "AI chat isn't connected yet. Try: flashlight on, battery, wifi, bluetooth, open <app>."
    }
}
