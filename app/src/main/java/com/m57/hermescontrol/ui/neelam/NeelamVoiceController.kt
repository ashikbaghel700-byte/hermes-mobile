package com.m57.hermescontrol.ui.neelam

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.annotation.MainThread
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * NEELAM voice engine: Android SpeechRecognizer (STT) + TextToSpeech (TTS).
 *
 * All native objects are created/destroyed on the main thread. The controller
 * owns the state machine; NeelamHudViewModel maps it to CompanionState and
 * sends transcripts through the existing Hermes gateway.
 */
class NeelamVoiceController(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)

    private val _state = MutableStateFlow(CompanionState.IDLE)
    val state: StateFlow<CompanionState> = _state.asStateFlow()

    private val _partial = MutableStateFlow("")
    val partial: StateFlow<String> = _partial.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    var onFinal: ((String) -> Unit)? = null
    var onPartial: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var ttsTurn = 0
    private var bargeInActive = false
    private var focusRequested = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val focusListener =
        AudioManager.OnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS) {
                tts?.stop()
                _state.value = CompanionState.IDLE
                releaseFocus()
            }
        }

    private val recognitionListener =
        object : RecognitionListener {
            override fun onReadyToSpeech() {
                if (_state.value != CompanionState.OFFLINE) {
                    _state.value = CompanionState.LISTENING
                }
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                // Final result arrives through onResults; keep listening state until then.
            }

            override fun onError(error: Int) {
                val message = errorMessage(error)
                _state.value = CompanionState.IDLE
                _partial.value = ""
                _error.value = message
                onError?.invoke(message)
            }

            override fun onResults(results: Bundle?) {
                val text =
                    results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull { !it.isNullOrBlank() }
                        .orEmpty()
                _partial.value = ""
                _error.value = null
                _state.value = CompanionState.IDLE
                if (text.isNotBlank()) onFinal?.invoke(text)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text =
                    partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull { !it.isNullOrBlank() }
                        .orEmpty()
                if (text.isNotBlank()) {
                    _partial.value = text
                    _state.value = CompanionState.LISTENING
                    onPartial?.invoke(text)
                }
            }

            override fun onEvent(
                eventType: Int,
                params: Bundle?,
            ) = Unit
        }

    init {
        ensureTts()
    }

    @MainThread
    fun startListening() {
        checkMainThread()
        if (_state.value == CompanionState.OFFLINE) return
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            val message = "Speech recognition is not available on this device"
            _state.value = CompanionState.IDLE
            _error.value = message
            onError?.invoke(message)
            return
        }
        ensureRecognizer() ?: return
        val recognizer = recognizer ?: return
        if (recognizer.isListening) recognizer.cancel()
        _partial.value = ""
        _error.value = null
        _state.value = CompanionState.LISTENING

        val intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("hi", "IN"))
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    "Neelam, bol lo...",
                )
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            }
        if (!recognizer.startListening(intent)) {
            _state.value = CompanionState.IDLE
            val message = "Could not start speech recognition"
            _error.value = message
            onError?.invoke(message)
        }
    }

    @MainThread
    fun cancel() {
        checkMainThread()
        bargeInActive = false
        runCatching { recognizer?.cancel() }
        runCatching { tts?.stop() }
        releaseFocus()
        _partial.value = ""
        _state.value = CompanionState.IDLE
    }

    /** True barge-in: stop TTS + release focus, wait ~150ms, then listen. */
    @MainThread
    fun bargeIn() {
        checkMainThread()
        when (_state.value) {
            CompanionState.SPEAKING -> {
                bargeInActive = true
                runCatching { tts?.stop() }
                releaseFocus()
                scope.launch {
                    delay(150L)
                    bargeInActive = false
                    startListening()
                }
            }

            CompanionState.LISTENING,
            CompanionState.THINKING,
            -> {
                cancel()
            }

            else -> {
                Unit
            }
        }
    }

    @MainThread
    fun speak(text: String) {
        checkMainThread()
        val tts = tts
        if (!ttsReady || tts == null) {
            _state.value = CompanionState.IDLE
            val message = "Text-to-speech is not ready"
            _error.value = message
            onError?.invoke(message)
            return
        }
        if (text.isBlank()) {
            _state.value = CompanionState.IDLE
            return
        }
        if (!requestFocus()) {
            _state.value = CompanionState.IDLE
            val message = "Audio focus is not available"
            _error.value = message
            onError?.invoke(message)
            return
        }
        ttsTurn += 1
        bargeInActive = false
        _state.value = CompanionState.SPEAKING
        val result =
            tts.speak(
                text,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "neelam-$ttsTurn",
            )
        if (result != TextToSpeech.SUCCESS) {
            _state.value = CompanionState.IDLE
            releaseFocus()
            val message = "Text-to-speech failed to start"
            _error.value = message
            onError?.invoke(message)
        }
    }

    @MainThread
    fun beginThinking() {
        if (_state.value != CompanionState.OFFLINE) {
            _state.value = CompanionState.THINKING
        }
    }

    @MainThread
    fun idle() {
        checkMainThread()
        _partial.value = ""
        _state.value =
            if (_state.value == CompanionState.OFFLINE) CompanionState.OFFLINE else CompanionState.IDLE
    }

    @MainThread
    fun release() {
        checkMainThread()
        runCatching { recognizer?.destroy() }
        recognizer = null
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
        releaseFocus()
        scope.cancel()
    }

    private fun ensureTts() {
        if (tts != null) return
        tts =
            TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = tts?.setLanguage(Locale("hi", "IN")) ?: TextToSpeech.LANG_NOT_SUPPORTED
                    val supported =
                        result != TextToSpeech.LANG_NOT_AVAILABLE &&
                            result != TextToSpeech.LANG_NOT_SUPPORTED
                    if (!supported) {
                        tts?.setLanguage(Locale.getDefault())
                    }
                    ttsReady = true
                } else {
                    ttsReady = false
                    _error.value = "Text-to-speech is unavailable"
                }
            }
        tts?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    if (utteranceId == "neelam-$ttsTurn") _state.value = CompanionState.SPEAKING
                }

                override fun onDone(utteranceId: String?) {
                    if (utteranceId == "neelam-$ttsTurn" && !bargeInActive) {
                        _state.value = CompanionState.IDLE
                        releaseFocus()
                    }
                }

                override fun onError(utteranceId: String?) {
                    if (utteranceId == "neelam-$ttsTurn" && !bargeInActive) {
                        _state.value = CompanionState.IDLE
                        releaseFocus()
                        val message = "Text-to-speech failed"
                        _error.value = message
                        onError?.invoke(message)
                    }
                }
            },
        )
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        val existing = recognizer
        if (existing != null) return existing
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) return null
        return runCatching {
            SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(recognitionListener)
            }
        }.getOrNull().also { recognizer = it }
    }

    private fun requestFocus(): Boolean {
        if (!focusRequested) {
            val result =
                audioManager.requestAudioFocus(
                    focusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
                )
            if (result == AudioManager.SRC_OK) focusRequested = true
        }
        return focusRequested
    }

    private fun releaseFocus() {
        if (focusRequested) {
            runCatching { audioManager.abandonAudioFocus(focusListener) }
            focusRequested = false
        }
    }

    private fun errorMessage(error: Int): String =
        when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio input error"
            SpeechRecognizer.ERROR_CLIENT -> "Speech recognition client error"
            SpeechRecognizer.ERROR_NETWORK -> "Network speech recognition error"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
            SpeechRecognizer.ERROR_BUSY -> "Speech recognition is busy"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy"
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> "Language not supported"
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Language unavailable"
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech match"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Speech timed out"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSION -> "Microphone permission is required"
            else -> "Speech recognition error ($error)"
        }

    private fun checkMainThread() {
        check(Looper.myLooper() == Looper.getMainLooper()) {
            "NeelamVoiceController must be used on the main thread"
        }
    }
}
