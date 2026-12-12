package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.GpuBenchmarkRenderer
import com.example.model.BenchmarkMode
import com.example.model.BenchmarkPhase
import com.example.model.BenchmarkRecord
import com.example.model.DeviceTelemetry
import com.example.model.LiveBenchmarkState
import com.example.ui.components.CpuCoreLoadGrid
import com.example.ui.components.GlViewportBox
import com.example.ui.components.MetricChipTile
import com.example.ui.components.ScoreGaugeRing
import com.example.ui.components.TelemetryLineChart
import com.example.ui.components.thermalColorForTemp
import com.example.ui.theme.LabCrimson
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabCyanContainer
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabObsidian
import com.example.ui.theme.LabOrange
import com.example.ui.theme.LabOrangeContainer
import com.example.ui.theme.LabOutline
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabSurfaceElevated
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.TelemetryNumberMedium
import com.example.ui.theme.TelemetryNumberSmall
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun KeepScreenOnEffect(enabled: Boolean) {
    val context = LocalContext.current
    DisposableEffect(enabled, context) {
        val window = (context as? Activity)?.window
        if (enabled) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
fun BenchmarkScreen(
    telemetry: DeviceTelemetry,
    liveState: LiveBenchmarkState,
    latestResult: BenchmarkRecord?,
    lastHistoryRecord: BenchmarkRecord?,
    gpuRenderer: GpuBenchmarkRenderer,
    onStartBenchmark: (BenchmarkMode) -> Unit,
    onStopBenchmark: () -> Unit,
    onDismissResult: () -> Unit,
    onOpenRecordDetail: (BenchmarkRecord) -> Unit,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunningHere = liveState.isRunning && liveState.mode != BenchmarkMode.STRESS
    KeepScreenOnEffect(enabled = isRunningHere)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isRunningHere) {
                item {
                    ActiveBenchmarkPanel(
                        telemetry = telemetry,
                        liveState = liveState,
                        gpuRenderer = gpuRenderer,
                        onStop = onStopBenchmark
                    )
                }
            } else {
                if (latestResult != null && latestResult.mode != BenchmarkMode.STRESS) {
                    item {
                        CompletedResultPanel(
                            record = latestResult,
                            onDismiss = onDismissResult,
                            onRunAgain = { onStartBenchmark(latestResult.mode) },
                            onGoHistory = onNavigateToHistory
                        )
                    }
                }

                item {
                    DeviceTelemetryHeroCard(telemetry = telemetry)
                }

                item {
                    RealTimeTelemetryGrid(telemetry = telemetry)
                }

                item {
                    GpuPreviewCard(
                        telemetry = telemetry,
                        gpuRenderer = gpuRenderer,
                        renderContinuously = !liveState.isRunning
                    )
                }

                item {
                    BenchmarkActionSection(
                        isBusy = liveState.isRunning,
                        onStartFull = { onStartBenchmark(BenchmarkMode.FULL) },
                        onStartCpu = { onStartBenchmark(BenchmarkMode.CPU) },
                        onStartGpu = { onStartBenchmark(BenchmarkMode.GPU) }
                    )
                }

                if (lastHistoryRecord != null) {
                    item {
                        LastSessionCard(
                            record = lastHistoryRecord,
                            onOpenDetail = { onOpenRecordDetail(lastHistoryRecord) }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun DeviceTelemetryHeroCard(telemetry: DeviceTelemetry) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = LabSurface,
        border = BorderStroke(1.dp, LabOutline)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_chip_telemetry_1797062591188),
                contentDescription = "Ilustrasi arsitektur chip CPU dan GPU",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.32f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                LabObsidian.copy(alpha = 0.94f),
                                LabSurface.copy(alpha = 0.72f),
                                LabObsidian.copy(alpha = 0.55f)
                            )
                        )
                    )
            )
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = LabCyanContainer,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, LabCyan.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(LabCyan, RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "LAB TELEMETRI AKTIF",
                                style = MaterialTheme.typography.labelSmall,
                                color = LabCyan
                            )
                        }
                    }
                    Text(
                        text = telemetry.abi,
                        style = MaterialTheme.typography.labelMedium,
                        color = LabOrange
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = telemetry.deviceModel.ifBlank { "Perangkat Android" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = LabTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${telemetry.socHardware} • ${telemetry.androidVersion}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RealTimeTelemetryGrid(telemetry: DeviceTelemetry) {
    val usedGb = String.format(Locale.US, "%.1f", telemetry.usedRamMb / 1024f)
    val totalGb = String.format(Locale.US, "%.1f", telemetry.totalRamMb / 1024f)
    val tempStr = String.format(Locale.US, "%.1f °C", telemetry.batteryTempC)
    val validFreqs = telemetry.coreFrequenciesMhz.filterNotNull()
    val cpuSubtitle = if (validFreqs.isNotEmpty()) {
        "${telemetry.cpuCores} Core (${validFreqs.max()} MHz)"
    } else {
        "${telemetry.cpuCores} Core Aktif"
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricChipTile(
                label = stringResource(R.string.label_cpu_cores).uppercase(),
                value = cpuSubtitle,
                accentColor = LabCyan,
                modifier = Modifier.weight(1f)
            )
            MetricChipTile(
                label = stringResource(R.string.label_ram).uppercase(),
                value = "$usedGb / $totalGb GB",
                accentColor = LabTextPrimary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricChipTile(
                label = stringResource(R.string.label_battery_temp).uppercase(),
                value = "$tempStr (${telemetry.batteryLevel}%)",
                accentColor = thermalColorForTemp(telemetry.batteryTempC),
                modifier = Modifier.weight(1f)
            )
            MetricChipTile(
                label = stringResource(R.string.label_thermal_status).uppercase(),
                value = telemetry.thermalStatusLabel,
                accentColor = if (telemetry.thermalStatusLabel == "Optimal" || telemetry.thermalStatusLabel == "Normal") LabEmerald else LabOrange,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GpuPreviewCard(
    telemetry: DeviceTelemetry,
    gpuRenderer: GpuBenchmarkRenderer,
    renderContinuously: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = LabSurface,
        border = BorderStroke(1.dp, LabOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlViewportBox(
                renderer = gpuRenderer,
                renderContinuously = renderContinuously,
                modifier = Modifier
                    .size(width = 112.dp, height = 96.dp)
                    .clip(MaterialTheme.shapes.medium)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.label_gpu_renderer).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = LabOrange
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = telemetry.gpuInfo.renderer,
                    style = MaterialTheme.typography.titleMedium,
                    color = LabTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${telemetry.gpuInfo.vendor} • ${telemetry.gpuInfo.version}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BenchmarkActionSection(
    isBusy: Boolean,
    onStartFull: () -> Unit,
    onStartCpu: () -> Unit,
    onStartGpu: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = onStartFull,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .testTag("start_full_benchmark_button"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = LabCyan,
                contentColor = LabObsidian
            )
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.btn_start_full),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onStartCpu,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("start_cpu_benchmark_button"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, LabCyan.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = LabCyanContainer.copy(alpha = 0.45f),
                    contentColor = LabCyan
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Memory,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.btn_test_cpu),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onStartGpu,
                enabled = !isBusy,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("start_gpu_benchmark_button"),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, LabOrange.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = LabOrangeContainer.copy(alpha = 0.45f),
                    contentColor = LabOrange
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.btn_test_gpu),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun ActiveBenchmarkPanel(
    telemetry: DeviceTelemetry,
    liveState: LiveBenchmarkState,
    gpuRenderer: GpuBenchmarkRenderer,
    onStop: () -> Unit
) {
    val isGpuPhase = liveState.phase == BenchmarkPhase.GPU_3D_SHADER
    val pct = (liveState.progress * 100f).roundToInt().coerceIn(0, 100)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = LabSurface,
            border = BorderStroke(1.dp, if (isGpuPhase) LabOrange else LabCyan)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = liveState.mode.displayName.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isGpuPhase) LabOrange else LabCyan
                    )
                    Text(
                        text = "$pct% • ${liveState.elapsedSec}d",
                        style = TelemetryNumberSmall,
                        color = LabTextPrimary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = liveState.phase.label,
                    style = MaterialTheme.typography.titleLarge,
                    color = LabTextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))

                LinearProgressIndicator(
                    progress = { liveState.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (isGpuPhase) LabOrange else LabCyan,
                    trackColor = LabSurfaceElevated,
                    strokeCap = StrokeCap.Round
                )
            }
        }

        if (isGpuPhase) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                GlViewportBox(
                    renderer = gpuRenderer,
                    renderContinuously = true,
                    modifier = Modifier.fillMaxSize()
                )

                // Live FPS Telemetry HUD Overlay
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = LabObsidian.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, LabOrange.copy(alpha = 0.6f))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text("FPS SAAT INI", style = MaterialTheme.typography.labelSmall, color = LabTextSecondary)
                            Text(
                                text = String.format(Locale.US, "%.1f", liveState.currentFps),
                                style = TelemetryNumberMedium,
                                color = LabOrange
                            )
                        }
                    }

                    Surface(
                        color = LabObsidian.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, LabCyan.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text("FRAME TIME", style = MaterialTheme.typography.labelSmall, color = LabTextSecondary)
                            Text(
                                text = String.format(Locale.US, "%.1f ms", liveState.frameTimeMs),
                                style = TelemetryNumberMedium,
                                color = LabCyan
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricChipTile(
                    label = "RATA-RATA FPS",
                    value = String.format(Locale.US, "%.1f FPS", liveState.avgFps),
                    accentColor = LabCyan,
                    modifier = Modifier.weight(1f)
                )
                MetricChipTile(
                    label = "SUHU BATERAI",
                    value = String.format(Locale.US, "%.1f °C", liveState.currentTempC),
                    accentColor = thermalColorForTemp(liveState.currentTempC),
                    modifier = Modifier.weight(1f)
                )
            }

            TelemetryLineChart(samples = liveState.samples, showTemperature = true)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricChipTile(
                    label = "SINGLE-CORE",
                    value = if (liveState.singleCoreScore > 0) "${liveState.singleCoreScore}" else "...",
                    accentColor = LabCyan,
                    modifier = Modifier.weight(1f)
                )
                MetricChipTile(
                    label = "MULTI-CORE",
                    value = if (liveState.multiCoreScore > 0) "${liveState.multiCoreScore}" else "...",
                    accentColor = LabOrange,
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = LabSurface,
                border = BorderStroke(1.dp, LabOutline)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Beban Thread & Core CPU",
                        style = MaterialTheme.typography.titleMedium,
                        color = LabTextPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CpuCoreLoadGrid(
                        coreLoads = liveState.coreUtilization,
                        coreFrequenciesMhz = telemetry.coreFrequenciesMhz
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onStop,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("stop_benchmark_button"),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, LabCrimson),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = LabCrimson.copy(alpha = 0.14f),
                contentColor = LabCrimson
            )
        ) {
            Icon(imageVector = Icons.Filled.Stop, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.btn_stop_test),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun CompletedResultPanel(
    record: BenchmarkRecord,
    onDismiss: () -> Unit,
    onRunAgain: () -> Unit,
    onGoHistory: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = LabSurface,
        border = BorderStroke(1.5.dp, LabCyan.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HASIL ${record.mode.displayName.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = LabCyan
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Tutup ringkasan hasil",
                        tint = LabTextSecondary
                    )
                }
            }

            ScoreGaugeRing(
                valueText = "${record.totalScore}",
                label = stringResource(R.string.score_total),
                fraction = (record.totalScore / 8000f).coerceIn(0.18f, 1f),
                accentColor = LabCyan
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (record.singleCoreScore > 0) {
                    MetricChipTile(
                        label = stringResource(R.string.score_single_core).uppercase(),
                        value = "${record.singleCoreScore}",
                        accentColor = LabCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (record.multiCoreScore > 0) {
                    MetricChipTile(
                        label = stringResource(R.string.score_multi_core).uppercase(),
                        value = "${record.multiCoreScore}",
                        accentColor = LabCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (record.gpuScore > 0) {
                    MetricChipTile(
                        label = stringResource(R.string.score_gpu).uppercase(),
                        value = "${record.gpuScore}",
                        accentColor = LabOrange,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (record.avgFps > 0f) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricChipTile(
                        label = stringResource(R.string.score_avg_fps).uppercase(),
                        value = String.format(Locale.US, "%.1f FPS", record.avgFps),
                        accentColor = LabOrange,
                        modifier = Modifier.weight(1f)
                    )
                    MetricChipTile(
                        label = stringResource(R.string.score_low_fps).uppercase(),
                        value = String.format(Locale.US, "%.1f FPS", record.low1PercentFps),
                        accentColor = LabEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    MetricChipTile(
                        label = stringResource(R.string.score_peak_temp).uppercase(),
                        value = String.format(Locale.US, "%.1f °C", record.peakTempC),
                        accentColor = thermalColorForTemp(record.peakTempC),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onGoHistory,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, LabOutline)
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Riwayat")
                }
                Button(
                    onClick = onRunAgain,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LabCyan,
                        contentColor = LabObsidian
                    )
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_run_again))
                }
            }
        }
    }
}

@Composable
private fun LastSessionCard(
    record: BenchmarkRecord,
    onOpenDetail: () -> Unit
) {
    Surface(
        onClick = onOpenDetail,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("latest_summary_detail_button"),
        shape = MaterialTheme.shapes.large,
        color = LabSurface,
        border = BorderStroke(1.dp, LabOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = LabSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Speed,
                            contentDescription = null,
                            tint = LabCyan
                        )
                    }
                }
                Column {
                    Text(
                        text = "Skor Terakhir (${record.mode.displayName})",
                        style = MaterialTheme.typography.titleMedium,
                        color = LabTextPrimary
                    )
                    Text(
                        text = if (record.avgFps > 0f) {
                            "Rata-rata ${String.format(Locale.US, "%.1f", record.avgFps)} FPS • Puncak ${String.format(Locale.US, "%.1f", record.peakTempC)}°C"
                        } else {
                            "Single ${record.singleCoreScore} • Multi ${record.multiCoreScore}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabTextSecondary
                    )
                }
            }
            Text(
                text = "${record.totalScore}",
                style = TelemetryNumberMedium,
                color = LabCyan
            )
        }
    }
}
