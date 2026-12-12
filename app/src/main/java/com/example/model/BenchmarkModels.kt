package com.example.model

enum class BenchmarkMode(val displayName: String, val shortCode: String) {
    FULL("Benchmark Lengkap", "FULL"),
    CPU("Benchmark CPU", "CPU"),
    GPU("Benchmark GPU 3D", "GPU"),
    STRESS("Stress Test", "STRESS")
}

enum class BenchmarkPhase(val label: String) {
    IDLE("Siap Menguji"),
    CPU_SINGLE_INT("CPU Single-Core: Aritmetika & Prima"),
    CPU_SINGLE_FLOAT("CPU Single-Core: Matriks Floating-Point"),
    CPU_SINGLE_CRYPTO("CPU Single-Core: Enkripsi SHA-256"),
    CPU_MULTI_CORE("CPU Multi-Core: Komputasi Paralel"),
    GPU_3D_SHADER("GPU 3D: Rendering Shader & Geometri"),
    STRESS_LOAD("Stress Test: Beban Gabungan CPU + GPU"),
    COMPLETED("Pengujian Selesai")
}

data class GpuHardwareInfo(
    val renderer: String = "Mendeteksi GPU...",
    val vendor: String = "-",
    val version: String = "OpenGL ES",
    val isDetected: Boolean = false
)

data class DeviceTelemetry(
    val deviceModel: String = "",
    val socHardware: String = "",
    val abi: String = "",
    val androidVersion: String = "",
    val cpuCores: Int = 1,
    val coreFrequenciesMhz: List<Int?> = emptyList(),
    val totalRamMb: Long = 0L,
    val usedRamMb: Long = 0L,
    val batteryTempC: Float = 0f,
    val batteryLevel: Int = 0,
    val thermalStatusLabel: String = "Normal",
    val gpuInfo: GpuHardwareInfo = GpuHardwareInfo()
)

data class TelemetryPoint(
    val elapsedSec: Int,
    val fps: Float,
    val tempC: Float,
    val cpuLoadPercent: Float
)

data class LiveBenchmarkState(
    val isRunning: Boolean = false,
    val mode: BenchmarkMode = BenchmarkMode.FULL,
    val phase: BenchmarkPhase = BenchmarkPhase.IDLE,
    val progress: Float = 0f,
    val elapsedSec: Int = 0,
    val totalDurationSec: Int = 0,
    val currentFps: Float = 0f,
    val avgFps: Float = 0f,
    val minFps: Float = 0f,
    val maxFps: Float = 0f,
    val frameTimeMs: Float = 0f,
    val currentTempC: Float = 0f,
    val coreUtilization: List<Float> = emptyList(),
    val samples: List<TelemetryPoint> = emptyList(),
    val singleCoreScore: Int = 0,
    val multiCoreScore: Int = 0,
    val gpuScore: Int = 0
)

data class BenchmarkRecord(
    val id: Long = 0L,
    val timestampMillis: Long = System.currentTimeMillis(),
    val mode: BenchmarkMode,
    val deviceModel: String,
    val gpuRenderer: String,
    val totalScore: Int,
    val singleCoreScore: Int,
    val multiCoreScore: Int,
    val gpuScore: Int,
    val avgFps: Float,
    val low1PercentFps: Float,
    val stabilityPercent: Float,
    val durationSec: Int,
    val startTempC: Float,
    val peakTempC: Float,
    val cpuOpsPerSec: Long,
    val samples: List<TelemetryPoint> = emptyList()
)
