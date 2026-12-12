package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.GpuBenchmarkRenderer
import com.example.model.BenchmarkMode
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
fun StressTestScreen(
    telemetry: DeviceTelemetry,
    liveState: LiveBenchmarkState,
    selectedDurationSec: Int,
    latestStressResult: BenchmarkRecord?,
    gpuRenderer: GpuBenchmarkRenderer,
    onSelectDuration: (Int) -> Unit,
    onStartStressTest: () -> Unit,
    onStopStressTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isRunningStress = liveState.isRunning && liveState.mode == BenchmarkMode.STRESS
    KeepScreenOnEffect(enabled = isRunningStress)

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
            if (isRunningStress) {
                item {
                    ActiveStressTestPanel(
                        telemetry = telemetry,
                        liveState = liveState,
                        gpuRenderer = gpuRenderer,
                        onStop = onStopStressTest
                    )
                }
            } else {
                item {
                    StressSetupCard(
                        telemetry = telemetry,
                        selectedDurationSec = selectedDurationSec,
                        isBusy = liveState.isRunning,
                        onSelectDuration = onSelectDuration,
                        onStartStressTest = onStartStressTest
                    )
                }

                if (latestStressResult != null) {
                    item {
                        StressResultSummaryCard(record = latestStressResult)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun StressSetupCard(
    telemetry: DeviceTelemetry,
    selectedDurationSec: Int,
    isBusy: Boolean,
    onSelectDuration: (Int) -> Unit,
    onStartStressTest: () -> Unit
) {
    val durations = listOf(
        60 to "1 Menit",
        180 to "3 Menit",
        300 to "5 Menit"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = LabSurface,
        border = BorderStroke(1.dp, LabOutline)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = LabOrangeContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.LocalFireDepartment,
                            contentDescription = null,
                            tint = LabOrange
                        )
                    }
                }
                Column {
                    Text(
                        text = stringResource(R.string.stress_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = LabTextPrimary
                    )
                    Text(
                        text = "Beban CPU + GPU Berkelanjutan",
                        style = MaterialTheme.typography.labelMedium,
                        color = LabOrange
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.stress_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = LabTextSecondary
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricChipTile(
                    label = "SUHU AWAL",
                    value = String.format(Locale.US, "%.1f °C", telemetry.batteryTempC),
                    accentColor = thermalColorForTemp(telemetry.batteryTempC),
                    modifier = Modifier.weight(1f)
                )
                MetricChipTile(
                    label = "STATUS TERMAL",
                    value = telemetry.thermalStatusLabel,
                    accentColor = LabCyan,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.stress_duration_label),
                style = MaterialTheme.typography.titleMedium,
                color = LabTextPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                durations.forEach { (sec, label) ->
                    val selected = selectedDurationSec == sec
                    val tag = when (sec) {
                        60 -> "duration_1m"
                        180 -> "duration_3m"
                        else -> "duration_5m"
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectDuration(sec) },
                        label = { Text(label) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(tag),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LabOrangeContainer,
                            selectedLabelColor = LabOrange,
                            containerColor = LabSurfaceElevated,
                            labelColor = LabTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            selectedBorderColor = LabOrange,
                            borderColor = LabOutline
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onStartStressTest,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("start_stress_test_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LabOrange,
                    contentColor = LabObsidian
                )
            ) {
                Icon(imageVector = Icons.Filled.LocalFireDepartment, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.btn_start_stress),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ActiveStressTestPanel(
    telemetry: DeviceTelemetry,
    liveState: LiveBenchmarkState,
    gpuRenderer: GpuBenchmarkRenderer,
    onStop: () -> Unit
) {
    val remaining = (liveState.totalDurationSec - liveState.elapsedSec).coerceAtLeast(0)
    val mins = remaining / 60
    val secs = remaining % 60
    val timeStr = String.format(Locale.US, "%02d:%02d", mins, secs)
    val stabilityLive = if (liveState.maxFps > 0f) {
        ((liveState.minFps.coerceAtLeast(1f) / liveState.maxFps) * 100f).coerceIn(0f, 100f)
    } else {
        100f
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = LabSurface,
            border = BorderStroke(1.dp, LabOrange)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STRESS TEST BERJALAN",
                        style = MaterialTheme.typography.labelMedium,
                        color = LabOrange
                    )
                    Text(
                        text = "Sisa $timeStr",
                        style = TelemetryNumberSmall,
                        color = LabTextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { liveState.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = LabOrange,
                    trackColor = LabSurfaceElevated,
                    strokeCap = StrokeCap.Round
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(MaterialTheme.shapes.large)
        ) {
            GlViewportBox(
                renderer = gpuRenderer,
                renderContinuously = true,
                modifier = Modifier.fillMaxSize()
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = LabObsidian.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, LabOrange.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text("FPS", style = MaterialTheme.typography.labelSmall, color = LabTextSecondary)
                        Text(
                            text = String.format(Locale.US, "%.1f", liveState.currentFps),
                            style = TelemetryNumberMedium,
                            color = LabOrange
                        )
                    }
                }
                Surface(
                    color = LabObsidian.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, thermalColorForTemp(liveState.currentTempC).copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text("SUHU", style = MaterialTheme.typography.labelSmall, color = LabTextSecondary)
                        Text(
                            text = String.format(Locale.US, "%.1f °C", liveState.currentTempC),
                            style = TelemetryNumberMedium,
                            color = thermalColorForTemp(liveState.currentTempC)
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
                value = String.format(Locale.US, "%.1f", liveState.avgFps),
                accentColor = LabCyan,
                modifier = Modifier.weight(1f)
            )
            MetricChipTile(
                label = "MIN FPS",
                value = String.format(Locale.US, "%.1f", liveState.minFps),
                accentColor = LabOrange,
                modifier = Modifier.weight(1f)
            )
            MetricChipTile(
                label = "STABILITAS",
                value = "${stabilityLive.roundToInt()}%",
                accentColor = if (stabilityLive >= 80f) LabEmerald else LabOrange,
                modifier = Modifier.weight(1f)
            )
        }

        TelemetryLineChart(samples = liveState.samples, showTemperature = true)

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = LabSurface,
            border = BorderStroke(1.dp, LabOutline)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Saturasi Core CPU",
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

        OutlinedButton(
            onClick = onStop,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("stop_stress_test_button"),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, LabCrimson),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = LabCrimson.copy(alpha = 0.14f),
                contentColor = LabCrimson
            )
        ) {
            Icon(imageVector = Icons.Filled.Stop, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.btn_stop_test), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun StressResultSummaryCard(record: BenchmarkRecord) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = LabSurface,
        border = BorderStroke(1.dp, LabOrange.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "HASIL STRESS TEST (${record.durationSec / 60} MENIT)",
                style = MaterialTheme.typography.labelMedium,
                color = LabOrange
            )
            Spacer(modifier = Modifier.height(8.dp))

            ScoreGaugeRing(
                valueText = "${record.stabilityPercent.roundToInt()}%",
                label = stringResource(R.string.score_stability),
                fraction = (record.stabilityPercent / 100f).coerceIn(0.05f, 1f),
                accentColor = if (record.stabilityPercent >= 80f) LabEmerald else LabOrange
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricChipTile(
                    label = "RATA-RATA FPS",
                    value = String.format(Locale.US, "%.1f", record.avgFps),
                    accentColor = LabCyan,
                    modifier = Modifier.weight(1f)
                )
                MetricChipTile(
                    label = "1% LOW FPS",
                    value = String.format(Locale.US, "%.1f", record.low1PercentFps),
                    accentColor = LabOrange,
                    modifier = Modifier.weight(1f)
                )
                MetricChipTile(
                    label = "SUHU PUNCAK",
                    value = String.format(Locale.US, "%.1f °C", record.peakTempC),
                    accentColor = thermalColorForTemp(record.peakTempC),
                    modifier = Modifier.weight(1f)
                )
            }

            if (record.samples.size >= 2) {
                Spacer(modifier = Modifier.height(12.dp))
                TelemetryLineChart(samples = record.samples, showTemperature = true)
            }
        }
    }
}
