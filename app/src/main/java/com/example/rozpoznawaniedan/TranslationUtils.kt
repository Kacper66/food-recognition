package com.example.rozpoznawaniedan

import android.os.Handler
import android.os.Looper
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference

object TranslationUtils {
    private const val MAX_CHUNK_SIZE = 1500
    private val deepLApiService = DeepLApiService.create()

    fun splitText(text: String): List<String> {
        val chunks = mutableListOf<String>()
        var currentChunk = StringBuilder()

        text.split(" ").forEach { word ->
            if (currentChunk.length + word.length + 1 <= MAX_CHUNK_SIZE) {
                if (currentChunk.isNotEmpty()) {
                    currentChunk.append(" ")
                }
                currentChunk.append(word)
            } else {
                chunks.add(currentChunk.toString())
                currentChunk = StringBuilder(word)
            }
        }

        if (currentChunk.isNotEmpty()) {
            chunks.add(currentChunk.toString())
        }

        return chunks
    }

    fun translateText(text: String, callback: (String) -> Unit) {
        val chunks = splitText(text)
        val translatedChunks = mutableListOf<String>()
        val latch = CountDownLatch(chunks.size)
        val error = AtomicReference<Exception?>(null)
        val handler = Handler(Looper.getMainLooper())

        chunks.forEach { chunk ->
            deepLApiService.translateText(chunk).enqueue(object : Callback<DeepLTranslationResponse> {
                override fun onResponse(
                    call: Call<DeepLTranslationResponse>,
                    response: Response<DeepLTranslationResponse>
                ) {
                    if (response.isSuccessful) {
                        response.body()?.translations?.firstOrNull()?.let { translation ->
                            translatedChunks.add(translation.text)
                        } ?: run {
                            translatedChunks.add(chunk)
                        }
                    } else {
                        translatedChunks.add(chunk)
                    }
                    latch.countDown()
                }

                override fun onFailure(call: Call<DeepLTranslationResponse>, t: Throwable) {
                    error.set(Exception(t))
                    translatedChunks.add(chunk)
                    latch.countDown()
                }
            })
        }

        Thread {
            latch.await()
            if (error.get() != null) {
            }
            val translatedText = translatedChunks.joinToString(" ")
            handler.post { callback(translatedText) }
        }.start()
    }
}