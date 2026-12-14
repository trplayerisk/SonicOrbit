package com.sonicorbit.app.data

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/** Cihazdan gerçekten okunabilen ses bilgileri. Hiçbir değer uydurulmaz. */
object HardwareInfo {

    fun collect(context: Context): List<Pair<String, String>> {
        val list = ArrayList<Pair<String, String>>()
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val pm = context.packageManager

        list += "Cihaz" to "${Build.MANUFACTURER} ${Build.MODEL}"
        list += "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        list += "Düşük gecikme özelliği" to yesNo(pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_LOW_LATENCY))
        list += "Profesyonel ses özelliği" to yesNo(pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_PRO))
        list += "Yerel örnekleme hızı" to ((am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE) ?: "bilinmiyor") + " Hz")
        list += "Yerel tampon (kare)" to (am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER) ?: "bilinmiyor")

        if (Build.VERSION.SDK_INT >= 32) {
            try {
                val sp = am.spatializer
                list += "Sistem Spatializer" to
                    (if (sp.isAvailable) "Var (${if (sp.isEnabled) "açık" else "kapalı"})" else "Yok")
            } catch (_: Exception) {
                list += "Sistem Spatializer" to "Okunamadı"
            }
        } else {
            list += "Sistem Spatializer" to "Bu Android sürümünde yok"
        }

        val outs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        if (outs.isEmpty()) {
            list += "Çıkış aygıtı" to "Bulunamadı"
        } else {
            outs.forEach { d ->
                val ch = d.channelCounts.takeIf { it.isNotEmpty() }?.joinToString("/") ?: "?"
                list += "Çıkış: ${typeName(d.type)}" to "kanal: $ch"
            }
        }
        return list
    }

    /** Kulaklık / harici çıkış takılı mı? (ITD/ILD sanallaştırma en iyi kulaklıkta çalışır.) */
    fun headphonesConnected(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            when (it.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_BLE_HEADSET -> true
                else -> false
            }
        }
    }

    private fun yesNo(b: Boolean) = if (b) "Evet" else "Hayır"

    private fun typeName(t: Int): String = when (t) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Dahili hoparlör"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Dahili ahize"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Kablolu kulaklık"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Kablolu kulaklık-mikrofon"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth (A2DP)"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth (SCO)"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB ses"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        else -> "Tür $t"
    }
}
