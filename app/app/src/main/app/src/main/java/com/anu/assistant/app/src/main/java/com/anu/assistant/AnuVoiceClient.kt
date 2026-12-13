
package com.anu.assistant

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object AnuVoiceClient {

    private const val BASE_URL =
        "https://YOUR-BACKEND-DOMAIN.com"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun generateVoice(
        context: Context,
        text: String
    ): File = withContext(Dispatchers.IO) {

        val json = JSONObject().apply {
            put("text", text)
        }

        val body = json.toString()
            .toRequestBody(
                "application/json".toMediaType()
            )

        val request = Request.Builder()
            .url("$BASE_URL/tts")
            .post(body)
            .build()

        client.newCall(request).execute().use { response ->

            if (!response.isSuccessful) {
                throw Exception("Voice server error: ${response.code}")
            }

            val audio = response.body?.bytes()
                ?: throw Exception("Audio পাওয়া যায়নি")

            File.createTempFile(
                "anu_voice_",
                ".mp3",
                context.cacheDir
            ).apply {
                writeBytes(audio)
            }
        }
    }
}
