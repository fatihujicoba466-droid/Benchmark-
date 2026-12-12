package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BenchLabDatabase
import com.example.data.BenchmarkRepository
import com.example.engine.DeviceTelemetryMonitor
import com.example.model.BenchmarkMode
import com.example.model.BenchmarkRecord
import com.example.model.TelemetryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: BenchLabDatabase
    private lateinit var repository: BenchmarkRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BenchLabDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BenchmarkRepository(db.benchmarkDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun appName_matchesBenchLab() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("BenchLab", appName)
    }

    @Test
    fun telemetryMonitor_readsDeviceInfo() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = DeviceTelemetryMonitor(context)
        val snap = monitor.readSnapshot()
        assertTrue(snap.cpuCores >= 1)
        assertTrue(snap.deviceModel.isNotBlank())
    }

    @Test
    fun repository_savesAndDeletesRecord() = runTest {
        val record = BenchmarkRecord(
            timestampMillis = 1700000000000L,
            mode = BenchmarkMode.FULL,
            deviceModel = "Test Device",
            gpuRenderer = "Test GPU",
            totalScore = 4520,
            singleCoreScore = 1120,
            multiCoreScore = 3850,
            gpuScore = 2490,
            avgFps = 59.2f,
            low1PercentFps = 52.4f,
            stabilityPercent = 91.5f,
            durationSec = 18,
            startTempC = 31.0f,
            peakTempC = 36.4f,
            cpuOpsPerSec = 42000L,
            samples = listOf(TelemetryPoint(1, 59.2f, 32.0f, 80f))
        )

        val insertedId = repository.saveRecord(record)
        assertTrue(insertedId > 0L)

        val listAfterInsert = repository.records.first()
        assertEquals(1, listAfterInsert.size)
        assertEquals(4520, listAfterInsert.first().totalScore)

        repository.deleteRecord(insertedId)
        val listAfterDelete = repository.records.first()
        assertTrue(listAfterDelete.isEmpty())
    }
}
