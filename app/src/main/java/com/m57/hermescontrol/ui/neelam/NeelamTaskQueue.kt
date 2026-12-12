package com.m57.hermescontrol.ui.neelam

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

@Serializable
data class NeelamTask(
    val id: String,
    val title: String,
    val agent: NeelamAgent,
    val priority: TaskPriority,
    val status: TaskStatus,
    val createdAt: Long,
    val completedAt: Long? = null,
    val resultSummary: String? = null,
)

enum class TaskPriority { HIGH, NORMAL, LOW }

enum class TaskStatus { PENDING, RUNNING, DONE, FAILED }

/**
 * Persistent, sequential task queue. JSON lives in filesDir and is replaced via
 * a temp file + atomic move so a crash cannot leave a half-written queue.
 *
 * Execution is injected by the ViewModel so the queue stays a pure state/policy
 * layer and reuses the existing Hermes RPC/WS client rather than adding networking.
 */
class NeelamTaskQueue(
    private val context: Context,
    private val execute: suspend (NeelamTask) -> String,
) {
    private val json =
        Json {
            ignoreUnknownKeys = true
            prettyPrint = true
            encodeDefaults = true
        }

    private val file = File(context.filesDir, "neelam_tasks.json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val runnerMutex = Mutex()
    private var runnerJob: Job? = null
    private var runAll = false

    private val _tasks = MutableStateFlow<List<NeelamTask>>(emptyList())
    val tasks: StateFlow<List<NeelamTask>> = _tasks.asStateFlow()

    init {
        load()
    }

    fun enqueue(task: NeelamTask): NeelamTask {
        val safe = task.copy(id = task.id.ifBlank { UUID.randomUUID().toString() })
        _tasks.update { current -> current + safe }
        persist()
        runAll()
        return safe
    }

    fun runNext() {
        scope.launch {
            runnerMutex.withLock {
                if (runnerJob?.isActive == true) {
                    if (runAll) return@withLock
                }
                runAll = false
                runnerJob = scope.launch { runLoop() }
            }
        }
    }

    fun runAll() {
        scope.launch {
            runnerMutex.withLock {
                if (runnerJob?.isActive == true) {
                    runAll = true
                    return@withLock
                }
                runAll = true
                runnerJob = scope.launch { runLoop() }
            }
        }
    }

    fun cancelCurrent() {
        runnerJob?.cancel()
        runnerJob = null
        val next =
            _tasks.value.map { task ->
                if (task.status ==
                    TaskStatus.RUNNING
                ) {
                    task.copy(status = TaskStatus.PENDING, resultSummary = null)
                } else {
                    task
                }
            }
        _tasks.value = next
        persist()
    }

    fun retry(id: String) {
        val next =
            _tasks.value.map { task ->
                if (task.id == id) {
                    task.copy(status = TaskStatus.PENDING, completedAt = null, resultSummary = null)
                } else {
                    task
                }
            }
        _tasks.value = next
        persist()
        runAll()
    }

    fun runTask(id: String) {
        if (_tasks.value.none { it.id == id && it.status == TaskStatus.PENDING }) return
        runAll()
    }

    fun delete(id: String) {
        val next = _tasks.value.filterNot { it.id == id }
        _tasks.value = next
        persist()
        if (next.none { it.status == TaskStatus.RUNNING }) {
            runnerJob?.cancel()
            runnerJob = null
        }
    }

    fun clearCompleted() {
        val next = _tasks.value.filterNot { it.status == TaskStatus.DONE }
        _tasks.value = next
        persist()
    }

    fun shutdown() {
        runnerJob?.cancel()
        runnerJob = null
        scope.cancel()
    }

    private suspend fun runLoop() {
        try {
            while (scope.isActive) {
                val task = nextPending() ?: break
                runOne(task)
                if (!runAll) break
            }
        } catch (e: CancellationException) {
            throw e
        }
    }

    private fun nextPending(): NeelamTask? =
        _tasks.value
            .filter { it.status == TaskStatus.PENDING }
            .minWithOrNull(
                compareBy<NeelamTask> { priorityRank(it.priority) }.thenBy { it.createdAt },
            )

    private fun priorityRank(priority: TaskPriority): Int =
        when (priority) {
            TaskPriority.HIGH -> 0
            TaskPriority.NORMAL -> 1
            TaskPriority.LOW -> 2
        }

    private suspend fun runOne(task: NeelamTask) {
        updateStatus(task.id, TaskStatus.RUNNING)
        try {
            val result = execute(task)
            updateTask(task.id) {
                it.copy(
                    status = TaskStatus.DONE,
                    completedAt = System.currentTimeMillis(),
                    resultSummary = result.trim().take(2_000),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updateTask(task.id) {
                it.copy(
                    status = TaskStatus.FAILED,
                    completedAt = System.currentTimeMillis(),
                    resultSummary = (e.message ?: "Task failed").take(500),
                )
            }
        }
    }

    private fun updateStatus(
        id: String,
        status: TaskStatus,
    ) {
        val next = _tasks.value.map { if (it.id == id) it.copy(status = status) else it }
        _tasks.value = next
        persist()
    }

    private fun updateTask(
        id: String,
        transform: (NeelamTask) -> NeelamTask,
    ) {
        val next = _tasks.value.map { if (it.id == id) transform(it) else it }
        _tasks.value = next
        persist()
    }

    private fun persist() {
        val snapshot = _tasks.value
        scope.launch(Dispatchers.IO) {
            runCatching {
                val tmp = File(file.parentFile, "${file.name}.${UUID.randomUUID()}.tmp")
                val serializer = kotlinx.serialization.builtins.ListSerializer(NeelamTask.serializer())
                tmp.writeText(json.encodeToString(serializer, snapshot))
                try {
                    Files.move(
                        tmp.toPath(),
                        file.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE,
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
            }.onFailure {
                // Keep the in-memory queue usable if the disk write is unavailable.
            }
        }
    }

    private fun load() {
        _tasks.value =
            runCatching {
                if (!file.exists()) {
                    emptyList()
                } else {
                    json.decodeFromString(
                        ListSerializer(NeelamTask.serializer()),
                        file.readText(),
                    )
                }
            }.getOrElse { error ->
                file.takeIf { it.exists() }?.renameTo(File(file.parentFile, "${file.name}.corrupt"))
                if (error is kotlinx.serialization.SerializationException) emptyList() else _tasks.value
            }
    }
}
