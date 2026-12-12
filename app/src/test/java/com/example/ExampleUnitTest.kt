package com.example

import com.example.data.TelemetryPointCodec
import com.example.engine.CpuBenchmarkEngine
import com.example.model.TelemetryPoint
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun telemetryCodec_roundTripsCorrectly() {
        val points = listOf(
            TelemetryPoint(elapsedSec = 1, fps = 58.5f, tempC = 34.2f, cpuLoadPercent = 85f),
            TelemetryPoint(elapsedSec = 2, fps = 55.1f, tempC = 35.0f, cpuLoadPercent = 90f)
        )
        val encoded = TelemetryPointCodec.encode(points)
        val decoded = TelemetryPointCodec.decode(encoded)
        assertEquals(2, decoded.size)
        assertEquals(58.5f, decoded[0].fps, 0.01f)
        assertEquals(35.0f, decoded[1].tempC, 0.01f)
    }

    @Test
    fun cpuStressBurst_executesRealWork() = runTest {
        val engine = CpuBenchmarkEngine()
        val work = engine.runSingleStressBurst(cores = 2)
        assertTrue(work != 0L)
    }
}
