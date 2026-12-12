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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * NEELAM HUD view-model: live Hermes connection, voice state, transcript
 * forwarding and TTS response. Uses the existing Hermes gateway client only —
 * no duplicate networking.
 */
class NeelamHudViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val voice = NeelamVoiceController(application)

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
                voice.state.value == CompanionState.THINKING,
            -> {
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

    private suspend fun sendToHermes(text: String) {
        val session = ensureSession()
        if (session == null) {
            voice.idle()
            _transcript.value = "Could not open a Hermes session"
            return
        }

        voice.beginThinking()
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
                PromptSubmitParams(sessionId = session, text = text),
            )
            val response = withTimeoutOrNull(120_000L) { reply.await() }.orEmpty()
            val spoken = stripForSpeech(response)
            if (spoken.isBlank()) {
                voice.speak("Koi jawab nahi mila.")
            } else {
                voice.speak(spoken)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            voice.idle()
            _transcript.value = "Message send failed: ${e.message ?: "unknown error"}"
        } finally {
            collector.cancel()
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
        super.onCleared()
    }
}
