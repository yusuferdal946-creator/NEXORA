package dev.zeka.app.device

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs

/**
 * Cihaz sağlığı raporu. Android'in izin verdiği, zararsız sistem bilgilerini
 * toplar. Gizli erişim veya izinsiz kontrol içermez.
 */
data class DeviceHealthReport(
    val device: String,
    val androidVersion: String,
    val sdk: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val totalStorageMb: Long,
    val freeStorageMb: Long,
    val batteryLevel: Int,
    val batteryStatus: String,
)

object DeviceHealth {

    fun report(context: Context): DeviceHealthReport {
        val appCtx = context.applicationContext

        val ramInfo = android.app.ActivityManager.MemoryInfo()
        (appCtx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager)
            .getMemoryInfo(ramInfo)

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalStorage = stat.totalBytes / (1024 * 1024)
        val freeStorage = stat.availableBytes / (1024 * 1024)

        val batteryManager = appCtx.getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager
        val level = batteryManager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val charging = batteryManager.isCharging

        return DeviceHealthReport(
            device = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidVersion = Build.VERSION.RELEASE,
            sdk = Build.VERSION.SDK_INT,
            totalRamMb = ramInfo.totalMem / (1024 * 1024),
            availableRamMb = ramInfo.availMem / (1024 * 1024),
            totalStorageMb = totalStorage,
            freeStorageMb = freeStorage,
            batteryLevel = level,
            batteryStatus = if (charging) "Şarj oluyor" else "Şarjda değil",
        )
    }
}
