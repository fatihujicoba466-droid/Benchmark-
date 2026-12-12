package com.example.ui.components

import android.opengl.GLSurfaceView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.engine.GpuBenchmarkRenderer
import com.example.model.TelemetryPoint
import com.example.ui.theme.LabCrimson
import com.example.ui.theme.LabCyan
import com.example.ui.theme.LabEmerald
import com.example.ui.theme.LabObsidian
import com.example.ui.theme.LabOrange
import com.example.ui.theme.LabOutline
import com.example.ui.theme.LabSurface
import com.example.ui.theme.LabSurfaceElevated
import com.example.ui.theme.LabTextMuted
import com.example.ui.theme.LabTextSecondary
import com.example.ui.theme.TelemetryNumberLarge
import com.example.ui.theme.TelemetryNumberSmall
import kotlin.math.roundToInt

@Composable
fun GlViewportBox(
    renderer: GpuBenchmarkRenderer,
    renderContinuously: Boolean,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var glView by remember { mutableStateOf<GLSurfaceView?>(null) }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView?.onResume()
                Lifecycle.Event.ON_PAUSE -> glView?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView?.onPause()
        }
    }

    AndroidView(
        modifier = modifier.clip(RoundedCornerShape(14.dp)),
        factory = { context ->
            GLSurfaceView(context).apply {
                setEGLContextClientVersion(2)
                setRenderer(renderer)
                renderMode = if (renderContinuously) {
                    GLSurfaceView.RENDERMODE_CONTINUOUSLY
                } else {
                    GLSurfaceView.RENDERMODE_WHEN_DIRTY
                }
                glView = this
            }
        },
        update = { view ->
            val desiredMode = if (renderContinuously) {
                GLSurfaceView.RENDERMODE_CONTINUOUSLY
            } else {
                GLSurfaceView.RENDERMODE_WHEN_DIRTY
            }
            if (view.renderMode != desiredMode) {
                view.renderMode = desiredMode
                if (!renderContinuously) {
                    view.requestRender()
                }
            }
        }
    )
}

@Composable
fun ScoreGaugeRing(
    valueText: String,
    label: String,
    fraction: Float,
    accentColor: Color = LabCyan,
    size: Dp = 156.dp,
    modifier: Modifier = Modifier
) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 180f, dampingRatio = 0.78f),
        label = "ScoreGaugeSweep"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val strokePx = 12.dp.toPx()
            val arcSize = Size(this.size.width, this.size.height)

            // Track background
            drawArc(
                color = LabSurfaceElevated,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset.Zero,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Active neon arc
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(accentColor, LabOrange, accentColor)
                ),
                startAngle = 135f,
                sweepAngle = 270f * animatedFraction,
                useCenter = false,
                topLeft = Offset.Zero,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = LabTextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = valueText,
                style = TelemetryNumberLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun TelemetryLineChart(
    samples: List<TelemetryPoint>,
    showTemperature: Boolean = true,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = LabObsidian,
        border = BorderStroke(1.dp, LabOutline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showTemperature) "Grafik FPS & Suhu Real-Time" else "Grafik Stabilitas FPS",
                    style = MaterialTheme.typography.labelMedium,
                    color = LabTextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot(color = LabCyan, label = "FPS")
                    if (showTemperature) {
                        LegendDot(color = LabOrange, label = "Suhu °C")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (samples.size < 2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Mengumpulkan sampel telemetri...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabTextMuted
                    )
                }
            } else {
                val maxFps = (samples.maxOfOrNull { it.fps } ?: 60f).coerceAtLeast(30f) * 1.15f
                val minTemp = (samples.minOfOrNull { it.tempC } ?: 25f) - 2f
                val maxTemp = ((samples.maxOfOrNull { it.tempC } ?: 45f) + 2f).coerceAtLeast(minTemp + 5f)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val gridSteps = 3
                    for (i in 0..gridSteps) {
                        val y = h * (i.toFloat() / gridSteps.toFloat())
                        drawLine(
                            color = LabOutline.copy(alpha = 0.6f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                        )
                    }

                    val fpsPath = Path()
                    val fillPath = Path()
                    val tempPath = Path()
                    val stepX = w / (samples.size - 1).coerceAtLeast(1)

                    samples.forEachIndexed { index, pt ->
                        val x = index * stepX
                        val fpsNorm = (pt.fps / maxFps).coerceIn(0f, 1f)
                        val yFps = h - (fpsNorm * (h - 8.dp.toPx())) - 4.dp.toPx()

                        if (index == 0) {
                            fpsPath.moveTo(x, yFps)
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, yFps)
                        } else {
                            fpsPath.lineTo(x, yFps)
                            fillPath.lineTo(x, yFps)
                        }
                        if (index == samples.lastIndex) {
                            fillPath.lineTo(x, h)
                            fillPath.close()
                        }

                        if (showTemperature) {
                            val tempNorm = ((pt.tempC - minTemp) / (maxTemp - minTemp)).coerceIn(0f, 1f)
                            val yTemp = h - (tempNorm * (h - 8.dp.toPx())) - 4.dp.toPx()
                            if (index == 0) tempPath.moveTo(x, yTemp) else tempPath.lineTo(x, yTemp)
                        }
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(LabCyan.copy(alpha = 0.28f), Color.Transparent)
                        )
                    )
                    drawPath(
                        path = fpsPath,
                        color = LabCyan,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    if (showTemperature) {
                        drawPath(
                            path = tempPath,
                            color = LabOrange,
                            style = Stroke(
                                width = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, shape = RoundedCornerShape(4.dp))
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LabTextSecondary
        )
    }
}

@Composable
fun CpuCoreLoadGrid(
    coreLoads: List<Float>,
    coreFrequenciesMhz: List<Int?>,
    modifier: Modifier = Modifier
) {
    val count = maxOf(coreLoads.size, coreFrequenciesMhz.size).coerceAtLeast(1)
    val rows = (0 until count).chunked(2)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { idx ->
                    val load = coreLoads.getOrElse(idx) { 0f }.coerceIn(0f, 1f)
                    val freq = coreFrequenciesMhz.getOrNull(idx)
                    val barColor = when {
                        load >= 0.8f -> LabOrange
                        load >= 0.4f -> LabCyan
                        else -> LabEmerald
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = LabSurface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, LabOutline)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "CORE #$idx",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LabTextSecondary
                                )
                                Text(
                                    text = if (freq != null) "$freq MHz" else "${(load * 100).roundToInt()}%",
                                    style = TelemetryNumberSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = barColor
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(LabSurfaceElevated)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(load.coerceAtLeast(0.04f))
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(barColor)
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun MetricChipTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = LabSurface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, LabOutline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = LabTextSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = TelemetryNumberSmall.copy(
                    fontSize = MaterialTheme.typography.titleMedium.fontSize,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor,
                maxLines = 1
            )
        }
    }
}

fun thermalColorForTemp(tempC: Float): Color {
    return when {
        tempC >= 43f -> LabCrimson
        tempC >= 37f -> LabOrange
        else -> LabEmerald
    }
}
