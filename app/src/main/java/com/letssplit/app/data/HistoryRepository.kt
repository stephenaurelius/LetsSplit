package com.letssplit.app.data

import android.content.Context
import com.letssplit.app.model.Bill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Stores saved bills as a small JSON file in app-private storage. */
class HistoryRepository(context: Context) {
    private val file = File(context.filesDir, "history.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()

    private val _history = MutableStateFlow<List<Bill>>(emptyList())
    val history: StateFlow<List<Bill>> = _history.asStateFlow()

    suspend fun load() = mutex.withLock {
        _history.value = withContext(Dispatchers.IO) {
            runCatching {
                if (file.exists()) json.decodeFromString<List<Bill>>(file.readText()) else emptyList()
            }.getOrDefault(emptyList())
        }
    }

    suspend fun add(bill: Bill) = update { list -> listOf(bill) + list.filterNot { it.id == bill.id } }

    suspend fun delete(id: String) = update { list -> list.filterNot { it.id == id } }

    private suspend fun update(transform: (List<Bill>) -> List<Bill>) = mutex.withLock {
        val updated = transform(_history.value)
        _history.value = updated
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, "history.json.tmp")
            tmp.writeText(json.encodeToString(updated))
            tmp.renameTo(file)
        }
    }
}
