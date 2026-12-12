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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BenchmarkMode
import com.example.model.BenchmarkRecord
import com.example.ui.components.MetricChipTile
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
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextPrimary
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.TelemetryNumberMedium
import com.example.ui.theme.TelemetryNumberSmall
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HistoryScreen(
    records: List<BenchmarkRecord>,
    isCompareMode: Boolean,
    compareSelectedIds: List<Long>,
    detailRecord: BenchmarkRecord?,
    onToggleCompareMode: () -> Unit,
    onToggleSelectForCompare: (Long) -> Unit,
    onOpenDetail: (BenchmarkRecord) -> Unit,
    onCloseDetail: () -> Unit,
    onDeleteRecord: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = LabTextPrimary
                    )
                    if (records.size >= 2) {
                        OutlinedButton(
                            onClick = onToggleCompareMode,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("toggle_compare_button"),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, if (isCompareMode) LabOrange else LabCyan),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isCompareMode) LabOrangeContainer.copy(alpha = 0.5f) else LabCyanContainer.copy(alpha = 0.4f),
                                contentColor = if (isCompareMode) LabOrange else LabCyan
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CompareArrows,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isCompareMode) {
                                    stringResource(R.string.btn_cancel_compare)
                                } else {
                                    stringResource(R.string.btn_compare)
                                }
                            )
                        }
                    }
                }
            }

            if (isCompareMode) {
                item {
                    val selectedRecords = compareSelectedIds.mapNotNull { id ->
                        records.find { it.id == id }
                    }
                    if (selectedRecords.size == 2) {
                        CompareRecordsCard(
                            first = selectedRecords[0],
                            second = selectedRecords[1]
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = LabCyanContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, LabCyan.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "${stringResource(R.string.compare_hint)} (${selectedRecords.size}/2 dipilih)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabCyan,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            if (records.isEmpty()) {
                item {
                    EmptyHistoryCard()
                }
            } else {
                items(records, key = { it.id }) { record ->
                    val isSelected = compareSelectedIds.contains(record.id)
                    HistoryRecordCard(
                        record = record,
                        isCompareMode = isCompareMode,
                        isSelected = isSelected,
                        onClick = {
                            if (isCompareMode) {
                                onToggleSelectForCompare(record.id)
                            } else {
                                onOpenDetail(record)
                            }
                        },
                        onDelete = { onDeleteRecord(record.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (detailRecord != null) {
        BenchmarkDetailDialog(
            record = detailRecord,
            onDismiss = onCloseDetail,
            onDelete = { onDeleteRecord(detailRecord.id) }
        )
    }
}

@Composable
private fun EmptyHistoryCard() {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        shape = MaterialTheme.shapes.large,
        color = LabSurface,
        border = BorderStroke(1.dp, LabOutline)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = LabSurfaceElevated,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Analytics,
                        contentDescription = null,
                        tint = LabCyan,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.history_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = LabTextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.history_empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = LabTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun HistoryRecordCard(
    record: BenchmarkRecord,
    isCompareMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val badgeColor = when (record.mode) {
        BenchmarkMode.FULL -> LabCyan
        BenchmarkMode.CPU -> LabEmerald
        BenchmarkMode.GPU -> LabOrange
        BenchmarkMode.STRESS -> LabCrimson
    }
    val dateStr = formatTimestamp(record.timestampMillis)

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_record_${record.id}"),
        shape = MaterialTheme.shapes.large,
        color = if (isSelected) LabSurfaceElevated else LabSurface,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) LabCyan else LabOutline
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = badgeColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = record.mode.shortCode,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabTextSecondary
                    )
                }

                if (isCompareMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (isSelected) "Dipilih untuk perbandingan" else "Pilih untuk dibandingkan",
                        tint = if (isSelected) LabCyan else LabTextMuted
                    )
                } else {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Hapus riwayat pengujian",
                            tint = LabTextMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (record.mode == BenchmarkMode.STRESS) {
                        Text(
                            text = "Stabilitas ${record.stabilityPercent.roundToInt()}% (${record.durationSec / 60}m)",
                            style = MaterialTheme.typography.titleMedium,
                            color = LabTextPrimary
                        )
                    } else {
                        Text(
                            text = record.mode.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = LabTextPrimary
                        )
                    }

                    val subline = buildList {
                        if (record.singleCoreScore > 0) add("SC ${record.singleCoreScore}")
                        if (record.multiCoreScore > 0) add("MC ${record.multiCoreScore}")
                        if (record.gpuScore > 0) add("GPU ${record.gpuScore}")
                        if (record.avgFps > 0f) add("${String.format(Locale.US, "%.1f", record.avgFps)} FPS")
                        add("${String.format(Locale.US, "%.1f", record.peakTempC)}°C")
                    }.joinToString(" • ")

                    Text(
                        text = subline,
                        style = TelemetryNumberSmall,
                        color = LabTextSecondary
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (record.mode == BenchmarkMode.STRESS) "STABILITAS" else "SKOR",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabTextMuted
                    )
                    Text(
                        text = if (record.mode == BenchmarkMode.STRESS) {
                            "${record.stabilityPercent.roundToInt()}%"
                        } else {
                            "${record.totalScore}"
                        },
                        style = TelemetryNumberMedium,
                        color = badgeColor
                    )
                }
            }
        }
    }
}

@Composable
private fun CompareRecordsCard(
    first: BenchmarkRecord,
    second: BenchmarkRecord
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = LabSurface,
        border = BorderStroke(1.5.dp, LabCyan.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "PERBANDINGAN SESI (A vs B)",
                style = MaterialTheme.typography.labelMedium,
                color = LabCyan
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "A: ${first.mode.shortCode} (${formatTimestamp(first.timestampMillis)})  vs  B: ${second.mode.shortCode} (${formatTimestamp(second.timestampMillis)})",
                style = MaterialTheme.typography.bodyMedium,
                color = LabTextSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))

            CompareMetricRow("Skor Total", first.totalScore.toFloat(), second.totalScore.toFloat(), "")
            CompareMetricRow("Single-Core", first.singleCoreScore.toFloat(), second.singleCoreScore.toFloat(), "")
            CompareMetricRow("Multi-Core", first.multiCoreScore.toFloat(), second.multiCoreScore.toFloat(), "")
            CompareMetricRow("Skor GPU", first.gpuScore.toFloat(), second.gpuScore.toFloat(), "")
            CompareMetricRow("Rata-rata FPS", first.avgFps, second.avgFps, " FPS", decimals = 1)
            CompareMetricRow("Suhu Puncak", first.peakTempC, second.peakTempC, " °C", decimals = 1, lowerIsBetter = true)
        }
    }
}

