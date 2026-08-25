package com.example.config

import android.util.Base64
import com.example.model.ProxyProtocol
import com.example.model.ServerEntity
import com.example.model.TransportNetwork
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

object UriParser {

    fun parse(rawUri: String): ServerEntity? {
        val trimmed = rawUri.trim()
        return when {
            trimmed.startsWith("vmess://", ignoreCase = true) -> parseVMess(trimmed)
            trimmed.startsWith("vless://", ignoreCase = true) -> parseVless(trimmed)
            trimmed.startsWith("trojan://", ignoreCase = true) -> parseTrojan(trimmed)
            trimmed.startsWith("ss://", ignoreCase = true) -> parseShadowsocks(trimmed)
            trimmed.startsWith("socks://", ignoreCase = true) || trimmed.startsWith("socks5://", ignoreCase = true) -> parseSocks(trimmed)
            else -> null
        }
    }

    private fun parseVMess(uriStr: String): ServerEntity? {
        return try {
            val base64Part = uriStr.substring("vmess://".length)
            val decoded = decodeBase64Safe(base64Part)
            val json = JSONObject(decoded)

            val remarks = json.optString("ps", "VMess Server")
            val address = json.optString("add", "")
            val port = json.optInt("port", 443)
            val userId = json.optString("id", "")
            val alterId = json.optInt("aid", 0)
            val security = json.optString("scy", "auto")
            val netStr = json.optString("net", "tcp").lowercase()
            val host = json.optString("host", "")
            val path = json.optString("path", "")
            val tlsStr = json.optString("tls", "")
            val sni = json.optString("sni", host)

            val network = when (netStr) {
                "ws", "websocket" -> TransportNetwork.WS
                "grpc" -> TransportNetwork.GRPC
                "h2", "http" -> TransportNetwork.H2
                "quic" -> TransportNetwork.QUIC
                "mkcp", "kcp" -> TransportNetwork.MKCP
                else -> TransportNetwork.TCP
            }

            ServerEntity(
                remarks = remarks,
                protocol = ProxyProtocol.VMESS,
                address = address,
                port = port,
                userId = userId,
                alterId = alterId,
                security = security,
                network = network,
                path = path,
                host = host,
                tlsEnabled = tlsStr.equals("tls", ignoreCase = true),
                tlsSni = sni,
                rawUri = uriStr
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseVless(uriStr: String): ServerEntity? {
        return try {
            val uri = URI(uriStr)
            val userId = uri.userInfo ?: ""
            val address = uri.host ?: ""
            val port = if (uri.port > 0) uri.port else 443
            val remarks = if (!uri.fragment.isNullOrEmpty()) URLDecoder.decode(uri.fragment, "UTF-8") else "VLESS Server"

            val queryParams = parseQueryParams(uri.rawQuery)
            val netStr = queryParams["type"]?.lowercase() ?: "tcp"
            val securityStr = queryParams["security"]?.lowercase() ?: "none"
            val path = queryParams["path"]?.let { URLDecoder.decode(it, "UTF-8") } ?: ""
            val host = queryParams["host"]?.let { URLDecoder.decode(it, "UTF-8") } ?: ""
            val serviceName = queryParams["serviceName"]?.let { URLDecoder.decode(it, "UTF-8") } ?: ""
            val sni = queryParams["sni"]?.let { URLDecoder.decode(it, "UTF-8") } ?: host

            val network = when (netStr) {
                "ws" -> TransportNetwork.WS
                "grpc" -> TransportNetwork.GRPC
                "h2" -> TransportNetwork.H2
                "quic" -> TransportNetwork.QUIC
                "mkcp" -> TransportNetwork.MKCP
                else -> TransportNetwork.TCP
            }

            ServerEntity(
                remarks = remarks,
                protocol = ProxyProtocol.VLESS,
                address = address,
                port = port,
                userId = userId,
                security = "none",
                network = network,
                path = path,
                host = host,
                serviceName = serviceName,
                tlsEnabled = securityStr == "tls" || securityStr == "reality",
                tlsSni = sni,
                rawUri = uriStr
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseTrojan(uriStr: String): ServerEntity? {
        return try {
            val uri = URI(uriStr)
            val password = uri.userInfo ?: ""
            val address = uri.host ?: ""
            val port = if (uri.port > 0) uri.port else 443
            val remarks = if (!uri.fragment.isNullOrEmpty()) URLDecoder.decode(uri.fragment, "UTF-8") else "Trojan Server"

            val queryParams = parseQueryParams(uri.rawQuery)
            val netStr = queryParams["type"]?.lowercase() ?: "tcp"
            val securityStr = queryParams["security"]?.lowercase() ?: "tls"
            val path = queryParams["path"]?.let { URLDecoder.decode(it, "UTF-8") } ?: ""
            val host = queryParams["host"]?.let { URLDecoder.decode(it, "UTF-8") } ?: ""
            val sni = queryParams["sni"]?.let { URLDecoder.decode(it, "UTF-8") } ?: host

            val network = when (netStr) {
                "ws" -> TransportNetwork.WS
                "grpc" -> TransportNetwork.GRPC
                "h2" -> TransportNetwork.H2
                else -> TransportNetwork.TCP
            }

            ServerEntity(
                remarks = remarks,
                protocol = ProxyProtocol.TROJAN,
                address = address,
                port = port,
                userId = password,
                network = network,
                path = path,
                host = host,
                tlsEnabled = securityStr != "none",
                tlsSni = sni,
                rawUri = uriStr
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseShadowsocks(uriStr: String): ServerEntity? {
        return try {
            val withoutScheme = uriStr.substring("ss://".length)
            val fragmentIndex = withoutScheme.indexOf('#')
            val remarks = if (fragmentIndex != -1) {
                URLDecoder.decode(withoutScheme.substring(fragmentIndex + 1), "UTF-8")
            } else {
                "Shadowsocks Server"
            }
            val mainPart = if (fragmentIndex != -1) withoutScheme.substring(0, fragmentIndex) else withoutScheme

            var method = "aes-256-gcm"
            var password = ""
            var address = ""
            var port = 8388

            if (mainPart.contains("@")) {
                // SIP002 format: base64(method:pass)@host:port
                val atParts = mainPart.split("@", limit = 2)
                val userPart = decodeBase64Safe(atParts[0])
                val hostPort = atParts[1].split(":", limit = 2)
                address = hostPort[0]
                port = hostPort.getOrNull(1)?.toIntOrNull() ?: 8388

                if (userPart.contains(":")) {
                    val up = userPart.split(":", limit = 2)
                    method = up[0]
                    password = up[1]
                }
            } else {
                // Legacy format: base64(method:pass@host:port)
                val decoded = decodeBase64Safe(mainPart)
                if (decoded.contains("@")) {
                    val atParts = decoded.split("@", limit = 2)
                    val methodPass = atParts[0].split(":", limit = 2)
                    method = methodPass.getOrNull(0) ?: "aes-256-gcm"
                    password = methodPass.getOrNull(1) ?: ""
                    val hostPort = atParts[1].split(":", limit = 2)
                    address = hostPort[0]
                    port = hostPort.getOrNull(1)?.toIntOrNull() ?: 8388
                }
            }

            ServerEntity(
                remarks = remarks,
                protocol = ProxyProtocol.SHADOWSOCKS,
                address = address,
                port = port,
                userId = "$method:$password",
                security = method,
                rawUri = uriStr
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseSocks(uriStr: String): ServerEntity? {
        return try {
            val clean = uriStr.replace("socks5://", "socks://")
            val uri = URI(clean)
            val address = uri.host ?: ""
            val port = if (uri.port > 0) uri.port else 1080
            val userInfo = uri.userInfo ?: ""
            val remarks = if (!uri.fragment.isNullOrEmpty()) URLDecoder.decode(uri.fragment, "UTF-8") else "SOCKS Server"

            ServerEntity(
                remarks = remarks,
                protocol = ProxyProtocol.SOCKS,
                address = address,
                port = port,
                userId = userInfo,
                rawUri = uriStr
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun toUri(server: ServerEntity): String {
        return when (server.protocol) {
            ProxyProtocol.VMESS -> {
                val netStr = when (server.network) {
                    TransportNetwork.WS -> "ws"
                    TransportNetwork.GRPC -> "grpc"
                    TransportNetwork.H2 -> "h2"
                    TransportNetwork.QUIC -> "quic"
                    TransportNetwork.MKCP -> "mkcp"
                    TransportNetwork.TCP -> "tcp"
                }
                val json = JSONObject().apply {
                    put("v", "2")
                    put("ps", server.remarks)
                    put("add", server.address)
                    put("port", server.port.toString())
                    put("id", server.userId)
                    put("aid", server.alterId.toString())
                    put("scy", server.security)
                    put("net", netStr)
                    put("type", "none")
                    put("host", server.host)
                    put("path", server.path)
                    put("tls", if (server.tlsEnabled) "tls" else "")
                    put("sni", server.tlsSni.ifEmpty { server.host })
                }
                val base64 = Base64.encodeToString(json.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                "vmess://$base64"
            }
            ProxyProtocol.VLESS -> {
                val netStr = when (server.network) {
                    TransportNetwork.WS -> "ws"
                    TransportNetwork.GRPC -> "grpc"
                    TransportNetwork.H2 -> "h2"
                    TransportNetwork.QUIC -> "quic"
                    TransportNetwork.MKCP -> "mkcp"
                    TransportNetwork.TCP -> "tcp"
                }
                val secStr = if (server.tlsEnabled) "tls" else "none"
                val encodedRemarks = URLEncoder.encode(server.remarks, "UTF-8")
                val params = mutableListOf<String>()
                params.add("type=$netStr")
                params.add("security=$secStr")
                if (server.path.isNotEmpty()) params.add("path=" + URLEncoder.encode(server.path, "UTF-8"))
                if (server.host.isNotEmpty()) params.add("host=" + URLEncoder.encode(server.host, "UTF-8"))
                if (server.tlsSni.isNotEmpty()) params.add("sni=" + URLEncoder.encode(server.tlsSni, "UTF-8"))
                if (server.serviceName.isNotEmpty()) params.add("serviceName=" + URLEncoder.encode(server.serviceName, "UTF-8"))

                "vless://${server.userId}@${server.address}:${server.port}?${params.joinToString("&")}#$encodedRemarks"
            }
            ProxyProtocol.TROJAN -> {
                val netStr = when (server.network) {
                    TransportNetwork.WS -> "ws"
                    TransportNetwork.GRPC -> "grpc"
                    TransportNetwork.H2 -> "h2"
                    else -> "tcp"
                }
                val secStr = if (server.tlsEnabled) "tls" else "none"
                val encodedRemarks = URLEncoder.encode(server.remarks, "UTF-8")
                val params = mutableListOf<String>()
                params.add("type=$netStr")
                params.add("security=$secStr")
                if (server.path.isNotEmpty()) params.add("path=" + URLEncoder.encode(server.path, "UTF-8"))
                if (server.host.isNotEmpty()) params.add("host=" + URLEncoder.encode(server.host, "UTF-8"))
                if (server.tlsSni.isNotEmpty()) params.add("sni=" + URLEncoder.encode(server.tlsSni, "UTF-8"))

                "trojan://${server.userId}@${server.address}:${server.port}?${params.joinToString("&")}#$encodedRemarks"
            }
            ProxyProtocol.SHADOWSOCKS -> {
                val encodedUser = Base64.encodeToString(server.userId.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                val encodedRemarks = URLEncoder.encode(server.remarks, "UTF-8")
                "ss://$encodedUser@${server.address}:${server.port}#$encodedRemarks"
            }
            ProxyProtocol.SOCKS -> {
                val encodedRemarks = URLEncoder.encode(server.remarks, "UTF-8")
                if (server.userId.isNotEmpty()) {
                    "socks://${server.userId}@${server.address}:${server.port}#$encodedRemarks"
                } else {
                    "socks://${server.address}:${server.port}#$encodedRemarks"
                }
            }
        }
    }

    private fun decodeBase64Safe(input: String): String {
        val clean = input.replace('-', '+').replace('_', '/').trim()
        val padded = when (clean.length % 4) {
            2 -> "$clean=="
            3 -> "$clean="
            else -> clean
        }
        val bytes = Base64.decode(padded, Base64.DEFAULT)
        return String(bytes, Charsets.UTF_8)
    }

    private fun parseQueryParams(query: String?): Map<String, String> {
        if (query.isNullOrEmpty()) return emptyMap()
        val result = mutableMapOf<String, String>()
        val pairs = query.split("&")
        for (pair in pairs) {
            val idx = pair.indexOf('=')
            if (idx != -1) {
                result[pair.substring(0, idx)] = pair.substring(idx + 1)
            }
        }
        return result
    }
}
