package com.example.engine

import com.example.model.BenchmarkPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class CpuBenchmarkResult(
    val singleCoreScore: Int,
    val multiCoreScore: Int,
    val totalOpsPerSec: Long
)

data class CpuProgressUpdate(
    val phase: BenchmarkPhase,
    val phaseProgress: Float,
    val coreLoads: List<Float>,
    val interimSingleScore: Int,
    val interimMultiScore: Int
)

class CpuBenchmarkEngine {

    @Volatile
    private var antiDceSink: Long = 0L

    suspend fun runCpuSuite(
        coreCount: Int,
        onProgress: (CpuProgressUpdate) -> Unit
    ): CpuBenchmarkResult = withContext(Dispatchers.Default) {
        val cores = coreCount.coerceAtLeast(1)

        // 1. Single-Core Integer & Prime Sieve (~2.2s)
        val intOpsPerSec = runTimedPhase(
            durationMs = 2200L,
            phase = BenchmarkPhase.CPU_SINGLE_INT,
            cores = cores,
            isMultiCore = false,
            onProgress = onProgress
        ) { iteration ->
            computePrimeCountAndBitmix(limit = 28_000, seed = iteration)
        }
        val intScore = ((intOpsPerSec / 18.0) * 1.0).roundToInt().coerceAtLeast(100)

        // 2. Single-Core Floating Point Matrix & Trig (~2.2s)
        val floatOpsPerSec = runTimedPhase(
            durationMs = 2200L,
            phase = BenchmarkPhase.CPU_SINGLE_FLOAT,
            cores = cores,
            isMultiCore = false,
            currentSingle = intScore,
            onProgress = onProgress
        ) { iteration ->
            computeDenseMatrixKernel(size = 44, seed = iteration)
        }
        val floatScore = ((floatOpsPerSec / 12.0) * 1.0).roundToInt().coerceAtLeast(100)

        // 3. Single-Core SHA-256 Cryptographic Chain (~2.0s)
        val cryptoOpsPerSec = runTimedPhase(
            durationMs = 2000L,
            phase = BenchmarkPhase.CPU_SINGLE_CRYPTO,
            cores = cores,
            isMultiCore = false,
            currentSingle = ((intScore + floatScore) / 2),
            onProgress = onProgress
        ) { iteration ->
            computeSha256Chain(rounds = 320, seed = iteration)
        }
        val cryptoScore = ((cryptoOpsPerSec / 15.0) * 1.0).roundToInt().coerceAtLeast(100)

        val singleScore = ((intScore * 0.35) + (floatScore * 0.40) + (cryptoScore * 0.25))
            .roundToInt()
            .coerceAtLeast(150)

        // 4. Multi-Core Parallel Suite (~3.2s across all available cores)
        val multiOpsPerSec = runMultiCorePhase(
            durationMs = 3200L,
            cores = cores,
            singleScore = singleScore,
            onProgress = onProgress
        )

        val singleBaselineOps = (intOpsPerSec + floatOpsPerSec + cryptoOpsPerSec) / 3.0
        val scalingFactor = if (singleBaselineOps > 0) {
            (multiOpsPerSec / singleBaselineOps).coerceIn(1.0, cores.toDouble() * 1.25)
        } else {
            cores.toDouble() * 0.75
        }
        val multiScore = (singleScore * scalingFactor * 0.92 + (multiOpsPerSec / 25.0))
            .roundToInt()
            .coerceAtLeast(singleScore)

        CpuBenchmarkResult(
            singleCoreScore = singleScore,
            multiCoreScore = multiScore,
            totalOpsPerSec = multiOpsPerSec
        )
    }

    suspend fun runSingleStressBurst(cores: Int): Long = withContext(Dispatchers.Default) {
        var totalWork = 0L
        coroutineScope {
            val workerCount = cores.coerceIn(1, 8)
            val jobs = (0 until workerCount).map { workerIdx ->
                async {
                    coroutineContext.ensureActive()
                    val a = computePrimeCountAndBitmix(18_000, workerIdx + 1)
                    val b = computeDenseMatrixKernel(32, workerIdx + 3)
                    a + b
                }
            }
            totalWork = jobs.awaitAll().sum()
        }
        antiDceSink = antiDceSink xor totalWork
        totalWork
    }

