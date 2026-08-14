package be.maurodruwel.tunneldash.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

// Cloudflare API Response Wrappers
@JsonClass(generateAdapter = true)
data class CloudflareResponse<T>(
    @Json(name = "success") val success: Boolean,
    @Json(name = "errors") val errors: List<CloudflareError> = emptyList(),
    @Json(name = "messages") val messages: List<CloudflareMessage> = emptyList(),
    @Json(name = "result") val result: T? = null,
    @Json(name = "result_info") val resultInfo: ResultInfo? = null
)

@JsonClass(generateAdapter = true)
data class CloudflareError(
    @Json(name = "code") val code: Int = 0,
    @Json(name = "message") val message: String = ""
)

@JsonClass(generateAdapter = true)
data class CloudflareMessage(
    @Json(name = "code") val code: Int? = null,
    @Json(name = "message") val message: String? = null
)

@JsonClass(generateAdapter = true)
data class ResultInfo(
    @Json(name = "count") val count: Int? = null,
    @Json(name = "page") val page: Int? = null,
    @Json(name = "per_page") val perPage: Int? = null,
    @Json(name = "total_count") val totalCount: Int? = null,
    @Json(name = "total_pages") val totalPages: Int? = null
)

// Cloudflared Tunnel Models - based on /accounts/{account_id}/cfd_tunnel API
// See: https://developers.cloudflare.com/api/resources/zero_trust/subresources/tunnels/
//
// TunnelDash Configuration in Metadata:
// - Use nested structure: metadata.tunneldashPort.{hostname: port}
// - Service type is auto-detected from tunnel configuration ingress rules (e.g., rdp://localhost:3389)
// - Example metadata: { "tunneldashPort": { "rdp-irongolem.maurodruwel.be": 50000, "ssh-server1.example.com": 50001 } }
@JsonClass(generateAdapter = true)
data class CloudflareTunnel(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "status") val status: String?, // "inactive", "degraded", "healthy", "down"
    @Json(name = "account_tag") val accountTag: String? = null,
    @Json(name = "config_src") val configSrc: String? = null, // "cloudflare" or "local"
    @Json(name = "connections") val connections: List<TunnelConnection>? = null,
    @Json(name = "conns_active_at") val connsActiveAt: String? = null,
    @Json(name = "conns_inactive_at") val connsInactiveAt: String? = null,
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "deleted_at") val deletedAt: String? = null,
    @Json(name = "metadata") val metadata: Map<String, Any>? = null, // Store tunneldashPort object with hostname mappings
    @Json(name = "remote_config") val remoteConfig: Boolean? = null,
    @Json(name = "tun_type") val tunType: String? = null // "cfd_tunnel"
)

// Tunnel Configuration - from /accounts/{account_id}/cfd_tunnel/{tunnel_id}/configurations
@JsonClass(generateAdapter = true)
data class TunnelConfiguration(
    @Json(name = "config") val config: TunnelConfig? = null
)

@JsonClass(generateAdapter = true)
data class TunnelConfig(
    @Json(name = "ingress") val ingress: List<IngressRule>? = null
)

@JsonClass(generateAdapter = true)
data class IngressRule(
    @Json(name = "hostname") val hostname: String? = null,
    @Json(name = "service") val service: String? = null,  // e.g., "rdp://localhost:3389", "ssh://localhost:22"
    @Json(name = "path") val path: String? = null
)

@JsonClass(generateAdapter = true)
data class TunnelConnection(
    @Json(name = "id") val id: String? = null,
    @Json(name = "client_id") val clientId: String? = null,
    @Json(name = "client_version") val clientVersion: String? = null,
    @Json(name = "colo_name") val coloName: String? = null,
    @Json(name = "is_pending_reconnect") val isPendingReconnect: Boolean? = null,
    @Json(name = "opened_at") val openedAt: String? = null,
    @Json(name = "origin_ip") val originIp: String? = null,
    @Json(name = "uuid") val uuid: String? = null
)

// Account Models
@JsonClass(generateAdapter = true)
data class CloudflareAccount(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String
)

// Protocol information extracted from ingress rules
data class Protocol(
    val name: String,           // e.g., "RDP", "SSH", "TCP"
    val serviceUrl: String,     // e.g., "rdp://localhost:3389"
    val hostname: String?,      // e.g., "ssh.maurodruwel.be" from ingress rule
    val port: Int?              // Port for this specific protocol from metadata
)

// Combined tunnel info for UI
data class TunnelInfo(
    val tunnel: CloudflareTunnel,
    val hostname: String,
    val port: Int?,  // Fallback port if no per-protocol ports configured
    val protocols: List<Protocol>,
    val isConnected: Boolean = false,
    val connectionInfo: String? = null,  // e.g., "DFW - 10.1.0.137"
    val cloudflaredVersion: String? = null  // e.g., "2022.7.1"
)
