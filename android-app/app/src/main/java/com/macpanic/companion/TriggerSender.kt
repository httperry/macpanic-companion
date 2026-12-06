package com.macpanic.companion

import android.content.Context
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors

object TriggerSender {
    private val executor = Executors.newSingleThreadExecutor()

    fun send(context: Context, action: String) {
        val appContext = context.applicationContext
        val rawUrl = PanicConfig.getServerUrl(appContext).trim().trimEnd('/')
        val token = PanicConfig.getAuthToken(appContext).trim()

        if (rawUrl.isEmpty() || token.isEmpty()) {
            PanicConfig.setLastStatus(appContext, "Error: Server URL or Auth Token is empty.")
            return
        }

        val endpoint = if (rawUrl.endsWith("/trigger")) rawUrl else "$rawUrl/trigger"

        executor.execute {
            val startedAt = System.currentTimeMillis()
            var conn: HttpURLConnection? = null
            try {
                val url = URL(endpoint)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 5000
                    readTimeout = 5000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    setRequestProperty("Authorization", "Bearer $token")
                }

                val payload = JSONObject().apply {
                    put("action", action)
                    put("timestamp", System.currentTimeMillis())
                    put("id", UUID.randomUUID().toString())
                }

                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }

                val code = conn.responseCode
                val elapsed = System.currentTimeMillis() - startedAt
                if (code in 200..299) {
                    val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                    val deliveredTo = runCatching {
                        JSONObject(responseText).optInt("deliveredTo", 0)
                    }.getOrDefault(0)
                    PanicConfig.setLastStatus(
                        appContext,
                        "Sent '$action' -> $code OK (${elapsed}ms, agents=$deliveredTo)"
                    )
                } else {
                    val errText = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                    PanicConfig.setLastStatus(
                        appContext,
                        "Failed '$action' -> HTTP $code $errText"
                    )
                }
            } catch (e: Exception) {
                PanicConfig.setLastStatus(
                    appContext,
                    "Error sending '$action': ${e.message ?: e.javaClass.simpleName}"
                )
            } finally {
                conn?.disconnect()
            }
        }
    }
}
