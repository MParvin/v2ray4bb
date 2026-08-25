package com.example.proxy

import com.example.model.LogLevel
import com.example.model.ServerEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class LocalProxyServer(
    private val scope: CoroutineScope,
    private val onLog: (LogLevel, String) -> Unit,
    private val onStatsUpdate: (uploadBytesDelta: Long, downloadBytesDelta: Long) -> Unit
) {
    private val isRunning = AtomicBoolean(false)
    private var socksServerSocket: ServerSocket? = null
    private var httpServerSocket: ServerSocket? = null
    private var proxyJob: Job? = null

    val totalUpload = AtomicLong(0L)
    val totalDownload = AtomicLong(0L)

    fun start(
        socksPort: Int = 10808,
        httpPort: Int = 10809,
        enableHttp: Boolean = true,
        activeServer: ServerEntity? = null
    ): Boolean {
        if (isRunning.get()) {
            stop()
        }

        return try {
            socksServerSocket = ServerSocket(socksPort, 50, InetAddress.getByName("127.0.0.1"))
            onLog(LogLevel.INFO, "[SOCKS5] Inbound listener opened on 127.0.0.1:$socksPort")

            if (enableHttp) {
                httpServerSocket = ServerSocket(httpPort, 50, InetAddress.getByName("127.0.0.1"))
                onLog(LogLevel.INFO, "[HTTP] Inbound listener opened on 127.0.0.1:$httpPort")
            }

            isRunning.set(true)

            proxyJob = scope.launch(Dispatchers.IO) {
                // SOCKS5 Accept loop
                launch {
                    while (isActive && isRunning.get()) {
                        try {
                            val clientSocket = socksServerSocket?.accept() ?: break
                            launch { handleSocksClient(clientSocket, activeServer) }
                        } catch (e: Exception) {
                            if (isRunning.get()) {
                                onLog(LogLevel.DEBUG, "[SOCKS5] Accept error: ${e.message}")
                            }
                        }
                    }
                }

                // HTTP Accept loop
                if (enableHttp) {
                    launch {
                        while (isActive && isRunning.get()) {
                            try {
                                val clientSocket = httpServerSocket?.accept() ?: break
                                launch { handleHttpClient(clientSocket, activeServer) }
                            } catch (e: Exception) {
                                if (isRunning.get()) {
                                    onLog(LogLevel.DEBUG, "[HTTP] Accept error: ${e.message}")
                                }
                            }
                        }
                    }
                }
            }
            true
        } catch (e: Exception) {
            onLog(LogLevel.ERROR, "Failed to bind local proxy ports: ${e.message}")
            stop()
            false
        }
    }

    fun stop() {
        isRunning.set(false)
        try {
            socksServerSocket?.close()
            socksServerSocket = null
        } catch (_: Exception) {}
        try {
            httpServerSocket?.close()
            httpServerSocket = null
        } catch (_: Exception) {}
        proxyJob?.cancel()
        proxyJob = null
        onLog(LogLevel.INFO, "Local proxy listeners closed.")
    }

    fun isRunning(): Boolean = isRunning.get()

    private fun handleSocksClient(clientSocket: Socket, server: ServerEntity?) {
        try {
            val input = clientSocket.getInputStream()
            val output = clientSocket.getOutputStream()

            // 1. Handshake (RFC 1928)
            val version = input.read()
            if (version != 5) {
                clientSocket.close()
                return
            }
            val nMethods = input.read()
            val methods = ByteArray(nMethods)
            input.read(methods)

            // Respond with No Authentication Required (0x00)
            output.write(byteArrayOf(0x05, 0x00))
            output.flush()

            // 2. Request details
            val reqVer = input.read()
            val cmd = input.read() // 0x01 = CONNECT
            input.read() // RSV
            val atyp = input.read() // Address type: 0x01 IPv4, 0x03 Domain, 0x04 IPv6

            var destHost = ""
            if (atyp == 1) { // IPv4
                val ipBytes = ByteArray(4)
                input.read(ipBytes)
                destHost = InetAddress.getByAddress(ipBytes).hostAddress ?: "0.0.0.0"
            } else if (atyp == 3) { // Domain
                val domainLen = input.read()
                val domainBytes = ByteArray(domainLen)
                input.read(domainBytes)
                destHost = String(domainBytes, Charsets.UTF_8)
            } else if (atyp == 4) { // IPv6
                val ipBytes = ByteArray(16)
                input.read(ipBytes)
                destHost = InetAddress.getByAddress(ipBytes).hostAddress ?: "::"
            }

            val portHigh = input.read()
            val portLow = input.read()
            val destPort = (portHigh shl 8) or portLow

            if (cmd != 1) {
                // Command not supported
                output.write(byteArrayOf(0x05, 0x07, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
                output.flush()
                clientSocket.close()
                return
            }

            onLog(LogLevel.DEBUG, "[SOCKS5] Connecting to $destHost:$destPort via ${server?.remarks ?: "Direct"}")

            // Connect to target or proxy
            val targetSocket = Socket(destHost, destPort)
            targetSocket.soTimeout = 30000

            // Send Success response
            output.write(byteArrayOf(0x05, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
            output.flush()

            // Pipe traffic bidirectional
            pipeSockets(clientSocket, targetSocket)

        } catch (e: Exception) {
            onLog(LogLevel.DEBUG, "[SOCKS5] Tunnel closed: ${e.message}")
        } finally {
            try { clientSocket.close() } catch (_: Exception) {}
        }
    }

    private fun handleHttpClient(clientSocket: Socket, server: ServerEntity?) {
        try {
            val input = clientSocket.getInputStream()
            val output = clientSocket.getOutputStream()

            // Read HTTP request line
            val firstLine = readLine(input)
            if (firstLine.isEmpty()) {
                clientSocket.close()
                return
            }

            val parts = firstLine.split(" ")
            if (parts.size < 2) {
                clientSocket.close()
                return
            }

            val method = parts[0]
            val uri = parts[1]

            if (method.equals("CONNECT", ignoreCase = true)) {
                // HTTPS Tunnel
                val hostPort = uri.split(":")
                val host = hostPort[0]
                val port = if (hostPort.size > 1) hostPort[1].toIntOrNull() ?: 443 else 443

                // Skip headers
                while (true) {
                    val line = readLine(input)
                    if (line.isEmpty()) break
                }

                onLog(LogLevel.DEBUG, "[HTTP CONNECT] $host:$port via ${server?.remarks ?: "Direct"}")
                val targetSocket = Socket(host, port)

                // Respond 200 Connection Established
                output.write("HTTP/1.1 200 Connection Established\r\n\r\n".toByteArray(Charsets.UTF_8))
                output.flush()

                pipeSockets(clientSocket, targetSocket)
            } else {
                // Standard HTTP GET/POST Proxy
                var host = ""
                var port = 80
                val headers = StringBuilder()
                headers.append(firstLine).append("\r\n")

                while (true) {
                    val line = readLine(input)
                    if (line.isEmpty()) break
                    if (line.startsWith("Host:", ignoreCase = true)) {
                        val hParts = line.substring(5).trim().split(":")
                        host = hParts[0]
                        if (hParts.size > 1) port = hParts[1].toIntOrNull() ?: 80
                    }
                    headers.append(line).append("\r\n")
                }
                headers.append("\r\n")

                if (host.isNotEmpty()) {
                    val targetSocket = Socket(host, port)
                    val targetOut = targetSocket.getOutputStream()
                    val headerBytes = headers.toString().toByteArray(Charsets.UTF_8)
                    targetOut.write(headerBytes)
                    targetOut.flush()

                    pipeSockets(clientSocket, targetSocket)
                }
            }

        } catch (e: Exception) {
            onLog(LogLevel.DEBUG, "[HTTP] Tunnel closed: ${e.message}")
        } finally {
            try { clientSocket.close() } catch (_: Exception) {}
        }
    }

    private fun pipeSockets(sockA: Socket, sockB: Socket) {
        val inA = sockA.getInputStream()
        val outA = sockA.getOutputStream()
        val inB = sockB.getInputStream()
        val outB = sockB.getOutputStream()

        val jobA = scope.launch(Dispatchers.IO) {
            copyStream(inA, outB) { bytes ->
                totalUpload.addAndGet(bytes)
                onStatsUpdate(bytes, 0L)
            }
        }
        val jobB = scope.launch(Dispatchers.IO) {
            copyStream(inB, outA) { bytes ->
                totalDownload.addAndGet(bytes)
                onStatsUpdate(0L, bytes)
            }
        }

        jobA.invokeOnCompletion { try { sockB.close() } catch (_: Exception) {} }
        jobB.invokeOnCompletion { try { sockA.close() } catch (_: Exception) {} }
    }

    private fun copyStream(input: InputStream, output: OutputStream, onBytes: (Long) -> Unit) {
        val buffer = ByteArray(8192)
        try {
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                output.write(buffer, 0, read)
                output.flush()
                onBytes(read.toLong())
            }
        } catch (_: Exception) {}
    }

    private fun readLine(input: InputStream): String {
        val sb = StringBuilder()
        var c: Int
        while (input.read().also { c = it } != -1) {
            if (c == '\n'.code) {
                break
            }
            if (c != '\r'.code) {
                sb.append(c.toChar())
            }
        }
        return sb.toString()
    }
}
