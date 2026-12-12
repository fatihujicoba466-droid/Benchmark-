package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BenchLabDatabase
import com.example.data.BenchmarkRepository
import com.example.engine.CpuBenchmarkEngine
import com.example.engine.DeviceTelemetryMonitor
import com.example.engine.GpuBenchmarkRenderer
import com.example.engine.GpuFrameStats
import com.example.model.BenchmarkMode
import com.example.model.BenchmarkPhase
import com.example.model.BenchmarkRecord
import com.example.model.DeviceTelemetry
import com.example.model.LiveBenchmarkState
import com.example.model.TelemetryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class BenchLabViewModel(application: Application) : AndroidViewModel(application) {

    private val telemetryMonitor = DeviceTelemetryMonitor(application)
    private val cpuEngine = CpuBenchmarkEngine()
    private val repository = BenchmarkRepository(
        BenchLabDatabase.getInstance(application).benchmarkDao()
    )

    val telemetry: StateFlow<DeviceTelemetry> = telemetryMonitor
        .observeTelemetry(intervalMs = 1000L)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = telemetryMonitor.readSnapshot()
        )

    val historyRecords: StateFlow<List<BenchmarkRecord>> = repository.records
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _liveState = MutableStateFlow(LiveBenchmarkState())
    val liveState: StateFlow<LiveBenchmarkState> = _liveState.asStateFlow()

    private val _latestResult = MutableStateFlow<BenchmarkRecord?>(null)
    val latestResult: StateFlow<BenchmarkRecord?> = _latestResult.asStateFlow()

    private val _selectedStressDurationSec = MutableStateFlow(60)
    val selectedStressDurationSec: StateFlow<Int> = _selectedStressDurationSec.asStateFlow()

    private val _isCompareMode = MutableStateFlow(false)
    val isCompareMode: StateFlow<Boolean> = _isCompareMode.asStateFlow()

    private val _compareSelectedIds = MutableStateFlow<List<Long>>(emptyList())
    val compareSelectedIds: StateFlow<List<Long>> = _compareSelectedIds.asStateFlow()

    private val _detailRecord = MutableStateFlow<BenchmarkRecord?>(null)
    val detailRecord: StateFlow<BenchmarkRecord?> = _detailRecord.asStateFlow()

    val gpuRenderer: GpuBenchmarkRenderer = GpuBenchmarkRenderer(
        onGpuDetected = { renderer, vendor, version ->
            telemetryMonitor.updateGpuInfo(renderer, vendor, version)
        },
        onFrameStatsUpdated = { stats ->
            handleLiveGpuStats(stats)
        }
    )

    private var activeJob: Job? = null

    private fun handleLiveGpuStats(stats: GpuFrameStats) {
        _liveState.update { state ->
            if (!state.isRunning) return@update state
            if (state.phase != BenchmarkPhase.GPU_3D_SHADER && state.phase != BenchmarkPhase.STRESS_LOAD) {
                return@update state
            }
            val liveGpuScore = ((stats.avgFps * 42f) + (stats.minFps.coerceAtLeast(1f) * 18f))
                .roundToInt()
                .coerceAtLeast(100)
            state.copy(
                currentFps = stats.currentFps,
                avgFps = stats.avgFps,
                minFps = stats.minFps,
                maxFps = stats.maxFps,
                frameTimeMs = stats.frameTimeMs,
                gpuScore = if (state.mode == BenchmarkMode.STRESS) state.gpuScore else liveGpuScore
            )
        }
    }

    fun selectStressDuration(seconds: Int) {
        if (!_liveState.value.isRunning) {
            _selectedStressDurationSec.value = seconds
        }
    }

    fun startBenchmark(mode: BenchmarkMode) {
        if (_liveState.value.isRunning) return

        _latestResult.value = null
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val startSnap = telemetryMonitor.readSnapshot()
            val cores = startSnap.cpuCores.coerceAtLeast(1)
            val startTemp = startSnap.batteryTempC
            var peakTemp = startTemp
            val samples = mutableListOf<TelemetryPoint>()

            val totalDuration = when (mode) {
                BenchmarkMode.FULL -> 18
                BenchmarkMode.CPU -> 10
                BenchmarkMode.GPU -> 8
                BenchmarkMode.STRESS -> _selectedStressDurationSec.value
            }

            _liveState.value = LiveBenchmarkState(
                isRunning = true,
                mode = mode,
                phase = when (mode) {
                    BenchmarkMode.GPU -> BenchmarkPhase.GPU_3D_SHADER
                    BenchmarkMode.STRESS -> BenchmarkPhase.STRESS_LOAD
                    else -> BenchmarkPhase.CPU_SINGLE_INT
                },
                progress = 0f,
                elapsedSec = 0,
                totalDurationSec = totalDuration,
                currentTempC = startTemp,
                coreUtilization = List(cores) { 0f }
            )

            try {
                var singleScore = 0
                var multiScore = 0
                var cpuOps = 0L
                var gpuScore = 0
                var avgFps = 0f
                var low1PctFps = 0f
                var stability = 100f

                if (mode == BenchmarkMode.FULL || mode == BenchmarkMode.CPU) {
                    gpuRenderer.isHeavyWorkload = false
                    val cpuStartMs = System.currentTimeMillis()

                    val cpuResult = cpuEngine.runCpuSuite(cores) { update ->
                        val elapsed = ((System.currentTimeMillis() - cpuStartMs) / 1000L).toInt()
                        val phaseBase = when (update.phase) {
                            BenchmarkPhase.CPU_SINGLE_INT -> 0.0f
                            BenchmarkPhase.CPU_SINGLE_FLOAT -> 0.23f
                            BenchmarkPhase.CPU_SINGLE_CRYPTO -> 0.46f
                            BenchmarkPhase.CPU_MULTI_CORE -> 0.68f
                            else -> 0f
                        }
                        val phaseWeight = if (update.phase == BenchmarkPhase.CPU_MULTI_CORE) 0.32f else 0.23f
                        val cpuOverall = (phaseBase + update.phaseProgress * phaseWeight).coerceIn(0f, 1f)
                        val globalProgress = if (mode == BenchmarkMode.FULL) cpuOverall * 0.55f else cpuOverall

                        val currentTemp = telemetry.value.batteryTempC
                        if (currentTemp > peakTemp) peakTemp = currentTemp

                        _liveState.update { st ->
                            st.copy(
                                phase = update.phase,
                                progress = globalProgress,
                                elapsedSec = elapsed,
                                currentTempC = currentTemp,
                                coreUtilization = update.coreLoads,
                                singleCoreScore = update.interimSingleScore,
                                multiCoreScore = update.interimMultiScore
                            )
                        }
                    }

                    singleScore = cpuResult.singleCoreScore
                    multiScore = cpuResult.multiCoreScore
                    cpuOps = cpuResult.totalOpsPerSec
                }

                if (mode == BenchmarkMode.FULL || mode == BenchmarkMode.GPU) {
                    val gpuDurationMs = 8000L
                    gpuRenderer.isHeavyWorkload = true
                    val gpuStartMs = System.currentTimeMillis()
                    var lastSampleSec = -1

                    while (true) {
                        val nowMs = System.currentTimeMillis()
                        val elapsedGpuMs = nowMs - gpuStartMs
                        if (elapsedGpuMs >= gpuDurationMs) break

                        val gpuFrac = (elapsedGpuMs.toFloat() / gpuDurationMs.toFloat()).coerceIn(0f, 1f)
                        val globalProgress = if (mode == BenchmarkMode.FULL) {
                            0.55f + gpuFrac * 0.45f
                        } else {
                            gpuFrac
                        }
                        val elapsedTotalSec = if (mode == BenchmarkMode.FULL) {
                            10 + (elapsedGpuMs / 1000L).toInt()
                        } else {
                            (elapsedGpuMs / 1000L).toInt()
                        }
                        val currentTemp = telemetry.value.batteryTempC
                        if (currentTemp > peakTemp) peakTemp = currentTemp

                        val secKey = (elapsedGpuMs / 1000L).toInt()
                        if (secKey > lastSampleSec) {
                            lastSampleSec = secKey
                            val fpsNow = _liveState.value.currentFps
                            if (fpsNow > 0f) {
                                samples.add(
                                    TelemetryPoint(
                                        elapsedSec = secKey,
                                        fps = fpsNow,
                                        tempC = currentTemp,
                                        cpuLoadPercent = 35f
                                    )
                                )
                            }
                        }

                        _liveState.update { st ->
                            st.copy(
                                phase = BenchmarkPhase.GPU_3D_SHADER,
                                progress = globalProgress,
                                elapsedSec = elapsedTotalSec,
                                currentTempC = currentTemp,
                                coreUtilization = List(cores) { idx -> if (idx == 0) 0.45f else 0.15f },
                                samples = samples.toList(),
                                singleCoreScore = singleScore,
                                multiCoreScore = multiScore
                            )
                        }
                        delay(200L)
                    }

                    val finalGpuStats = gpuRenderer.snapshotFinalStats()
                    gpuRenderer.isHeavyWorkload = false

                    avgFps = finalGpuStats.avgFps
                    low1PctFps = finalGpuStats.low1PercentFps
                    val maxObserved = finalGpuStats.maxFps.coerceAtLeast(avgFps).coerceAtLeast(1f)
                    stability = ((low1PctFps / maxObserved) * 100f).coerceIn(10f, 100f)
                    gpuScore = ((avgFps * 42f) + (low1PctFps * 22f))
                        .roundToInt()
                        .coerceAtLeast(150)
                }

                if (mode == BenchmarkMode.STRESS) {
                    val stressDurationSec = _selectedStressDurationSec.value
                    val stressDurationMs = stressDurationSec * 1000L
                    gpuRenderer.isHeavyWorkload = true
                    val stressStartMs = System.currentTimeMillis()
                    var lastSampleSec = -1

                    // Run concurrent CPU stress bursts alongside heavy GPU rendering
                    val cpuStressJob = launch {
                        while (System.currentTimeMillis() - stressStartMs < stressDurationMs) {
                            cpuEngine.runSingleStressBurst(cores)
                            delay(80L)
                        }
                    }

                    try {
                        while (true) {
                            val elapsedMs = System.currentTimeMillis() - stressStartMs
                            if (elapsedMs >= stressDurationMs) break

                            val secElapsed = (elapsedMs / 1000L).toInt()
                            val progress = (elapsedMs.toFloat() / stressDurationMs.toFloat()).coerceIn(0f, 1f)
                            val currentTemp = telemetry.value.batteryTempC
                            if (currentTemp > peakTemp) peakTemp = currentTemp

                            if (secElapsed > lastSampleSec) {
                                lastSampleSec = secElapsed
                                val fpsNow = _liveState.value.currentFps
                                samples.add(
                                    TelemetryPoint(
                                        elapsedSec = secElapsed,
                                        fps = fpsNow,
                                        tempC = currentTemp,
                                        cpuLoadPercent = 88f
                                    )
                                )
                            }

                            _liveState.update { st ->
                                st.copy(
                                    phase = BenchmarkPhase.STRESS_LOAD,
                                    progress = progress,
                                    elapsedSec = secElapsed,
                                    totalDurationSec = stressDurationSec,
                                    currentTempC = currentTemp,
                                    coreUtilization = List(cores) { idx ->
                                        (0.84f + ((idx + secElapsed) % 3) * 0.05f).coerceAtMost(1f)
                                    },
                                    samples = samples.toList()
                                )
                            }
                            delay(250L)
                        }
                    } finally {
                        cpuStressJob.cancel()
                    }

                    val finalStats = gpuRenderer.snapshotFinalStats()
                    gpuRenderer.isHeavyWorkload = false

                    avgFps = finalStats.avgFps
                    low1PctFps = finalStats.low1PercentFps
                    val maxObserved = finalStats.maxFps.coerceAtLeast(avgFps).coerceAtLeast(1f)
                    stability = ((low1PctFps / maxObserved) * 100f).coerceIn(5f, 100f)
                    gpuScore = ((avgFps * 35f) + (stability * 12f)).roundToInt().coerceAtLeast(100)
                }

                val totalScore = when (mode) {
                    BenchmarkMode.FULL -> ((singleScore * 0.30) + (multiScore * 0.35) + (gpuScore * 0.35)).roundToInt()
                    BenchmarkMode.CPU -> ((singleScore * 0.40) + (multiScore * 0.60)).roundToInt()
                    BenchmarkMode.GPU -> gpuScore
                    BenchmarkMode.STRESS -> ((stability * 25f) + (avgFps * 30f)).roundToInt()
                }

                val actualDuration = when (mode) {
                    BenchmarkMode.FULL -> 18
                    BenchmarkMode.CPU -> 10
                    BenchmarkMode.GPU -> 8
                    BenchmarkMode.STRESS -> _selectedStressDurationSec.value
                }

                val latestSnap = telemetry.value
                val record = BenchmarkRecord(
                    timestampMillis = System.currentTimeMillis(),
                    mode = mode,
                    deviceModel = latestSnap.deviceModel.ifBlank { startSnap.deviceModel },
                    gpuRenderer = latestSnap.gpuInfo.renderer,
                    totalScore = totalScore,
                    singleCoreScore = singleScore,
                    multiCoreScore = multiScore,
                    gpuScore = gpuScore,
                    avgFps = avgFps,
                    low1PercentFps = low1PctFps,
                    stabilityPercent = stability,
                    durationSec = actualDuration,
                    startTempC = startTemp,
                    peakTempC = peakTemp,
                    cpuOpsPerSec = cpuOps,
                    samples = samples
                )

                val savedId = repository.saveRecord(record)
                val savedRecord = record.copy(id = savedId)

                _latestResult.value = savedRecord
                _liveState.value = LiveBenchmarkState(
                    isRunning = false,
                    mode = mode,
                    phase = BenchmarkPhase.COMPLETED,
                    progress = 1f
                )
            } catch (_: CancellationException) {
                gpuRenderer.isHeavyWorkload = false
                _liveState.value = LiveBenchmarkState()
            } catch (_: Throwable) {
                gpuRenderer.isHeavyWorkload = false
                _liveState.value = LiveBenchmarkState()
            }
        }
    }

    fun stopBenchmark() {
        activeJob?.cancel()
        activeJob = null
        gpuRenderer.isHeavyWorkload = false
        _liveState.value = LiveBenchmarkState()
    }

    fun dismissLatestResult() {
        _latestResult.value = null
    }

    fun toggleCompareMode() {
        val next = !_isCompareMode.value
        _isCompareMode.value = next
        if (!next) {
            _compareSelectedIds.value = emptyList()
        }
    }

    fun toggleCompareSelection(recordId: Long) {
        _compareSelectedIds.update { current ->
            if (current.contains(recordId)) {
                current - recordId
            } else if (current.size < 2) {
                current + recordId
            } else {
                listOf(current[1], recordId)
            }
        }
    }

    fun openDetail(record: BenchmarkRecord) {
        _detailRecord.value = record
    }

    fun closeDetail() {
        _detailRecord.value = null
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch {
            repository.deleteRecord(id)
            _compareSelectedIds.update { it - id }
            if (_detailRecord.value?.id == id) {
                _detailRecord.value = null
            }
            if (_latestResult.value?.id == id) {
                _latestResult.value = null
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeJob?.cancel()
        gpuRenderer.isHeavyWorkload = false
    }
}
