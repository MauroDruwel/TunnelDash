package be.maurodruwel.tunneldash.data.repository

import be.maurodruwel.tunneldash.data.api.ApiClient
import be.maurodruwel.tunneldash.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CloudflareRepository {
    
    private val api = ApiClient.cloudflareApi
    
    private fun authHeader(token: String) = "Bearer $token"
    
    suspend fun getAccounts(token: String): Result<List<CloudflareAccount>> = withContext(Dispatchers.IO) {
        try {
            val response = api.getAccounts(authHeader(token))
            if (response.success && response.result != null) {
                Result.success(response.result)
            } else {
                val errorMsg = response.errors.firstOrNull()?.message ?: "Unknown error"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getTunnels(token: String, accountId: String): Result<List<CloudflareTunnel>> = withContext(Dispatchers.IO) {
        try {
            val response = api.getTunnels(authHeader(token), accountId)
            if (response.success && response.result != null) {
                Result.success(response.result)
            } else {
                val errorMsg = response.errors.firstOrNull()?.message ?: "Unknown error"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getZones(token: String): Result<List<CloudflareZone>> = withContext(Dispatchers.IO) {
        try {
            val response = api.getZones(authHeader(token))
            if (response.success && response.result != null) {
                Result.success(response.result)
            } else {
                val errorMsg = response.errors.firstOrNull()?.message ?: "Unknown error"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getDnsRecords(token: String, zoneId: String, type: String? = null): Result<List<DnsRecord>> = withContext(Dispatchers.IO) {
        try {
            val response = api.getDnsRecords(authHeader(token), zoneId, type)
            if (response.success && response.result != null) {
                Result.success(response.result)
            } else {
                val errorMsg = response.errors.firstOrNull()?.message ?: "Unknown error"
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun discoverTunnelEndpoints(
        token: String,
        accountId: String
    ): Result<List<TunnelInfo>> = withContext(Dispatchers.IO) {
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
                            isConnected = tunnel.status == "active" || 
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
                            isConnected = tunnel.status == "active"
                        )
                    )
                }
            }
            
            Result.success(tunnelInfoList)
        } catch (e: Exception) {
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
