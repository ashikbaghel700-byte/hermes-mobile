package com.m57.hermescontrol.ui.neelam

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.m57.hermescontrol.data.session.ActiveSessionHolder
import com.m57.hermescontrol.data.ws.ConnectionStatus
import com.m57.hermescontrol.data.ws.HermesWsClient
import com.m57.hermescontrol.data.ws.WsEvent
import com.m57.hermescontrol.data.ws.contract.DESKTOP_SESSION_SOURCE
import com.m57.hermescontrol.data.ws.contract.HermesRpcCaller
import com.m57.hermescontrol.data.ws.contract.PromptSubmitParams
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.data.ws.contract.SessionCreateParams
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * NEELAM HUD view-model: live Hermes connection, voice state, transcript
 * forwarding and TTS response. Uses the existing Hermes gateway client only —
 * no duplicate networking.
 */
class NeelamHudViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val voice = NeelamVoiceController(application)

    private val taskExecutor: suspend (NeelamTask) -> String = { task ->
        if (HermesWsClient.connectionStatus.value != ConnectionStatus.CONNECTED) {
            error("Hermes is offline")
        }
        askHermes("${task.agent.systemPrefix}\n\n${task.title}")
            ?: error("Hermes returned no response")
    }

    private val queue = NeelamTaskQueue(application, taskExecutor)

    val tasks = queue.tasks

    private val _aiBrief = MutableStateFlow<String?>(null)
    val aiBrief = _aiBrief.asStateFlow()
    val aiBriefLoading = MutableStateFlow(false)

    val voiceState: StateFlow<CompanionState> = voice.state

    private val _transcript = MutableStateFlow("")
    val transcript: StateFlow<String> = _transcript.asStateFlow()

    val hermesConnected: StateFlow<Boolean> =
        HermesWsClient.connectionStatus
            .map { it == ConnectionStatus.CONNECTED }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = HermesWsClient.connectionStatus.value == ConnectionStatus.CONNECTED,
            )

    val companionState: StateFlow<CompanionState> =
        combine(voice.state, hermesConnected) { state, connected ->
            if (connected) state else CompanionState.OFFLINE
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = CompanionState.OFFLINE,
        )

    private var voiceSessionId: String? = null
    private var sendJob: Job? = null

    init {
        voice.onPartial = { text -> _transcript.value = text }
        voice.onFinal = { text ->
            _transcript.value = text
            handleFinalTranscript(text)
        }
        voice.onError = { message ->
            _transcript.value = message
        }
    }

    fun onMicClick() {
        when {
            !hermesConnected.value -> {
                _transcript.value = "Hermes is offline"
                voice.idle()
            }

            voice.state.value == CompanionState.SPEAKING -> {
                voice.bargeIn()
            }

            voice.state.value == CompanionState.LISTENING ||
                voice.state.value == CompanionState.THINKING -> {
                voice.cancel()
            }

            else -> {
                voice.startListening()
            }
        }
    }

    fun onPetTap() = onMicClick()

    fun onScreenLeaving() {
        if (voice.state.value == CompanionState.LISTENING) voice.cancel()
    }

    fun hasMicPermission(): Boolean =
        getApplication<Application>()
            .checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun onPermissionDenied() {
        _transcript.value = "Microphone permission is required"
        voice.idle()
    }

    fun addTask(
        title: String,
        agent: NeelamAgent?,
    ) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val priority =
            when {
                Regex("(?i)\\b(urgent|asap|today)\\b").containsMatchIn(clean) -> TaskPriority.HIGH
                Regex("(?i)\\b(low|someday)\\b").containsMatchIn(clean) -> TaskPriority.LOW
                else -> TaskPriority.NORMAL
            }
        queue.enqueue(
            NeelamTask(
                id = UUID.randomUUID().toString(),
                title = clean,
                agent = agent ?: NeelamAgentRouter.route(clean),
                priority = priority,
                status = TaskStatus.PENDING,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    fun runTask(id: String) = queue.runTask(id)

    fun retryTask(id: String) = queue.retry(id)

    fun deleteTask(id: String) = queue.delete(id)

    fun clearCompleted() = queue.clearCompleted()

    fun cancelCurrent() = queue.cancelCurrent()

    fun generateAiBrief() {
        if (aiBriefLoading.value) return
        aiBriefLoading.value = true
        viewModelScope.launch {
            try {
                val report = NeelamDailyReport.buildLocalReport(queue.tasks.value)
                val prompt =
                    "You are Neelam's executive assistant. Write a crisp 3-bullet executive recap " +
                        "in Hinglish or English based only on this local report. Do not invent data.\n\n" +
                        report.markdown
                _aiBrief.value = askHermes(prompt) ?: report.markdown
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiBrief.value = NeelamDailyReport.buildLocalReport(queue.tasks.value).markdown
            } finally {
                aiBriefLoading.value = false
            }
        }
    }

    fun readAloud() {
        val text =
            _aiBrief.value?.takeIf { it.isNotBlank() }
                ?: NeelamDailyReport.buildLocalReport(queue.tasks.value).markdown
        voice.speak(stripForSpeech(text))
    }

    private fun handleFinalTranscript(text: String) {
        if (!hermesConnected.value) {
            _transcript.value = "Hermes is offline"
            voice.idle()
            return
        }
        sendJob?.cancel()
        sendJob =
            viewModelScope.launch {
                sendToHermes(text)
            }
    }

    private suspend fun askHermes(prompt: String): String? {
        val session = ensureSession() ?: return null
        val reply = CompletableDeferred<String>()
        val collector =
            viewModelScope.launch {
                HermesWsClient.events
                    .filter { event ->
                        event is WsEvent.MessageComplete &&
                            (event.sessionId == session || event.storedSessionId == session)
                    }.collect { event ->
                        val complete = event as WsEvent.MessageComplete
                        if (!reply.isCompleted) reply.complete(complete.text)
                    }
            }

        try {
            HermesRpcCaller.call(
                RpcMethods.PROMPT_SUBMIT,
                PromptSubmitParams(sessionId = session, text = prompt),
            )
            return withTimeoutOrNull(120_000L) { reply.await() }?.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        } finally {
            collector.cancel()
        }
    }

    private suspend fun sendToHermes(text: String) {
        voice.beginThinking()
        val reply = askHermes(text)
        if (reply == null) {
            voice.idle()
            _transcript.value = "Hermes did not reply"
            return
        }
        val spoken = stripForSpeech(reply)
        if (spoken.isBlank()) {
            voice.speak("Koi jawab nahi mila.")
        } else {
            voice.speak(spoken)
        }
    }

    private suspend fun ensureSession(): String? {
        voiceSessionId?.let { return it }
        val active = ActiveSessionHolder.activeSessionId.value
        if (active != null) {
            voiceSessionId = active
            return active
        }
        return runCatching {
            val created =
                HermesRpcCaller.call(
                    RpcMethods.SESSION_CREATE,
                    SessionCreateParams(
                        source = DESKTOP_SESSION_SOURCE,
                        hidden = true,
                        title = "Neelam Voice",
                    ),
                )
            (created.sessionId ?: created.storedSessionId)?.also { voiceSessionId = it }
        }.getOrNull()
    }

    /** Strip markdown and raw URLs so TTS sounds natural. */
    private fun stripForSpeech(input: String): String {
        var text = input
        text = text.replace("```", "")
        text = Regex("`{1,3}").replace(text, "")
        text = text.replace("#", "")
        text = text.replace("**", "")
        text = text.replace("__", "")
        text = Regex("\\[([^\\]]*)\\]\\([^)]*\\)").replace(text, "$1")
        text = Regex("https?://\\S+").replace(text, " ")
        text = text.replace("\n", " ").replace(Regex("\\s+"), " ")
        return text.trim()
    }

    override fun onCleared() {
        voice.release()
        queue.shutdown()
        super.onCleared()
    }
}
