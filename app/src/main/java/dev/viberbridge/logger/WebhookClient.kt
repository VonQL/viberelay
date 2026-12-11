package dev.viberbridge.logger

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * POSTs one event to the webhook. With a secret set, signs it:
 *   X-Bridge-Timestamp: <ms>
 *   X-Bridge-Signature: sha256=<hex HMAC-SHA256(secret, "<ms>.<body>")>
 * The server answers 200 {"reply": "..."} to reply, or 204 / no "reply" to stay silent.
 */
object WebhookClient {

    sealed interface Result {
        data class Reply(val text: String) : Result
        data object NoReply : Result
        data class Failed(val why: String) : Result
    }

    private const val MAX_REPLY_CHARS = 2000

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    fun post(url: String, secret: String, body: String): Result {
        return try {
            val builder = Request.Builder()
                .url(url)
                .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            if (secret.isNotEmpty()) {
                val ts = System.currentTimeMillis().toString()
                builder.header("X-Bridge-Timestamp", ts)
                builder.header("X-Bridge-Signature", "sha256=" + hmacHex(secret, "$ts.$body"))
            }
            client.newCall(builder.build()).execute().use { resp ->
                when {
                    resp.code == 204 -> Result.NoReply
                    !resp.isSuccessful -> Result.Failed("HTTP ${resp.code}")
                    else -> {
                        val text = resp.body?.string().orEmpty()
                        if (text.isBlank()) {
                            Result.NoReply
                        } else {
                            val json = JSONObject(text)
                            val reply = if (json.isNull("reply")) "" else json.optString("reply", "")
                            if (reply.isBlank()) Result.NoReply else Result.Reply(reply.take(MAX_REPLY_CHARS))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Result.Failed("${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun hmacHex(secret: String, data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(data.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
