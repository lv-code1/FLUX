package app.flux.ai

import android.content.Context
import org.json.JSONObject

internal object AiDesignKeyStore {
    fun hasKey(context: Context): Boolean = false
    fun save(context: Context, value: String) {
        throw UnsupportedOperationException("AI Design is currently available on Android only.")
    }
    fun read(context: Context): String? = null
    fun clear(context: Context) = Unit
}

internal object AiDesignClient {
    suspend fun generate(apiKey: String, prompt: String): JSONObject {
        throw UnsupportedOperationException("AI Design is currently available on Android only.")
    }
}
