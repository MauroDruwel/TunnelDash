package be.maurodruwel.tunneldash.data.repository

import be.maurodruwel.tunneldash.data.api.ApiClient
import be.maurodruwel.tunneldash.data.api.UpdateTunnelRequest
import be.maurodruwel.tunneldash.data.model.CloudflareAccount
import be.maurodruwel.tunneldash.data.model.CloudflareTunnel
import be.maurodruwel.tunneldash.data.model.TunnelInfo
import be.maurodruwel.tunneldash.data.util.Versions
import retrofit2.HttpException

class CloudflareRepository {

    private val api = ApiClient.cloudflareApi
    private val githubApi = ApiClient.githubApi

    private fun authHeader(token: String) = "Bearer $token"

    suspend fun getLatestCloudflaredVersion(): Result<String> {
        return try {
            val release = githubApi.getLatestRelease("cloudflare", "cloudflared")
            Result.success(release.tagName.removePrefix("v"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isVersionOutdated(currentVersion: String?, latestVersion: String?): Boolean =
        Versions.isOutdated(currentVersion, latestVersion)

    suspend fun getAccounts(token: String): Result<List<CloudflareAccount>> {
        return try {
            val response = api.getAccounts(authHeader(token))
            if (response.success && (response.result != null)) {
                Result.success(response.result)
            } else {
                Result.failure(CloudflareApiException(response.errors.firstOrNull()?.message ?: "Unknown error"))
            }
        } catch (e: Exception) {
            Result.failure(mapNetworkError(e))
        }
    }

    suspend fun discoverTunnelEndpoints(
        token: String,
        accountId: String,
        portRangeStart: String? = null,
    ): Result<List<TunnelInfo>> {
        return try {
            val tunnels = getTunnelsPaginated(token, accountId)

            // First pass: collect existing ports from metadata to detect range and avoid duplicates
            val existingPorts = mutableSetOf<Int>()
            val detectedPortRange = mutableSetOf<Int>()
            tunnels.forEach { tunnel ->
                TunnelParser.extractPortsFromMetadata(tunnel.metadata).hostnameToPort.values.forEach { port ->
                    existingPorts.add(port)
                    detectedPortRange.add(port)
                }
            }

            // Detect port range from existing metadata, falling back to the configured
            // start or the safe default of 50000.
            val effectivePortRangeStart = when {
                portRangeStart != null -> portRangeStart.toIntOrNull() ?: DEFAULT_PORT_RANGE_START
                detectedPortRange.isNotEmpty() -> {
                    val detectedStart = detectedPortRange.minOrNull() ?: DEFAULT_PORT_RANGE_START
                    (detectedStart / 1000) * 1000
                }
                else -> DEFAULT_PORT_RANGE_START
            }

            // Track tunnels that need metadata updates (hostname -> port mappings to persist)
            val metadataUpdates = mutableMapOf<String, MutableMap<String, Int>>()

            val tunnelInfoList = tunnels.map { tunnel ->
                val portConfig = TunnelParser.extractPortsFromMetadata(tunnel.metadata)
                val newPortAssignments = mutableMapOf<String, Int>()

                val protocols = fetchProtocols(
                    token,
                    accountId,
                    tunnel,
                    portConfig,
                    effectivePortRangeStart,
                    existingPorts,
                    newPortAssignments
                )

                if (newPortAssignments.isNotEmpty()) {
                    metadataUpdates[tunnel.id] = newPortAssignments
                }

                TunnelParser.buildTunnelInfo(tunnel, protocols)
            }

            // Persist auto-assigned ports to tunnel metadata (best-effort)
            persistMetadataUpdates(token, accountId, tunnels, metadataUpdates)

            Result.success(tunnelInfoList.sortedByDescending { it.isConnected })
        } catch (e: Exception) {
            Result.failure(mapNetworkError(e))
        }
    }

    /**
     * Fetches all tunnels across pages. Cloudflare caps results at 20 per page
     * by default; we request 50 and keep going until every page is fetched.
     */
    private suspend fun getTunnelsPaginated(token: String, accountId: String): List<CloudflareTunnel> {
        var page = 1
        val allTunnels = mutableListOf<CloudflareTunnel>()
        do {
            val response = api.getTunnels(authHeader(token), accountId, page = page)
            if (!response.success) {
                throw CloudflareApiException(response.errors.firstOrNull()?.message ?: "Failed to fetch tunnels")
            }
            response.result?.let { allTunnels.addAll(it) }
            val totalPages = response.resultInfo?.totalPages ?: 1
            page++
        } while (page <= totalPages && page <= MAX_PAGES)
        return allTunnels
    }

    private suspend fun fetchProtocols(
        token: String,
        accountId: String,
        tunnel: CloudflareTunnel,
        portConfig: TunnelParser.PortConfig,
        portRangeStart: Int,
        existingPorts: MutableSet<Int>,
        newPortAssignments: MutableMap<String, Int>
    ): List<be.maurodruwel.tunneldash.data.model.Protocol> {
        return try {
            val response = api.getTunnelConfiguration(authHeader(token), accountId, tunnel.id)
            if (response.success && response.result?.config?.ingress != null) {
                TunnelParser.parseProtocols(
                    ingress = response.result.config.ingress,
                    portConfig = portConfig,
                    portRangeStart = portRangeStart,
                    existingPorts = existingPorts,
                    newPortAssignments = newPortAssignments
                )
            } else {
                emptyList()
            }
        } catch (ignored: Exception) {
            // A single tunnel's config must never fail the whole discovery.
            emptyList()
        }
    }

    private suspend fun persistMetadataUpdates(
        token: String,
        accountId: String,
        tunnels: List<CloudflareTunnel>,
        metadataUpdates: Map<String, MutableMap<String, Int>>
    ) {
        if (metadataUpdates.isEmpty()) return

        val tunnelById = tunnels.associateBy { it.id }
        for ((tunnelId, newPorts) in metadataUpdates) {
            val tunnel = tunnelById[tunnelId] ?: continue
            try {
                val request = UpdateTunnelRequest(
                    metadata = TunnelParser.mergeTunneldashPort(tunnel.metadata, newPorts)
                )
                api.updateTunnelMetadata(authHeader(token), accountId, tunnelId, request)
            } catch (e: HttpException) {
                // 403 = token lacks Cloudflare Tunnel:Edit. Ports work in-session
                // but won't persist across devices. Non-fatal.
                if (e.code() != 403) throw e
            }
        }
    }

    suspend fun syncPortsToMetadata(
        token: String,
        accountId: String,
        tunnelInfoList: List<TunnelInfo>
    ): Result<Int> {
        return try {
            var updatedCount = 0
            for (tunnelInfo in tunnelInfoList) {
                val portMappings = mutableMapOf<String, Int>()
                tunnelInfo.protocols.forEach { protocol ->
                    if (protocol.hostname != null && protocol.port != null) {
                        portMappings[protocol.hostname.lowercase()] = protocol.port
                    }
                }
                if (portMappings.isEmpty()) continue

                try {
                    val request = UpdateTunnelRequest(
                        metadata = TunnelParser.mergeTunneldashPort(tunnelInfo.tunnel.metadata, portMappings)
                    )
                    val response = api.updateTunnelMetadata(
                        authHeader(token),
                        accountId,
                        tunnelInfo.tunnel.id,
                        request
                    )
                    if (response.success) {
                        updatedCount++
                    }
                } catch (e: HttpException) {
                    if (e.code() != 403) throw e
                }
            }
            Result.success(updatedCount)
        } catch (e: Exception) {
            Result.failure(mapNetworkError(e))
        }
    }

    private fun mapNetworkError(e: Exception): Exception = when (e) {
        is HttpException -> when (e.code()) {
            401 -> InvalidTokenException()
            403 -> CloudflareApiException("The API token lacks the required permissions.")
            else -> CloudflareApiException("Cloudflare API error (HTTP ${e.code()})")
        }
        else -> e
    }

    companion object {
        private const val DEFAULT_PORT_RANGE_START = 50000
        private const val MAX_PAGES = 20
    }
}

class CloudflareApiException(message: String) : Exception(message)

class InvalidTokenException : Exception("Invalid or expired API token")
