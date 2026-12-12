package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.example.model.DeviceTelemetry
import com.example.model.GpuHardwareInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File

class DeviceTelemetryMonitor(private val context: Context) {

    private val gpuInfoFlow = MutableStateFlow(GpuHardwareInfo())

    fun updateGpuInfo(renderer: String, vendor: String, version: String) {
        if (renderer.isNotBlank()) {
            gpuInfoFlow.value = GpuHardwareInfo(
                renderer = renderer.trim(),
                vendor = vendor.trim(),
                version = version.trim(),
                isDetected = true
            )
        }
    }

    fun observeTelemetry(intervalMs: Long = 1000L): Flow<DeviceTelemetry> = flow {
        while (true) {
            emit(readSnapshot())
            delay(intervalMs)
        }
    }.flowOn(Dispatchers.IO)

    fun readSnapshot(): DeviceTelemetry {
        val manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val model = if (Build.MODEL.startsWith(manufacturer, ignoreCase = true)) {
            Build.MODEL
        } else {
            "$manufacturer ${Build.MODEL}"
        }

        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN } ?: Build.HARDWARE
        } else {
            Build.HARDWARE
        }

        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val frequencies = (0 until cpuCores).map { index -> readCoreFreqMhz(index) }

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)

        val batteryIntent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 300) ?: 300
        val tempC = rawTemp / 10f
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 0

        val thermalLabel = readThermalStatusLabel()

        return DeviceTelemetry(
            deviceModel = model,
            socHardware = "$socModel (${Build.BOARD})",
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a",
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            cpuCores = cpuCores,
            coreFrequenciesMhz = frequencies,
            totalRamMb = totalRamMb,
            usedRamMb = usedRamMb,
            batteryTempC = tempC,
            batteryLevel = batteryPct,
            thermalStatusLabel = thermalLabel,
            gpuInfo = gpuInfoFlow.value
        )
    }

    private fun readCoreFreqMhz(coreIndex: Int): Int? {
        return try {
            val file = File("/sys/devices/system/cpu/cpu$coreIndex/cpufreq/scaling_cur_freq")
            if (file.exists() && file.canRead()) {
                val khz = file.readText().trim().toLongOrNull()
                if (khz != null && khz > 0) (khz / 1000L).toInt() else null
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun readThermalStatusLabel(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return "Standar"
        }
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            when (pm?.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Optimal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Hangat Ringan"
                PowerManager.THERMAL_STATUS_MODERATE -> "Hangat Sedang"
                PowerManager.THERMAL_STATUS_SEVERE -> "Termal Tinggi"
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Kritis / Throttling"
                else -> "Normal"
            }
        } catch (_: Throwable) {
            "Normal"
        }
    }
}
