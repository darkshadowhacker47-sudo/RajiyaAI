package com.rajiya.ai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rajiya.ai.core.model.ConnectionStatus
import com.rajiya.ai.data.chat.ChatMessage
import com.rajiya.ai.data.chat.ChatRole
import com.rajiya.ai.data.chat.ConversationStore
import com.rajiya.ai.data.gemini.AppSettings
import com.rajiya.ai.data.gemini.GeminiClient
import com.rajiya.ai.data.gemini.GeminiError
import com.rajiya.ai.data.gemini.GeminiException
import com.rajiya.ai.data.gemini.LiveModel
import com.rajiya.ai.data.gemini.ModelsUiState
import com.rajiya.ai.data.gemini.LiveVoice
import com.rajiya.ai.data.gemini.ReplyLanguage
import com.rajiya.ai.data.gemini.SystemPrompt
import com.rajiya.ai.data.gemini.TextModel
import com.rajiya.ai.data.settings.SettingsStore
import com.rajiya.ai.voice.VoiceController
import com.rajiya.ai.voice.VoiceError
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class KeyUiState(
    val draft: String = "",
    val status: ConnectionStatus = ConnectionStatus.NOT_SET,
    val detail: GeminiError? = null,
    val hasUnsavedChanges: Boolean = false,
    val loaded: Boolean = false
)

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isSending: Boolean = false,
    /** Partial answer while streaming. Never persisted; dropped if the request fails. */
    val streamingText: String? = null,
    val error: GeminiError? = null,
    val loaded: Boolean = false
)

/** One activity-scoped ViewModel holding settings, key state and the current conversation. */
class RajiyaViewModel(app: Application) : AndroidViewModel(app) {

    private val settingsStore = SettingsStore(app)
    private val conversationStore = ConversationStore(app)
    private val client = GeminiClient()

    val settings: StateFlow<AppSettings> = settingsStore.settings

    /** The only owner of the microphone, speaker and Live socket. */
    val voice = VoiceController(app, viewModelScope)

    private val _key = MutableStateFlow(KeyUiState())
    val key: StateFlow<KeyUiState> = _key.asStateFlow()

    private val _chat = MutableStateFlow(ChatUiState())
    val chat: StateFlow<ChatUiState> = _chat.asStateFlow()

    private val _models = MutableStateFlow(ModelsUiState())
    val models: StateFlow<ModelsUiState> = _models.asStateFlow()

    private var savedKey: String? = null
    private var sendJob: Job? = null
    private var testJob: Job? = null
    private var modelsJob: Job? = null

