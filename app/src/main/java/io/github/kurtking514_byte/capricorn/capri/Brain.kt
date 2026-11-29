package io.github.kurtking514_byte.capricorn.capri

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference

/**
 * 7.1: runs her brain ([BrainModel]) with MediaPipe LLM Inference on the phone's CPU.
 * Nothing talks to it yet (7.2); loading on demand / unloading when idle is 7.3.
 */
object Brain {
    private val lock = Object()
    private var llm: LlmInference? = null

    private fun options(path: String) = LlmInference.LlmInferenceOptions.builder()
        .setModelPath(path)
        .setMaxTokens(BrainModel.MAX_TOKENS)
        .setMaxTopK(64)
        .setPreferredBackend(LlmInference.Backend.CPU)
        .build()

    /** Loads it once and closes it again: throws if it can't run on this phone. Background thread. */
    fun test(context: Context, path: String) {
        LlmInference.createFromOptions(context.applicationContext, options(path)).close()
    }

    /** Frees it, if it's loaded. */
    fun unload() {
        synchronized(lock) {
            try { llm?.close() } catch (_: Throwable) { }
            llm = null
        }
    }
}
