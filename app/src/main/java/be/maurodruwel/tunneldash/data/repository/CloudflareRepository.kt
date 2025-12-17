package be.maurodruwel.tunneldash.data.repository

import android.util.Log
import be.maurodruwel.tunneldash.data.api.ApiClient
import be.maurodruwel.tunneldash.data.model.CloudflareAccount
import be.maurodruwel.tunneldash.data.model.CloudflareTunnel
import be.maurodruwel.tunneldash.data.model.TunnelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

class CloudflareRepository {

    private val api = ApiClient.cloudflareApi
    private val githubApi = ApiClient.githubApi

    private fun authHeader(token: String) = "Bearer $token"

    suspend fun getLatestCloudflaredVersion(): Result<String> = withContext(Dispatchers.IO) {
        Log.d("CloudflareRepository", "Fetching latest cloudflared version from GitHub...")
        try {
            val release = githubApi.getLatestRelease("cloudflare", "cloudflared")
            val version = release.tagName.removePrefix("v")  // Remove "v" prefix from tag
            Log.d("CloudflareRepository", "Latest cloudflared version: $version")
            Result.success(version)
        } catch (e: Exception) {
            Log.e("CloudflareRepository", "Failed to fetch latest cloudflared version", e)
            Result.failure(e)
        }
    }

    fun isVersionOutdated(currentVersion: String?, latestVersion: String?): Boolean {
        if (currentVersion == null || latestVersion == null) return false
        return compareVersions(currentVersion, latestVersion) < 0
    }

    private fun compareVersions(v1: String, v2: String): Int {
        val v1Parts = v1.replace("v", "").split(".").mapNotNull { it.toIntOrNull() }
        val v2Parts = v2.replace("v", "").split(".").mapNotNull { it.toIntOrNull() }
        
        val maxLength = maxOf(v1Parts.size, v2Parts.size)
        for (i in 0 until maxLength) {
            val part1 = v1Parts.getOrNull(i) ?: 0
            val part2 = v2Parts.getOrNull(i) ?: 0
            if (part1 < part2) return -1
            if (part1 > part2) return 1
        }
        return 0
    }