@Composable
private fun CompareMetricRow(
    label: String,
    valA: Float,
    valB: Float,
    suffix: String,
    decimals: Int = 0,
    lowerIsBetter: Boolean = false
) {
    if (valA <= 0f && valB <= 0f) return

    val fmt = if (decimals == 0) "%.0f" else "%.${decimals}f"
    val strA = String.format(Locale.US, fmt, valA) + suffix
    val strB = String.format(Locale.US, fmt, valB) + suffix

    val deltaPct = if (valA > 0f) ((valB - valA) / valA) * 100f else 0f
    val deltaImproved = if (lowerIsBetter) valB <= valA else valB >= valA
    val deltaColor = when {
        kotlin.math.abs(deltaPct) < 0.5f -> LabTextSecondary
        deltaImproved -> LabEmerald
        else -> LabCrimson
    }
    val deltaPrefix = if (deltaPct >= 0f) "+" else ""
    val deltaText = "$deltaPrefix${String.format(Locale.US, "%.1f", deltaPct)}%"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = LabTextSecondary,
            modifier = Modifier.weight(1.1f)
        )
        Text(
            text = strA,
            style = TelemetryNumberSmall,
            color = LabTextPrimary,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = strB,
            style = TelemetryNumberSmall,
            color = LabTextPrimary,
            modifier = Modifier.weight(0.9f)
        )
        Text(
            text = deltaText,
            style = TelemetryNumberSmall,
            fontWeight = FontWeight.Bold,
            color = deltaColor,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.8f)
        )
    }
}

@Composable
fun BenchmarkDetailDialog(
    record: BenchmarkRecord,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LabSurface,
        title = {
            Column {
                Text(
                    text = record.mode.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = LabTextPrimary
                )
                Text(
                    text = "${formatTimestamp(record.timestampMillis)} • ${record.deviceModel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabTextSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricChipTile(
                        label = "SKOR TOTAL",
                        value = "${record.totalScore}",
                        accentColor = LabCyan,
                        modifier = Modifier.weight(1f)
                    )
                    MetricChipTile(
                        label = "STABILITAS",
                        value = "${record.stabilityPercent.roundToInt()}%",
                        accentColor = LabEmerald,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (record.singleCoreScore > 0) {
                        MetricChipTile(
                            label = "SINGLE-CORE",
                            value = "${record.singleCoreScore}",
                            accentColor = LabCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (record.multiCoreScore > 0) {
                        MetricChipTile(
                            label = "MULTI-CORE",
                            value = "${record.multiCoreScore}",
                            accentColor = LabCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (record.gpuScore > 0) {
                        MetricChipTile(
                            label = "SKOR GPU",
                            value = "${record.gpuScore}",
                            accentColor = LabOrange,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricChipTile(
                        label = "RATA-RATA FPS",
                        value = String.format(Locale.US, "%.1f", record.avgFps),
                        accentColor = LabOrange,
                        modifier = Modifier.weight(1f)
                    )
                    MetricChipTile(
                        label = "SUHU AWAL → PUNCAK",
                        value = String.format(Locale.US, "%.1f → %.1f°C", record.startTempC, record.peakTempC),
                        accentColor = thermalColorForTemp(record.peakTempC),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (record.samples.size >= 2) {
                    TelemetryLineChart(samples = record.samples, showTemperature = true)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = LabCyan)
            }
        },
        dismissButton = {
            TextButton(onClick = onDelete) {
                Text(stringResource(R.string.btn_delete), color = LabCrimson)
            }
        }
    )
}

private fun formatTimestamp(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID"))
    return sdf.format(Date(millis))
}
