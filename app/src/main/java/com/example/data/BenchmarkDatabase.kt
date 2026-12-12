package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.BenchmarkMode
import com.example.model.BenchmarkRecord
import com.example.model.TelemetryPoint
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "benchmark_records")
data class BenchmarkRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long,
    val modeName: String,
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
    val samplesSerialized: String
)

@Dao
interface BenchmarkDao {
    @Query("SELECT * FROM benchmark_records ORDER BY timestampMillis DESC")
    fun observeAllRecords(): Flow<List<BenchmarkRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: BenchmarkRecordEntity): Long

    @Query("DELETE FROM benchmark_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM benchmark_records")
    suspend fun deleteAll()
}

@Database(entities = [BenchmarkRecordEntity::class], version = 1, exportSchema = false)
abstract class BenchLabDatabase : RoomDatabase() {
    abstract fun benchmarkDao(): BenchmarkDao

    companion object {
        @Volatile
        private var INSTANCE: BenchLabDatabase? = null

        fun getInstance(context: Context): BenchLabDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BenchLabDatabase::class.java,
                    "benchlab_history.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object TelemetryPointCodec {
    fun encode(points: List<TelemetryPoint>): String {
        return points.joinToString(";") { p ->
            "${p.elapsedSec},${p.fps},${p.tempC},${p.cpuLoadPercent}"
        }
    }

    fun decode(raw: String): List<TelemetryPoint> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { token ->
            val parts = token.split(",")
            if (parts.size < 4) return@mapNotNull null
            val sec = parts[0].toIntOrNull() ?: return@mapNotNull null
            val fps = parts[1].toFloatOrNull() ?: return@mapNotNull null
            val temp = parts[2].toFloatOrNull() ?: return@mapNotNull null
            val cpu = parts[3].toFloatOrNull() ?: return@mapNotNull null
            TelemetryPoint(sec, fps, temp, cpu)
        }
    }
}

fun BenchmarkRecordEntity.toDomain(): BenchmarkRecord {
    val parsedMode = runCatching { BenchmarkMode.valueOf(modeName) }.getOrDefault(BenchmarkMode.FULL)
    return BenchmarkRecord(
        id = id,
        timestampMillis = timestampMillis,
        mode = parsedMode,
        deviceModel = deviceModel,
        gpuRenderer = gpuRenderer,
        totalScore = totalScore,
        singleCoreScore = singleCoreScore,
        multiCoreScore = multiCoreScore,
        gpuScore = gpuScore,
        avgFps = avgFps,
        low1PercentFps = low1PercentFps,
        stabilityPercent = stabilityPercent,
        durationSec = durationSec,
        startTempC = startTempC,
        peakTempC = peakTempC,
        cpuOpsPerSec = cpuOpsPerSec,
        samples = TelemetryPointCodec.decode(samplesSerialized)
    )
}

fun BenchmarkRecord.toEntity(): BenchmarkRecordEntity {
    return BenchmarkRecordEntity(
        id = id,
        timestampMillis = timestampMillis,
        modeName = mode.name,
        deviceModel = deviceModel,
        gpuRenderer = gpuRenderer,
        totalScore = totalScore,
        singleCoreScore = singleCoreScore,
        multiCoreScore = multiCoreScore,
        gpuScore = gpuScore,
        avgFps = avgFps,
        low1PercentFps = low1PercentFps,
        stabilityPercent = stabilityPercent,
        durationSec = durationSec,
        startTempC = startTempC,
        peakTempC = peakTempC,
        cpuOpsPerSec = cpuOpsPerSec,
        samplesSerialized = TelemetryPointCodec.encode(samples)
    )
}
