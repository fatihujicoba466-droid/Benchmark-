package com.example.data

import com.example.model.BenchmarkRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class BenchmarkRepository(private val dao: BenchmarkDao) {
    val records: Flow<List<BenchmarkRecord>> = dao.observeAllRecords()
        .map { list -> list.map { it.toDomain() } }

    suspend fun saveRecord(record: BenchmarkRecord): Long {
        return dao.insertRecord(record.toEntity())
    }

    suspend fun deleteRecord(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearAll() {
        dao.deleteAll()
    }
}
