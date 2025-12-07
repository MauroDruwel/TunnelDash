package be.maurodruwel.tunneldash.data.repository

import android.util.Log
import be.maurodruwel.tunneldash.data.api.ApiClient
import be.maurodruwel.tunneldash.data.model.CloudflareAccount
import be.maurodruwel.tunneldash.data.model.CloudflareTunnel
import be.maurodruwel.tunneldash.data.model.CloudflareZone
import be.maurodruwel.tunneldash.data.model.DnsRecord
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
            // Get all tunnels
            val tunnelsResult = getTunnels(token, accountId)
            if (tunnelsResult.isFailure) {
                return@withContext Result.failure(tunnelsResult.exceptionOrNull()!!)
            }
            val tunnels = tunnelsResult.getOrNull() ?: emptyList()

            // Get all zones
            val zonesResult = getZones(token)
            if (zonesResult.isFailure) {
                return@withContext Result.failure(zonesResult.exceptionOrNull()!!)
            }
            val zones = zonesResult.getOrNull() ?: emptyList()

            // Collect all DNS records across zones
            val allDnsRecords = mutableListOf<DnsRecord>()
            for (zone in zones) {
                val dnsResult = getDnsRecords(token, zone.id, "CNAME")
                if (dnsResult.isSuccess) {
                    allDnsRecords.addAll(dnsResult.getOrNull() ?: emptyList())
                }
            }

            // Match tunnels with DNS records (CNAME records pointing to tunnel)
            val tunnelInfoList = mutableListOf<TunnelInfo>()
            for (tunnel in tunnels) {
                // Find DNS records that point to this tunnel
                // Cloudflare tunnel DNS records look like: <tunnel-id>.cfargotunnel.com
                val tunnelDnsRecords = allDnsRecords.filter { dns ->
                    dns.content.contains(tunnel.id) || dns.content.contains("cfargotunnel.com")
                }

                for (dnsRecord in tunnelDnsRecords) {
                    // Extract port from DNS record comment/description
                    val port = extractPortFromComment(dnsRecord.comment)
                    val service = extractServiceFromHostname(dnsRecord.name)

                    tunnelInfoList.add(
                        TunnelInfo(
                            tunnel = tunnel,
                            hostname = dnsRecord.name,
                            port = port,
                            service = service,
                            // Tunnel is connected if status is "healthy" or has active connections
                            isConnected = tunnel.status == "healthy" ||
                                (tunnel.connections?.isNotEmpty() == true)
                        )
                    )
                }

                // If no DNS records found for this tunnel, add it anyway
                if (tunnelDnsRecords.isEmpty()) {
                    tunnelInfoList.add(
                        TunnelInfo(
                            tunnel = tunnel,
                            hostname = "${tunnel.name}.cfargotunnel.com",
                            port = null,
                            service = tunnel.name,
                            isConnected = tunnel.status == "healthy"
                        )
                    )
                }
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

    private suspend fun getZones(token: String): Result<List<CloudflareZone>> = withContext(Dispatchers.IO) {
        Log.d("CloudflareRepository", "Fetching zones...")
        try {
            val response = api.getZones(authHeader(token))
            if (response.success && response.result != null) {
                Log.d("CloudflareRepository", "Successfully fetched ${response.result.size} zones.")
                Result.success(response.result)
            } else {
                val errorMsg = response.errors.firstOrNull()?.message ?: "Unknown error"
                Log.e("CloudflareRepository", "Failed to fetch zones: $errorMsg")
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Log.e("CloudflareRepository", "Exception while fetching zones", e)
            Result.failure(e)
        }
    }

    private suspend fun getDnsRecords(token: String, zoneId: String, type: String? = null): Result<List<DnsRecord>> = withContext(Dispatchers.IO) {
        Log.d("CloudflareRepository", "Fetching DNS records for zone $zoneId...")
        try {
            val response = api.getDnsRecords(authHeader(token), zoneId, type)
            if (response.success && response.result != null) {
                Log.d("CloudflareRepository", "Successfully fetched ${response.result.size} DNS records.")
                Result.success(response.result)
            } else {
                val errorMsg = response.errors.firstOrNull()?.message ?: "Unknown error"
                Log.e("CloudflareRepository", "Failed to fetch DNS records: $errorMsg")
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Log.e("CloudflareRepository", "Exception while fetching DNS records", e)
            Result.failure(e)
        }
    }

    private fun extractPortFromComment(comment: String?): Int? {
        if (comment.isNullOrBlank()) return null

        // Try to find a port number in the comment
        // Common formats: "port:1234", "1234", ":1234"
        val portRegex = """(?:port[:\s]*)?(\d{2,5})""".toRegex(RegexOption.IGNORE_CASE)
        val match = portRegex.find(comment)
        return match?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun extractServiceFromHostname(hostname: String): String {
        // Extract service name from hostname like "rdp.example.com" -> "rdp"
        val parts = hostname.split(".")
        return if (parts.isNotEmpty()) parts[0].uppercase() else "TUNNEL"
    }
}
