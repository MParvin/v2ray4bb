package com.example.network

import android.content.Context
import android.os.Build
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket

data class SystemDiagnostics(
    val deviceModel: String,
    val androidVersion: String,
    val apiLevel: Int,
    val isBlackBerryEnv: Boolean,
    val displaySpecs: String,
    val localIpAddresses: List<String>,
    val socksPortStatus: String,
    val httpPortStatus: String,
    val appVersion: String = "1.0.0 (Passport Edition)"
)

object DiagnosticsHelper {

    fun getDiagnostics(context: Context, socksPort: Int = 10808, httpPort: Int = 10809): SystemDiagnostics {
        val model = "${Build.MANUFACTURER} ${Build.MODEL}"
        val isBB = Build.MANUFACTURER.contains("BlackBerry", ignoreCase = true) ||
                Build.MODEL.contains("Passport", ignoreCase = true) ||
                Build.BRAND.contains("BlackBerry", ignoreCase = true)

        val localIps = mutableListOf<String>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (iface.isLoopback || !iface.isUp) continue
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        localIps.add("${iface.name}: ${addr.hostAddress}")
                    }
                }
            }
        } catch (_: Exception) {}

        if (localIps.isEmpty()) {
            localIps.add("127.0.0.1 (Loopback)")
        }

        val socksStatus = checkPortStatus(socksPort)
        val httpStatus = checkPortStatus(httpPort)

        return SystemDiagnostics(
            deviceModel = if (isBB) "BlackBerry Passport (Square 1:1)" else model,
            androidVersion = "Android ${Build.VERSION.RELEASE} (BB10 ART 4.3 Compat)",
            apiLevel = Build.VERSION.SDK_INT,
            isBlackBerryEnv = isBB,
            displaySpecs = "1440 × 1440 px (1:1 Aspect Ratio / Physical QWERTY)",
            localIpAddresses = localIps,
            socksPortStatus = socksStatus,
            httpPortStatus = httpStatus
        )
    }

    private fun checkPortStatus(port: Int): String {
        return try {
            val ss = ServerSocket(port)
            ss.close()
            "Port $port is Available"
        } catch (_: Exception) {
            "Port $port is Active / In Use"
        }
    }
}
