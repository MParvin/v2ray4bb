package com.example.config

import com.example.model.ProxyConfig
import com.example.model.ProxyProtocol
import com.example.model.RoutingPreset
import com.example.model.RoutingRuleEntity
import com.example.model.RuleAction
import com.example.model.RuleType
import com.example.model.ServerEntity
import com.example.model.TransportNetwork
import org.json.JSONArray
import org.json.JSONObject

object V2RayConfigBuilder {

    fun buildConfig(
        server: ServerEntity,
        proxyConfig: ProxyConfig,
        customRules: List<RoutingRuleEntity> = emptyList(),
        logFilePath: String = ""
    ): JSONObject {
        val root = JSONObject()

        // 1. Log Section
        val logObj = JSONObject().apply {
            put("loglevel", proxyConfig.logLevel)
            if (logFilePath.isNotEmpty()) {
                put("access", "$logFilePath/access.log")
                put("error", "$logFilePath/error.log")
            }
        }
        root.put("log", logObj)

        // 2. Inbounds Section (SOCKS5 + HTTP)
        val inbounds = JSONArray()

        // SOCKS5 Inbound
        val socksInbound = JSONObject().apply {
            put("tag", "socks-in")
            put("port", proxyConfig.socksPort)
            put("listen", if (proxyConfig.allowLanAccess) "0.0.0.0" else "127.0.0.1")
            put("protocol", "socks")
            put("settings", JSONObject().apply {
                put("auth", "noauth")
                put("udp", proxyConfig.enableUdp)
            })
            put("sniffing", JSONObject().apply {
                put("enabled", true)
                put("destOverride", JSONArray().apply {
                    put("http")
                    put("tls")
                })
            })
        }
        inbounds.put(socksInbound)

        // HTTP Inbound
        if (proxyConfig.enableHttp) {
            val httpInbound = JSONObject().apply {
                put("tag", "http-in")
                put("port", proxyConfig.httpPort)
                put("listen", if (proxyConfig.allowLanAccess) "0.0.0.0" else "127.0.0.1")
                put("protocol", "http")
                put("settings", JSONObject().apply {
                    put("allowTransparent", false)
                })
            }
            inbounds.put(httpInbound)
        }
        root.put("inbounds", inbounds)

        // 3. Outbounds Section (Proxy + Direct + Block)
        val outbounds = JSONArray()

        // Main Proxy Outbound
        val proxyOutbound = buildProxyOutbound(server, proxyConfig)
        outbounds.put(proxyOutbound)

        // Direct (Freedom) Outbound
        val directOutbound = JSONObject().apply {
            put("tag", "direct")
            put("protocol", "freedom")
            put("settings", JSONObject().apply {
                put("domainStrategy", "UseIP")
            })
        }
        outbounds.put(directOutbound)

        // Block (Blackhole) Outbound
        val blockOutbound = JSONObject().apply {
            put("tag", "block")
            put("protocol", "blackhole")
            put("settings", JSONObject().apply {
                put("response", JSONObject().apply {
                    put("type", "none")
                })
            })
        }
        outbounds.put(blockOutbound)

        root.put("outbounds", outbounds)

        // 4. Routing Section
        val routing = JSONObject().apply {
            put("domainStrategy", "IPIfNonMatch")
            put("rules", buildRoutingRules(proxyConfig.routingPreset, customRules))
        }
        root.put("routing", routing)

        // 5. DNS Section
        val dnsServersArray = JSONArray()
        val dnsList = proxyConfig.dnsServers.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (dnsList.isNotEmpty()) {
            dnsList.forEach { dnsServersArray.put(it) }
        } else {
            dnsServersArray.put("8.8.8.8")
            dnsServersArray.put("1.1.1.1")
        }
        val dnsObj = JSONObject().apply {
            put("servers", dnsServersArray)
        }
        root.put("dns", dnsObj)

        return root
    }

