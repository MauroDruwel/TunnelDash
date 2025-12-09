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

    private fun authHeader(token: String) = "Bearer $token"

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
        accountId: String
    ): Result<List<TunnelInfo>> = withContext(Dispatchers.IO) {
        Log.d("CloudflareRepository", "Discovering tunnel endpoints for account $accountId...")
        try {
            // Get all tunnels with metadata
            val tunnelsResult = getTunnels(token, accountId)
            if (tunnelsResult.isFailure) {
                return@withContext Result.failure(tunnelsResult.exceptionOrNull()!!)
            }
            val tunnels = tunnelsResult.getOrNull() ?: emptyList()

            // Fetch all tunnel configurations in parallel
            val tunnelInfoList = coroutineScope {
                tunnels.map { tunnel ->
                    async {
                        // Extract port from tunnel metadata (tunneldashPort field)
                        val port = extractPortFromMetadata(tunnel.metadata)
                        
                        // Extract protocols from tunnel configuration ingress rules (parallel)
                        val protocols = extractProtocolsFromTunnelConfig(token, accountId, tunnel.id)
                        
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
                            port = port,  // Can be null if not configured in metadata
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
     * Extracts port number from tunnel metadata.
     * Looks for "tunneldashPort" field in the metadata map.
     */
    private fun extractPortFromMetadata(metadata: Map<String, Any>?): Int? {
        if (metadata == null) return null
        
        // Try to get tunneldashPort from metadata
        val portValue = metadata["tunneldashPort"]
        
        return when (portValue) {
            is Number -> portValue.toInt()
            is String -> portValue.toIntOrNull()
            else -> null
        }
    }

    /**
     * Extracts all protocols from tunnel configuration ingress rules.
     * Parses service URLs and hostnames from ingress rules 
     * (e.g., hostname="ssh.maurodruwel.be", service="ssh://localhost:22" → Protocol("SSH", "ssh://localhost:22", "ssh.maurodruwel.be"))
     * Returns a list of all detected protocols in the tunnel.
     */
    private suspend fun extractProtocolsFromTunnelConfig(token: String, accountId: String, tunnelId: String): List<be.maurodruwel.tunneldash.data.model.Protocol> {
        val protocols = mutableListOf<be.maurodruwel.tunneldash.data.model.Protocol>()
        
        try {
            val response = api.getTunnelConfiguration(authHeader(token), accountId, tunnelId)
            
            if (response.success && response.result?.config?.ingress != null) {
                // Look through ingress rules for service definitions
                for (rule in response.result.config.ingress) {
                    val service = rule.service ?: continue
                    
                    // Skip catch-all rules (usually http_status:404 at the end)
                    if (service.startsWith("http_status:")) continue
                    
                    // Extract protocol from service URL (e.g., "rdp://..." -> "RDP")
                    val protocolName = service.substringBefore("://", "").uppercase()
                    
                    if (protocolName.isNotEmpty() && protocolName != service.uppercase()) {
                        protocols.add(be.maurodruwel.tunneldash.data.model.Protocol(
                            name = protocolName,
                            serviceUrl = service,
                            hostname = rule.hostname  // e.g., "ssh.maurodruwel.be"
                        ))
                        Log.d("CloudflareRepository", "Detected protocol '$protocolName' from ingress rule: hostname=${rule.hostname}, service=$service")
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
