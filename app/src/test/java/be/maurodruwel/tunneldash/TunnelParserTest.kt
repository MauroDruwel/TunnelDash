package be.maurodruwel.tunneldash

import be.maurodruwel.tunneldash.data.model.CloudflareTunnel
import be.maurodruwel.tunneldash.data.model.IngressRule
import be.maurodruwel.tunneldash.data.model.TunnelConnection
import be.maurodruwel.tunneldash.data.repository.TunnelParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TunnelParserTest {

    private fun tunnel(
        status: String? = "healthy",
        metadata: Map<String, Any>? = null,
        connections: List<TunnelConnection>? = emptyList()
    ) = CloudflareTunnel(
        id = "tunnel-1",
        name = "test-tunnel",
        status = status,
        metadata = metadata,
        connections = connections
    )

    @Test
    fun `extracts nested tunneldashPort metadata`() {
        val metadata = mapOf(
            "tunneldashPort" to mapOf(
                "rdp.example.com" to 50000,
                "ssh.example.com" to "50001",
                "tcp.example.com" to 50002.5
            )
        )
        val config = TunnelParser.extractPortsFromMetadata(metadata)
        assertEquals(50000, config.hostnameToPort["rdp.example.com"])
        assertEquals(50001, config.hostnameToPort["ssh.example.com"])
        assertEquals(50002, config.hostnameToPort["tcp.example.com"])
    }

    @Test
    fun `extracts flat metadata for backward compatibility`() {
        val metadata = mapOf(
            "rdp.example.com" to 50000,
            "other" to "not-a-port"
        )
        val config = TunnelParser.extractPortsFromMetadata(metadata)
        assertEquals(50000, config.hostnameToPort["rdp.example.com"])
        assertNull(config.hostnameToPort["other"])
    }

    @Test
    fun `keys are lowercased`() {
        val config = TunnelParser.extractPortsFromMetadata(
            mapOf("tunneldashPort" to mapOf("RDP.Example.COM" to 50000))
        )
        assertEquals(50000, config.hostnameToPort["rdp.example.com"])
    }

    @Test
    fun `null metadata yields empty config`() {
        assertTrue(TunnelParser.extractPortsFromMetadata(null).hostnameToPort.isEmpty())
    }

    @Test
    fun `parses ingress rules and assigns ports`() {
        val ingress = listOf(
            IngressRule(hostname = "rdp.example.com", service = "rdp://localhost:3389"),
            IngressRule(hostname = "ssh.example.com", service = "ssh://localhost:22"),
            IngressRule(hostname = null, service = "http_status:404"),
            IngressRule(hostname = "web.example.com", service = "http://localhost:8080")
        )
        val portConfig = TunnelParser.PortConfig(mapOf("rdp.example.com" to 50000))
        val existing = mutableSetOf(50000)
        val newAssignments = mutableMapOf<String, Int>()

        val protocols = TunnelParser.parseProtocols(
            ingress = ingress,
            portConfig = portConfig,
            portRangeStart = 50000,
            existingPorts = existing,
            newPortAssignments = newAssignments
        )

        assertEquals(3, protocols.size)
        // Existing metadata port wins
        assertEquals(50000, protocols[0].port)
        // New hostnames get sequential ports
        assertEquals(50001, protocols[1].port)
        assertEquals(50002, protocols[2].port)
        // New assignments are tracked for persistence
        assertEquals(50001, newAssignments["ssh.example.com"])
        assertEquals(50002, newAssignments["web.example.com"])
        // Catch-all http_status rule is skipped
        assertTrue(protocols.none { it.name == "HTTP_STATUS" })
    }

    @Test
    fun `merges new ports into existing tunneldashPort metadata`() {
        val existing = mapOf(
            "tunneldashPort" to mapOf("old.example.com" to 49000)
        )
        val merged = TunnelParser.mergeTunneldashPort(existing, mapOf("new.example.com" to 50001))

        @Suppress("UNCHECKED_CAST")
        val tunneldashPort = merged["tunneldashPort"] as Map<String, Any>
        assertEquals(49000, tunneldashPort["old.example.com"])
        assertEquals(50001, tunneldashPort["new.example.com"])
    }

    @Test
    fun `builds tunnel info with connection details`() {
        val cloudflareTunnel = tunnel(
            connections = listOf(
                TunnelConnection(coloName = "DFW", originIp = "10.0.0.1", clientVersion = "2026.1.1"),
                TunnelConnection(coloName = "DFW", originIp = "10.0.0.2", clientVersion = "2026.1.1")
            )
        )
        val info = TunnelParser.buildTunnelInfo(cloudflareTunnel, emptyList())

        assertTrue(info.isConnected)
        assertEquals("DFW", info.connectionInfo?.substringBefore(" - "))
        assertEquals("2026.1.1", info.cloudflaredVersion)
        assertEquals("tunnel-1.cfargotunnel.com", info.hostname)
    }

    @Test
    fun `offline tunnel with no connections is disconnected`() {
        val info = TunnelParser.buildTunnelInfo(tunnel(status = "down", connections = emptyList()), emptyList())
        assertTrue(!info.isConnected)
    }
}