    // Conflated channel + single consumer keeps disk writes ordered and drops stale snapshots.
    private val saveRequests = Channel<List<ChatMessage>>(Channel.CONFLATED)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            for (snapshot in saveRequests) conversationStore.save(snapshot)
        }
        viewModelScope.launch {
            val (storedKey, messages) = withContext(Dispatchers.IO) {
                settingsStore.readApiKey() to conversationStore.load()
            }
            savedKey = storedKey
            _key.update {
                it.copy(
                    draft = storedKey.orEmpty(),
                    status = if (storedKey == null) ConnectionStatus.NOT_SET else ConnectionStatus.SAVED,
                    hasUnsavedChanges = false,
                    loaded = true
                )
            }
            _chat.update { it.copy(messages = messages, loaded = true) }
            if (storedKey != null) refreshModels(storedKey)
        }
    }

    // ---------- Settings ----------

    fun setModel(model: TextModel) = settingsStore.setModel(model)

    fun setLanguage(language: ReplyLanguage) = settingsStore.setLanguage(language)

    fun setLiveModel(model: LiveModel) = settingsStore.setLiveModel(model)

    fun setVoice(voice: LiveVoice) = settingsStore.setVoice(voice)

    fun onKeyDraftChange(value: String) {
        testJob?.cancel()
        _key.update {
            it.copy(
                draft = value,
                hasUnsavedChanges = value.trim() != savedKey.orEmpty(),
                // Editing invalidates any earlier test result; the pill goes back to the stored key's state.
                status = if (savedKey == null) ConnectionStatus.NOT_SET else ConnectionStatus.SAVED,
                detail = null
            )
        }
    }

    fun saveApiKey() {
        val value = _key.value.draft.trim()
        testJob?.cancel()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { settingsStore.writeApiKey(value.ifEmpty { null }) }
            if (!ok) {
                _key.update { it.copy(detail = GeminiError.SecureStorageFailed) }
                return@launch
            }
            savedKey = value.ifEmpty { null }
            val keyNow = savedKey
            if (keyNow != null) refreshModels(keyNow) else clearModels()
            _key.update {
                it.copy(
                    draft = value,
                    status = if (savedKey == null) ConnectionStatus.NOT_SET else ConnectionStatus.SAVED,
                    detail = null,
                    hasUnsavedChanges = false
                )
            }
        }
    }

    fun testConnection() {
        val candidate = _key.value.draft.trim()
        if (candidate.isEmpty()) {
            _key.update { it.copy(status = ConnectionStatus.NOT_SET, detail = GeminiError.MissingKey) }
            return
        }
        testJob?.cancel()
        testJob = viewModelScope.launch {
            _key.update { it.copy(status = ConnectionStatus.CHECKING, detail = null) }
            try {
                client.testConnection(candidate)
                _key.update { it.copy(status = ConnectionStatus.CONNECTED, detail = null) }
                refreshModels(candidate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiException) {
                val status = when (e.error) {
                    GeminiError.InvalidKey -> ConnectionStatus.REJECTED
                    GeminiError.NoInternet, GeminiError.Timeout -> ConnectionStatus.OFFLINE
                    // Quota / server problems say nothing about the key itself.
                    else -> if (savedKey == null) ConnectionStatus.NOT_SET else ConnectionStatus.SAVED
                }
                _key.update { it.copy(status = status, detail = e.error) }
            } catch (e: Exception) {
                _key.update { it.copy(status = ConnectionStatus.SAVED, detail = GeminiError.Unknown(null)) }
            }
        }
    }

    // ---------- Chat ----------

    fun sendMessage(raw: String) {
        val text = raw.trim()
        val state = _chat.value
        if (text.isEmpty() || state.isSending || !state.loaded) return
        val message = ChatMessage(UUID.randomUUID().toString(), ChatRole.USER, text, System.currentTimeMillis())
        val updated = state.messages + message
        _chat.update { it.copy(messages = updated, isSending = true, error = null) }
        saveRequests.trySend(updated)
        requestReply()
    }

    /** Re-sends the conversation when the last message is the user's and has no reply. */
    fun retry() {
        val state = _chat.value
        if (state.isSending || state.messages.lastOrNull()?.role != ChatRole.USER) return
        _chat.update { it.copy(isSending = true, error = null) }
        requestReply()
    }

    fun newConversation() {
        sendJob?.cancel()
        _chat.update { it.copy(messages = emptyList(), isSending = false, streamingText = null, error = null) }
        saveRequests.trySend(emptyList())
    }

    private fun requestReply() {
        sendJob?.cancel()
        sendJob = viewModelScope.launch {
            val history = _chat.value.messages
            val apiKey = savedKey
            val current = settings.value
            val answer = StringBuilder()
            try {
                if (apiKey == null) throw GeminiException(GeminiError.MissingKey)
                client.streamGenerate(apiKey, current.model, SystemPrompt.build(current.language), history) { delta ->
                    answer.append(delta)
                    _chat.update { it.copy(streamingText = answer.toString()) }
                }
                val text = answer.toString().trim()
                if (text.isEmpty()) throw GeminiException(GeminiError.EmptyResponse)
                val reply = ChatMessage(UUID.randomUUID().toString(), ChatRole.MODEL, text, System.currentTimeMillis())
                val updated = _chat.value.messages + reply
                _chat.update { it.copy(messages = updated, isSending = false, streamingText = null, error = null) }
                saveRequests.trySend(updated)
                _key.update { it.copy(status = ConnectionStatus.CONNECTED, detail = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiException) {
                // The partial answer is dropped; the user can Retry.
                _chat.update { it.copy(isSending = false, streamingText = null, error = e.error) }
                if (e.error == GeminiError.InvalidKey) {
                    _key.update { it.copy(status = ConnectionStatus.REJECTED, detail = GeminiError.InvalidKey) }
                }
            } catch (e: Exception) {
                _chat.update { it.copy(isSending = false, streamingText = null, error = GeminiError.Unknown(null)) }
            }
        }
    }

    // ---------- Model availability ----------

    private fun refreshModels(apiKey: String) {
        modelsJob?.cancel()
        modelsJob = viewModelScope.launch {
            _models.update { it.copy(checking = true, error = null) }
            try {
                val list = client.listModels(apiKey)
                _models.value = ModelsUiState(models = list)
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiException) {
                _models.value = ModelsUiState(error = e.error)
            } catch (e: Exception) {
                _models.value = ModelsUiState(error = GeminiError.Unknown(null))
            }
        }
    }

    private fun clearModels() {
        modelsJob?.cancel()
        _models.value = ModelsUiState()
    }

    // ---------- Voice ----------

    /** Starts a live voice session. The UI has already made sure RECORD_AUDIO is granted. */
    fun startVoice() {
        if (!_key.value.loaded) return
        val apiKey = savedKey
        if (apiKey == null) {
            voice.fail(VoiceError.MissingKey)
            return
        }
        val current = settings.value
        voice.start(VoiceController.Config(apiKey, current.liveModel, current.voice, current.language))
    }

    fun stopVoice() = voice.stop()

    fun toggleMute() = voice.setMuted(!voice.ui.value.muted)

    fun interrupt() = voice.interrupt()

    /** Called when the app is no longer visible: the microphone must never stay open in the background. */
    fun onAppBackgrounded() = voice.stop()

    override fun onCleared() {
        voice.release()
        super.onCleared()
    }
}
