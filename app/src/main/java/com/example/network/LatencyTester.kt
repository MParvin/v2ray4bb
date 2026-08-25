package com.example.network

import com.example.model.ServerEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

object LatencyTester {

    suspend fun testServerLatency(server: ServerEntity, timeoutMs: Int = 3000): Long = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        val socket = Socket()
        try {
            val address = InetSocketAddress(server.address, server.port)
            socket.connect(address, timeoutMs)
            val elapsed = System.currentTimeMillis() - startTime
            elapsed
        } catch (_: Exception) {
            -1L
        } finally {
            try { socket.close() } catch (_: Exception) {}
        }
    }

    suspend fun testAllServers(
        servers: List<ServerEntity>,
        onResult: suspend (id: Long, latency: Long) -> Unit
    ) = coroutineScope {
        val deferreds = servers.map { server ->
            async(Dispatchers.IO) {
                val latency = testServerLatency(server)
                onResult(server.id, latency)
                Pair(server.id, latency)
            }
        }
        deferreds.awaitAll()
    }
}
