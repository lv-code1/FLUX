package app.flux.ai

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Optional, free, on-device FLUX chat model.
 *
 * The model stays in app-private storage. Engine and Conversation are owned
 * by one single-thread executor and are never initialized on the UI thread.
 */
internal class AndroidLocalAiBackend(context: Context) : AiChatBackend {
    private val appContext = context.applicationContext
    private val modelFile = File(appContext.filesDir, "ai/qwen3_0.6b_nothink_q4_block32_ekv1280.litertlm")
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "FLUX-Local-AI").apply { isDaemon = true }
    }
    private val engineDispatcher = executor.asCoroutineDispatcher()
    private val mutableState = MutableStateFlow(AiChatState(downloaded = isValidModel()))
    override val state: StateFlow<AiChatState> = mutableState.asStateFlow()

    private var engine: Engine? = null
    private var conversation: Conversation? = null

    override suspend fun downloadModel() {
        if (isValidModel()) {
            mutableState.value = mutableState.value.copy(downloaded = true, error = null)
            return
        }
        mutableState.value = mutableState.value.copy(downloadProgress = 0f, error = null)
        withContext(Dispatchers.IO) {
            val parent = modelFile.parentFile ?: error("Cannot prepare model folder")
            check(parent.exists() || parent.mkdirs()) { "Cannot create model folder" }
            val temporary = File(parent, modelFile.name + ".part")
            val digest = MessageDigest.getInstance("SHA-256")
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 30_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "FLUX-Android")
                }
                check(connection.responseCode in 200..299) { "Model download failed: HTTP ${connection.responseCode}" }
                val total = connection.contentLengthLong
                connection.inputStream.use { input ->
                    temporary.outputStream().buffered().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var copied = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            digest.update(buffer, 0, count)
                            copied += count
                            if (total > 0) mutableState.value = mutableState.value.copy(downloadProgress = (copied.toFloat() / total).coerceIn(0f, 1f))
                        }
                        output.flush()
                        check(copied >= MIN_MODEL_BYTES) { "The downloaded model is incomplete (${copied / (1024 * 1024)} MB)." }
                        if (total > 0) check(copied == total) { "Model download ended early." }
                        val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                        check(actualSha256.equals(MODEL_SHA256, ignoreCase = true)) { "Model checksum mismatch. The partial download was discarded." }
                    }
                }
                check(temporary.renameTo(modelFile)) { "Could not finalize the downloaded model." }
                mutableState.value = mutableState.value.copy(downloaded = true, downloadProgress = null, error = null)
            } catch (failure: Exception) {
                temporary.delete()
                mutableState.value = mutableState.value.copy(downloadProgress = null, error = failure.localizedMessage ?: "Model download failed.")
                throw failure
            } finally {
                connection?.disconnect()
            }
        }
    }

    override suspend fun loadModel() {
        check(isValidModel()) { "Сначала скачай локальную модель." }
        if (mutableState.value.ready) return
        mutableState.value = mutableState.value.copy(loading = true, error = null)
        try {
            withContext(engineDispatcher) {
                val candidate = Engine(
                    EngineConfig(
                        modelPath = modelFile.absolutePath,
                        backend = Backend.CPU(),
                        cacheDir = appContext.cacheDir.absolutePath,
                    ),
                )
                try {
                    candidate.initialize()
                    val chat = candidate.createConversation(
                        ConversationConfig(
                            systemInstruction = Contents.of(
                                "You are FLUX AI, a friendly and skilled video editing assistant. Reply in the user's language. " +
                                    "Help with many editing genres: gaming, AMV/velocity, music videos, cinematic, vlog, short-form, tutorials, " +
                                    "podcasts, documentary, travel, product, sports, comedy, aesthetic and mixed styles. " +
                                    "Give practical, editable suggestions. Do not claim to have inspected footage, heard audio, detected beats, " +
                                    "or changed a project unless the app actually supplied that information or action. " +
                                    "All timeline changes require the user's approval. Be concise, warm and creative.",
                            ),
                            samplerConfig = SamplerConfig(temperature = 0.72, topK = 40, topP = 0.9),
                        ),
                    )
                    engine = candidate
                    conversation = chat
                } catch (failure: Exception) {
                    runCatching { candidate.close() }
                    throw failure
                }
            }
            mutableState.value = mutableState.value.copy(downloaded = true, loading = false, ready = true, error = null)
        } catch (failure: Exception) {
            mutableState.value = mutableState.value.copy(loading = false, error = failure.localizedMessage ?: "Model initialization failed.")
            throw failure
        }
    }

    override suspend fun sendMessage(prompt: String, onToken: (String) -> Unit) {
        require(prompt.isNotBlank()) { "Message cannot be empty." }
        withContext(engineDispatcher) {
            val active = checkNotNull(conversation) { "Загрузи и запусти локальную модель." }
            active.sendMessageStream(prompt, maxOutputToken = 512).collect { message ->
                val chunk = message.toString()
                if (chunk.isNotEmpty()) {
                    withContext(Dispatchers.Main.immediate) { onToken(chunk) }
                }
            }
        }
    }

    private fun isValidModel(): Boolean = modelFile.isFile && modelFile.length() >= MIN_MODEL_BYTES

    private companion object {
        const val MIN_MODEL_BYTES = 250L * 1024L * 1024L
        const val MODEL_SHA256 = "2df6821ec12702dafd33915e7a1a1adc7c4b053f3672fd9555dfaf3a114c4139"
        const val MODEL_URL =
            "https://huggingface.co/litert-community/Qwen3-0.6B-int4/resolve/main/qwen3_0.6b_nothink_q4_block32_ekv1280.litertlm"
    }
}