    private fun buildProxyOutbound(server: ServerEntity, config: ProxyConfig): JSONObject {
        val outbound = JSONObject()
        outbound.put("tag", "proxy")

        when (server.protocol) {
            ProxyProtocol.VMESS -> {
                outbound.put("protocol", "vmess")
                val vnext = JSONArray()
                val serverObj = JSONObject().apply {
                    put("address", server.address)
                    put("port", server.port)
                    val users = JSONArray().apply {
                        put(JSONObject().apply {
                            put("id", server.userId)
                            put("alterId", server.alterId)
                            put("security", if (server.security.isNotEmpty()) server.security else "auto")
                        })
                    }
                    put("users", users)
                }
                vnext.put(serverObj)
                outbound.put("settings", JSONObject().apply { put("vnext", vnext) })
            }
            ProxyProtocol.VLESS -> {
                outbound.put("protocol", "vless")
                val vnext = JSONArray()
                val serverObj = JSONObject().apply {
                    put("address", server.address)
                    put("port", server.port)
                    val users = JSONArray().apply {
                        put(JSONObject().apply {
                            put("id", server.userId)
                            put("encryption", "none")
                        })
                    }
                    put("users", users)
                }
                vnext.put(serverObj)
                outbound.put("settings", JSONObject().apply { put("vnext", vnext) })
            }
            ProxyProtocol.TROJAN -> {
                outbound.put("protocol", "trojan")
                val servers = JSONArray()
                val serverObj = JSONObject().apply {
                    put("address", server.address)
                    put("port", server.port)
                    put("password", server.userId)
                }
                servers.put(serverObj)
                outbound.put("settings", JSONObject().apply { put("servers", servers) })
            }
            ProxyProtocol.SHADOWSOCKS -> {
                outbound.put("protocol", "shadowsocks")
                val servers = JSONArray()
                var method = server.security.ifEmpty { "aes-256-gcm" }
                var password = server.userId
                if (server.userId.contains(":")) {
                    val parts = server.userId.split(":", limit = 2)
                    method = parts[0]
                    password = parts[1]
                }
                val serverObj = JSONObject().apply {
                    put("address", server.address)
                    put("port", server.port)
                    put("method", method)
                    put("password", password)
                }
                servers.put(serverObj)
                outbound.put("settings", JSONObject().apply { put("servers", servers) })
            }
            ProxyProtocol.SOCKS -> {
                outbound.put("protocol", "socks")
                val servers = JSONArray()
                val serverObj = JSONObject().apply {
                    put("address", server.address)
                    put("port", server.port)
                    if (server.userId.isNotEmpty() && server.userId.contains(":")) {
                        val users = JSONArray()
                        val parts = server.userId.split(":", limit = 2)
                        users.put(JSONObject().apply {
                            put("user", parts[0])
                            put("pass", parts[1])
                        })
                        put("users", users)
                    }
                }
                servers.put(serverObj)
                outbound.put("settings", JSONObject().apply { put("servers", servers) })
            }
        }

        // StreamSettings
        val streamSettings = buildStreamSettings(server)
        outbound.put("streamSettings", streamSettings)

        // Mux
        if (config.enableMux) {
            val mux = JSONObject().apply {
                put("enabled", true)
                put("concurrency", config.muxConcurrency)
            }
            outbound.put("mux", mux)
        }

        return outbound
    }