    suspend fun getAccounts(token: String): Result<List<CloudflareAccount>> = withContext(Dispatchers.IO) {
        Log.d("CloudflareRepository", "Fetching accounts...")
        try {
            val response = api.getAccounts(authHeader(token))
            if (response.success && response.result != null) {
                Log.d("CloudflareRepository", "Successfully fetched ${response.result.size} accounts.")
                Result.success(response.result)
            } else {
                val errorMsg = response.errors.firstOrNull()?.message ?: "Unknown error"
                Log.e("CloudflareRepository", "Failed to fetch accounts: $errorMsg")
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Log.e("CloudflareRepository", "Exception while fetching accounts", e)
            Result.failure(e)
        }
    }

    suspend fun discoverTunnelEndpoints(
        token: String,
        accountId: String,
        portRangeStart: String? = null
    ): Result<List<TunnelInfo>> = withContext(Dispatchers.IO) {
        Log.d("CloudflareRepository", "Discovering tunnel endpoints for account $accountId...")
        try {
            // Get all tunnels with metadata
            val tunnelsResult = getTunnels(token, accountId)
            if (tunnelsResult.isFailure) {
                return@withContext Result.failure(tunnelsResult.exceptionOrNull()!!)
            }
            val tunnels = tunnelsResult.getOrNull() ?: emptyList()

            // First pass: collect all existing ports from metadata to detect range and avoid duplicates
            val existingPorts = mutableSetOf<Int>()
            val detectedPortRange = mutableSetOf<Int>()
            
            tunnels.forEach { tunnel ->
                val portConfig = extractPortsFromMetadata(tunnel.metadata)
                portConfig.perProtocolPorts.values.forEach { port ->
                    existingPorts.add(port)
                    detectedPortRange.add(port)
                }
                portConfig.fallbackPort?.let { port ->
                    existingPorts.add(port)
                    detectedPortRange.add(port)
                }
            }
            
            // Detect port range from existing metadata (e.g., if ports like 49152, 49153 exist, use 49152)
            val effectivePortRangeStart = when {
                portRangeStart != null -> portRangeStart.toIntOrNull() ?: 49152
                detectedPortRange.isNotEmpty() -> {
                    // Find the smallest port in thousands range (e.g., 49152, 50000, etc.)
                    val detectedStart = detectedPortRange.minOrNull() ?: 49152
                    (detectedStart / 1000) * 1000  // Round down to nearest thousand
                }
                else -> 49152  // Default: IANA dynamic/private port range (49152-65535)
            }
            
            Log.d("CloudflareRepository", "Using port range starting at: $effectivePortRangeStart")

            // Fetch all tunnel configurations in parallel
            val tunnelInfoList = coroutineScope {
                tunnels.map { tunnel ->
                    async {
                        // Extract ports from tunnel metadata (supports per-protocol and fallback)
                        val portConfig = extractPortsFromMetadata(tunnel.metadata)
                        
                        // Extract protocols from tunnel configuration ingress rules (parallel)
                        val protocols = extractProtocolsFromTunnelConfig(
                            token, 
                            accountId, 
                            tunnel.id, 
                            portConfig, 
                            effectivePortRangeStart, 
                            existingPorts
                        )
                        
                        // Generate hostname for the tunnel
                        val hostname = "${tunnel.id}.cfargotunnel.com"
                        
                        // Extract connection info from all connections (comma-separated)
                        val connections = tunnel.connections ?: emptyList()
                        val coloNames = connections.mapNotNull { it.coloName }.distinct().joinToString(", ")
                        val originIps = connections.mapNotNull { it.originIp }.distinct().joinToString(", ")
                        val connectionInfo = if (coloNames.isNotEmpty() && originIps.isNotEmpty()) {
                            "$coloNames - $originIps"
                        } else null
                        
                        val cloudflaredVersions = connections.mapNotNull { it.clientVersion }.distinct()
                        val cloudflaredVersion = cloudflaredVersions.joinToString(", ").ifEmpty { null }

                        TunnelInfo(
                            tunnel = tunnel,
                            hostname = hostname,
                            port = portConfig.fallbackPort,  // Can be null if not configured in metadata
                            protocols = protocols,
                            // Tunnel is connected if status is "healthy" or has active connections
                            isConnected = tunnel.status == "healthy" ||
                                (tunnel.connections?.isNotEmpty() == true),
                            connectionInfo = connectionInfo,
                            cloudflaredVersion = cloudflaredVersion
                        )
                    }
                }.awaitAll()
            }

            // Sort tunnels: online first, then offline
            val sortedTunnelInfoList = tunnelInfoList.sortedByDescending { it.isConnected }
            
            Log.d("CloudflareRepository", "Successfully discovered ${sortedTunnelInfoList.size} tunnel endpoints.")
            Result.success(sortedTunnelInfoList)
        } catch (e: Exception) {
            Log.e("CloudflareRepository", "Exception while discovering tunnel endpoints", e)
            Result.failure(e)
        }
    }

    private suspend fun getTunnels(token: String, accountId: String): Result<List<CloudflareTunnel>> = withContext(Dispatchers.IO) {
        Log.d("CloudflareRepository", "Fetching tunnels for account $accountId...")
        try {
            val response = api.getTunnels(authHeader(token), accountId, isDeleted = false)
            if (response.success && response.result != null) {
                Log.d("CloudflareRepository", "Successfully fetched ${response.result.size} tunnels.")
                Result.success(response.result)
            } else {
                val errorMsg = response.errors.firstOrNull()?.message ?: "Unknown error"
                Log.e("CloudflareRepository", "Failed to fetch tunnels: $errorMsg")
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Log.e("CloudflareRepository", "Exception while fetching tunnels", e)
            Result.failure(e)
        }
    }

    /**
     * Port configuration extracted from metadata.
     * Supports both per-protocol ports (map) and fallback port (single value).
     */
    private data class PortConfig(
        val perProtocolPorts: Map<String, Int> = emptyMap(),
        val fallbackPort: Int? = null
    )
    
    /**
     * Extracts port configuration from tunnel metadata.
     * Supports three formats:
     * 1. Per-hostname: {"rdp-irongolem.maurodruwel.be": 49152, "ssh-server.example.com": 49153}
     * 2. Per-protocol (legacy): {"ssh": 22, "rdp": 3389, "http": 8080}
     * 3. Fallback (legacy): {"tunneldashPort": 3389}
     */
    private fun extractPortsFromMetadata(metadata: Map<String, Any>?): PortConfig {
        if (metadata == null) return PortConfig()
        
        val perProtocolPorts = mutableMapOf<String, Int>()
        var fallbackPort: Int? = null
        
        for ((key, value) in metadata) {
            val portValue = when (value) {
                is Number -> value.toInt()
                is String -> value.toIntOrNull()
                is Double -> value.toInt()
                else -> null
            }
            
            if (portValue != null) {
                when (key) {
                    "tunneldashPort" -> fallbackPort = portValue  // Legacy fallback
                    else -> {
                        // Supports both hostname-based keys (e.g., "rdp-irongolem.maurodruwel.be")
                        // and protocol-based keys (e.g., "ssh")
                        perProtocolPorts[key.lowercase()] = portValue
                    }
                }
            }
        }
        
        return PortConfig(perProtocolPorts, fallbackPort)
    }

    /**
     * Extracts all protocols from tunnel configuration ingress rules.
     * Parses service URLs and hostnames from ingress rules and assigns ports from config.
     * Port lookup priority:
     * 1. Hostname-based key (e.g., "rdp-irongolem.maurodruwel.be": 49152)
     * 2. Protocol-based key (e.g., "rdp": 3389)
     * 3. Fallback port (e.g., "tunneldashPort": 3389)
     * 4. Auto-generated from port range (e.g., 49152, 49153, 49154...)
     * (e.g., hostname="ssh.maurodruwel.be", service="ssh://localhost:22" → Protocol("SSH", "ssh://localhost:22", "ssh.maurodruwel.be", 49152))
     * Returns a list of all detected protocols in the tunnel.
     */
    private suspend fun extractProtocolsFromTunnelConfig(
        token: String,
        accountId: String,
        tunnelId: String,
        portConfig: PortConfig,
        portRangeStart: Int = 49152,
        existingPorts: MutableSet<Int>
    ): List<be.maurodruwel.tunneldash.data.model.Protocol> {
        val protocols = mutableListOf<be.maurodruwel.tunneldash.data.model.Protocol>()
        
        try {
            val response = api.getTunnelConfiguration(authHeader(token), accountId, tunnelId)
            
            if (response.success && response.result?.config?.ingress != null) {
                // Look through ingress rules for service definitions
                for (rule in response.result.config.ingress) {
                    val service = rule.service ?: continue
                    
                    // Skip catch-all rules (usually http_status:404 at the end)
                    if (service.startsWith("http_status:")) continue
                    
                    // Extract protocol from service URL (e.g., "rdp://..." -> "rdp", "http://..." -> "http")
                    val protocolName = service.substringBefore("://", "").uppercase()
                    val protocolKey = service.substringBefore("://", "").lowercase()
                    val hostname = rule.hostname?.lowercase()  // e.g., "rdp-irongolem.maurodruwel.be"
                    
                    if (protocolName.isNotEmpty() && protocolName != service.uppercase()) {
                        // Priority 1: Try hostname-based key first (e.g., "rdp-irongolem.maurodruwel.be")
                        // Priority 2: Try protocol-based key (e.g., "rdp")
                        // Priority 3: Use fallback port
                        // Priority 4: Auto-generate from range
                        val port = hostname?.let { portConfig.perProtocolPorts[it] }
                            ?: portConfig.perProtocolPorts[protocolKey]
                            ?: portConfig.fallbackPort 
                            ?: run {
                                // Auto-generate port from range if not in metadata
                                var candidatePort = portRangeStart
                                while (existingPorts.contains(candidatePort)) {
                                    candidatePort++
                                }
                                existingPorts.add(candidatePort)
                                val lookupKey = hostname ?: protocolKey
                                Log.d("CloudflareRepository", "Auto-assigned port $candidatePort for '$lookupKey' (not in metadata)")
                                candidatePort
                            }
                        
                        protocols.add(be.maurodruwel.tunneldash.data.model.Protocol(
                            name = protocolName,
                            serviceUrl = service,
                            hostname = rule.hostname,  // e.g., "rdp-irongolem.maurodruwel.be"
                            port = port
                        ))
                        Log.d("CloudflareRepository", "Detected protocol '$protocolName' (port=$port) from ingress rule: hostname=${rule.hostname}, service=$service")
                    }
                }
            }
            
            if (protocols.isEmpty()) {
                Log.d("CloudflareRepository", "No protocols found in configuration for tunnel $tunnelId")
            }
        } catch (e: Exception) {
            Log.e("CloudflareRepository", "Failed to fetch tunnel configuration for $tunnelId", e)
        }
        
        return protocols
    }
}
