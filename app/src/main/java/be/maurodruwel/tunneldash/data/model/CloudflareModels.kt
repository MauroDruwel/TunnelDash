package be.maurodruwel.tunneldash.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

// Cloudflare API Response Wrappers
@JsonClass(generateAdapter = true)
data class CloudflareResponse<T>(
    @Json(name = "success") val success: Boolean,
    @Json(name = "errors") val errors: List<CloudflareError>,
    @Json(name = "messages") val messages: List<String>,
    @Json(name = "result") val result: T?
)

@JsonClass(generateAdapter = true)
data class CloudflareError(
    @Json(name = "code") val code: Int,
    @Json(name = "message") val message: String
)

// Tunnel Models
@JsonClass(generateAdapter = true)
data class CloudflareTunnel(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "status") val status: String?,
    @Json(name = "created_at") val createdAt: String?,
    @Json(name = "connections") val connections: List<TunnelConnection>?
)

@JsonClass(generateAdapter = true)
data class TunnelConnection(
    @Json(name = "id") val id: String?,
    @Json(name = "is_pending_reconnect") val isPendingReconnect: Boolean?
)

// DNS Record Models
@JsonClass(generateAdapter = true)
data class DnsRecord(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "type") val type: String,
    @Json(name = "content") val content: String,
    @Json(name = "comment") val comment: String?,
    @Json(name = "proxied") val proxied: Boolean?,
    @Json(name = "ttl") val ttl: Int?
)

// Zone Models
@JsonClass(generateAdapter = true)
data class CloudflareZone(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "status") val status: String?
)

// Account Models
@JsonClass(generateAdapter = true)
data class CloudflareAccount(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String
)

// Combined tunnel info for UI
data class TunnelInfo(
    val tunnel: CloudflareTunnel,
    val hostname: String,
    val port: Int?,
    val service: String,
    val isConnected: Boolean = false
)
