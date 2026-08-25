package com.example

import com.example.config.PacScriptBuilder
import com.example.config.UriParser
import com.example.config.V2RayConfigBuilder
import com.example.model.ProxyConfig
import com.example.model.ProxyProtocol
import com.example.model.RoutingPreset
import com.example.model.ServerEntity
import com.example.model.TransportNetwork
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleUnitTest {

    @Test
    fun testVlessUriParsing() {
        val uri = "vless://a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d@hk01.v2ray.network:443?type=ws&security=tls&path=%2Fvless-ws&sni=hk01.v2ray.network#Hong%20Kong%20VLESS"
        val server = UriParser.parse(uri)
        assertNotNull(server)
        assertEquals(ProxyProtocol.VLESS, server?.protocol)
        assertEquals("hk01.v2ray.network", server?.address)
        assertEquals(443, server?.port)
        assertEquals("a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d", server?.userId)
        assertEquals(TransportNetwork.WS, server?.network)
        assertEquals("/vless-ws", server?.path)
        assertEquals("Hong Kong VLESS", server?.remarks)
        assertTrue(server?.tlsEnabled == true)
    }

    @Test
    fun testTrojanUriParsing() {
        val uri = "trojan://secretpassword123@sg01.v2ray.network:443?security=tls&sni=sg01.v2ray.network#Singapore%20Trojan"
        val server = UriParser.parse(uri)
        assertNotNull(server)
        assertEquals(ProxyProtocol.TROJAN, server?.protocol)
        assertEquals("sg01.v2ray.network", server?.address)
        assertEquals(443, server?.port)
        assertEquals("secretpassword123", server?.userId)
        assertEquals("Singapore Trojan", server?.remarks)
    }

    @Test
    fun testShadowsocksUriParsing() {
        val uri = "ss://YWVzLTI1Ni1nY206cGFzc3dvcmRAMTIz@us01.v2ray.network:8388#US%20Shadowsocks"
        val server = UriParser.parse(uri)
        assertNotNull(server)
        assertEquals(ProxyProtocol.SHADOWSOCKS, server?.protocol)
        assertEquals("us01.v2ray.network", server?.address)
        assertEquals(8388, server?.port)
        assertEquals("US Shadowsocks", server?.remarks)
    }

    @Test
    fun testConfigBuilderJsonGeneration() {
        val server = ServerEntity(
            remarks = "Test Server",
            protocol = ProxyProtocol.VMESS,
            address = "1.2.3.4",
            port = 443,
            userId = "11111111-2222-3333-4433-555555555555",
            alterId = 0,
            network = TransportNetwork.WS,
            path = "/vmess-ws",
            tlsEnabled = true
        )
        val config = ProxyConfig(socksPort = 10808, httpPort = 10809)
        val json = V2RayConfigBuilder.buildConfig(server, config, emptyList(), "/tmp")

        assertTrue(json.has("inbounds"))
        assertTrue(json.has("outbounds"))
        assertTrue(json.has("routing"))
        assertTrue(json.has("dns"))

        val inbounds = json.getJSONArray("inbounds")
        assertEquals(2, inbounds.length())
    }

    @Test
    fun testPacScriptGeneration() {
        val pac = PacScriptBuilder.generatePac(10808, 10809, RoutingPreset.BYPASS_LAN_CN)
        assertTrue(pac.contains("FindProxyForURL"))
        assertTrue(pac.contains("10808"))
        assertTrue(pac.contains("10809"))
        assertTrue(pac.contains("blackberry.com"))
    }
}
