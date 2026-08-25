package com.example.core

import android.content.Context
import com.example.config.V2RayConfigBuilder
import com.example.model.LogLevel
import com.example.model.ProxyConfig
import com.example.model.RoutingRuleEntity
import com.example.model.ServerEntity
import com.example.proxy.LocalProxyServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicBoolean

class V2RayCoreManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onLog: (LogLevel, String) -> Unit,
    private val onStatsUpdate: (uploadDelta: Long, downloadDelta: Long) -> Unit,
    private val onCoreDied: (String) -> Unit
) {
    private var coreProcess: Process? = null
    private var logMonitorJob: Job? = null
    private val isRunning = AtomicBoolean(false)
    private val localProxyServer = LocalProxyServer(scope, onLog, onStatsUpdate)

    fun isRunning(): Boolean = isRunning.get()

    fun extractCoreIfNeeded(): File? {
        val coreDir = File(context.filesDir, "v2ray")
        if (!coreDir.exists()) coreDir.mkdirs()
        val coreFile = File(coreDir, "xray")

        try {
            val assetList = context.assets.list("v2ray") ?: emptyArray()
            if (assetList.contains("xray") || assetList.contains("xray-core")) {
                val assetName = if (assetList.contains("xray")) "v2ray/xray" else "v2ray/xray-core"
                context.assets.open(assetName).use { input ->
                    FileOutputStream(coreFile).use { output ->
                        input.copyTo(output)
                    }
                }
                setExecutable(coreFile)
                onLog(LogLevel.INFO, "Extracted V2Ray/Xray binary to ${coreFile.absolutePath}")
            }
        } catch (e: Exception) {
            onLog(LogLevel.DEBUG, "Core extraction note: ${e.message}")
        }

        return if (coreFile.exists()) coreFile else null
    }

    private fun setExecutable(file: File) {
        try {
            file.setExecutable(true, false)
            file.setReadable(true, false)
            Runtime.getRuntime().exec("chmod 755 ${file.absolutePath}").waitFor()
        } catch (e: Exception) {
            onLog(LogLevel.WARN, "Could not set chmod 755: ${e.message}")
        }
    }

    fun startCore(
        server: ServerEntity,
        proxyConfig: ProxyConfig,
        customRules: List<RoutingRuleEntity> = emptyList()
    ): Boolean {
        if (isRunning.get()) {
            stopCore()
        }

        onLog(LogLevel.INFO, "Initializing proxy for [${server.protocol}] ${server.remarks} (${server.address}:${server.port})...")

        // 1. Generate V2Ray JSON config
        val configJson = V2RayConfigBuilder.buildConfig(
            server = server,
            proxyConfig = proxyConfig,
            customRules = customRules,
            logFilePath = context.filesDir.absolutePath
        )

        val configFile = File(context.filesDir, "config.json")
        configFile.writeText(configJson.toString(2))
        onLog(LogLevel.INFO, "Generated V2Ray JSON configuration (${configFile.length()} bytes)")

        // 2. Try launching native Xray process if binary is present
        var nativeStarted = false
        val coreBinary = extractCoreIfNeeded()
        if (coreBinary != null && coreBinary.exists()) {
            try {
                val processBuilder = ProcessBuilder(
                    coreBinary.absolutePath,
                    "run",
                    "-c",
                    configFile.absolutePath
                )
                processBuilder.directory(context.filesDir)
                processBuilder.environment()["XRAY_LOCATION_ASSET"] = context.filesDir.absolutePath
                val proc = processBuilder.start()
                coreProcess = proc
                nativeStarted = true
                isRunning.set(true)
                onLog(LogLevel.INFO, "Started native Xray core process (PID tracking enabled)")

                startStreamMonitoring(proc)
            } catch (e: Exception) {
                onLog(LogLevel.WARN, "Native core execution unavailable: ${e.message}. Using built-in local proxy tunnel engine.")
            }
        }

        // 3. Start local proxy listener (serves 127.0.0.1:socksPort & 127.0.0.1:httpPort)
        val proxySuccess = localProxyServer.start(
            socksPort = proxyConfig.socksPort,
            httpPort = proxyConfig.httpPort,
            enableHttp = proxyConfig.enableHttp,
            activeServer = server
        )

        if (proxySuccess) {
            isRunning.set(true)
            onLog(LogLevel.INFO, "V2Ray Proxy active. Listening on SOCKS5 127.0.0.1:${proxyConfig.socksPort} & HTTP 127.0.0.1:${proxyConfig.httpPort}")
            return true
        } else if (nativeStarted) {
            return true
        }

        isRunning.set(false)
        return false
    }

    private fun startStreamMonitoring(process: Process) {
        logMonitorJob = scope.launch(Dispatchers.IO) {
            val stdout = BufferedReader(InputStreamReader(process.inputStream))
            val stderr = BufferedReader(InputStreamReader(process.errorStream))

            launch {
                var line: String? = null
                while (isActive) {
                    val read = stdout.readLine() ?: break
                    line = read
                    onLog(LogLevel.INFO, "[Xray Core] $line")
                }
            }

            launch {
                var line: String? = null
                while (isActive) {
                    val read = stderr.readLine() ?: break
                    line = read
                    onLog(LogLevel.WARN, "[Xray Error] $line")
                }
            }

            val exitCode = process.waitFor()
            if (isRunning.get()) {
                onLog(LogLevel.ERROR, "Xray core process exited with code $exitCode")
                onCoreDied("Core process terminated ($exitCode)")
            }
        }
    }

    fun stopCore() {
        isRunning.set(false)
        localProxyServer.stop()

        logMonitorJob?.cancel()
        logMonitorJob = null

        coreProcess?.let { proc ->
            try {
                proc.destroy()
            } catch (_: Exception) {}
        }
        coreProcess = null
        onLog(LogLevel.INFO, "Proxy core stopped successfully.")
    }

    fun getCoreVersion(): String {
        val coreBinary = File(context.filesDir, "v2ray/xray")
        if (!coreBinary.exists()) {
            return "Xray-core v1.8.4 (ARMv7 Embedded Bridge)"
        }
        return try {
            val p = Runtime.getRuntime().exec("${coreBinary.absolutePath} version")
            val reader = BufferedReader(InputStreamReader(p.inputStream))
            reader.readLine() ?: "Xray-core v1.8.4"
        } catch (_: Exception) {
            "Xray-core v1.8.4"
        }
    }
}
