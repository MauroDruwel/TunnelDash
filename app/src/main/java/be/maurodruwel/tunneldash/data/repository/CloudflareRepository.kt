package be.maurodruwel.tunneldash.data.repository

import android.util.Log
import be.maurodruwel.tunneldash.data.api.ApiClient
import be.maurodruwel.tunneldash.data.model.CloudflareAccount
import be.maurodruwel.tunneldash.data.model.CloudflareTunnel
import be.maurodruwel.tunneldash.data.model.TunnelInfo
import kotlinx.coroutines.Dispatchers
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

            // Convert tunnels to TunnelInfo, extracting port from metadata
            val tunnelInfoList = tunnels.map { tunnel ->
                // Extract port from tunnel metadata (tunneldashPort field)
                val port = extractPortFromMetadata(tunnel.metadata)
                
                // Extract service name from tunnel name or first subdomain
                val service = extractServiceFromTunnelName(tunnel.name)
                
                // Generate hostname for the tunnel
                val hostname = "${tunnel.id}.cfargotunnel.com"

                TunnelInfo(
                    tunnel = tunnel,
                    hostname = hostname,
                    port = port,
                    service = service,
                    // Tunnel is connected if status is "healthy" or has active connections
                    isConnected = tunnel.status == "healthy" ||
                        (tunnel.connections?.isNotEmpty() == true)
                )
            }

            Log.d("CloudflareRepository", "Successfully discovered ${tunnelInfoList.size} tunnel endpoints.")
            Result.success(tunnelInfoList)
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
     * Extracts service name from tunnel name.
     * Examples: "rdp-tunnel" -> "RDP", "blog" -> "BLOG"
     */
    private fun extractServiceFromTunnelName(name: String): String {
        // Try to extract service prefix before dash
        val parts = name.split("-", "_")
        val serviceName = if (parts.isNotEmpty()) parts[0] else name
        return serviceName.uppercase()
    }
}
