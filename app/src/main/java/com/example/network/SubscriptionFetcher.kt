package com.example.network

import android.util.Base64
import com.example.config.UriParser
import com.example.model.ServerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class SubscriptionFetcher {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchSubscription(
        url: String,
        subscriptionId: Long,
        subscriptionName: String
    ): Result<List<ServerEntity>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "v2rayng/1.8.5 (BlackBerry Passport ART)")
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("HTTP Error ${response.code}: ${response.message}"))
            }

            val body = response.body?.string() ?: ""
            if (body.isEmpty()) {
                return@withContext Result.failure(Exception("Empty subscription response"))
            }

            val decodedContent = decodeSubscriptionBody(body)
            val lines = decodedContent.split("\n", "\r").map { it.trim() }.filter { it.isNotEmpty() }

            val servers = mutableListOf<ServerEntity>()
            for (line in lines) {
                val parsed = UriParser.parse(line)
                if (parsed != null) {
                    servers.add(
                        parsed.copy(
                            subscriptionId = subscriptionId,
                            remarks = if (parsed.remarks.isEmpty()) "$subscriptionName Server" else parsed.remarks
                        )
                    )
                }
            }

            if (servers.isEmpty()) {
                return@withContext Result.failure(Exception("No valid proxy nodes found in subscription"))
            }

            Result.success(servers)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun decodeSubscriptionBody(body: String): String {
        return try {
            val clean = body.replace('-', '+').replace('_', '/').trim()
            val padded = when (clean.length % 4) {
                2 -> "$clean=="
                3 -> "$clean="
                else -> clean
            }
            val decodedBytes = Base64.decode(padded, Base64.DEFAULT)
            String(decodedBytes, Charsets.UTF_8)
        } catch (_: Exception) {
            body // Return raw text if not base64 encoded
        }
    }
}
