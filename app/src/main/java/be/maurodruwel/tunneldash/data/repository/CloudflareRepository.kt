package be.maurodruwel.tunneldash.data.repository

import android.util.Log
import be.maurodruwel.tunneldash.data.api.ApiClient
import be.maurodruwel.tunneldash.data.api.UpdateTunnelRequest
import be.maurodruwel.tunneldash.data.model.CloudflareAccount
import be.maurodruwel.tunneldash.data.model.CloudflareTunnel
import be.maurodruwel.tunneldash.data.model.TunnelInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import retrofit2.HttpException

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
                portConfig.hostnameToPort.values.forEach { port ->
                    existingPorts.add(port)
                    detectedPortRange.add(port)
                }
            }
            
            // Detect port range from existing metadata (e.g., if ports like 50000, 50001 exist, use 50000)
            val effectivePortRangeStart = when {
                portRangeStart != null -> portRangeStart.toIntOrNull() ?: 50000
                detectedPortRange.isNotEmpty() -> {
                    // Find the smallest port in thousands range (e.g., 49152, 50000, etc.)
                    val detectedStart = detectedPortRange.minOrNull() ?: 50000
                    (detectedStart / 1000) * 1000  // Round down to nearest thousand
                }
                else -> 50000  // Default: Safe high-range port to avoid conflicts
            }
            
            Log.d("CloudflareRepository", "Using port range starting at: $effectivePortRangeStart")

            // Track tunnels that need metadata updates (hostname -> port mappings to persist)
            val metadataUpdates = mutableMapOf<String, MutableMap<String, Int>>()

            // Fetch all tunnel configurations in parallel
            val tunnelInfoList = coroutineScope {
                tunnels.map { tunnel ->
                    async {
                        // Extract ports from tunnel metadata (supports per-protocol and fallback)
                        val portConfig = extractPortsFromMetadata(tunnel.metadata)
                        
                        // Track new port assignments for this tunnel
                        val newPortAssignments = mutableMapOf<String, Int>()
                        
                        // Extract protocols from tunnel configuration ingress rules (parallel)
                        val protocols = extractProtocolsFromTunnelConfig(
                            token, 
                            accountId, 
                            tunnel.id, 
                            portConfig, 
                            effectivePortRangeStart, 
                            existingPorts,
                            newPortAssignments  // Pass to track new assignments
                        )
                        
                        // If new ports were assigned, track them for metadata update
                        if (newPortAssignments.isNotEmpty()) {
                            metadataUpdates[tunnel.id] = newPortAssignments
                        }
                        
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
                            port = null,  // No fallback port - only hostname-based ports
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

            // Persist auto-assigned ports to tunnel metadata
            if (metadataUpdates.isNotEmpty()) {
                Log.d("CloudflareRepository", "Persisting ${metadataUpdates.size} tunnel metadata updates...")
                coroutineScope {
                    metadataUpdates.map { (tunnelId, newPorts) ->
                        async {
                            try {
                                // Find the tunnel to get its existing metadata
                                val tunnel = tunnels.find { it.id == tunnelId }
                                if (tunnel != null) {
                                    // Merge existing metadata with new port assignments
                                    // IMPORTANT: Convert all values to integers to ensure proper JSON serialization
                                    @Suppress("UNCHECKED_CAST")
                                    val existingTunneldashPort = (tunnel.metadata?.get("tunneldashPort") as? Map<String, Any>) ?: emptyMap()
                                    val updatedTunneldashPort = existingTunneldashPort.toMutableMap()
                                    newPorts.forEach { (hostname, port) ->
                                        updatedTunneldashPort[hostname] = port  // Ensure it's stored as Int
                                    }
                                    
                                    // Update tunnel metadata via API
                                    val request = UpdateTunnelRequest(metadata = mapOf("tunneldashPort" to updatedTunneldashPort))
                                    val response = api.updateTunnelMetadata(
                                        authHeader(token),
                                        accountId,
                                        tunnelId,
                                        request
                                    )
                                    
                                    if (response.success) {
                                        Log.d("CloudflareRepository", "✅ Successfully persisted metadata for tunnel $tunnelId: ${newPorts.entries.joinToString { "${it.key}:${it.value}" }}")
                                    } else {
                                        val errorMsg = response.errors.firstOrNull()?.message ?: "Unknown error"
                                        Log.e("CloudflareRepository", "❌ Failed to persist metadata for tunnel $tunnelId: $errorMsg")
                                    }
                                }
                            } catch (e: retrofit2.HttpException) {
                                if (e.code() == 403) {
                                    Log.w("CloudflareRepository", "⚠️ Insufficient permissions to update metadata for tunnel $tunnelId. The API token needs 'Cloudflare Tunnel:Edit' permission. Ports will be auto-assigned but not persisted.")
                                } else {
                                    Log.e("CloudflareRepository", "❌ HTTP error persisting metadata for tunnel $tunnelId: ${e.code()} ${e.message()}", e)
                                }
                            } catch (e: Exception) {
                                Log.e("CloudflareRepository", "❌ Exception persisting metadata for tunnel $tunnelId", e)
                            }
                        }
                    }.awaitAll()
                }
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
     * Simple hostname-to-port mapping only.
     */
    private data class PortConfig(
        val hostnameToPort: Map<String, Int> = emptyMap()
    )
    
    /**
     * Extracts port configuration from tunnel metadata.
     * Supports nested structure: metadata.tunneldashPort.{hostname: port}
     * Falls back to flat structure for backward compatibility.
     */
    private fun extractPortsFromMetadata(metadata: Map<String, Any>?): PortConfig {
        if (metadata == null) return PortConfig()
        
        val hostnameToPort = mutableMapOf<String, Int>()
        
        // Check for nested tunneldashPort structure first
        @Suppress("UNCHECKED_CAST")
        val tunneldashPortData = metadata["tunneldashPort"] as? Map<String, Any>
        if (tunneldashPortData != null) {
            // Nested structure: metadata.tunneldashPort.{hostname: port}
            for ((key, value) in tunneldashPortData) {
                val portValue = when (value) {
                    is Number -> value.toInt()
                    is String -> value.toIntOrNull()
                    is Double -> value.toInt()
                    else -> null
                }
                if (portValue != null) {
                    hostnameToPort[key.lowercase()] = portValue
                }
            }
        } else {
            // Fallback to flat structure for backward compatibility
            for ((key, value) in metadata) {
                if (key != "tunneldashPort") { // Skip the tunneldashPort key if it exists but isn't a map
                    val portValue = when (value) {
                        is Number -> value.toInt()
                        is String -> value.toIntOrNull()
                        is Double -> value.toInt()
                        else -> null
                    }
                    
                    if (portValue != null) {
                        hostnameToPort[key.lowercase()] = portValue
                    }
                }
            }
        }
        
        return PortConfig(hostnameToPort)
    }

    /**
     * Extracts all protocols from tunnel configuration ingress rules.
     * Parses service URLs and hostnames from ingress rules and assigns ports from config.
     * Port lookup:
     * 1. Hostname-based key in metadata (e.g., "rdp-irongolem.maurodruwel.be": 50000)
     * 2. Auto-assigned from port range (e.g., 50000, 50001, 50002...)
     * Returns a list of all detected protocols in the tunnel.
     */
    private suspend fun extractProtocolsFromTunnelConfig(
        token: String,
        accountId: String,
        tunnelId: String,
        portConfig: PortConfig,
        portRangeStart: Int = 50000,
        existingPorts: MutableSet<Int>,
        newPortAssignments: MutableMap<String, Int>  // Track new port assignments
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
                    val hostname = rule.hostname?.lowercase()  // e.g., "rdp-irongolem.maurodruwel.be"
                    
                    if (protocolName.isNotEmpty() && protocolName != service.uppercase()) {
                        // Simple port lookup: use hostname key or auto-assign
                        val port = hostname?.let { portConfig.hostnameToPort[it] }
                            ?: run {
                                // Auto-generate port from range if not in metadata
                                var candidatePort = portRangeStart
                                while (existingPorts.contains(candidatePort)) {
                                    candidatePort++
                                }
                                existingPorts.add(candidatePort)
                                
                                // Track this new assignment for metadata update
                                if (hostname != null) {
                                    newPortAssignments[hostname] = candidatePort
                                    Log.d("CloudflareRepository", "Auto-assigned port $candidatePort for hostname '$hostname' (will persist to metadata)")
                                } else {
                                    Log.d("CloudflareRepository", "Auto-assigned port $candidatePort for hostname '$hostname' (no hostname, cannot persist)")
                                }
                                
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

    /**
     * Manually sync all port assignments to Cloudflare metadata.
     * Forces an update of all hostname->port mappings to the tunnel metadata.
     */
    suspend fun syncPortsToMetadata(
        token: String,
        accountId: String,
        tunnelInfoList: List<TunnelInfo>
    ): Result<Int> = withContext(Dispatchers.IO) {
        Log.d("CloudflareRepository", "Manually syncing ports to metadata for ${tunnelInfoList.size} tunnels...")
        try {
            var updatedCount = 0
            
            coroutineScope {
                tunnelInfoList.map { tunnelInfo ->
                    async {
                        try {
                            // Collect all hostname->port mappings from this tunnel's protocols
                            val portMappings = mutableMapOf<String, Int>()
                            tunnelInfo.protocols.forEach { protocol ->
                                if (protocol.hostname != null && protocol.port != null) {
                                    portMappings[protocol.hostname.lowercase()] = protocol.port
                                }
                            }
                            
                            if (portMappings.isNotEmpty()) {
                                // Merge with existing metadata
                                @Suppress("UNCHECKED_CAST")
                                val existingTunneldashPort = (tunnelInfo.tunnel.metadata?.get("tunneldashPort") as? Map<String, Any>) ?: emptyMap()
                                val updatedTunneldashPort = existingTunneldashPort.toMutableMap()
                                portMappings.forEach { (hostname, port) ->
                                    updatedTunneldashPort[hostname] = port  // Ensure it's stored as Int
                                }
                                
                                // Update tunnel metadata via API
                                val request = UpdateTunnelRequest(metadata = mapOf("tunneldashPort" to updatedTunneldashPort))
                                val response = api.updateTunnelMetadata(
                                    authHeader(token),
                                    accountId,
                                    tunnelInfo.tunnel.id,
                                    request
                                )
                                
                                if (response.success) {
                                    updatedCount++
                                    Log.d("CloudflareRepository", "✅ Synced metadata for tunnel ${tunnelInfo.tunnel.name}: ${portMappings.entries.joinToString { "${it.key}:${it.value}" }}")
                                } else {
                                    val errorMsg = response.errors.firstOrNull()?.message ?: "Unknown error"
                                    Log.e("CloudflareRepository", "❌ Failed to sync metadata for tunnel ${tunnelInfo.tunnel.name}: $errorMsg")
                                }
                            }
                        } catch (e: HttpException) {
                            if (e.code() == 403) {
                                Log.w("CloudflareRepository", "⚠️ Insufficient permissions to sync metadata for tunnel ${tunnelInfo.tunnel.name}. The API token needs 'Cloudflare Tunnel:Edit' permission.")
                            } else {
                                Log.e("CloudflareRepository", "❌ HTTP error syncing metadata for tunnel ${tunnelInfo.tunnel.name}: ${e.code()} ${e.message()}", e)
                            }
                        } catch (e: Exception) {
                            Log.e("CloudflareRepository", "❌ Exception syncing metadata for tunnel ${tunnelInfo.tunnel.name}", e)
                        }
                    }
                }.awaitAll()
            }
            
            Log.d("CloudflareRepository", "✅ Successfully synced metadata for $updatedCount/${tunnelInfoList.size} tunnels")
            Result.success(updatedCount)
        } catch (e: Exception) {
            Log.e("CloudflareRepository", "Exception during metadata sync", e)
            Result.failure(e)
        }
    }
}
