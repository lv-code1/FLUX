package app.flux.ai

import kotlinx.coroutines.flow.StateFlow

data class AiChatState(
    val downloaded: Boolean = false,
    val downloadProgress: Float? = null,
    val loading: Boolean = false,
    val ready: Boolean = false,
    val error: String? = null,
)

interface AiChatBackend {
    val state: StateFlow<AiChatState>
    suspend fun downloadModel()
    suspend fun loadModel()
    suspend fun sendMessage(prompt: String, onToken: (String) -> Unit)
}

object AiChatBackends {
    @Volatile var current: AiChatBackend? = null
        private set

    @Synchronized
    fun installIfAbsent(backend: AiChatBackend) {
        if (current == null) current = backend
    }
}