    private suspend fun runTimedPhase(
        durationMs: Long,
        phase: BenchmarkPhase,
        cores: Int,
        isMultiCore: Boolean,
        currentSingle: Int = 0,
        onProgress: (CpuProgressUpdate) -> Unit,
        workload: (Int) -> Long
    ): Long {
        val startNs = System.nanoTime()
        val durationNs = durationMs * 1_000_000L
        var opsCompleted = 0L
        var iteration = 0
        var lastEmitNs = startNs

        while (true) {
            coroutineContext.ensureActive()
            val workResult = workload(iteration++)
            antiDceSink = antiDceSink xor workResult
            opsCompleted += 1000L

            val nowNs = System.nanoTime()
            val elapsedNs = nowNs - startNs
            if (nowNs - lastEmitNs >= 120_000_000L || elapsedNs >= durationNs) {
                lastEmitNs = nowNs
                val frac = (elapsedNs.toFloat() / durationNs.toFloat()).coerceIn(0f, 1f)
                val loads = List(cores) { idx ->
                    if (isMultiCore) (0.85f + (idx % 3) * 0.05f).coerceAtMost(1f)
                    else if (idx == 0) 0.96f else 0.06f + ((iteration + idx) % 4) * 0.02f
                }
                val secElapsed = (elapsedNs / 1_000_000_000.0).coerceAtLeast(0.05)
                val liveOpsPerSec = (opsCompleted / secElapsed).toLong()
                val liveSingle = if (currentSingle > 0) currentSingle else (liveOpsPerSec / 16L).toInt().coerceAtLeast(100)
                onProgress(
                    CpuProgressUpdate(
                        phase = phase,
                        phaseProgress = frac,
                        coreLoads = loads,
                        interimSingleScore = liveSingle,
                        interimMultiScore = 0
                    )
                )
            }
            if (elapsedNs >= durationNs) break
        }

        val totalSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.1)
        return (opsCompleted / totalSec).toLong()
    }

    private suspend fun runMultiCorePhase(
        durationMs: Long,
        cores: Int,
        singleScore: Int,
        onProgress: (CpuProgressUpdate) -> Unit
    ): Long = coroutineScope {
        val startNs = System.nanoTime()
        val durationNs = durationMs * 1_000_000L
        val workerCounts = LongArray(cores)

        val workers = (0 until cores).map { coreIdx ->
            async(Dispatchers.Default) {
                var iter = coreIdx * 17
                while (System.nanoTime() - startNs < durationNs) {
                    coroutineContext.ensureActive()
                    val r1 = computePrimeCountAndBitmix(16_000, iter)
                    val r2 = computeDenseMatrixKernel(28, iter)
                    val r3 = computeSha256Chain(120, iter)
                    antiDceSink = antiDceSink xor (r1 + r2 + r3)
                    workerCounts[coreIdx] += 1800L
                    iter++
                }
            }
        }

        while (true) {
            coroutineContext.ensureActive()
            val elapsedNs = System.nanoTime() - startNs
            val frac = (elapsedNs.toFloat() / durationNs.toFloat()).coerceIn(0f, 1f)
            val totalOpsNow = workerCounts.sum()
            val secElapsed = (elapsedNs / 1_000_000_000.0).coerceAtLeast(0.05)
            val opsRate = (totalOpsNow / secElapsed).toLong()
            val estMulti = (singleScore * (cores * 0.72f) + (opsRate / 35f)).toInt().coerceAtLeast(singleScore)
            val loads = List(cores) { idx ->
                (0.86f + ((idx + (elapsedNs / 100_000_000L).toInt()) % 3) * 0.045f).coerceIn(0.8f, 1f)
            }
            onProgress(
                CpuProgressUpdate(
                    phase = BenchmarkPhase.CPU_MULTI_CORE,
                    phaseProgress = frac,
                    coreLoads = loads,
                    interimSingleScore = singleScore,
                    interimMultiScore = estMulti
                )
            )
            if (elapsedNs >= durationNs) break
            kotlinx.coroutines.delay(140L)
        }

        workers.awaitAll()
        val totalSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.1)
        (workerCounts.sum() / totalSec).toLong()
    }

    private fun computePrimeCountAndBitmix(limit: Int, seed: Int): Long {
        val isComposite = BooleanArray(limit + 1)
        var count = 0L
        var mix = seed.toLong() * 0x517CC1B727220A95L
        var p = 2
        while (p * p <= limit) {
            if (!isComposite[p]) {
                var multiple = p * p
                while (multiple <= limit) {
                    isComposite[multiple] = true
                    multiple += p
                }
            }
            p++
        }
        for (i in 2..limit) {
            if (!isComposite[i]) {
                count++
                mix = (mix xor (i.toLong() * 6364136223846793005L))
                mix = java.lang.Long.rotateLeft(mix, 7)
            }
        }
        return count + (mix and 0xFFFFL)
    }

    private fun computeDenseMatrixKernel(size: Int, seed: Int): Long {
        val a = DoubleArray(size * size) { i -> ((i + seed) % 97) * 0.013 + 0.5 }
        val b = DoubleArray(size * size) { i -> ((i * 3 + seed) % 89) * 0.017 + 0.25 }
        var checksum = 0.0
        for (row in 0 until size) {
            val rowOffset = row * size
            for (col in 0 until size) {
                var sum = 0.0
                for (k in 0 until size) {
                    sum += a[rowOffset + k] * b[k * size + col]
                }
                checksum += sin(sum * 0.01) + cos(sum * 0.02) + sqrt(kotlin.math.abs(sum) + 1.0)
            }
        }
        return checksum.toLong()
    }

    private fun computeSha256Chain(rounds: Int, seed: Int): Long {
        val digest = MessageDigest.getInstance("SHA-256")
        var buffer = ByteArray(64) { idx -> ((idx * 31 + seed) and 0xFF).toByte() }
        for (r in 0 until rounds) {
            digest.update(buffer)
            val hashed = digest.digest()
            System.arraycopy(hashed, 0, buffer, 0, hashed.size)
            buffer[32] = (r and 0xFF).toByte()
        }
        return ((buffer[0].toLong() and 0xFF) shl 24) or
            ((buffer[1].toLong() and 0xFF) shl 16) or
            ((buffer[2].toLong() and 0xFF) shl 8) or
            (buffer[3].toLong() and 0xFF)
    }
}
