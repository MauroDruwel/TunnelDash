package be.maurodruwel.tunneldash.data.repository

import be.maurodruwel.tunneldash.data.model.CloudflareTunnel
import be.maurodruwel.tunneldash.data.model.IngressRule
import be.maurodruwel.tunneldash.data.model.Protocol
import be.maurodruwel.tunneldash.data.model.TunnelInfo

/**
 * Pure, Android-free parsing logic for Cloudflare tunnel metadata and
 * ingress rules. Kept dependency-free so it is fully unit-testable.
 */
object TunnelParser {

    /** Hostname -> port mapping extracted from tunnel metadata. */
    data class PortConfig(
        val hostnameToPort: Map<String, Int> = emptyMap(),
    )

    /**
     * Extracts port configuration from tunnel metadata.
     * Supports the nested structure metadata.tunneldashPort.{hostname: port}
     * and falls back to the flat structure for backward compatibility.
     */
    fun extractPortsFromMetadata(metadata: Map<String, Any>?): PortConfig {
        if (metadata == null) return PortConfig()

        val hostnameToPort = mutableMapOf<String, Int>()

        @Suppress("UNCHECKED_CAST")
        val tunneldashPortData = metadata["tunneldashPort"] as? Map<String, Any>
        if (tunneldashPortData != null) {
            for ((key, value) in tunneldashPortData) {
                value.toPortValue()?.let {
                    hostnameToPort[key.lowercase()] = it
                }
            }
        } else {
            for ((key, value) in metadata) {
                if (key != "tunneldashPort") {
                    val port = value.toPortValue()
                    if (port != null) hostnameToPort[key.lowercase()] = port
                }
            }
        }
        return PortConfig(hostnameToPort)
    }

    private fun Any?.toPortValue(): Int? = when (this) {
        is Number -> toInt()
        is String -> toIntOrNull()
        else -> null
    }

    /**
     * Extracts protocols from ingress rules. Assigns ports from metadata
     * (hostname key) or auto-assigns from the port range when absent.
     * New auto-assignments are tracked in [newPortAssignments] for persistence.
     */
    fun parseProtocols(
        ingress: List<IngressRule>?,
        portConfig: PortConfig,
        portRangeStart: Int,
        existingPorts: MutableSet<Int>,
        newPortAssignments: MutableMap<String, Int>
    ): List<Protocol> {
        if (ingress == null) return emptyList()

        val protocols = mutableListOf<Protocol>()

        for (rule in ingress) {
            val service = rule.service ?: continue

            // Skip catch-all rules (usually http_status:404 at the end)
            if (service.startsWith("http_status:")) continue

            // Extract protocol from service URL (e.g., "rdp://..." -> "rdp")
            val protocolName = service.substringBefore("://", "").uppercase()
            if (protocolName.isEmpty() || (protocolName == service.uppercase())) continue

            val hostname = rule.hostname?.lowercase()
            val port = hostname?.let { portConfig.hostnameToPort[it] }
                ?: assignPort(portRangeStart, existingPorts, newPortAssignments, hostname)

            protocols += Protocol(
                name = protocolName,
                serviceUrl = service,
                hostname = rule.hostname,
                port = port
            )
        }
        return protocols
    }

    private fun assignPort(
        portRangeStart: Int,
        existingPorts: MutableSet<Int>,
        newPortAssignments: MutableMap<String, Int>,
        hostname: String?
    ): Int {
        var candidatePort = portRangeStart
        while (existingPorts.contains(candidatePort)) {
            candidatePort++
        }
        existingPorts.add(candidatePort)
        if (hostname != null) {
            newPortAssignments[hostname] = candidatePort
        }
        return candidatePort
    }

    /**
     * Builds the UI-facing tunnel info from raw tunnel data and parsed protocols.
     */
    fun buildTunnelInfo(
        tunnel: CloudflareTunnel,
        protocols: List<Protocol>,
    ): TunnelInfo {
        val connections = tunnel.connections ?: emptyList()
        val coloNames = connections.asSequence()
            .mapNotNull { it.coloName }
            .distinct()
            .joinToString(", ")
        val originIps = connections.asSequence()
            .mapNotNull { it.originIp }
            .distinct()
            .joinToString(", ")
        val connectionInfo = if (coloNames.isNotEmpty() && originIps.isNotEmpty()) {
            "$coloNames - $originIps"
        } else null
        val cloudflaredVersion = connections.asSequence()
            .mapNotNull { it.clientVersion }
            .distinct()
            .joinToString(", ")
            .ifEmpty { null }

        return TunnelInfo(
            tunnel = tunnel,
            hostname = "${tunnel.id}.cfargotunnel.com",
            port = null,
            protocols = protocols,
            isConnected = tunnel.status == "healthy" || connections.isNotEmpty(),
            connectionInfo = connectionInfo,
            cloudflaredVersion = cloudflaredVersion
        )
    }

    /**
     * Merges [newPorts] into the existing tunneldashPort metadata for a tunnel.
     */
    @Suppress("UNCHECKED_CAST")
    fun mergeTunneldashPort(
        existingMetadata: Map<String, Any>?,
        newPorts: Map<String, Int>,
    ): Map<String, Any> {
        val existing = (existingMetadata?.get("tunneldashPort") as? Map<String, Any>)
            ?: emptyMap()
        val merged = existing.toMutableMap()
        newPorts.forEach { (hostname, port) ->
            merged[hostname] = port
        }
        return mapOf("tunneldashPort" to merged)
    }
}