    private fun buildStreamSettings(server: ServerEntity): JSONObject {
        val stream = JSONObject()
        val netStr = when (server.network) {
            TransportNetwork.WS -> "ws"
            TransportNetwork.GRPC -> "grpc"
            TransportNetwork.H2 -> "h2"
            TransportNetwork.QUIC -> "quic"
            TransportNetwork.MKCP -> "mkcp"
            TransportNetwork.TCP -> "tcp"
        }
        stream.put("network", netStr)

        if (server.tlsEnabled) {
            stream.put("security", "tls")
            val tlsSettings = JSONObject().apply {
                if (server.tlsSni.isNotEmpty()) {
                    put("serverName", server.tlsSni)
                } else if (server.host.isNotEmpty()) {
                    put("serverName", server.host)
                }
                put("allowInsecure", server.tlsAllowInsecure)
            }
            stream.put("tlsSettings", tlsSettings)
        } else {
            stream.put("security", "none")
        }

        when (server.network) {
            TransportNetwork.WS -> {
                val wsSettings = JSONObject().apply {
                    if (server.path.isNotEmpty()) put("path", server.path) else put("path", "/")
                    if (server.host.isNotEmpty()) {
                        val headers = JSONObject()
                        headers.put("Host", server.host)
                        put("headers", headers)
                    }
                }
                stream.put("wsSettings", wsSettings)
            }
            TransportNetwork.GRPC -> {
                val grpcSettings = JSONObject().apply {
                    if (server.serviceName.isNotEmpty()) {
                        put("serviceName", server.serviceName)
                    }
                    put("multiMode", true)
                }
                stream.put("grpcSettings", grpcSettings)
            }
            TransportNetwork.H2 -> {
                val h2Settings = JSONObject().apply {
                    if (server.path.isNotEmpty()) put("path", server.path) else put("path", "/")
                    if (server.host.isNotEmpty()) {
                        val hosts = JSONArray()
                        hosts.put(server.host)
                        put("host", hosts)
                    }
                }
                stream.put("httpSettings", h2Settings)
            }
            TransportNetwork.TCP -> {
                if (server.host.isNotEmpty()) {
                    val tcpSettings = JSONObject().apply {
                        val header = JSONObject().apply {
                            put("type", "http")
                            val request = JSONObject().apply {
                                val headers = JSONObject()
                                headers.put("Host", JSONArray().apply { put(server.host) })
                                put("headers", headers)
                            }
                            put("request", request)
                        }
                        put("header", header)
                    }
                    stream.put("tcpSettings", tcpSettings)
                }
            }
            else -> {}
        }

        return stream
    }

    private fun buildRoutingRules(preset: RoutingPreset, customRules: List<RoutingRuleEntity>): JSONArray {
        val rules = JSONArray()

        when (preset) {
            RoutingPreset.GLOBAL -> {
                // All traffic through proxy
                val rule = JSONObject().apply {
                    put("type", "field")
                    put("outboundTag", "proxy")
                    put("network", "tcp,udp")
                }
                rules.put(rule)
            }
            RoutingPreset.BYPASS_LAN -> {
                // Direct LAN IP rule
                val lanRule = JSONObject().apply {
                    put("type", "field")
                    put("outboundTag", "direct")
                    put("ip", JSONArray().apply {
                        put("geoip:private")
                    })
                }
                rules.put(lanRule)
            }
            RoutingPreset.BYPASS_LAN_CN -> {
                // Direct LAN IP rule
                val lanRule = JSONObject().apply {
                    put("type", "field")
                    put("outboundTag", "direct")
                    put("ip", JSONArray().apply {
                        put("geoip:private")
                    })
                }
                rules.put(lanRule)

                // Direct CN domains
                val cnDomainRule = JSONObject().apply {
                    put("type", "field")
                    put("outboundTag", "direct")
                    put("domain", JSONArray().apply {
                        put("geosite:cn")
                    })
                }
                rules.put(cnDomainRule)

                // Direct CN IP
                val cnIpRule = JSONObject().apply {
                    put("type", "field")
                    put("outboundTag", "direct")
                    put("ip", JSONArray().apply {
                        put("geoip:cn")
                    })
                }
                rules.put(cnIpRule)
            }
            RoutingPreset.CUSTOM -> {
                for (rule in customRules.filter { it.enabled }) {
                    val tag = when (rule.action) {
                        RuleAction.PROXY -> "proxy"
                        RuleAction.DIRECT -> "direct"
                        RuleAction.BLOCK -> "block"
                    }
                    val jsonRule = JSONObject().apply {
                        put("type", "field")
                        put("outboundTag", tag)
                        when (rule.ruleType) {
                            RuleType.DOMAIN, RuleType.GEOSITE -> {
                                put("domain", JSONArray().apply { put(rule.ruleValue) })
                            }
                            RuleType.IP, RuleType.GEOIP -> {
                                put("ip", JSONArray().apply { put(rule.ruleValue) })
                            }
                        }
                    }
                    rules.put(jsonRule)
                }
            }
        }

        return rules
    }
}
