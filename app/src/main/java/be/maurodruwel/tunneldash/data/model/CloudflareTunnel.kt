package be.maurodruwel.tunneldash.data.model

import com.squareup.moshi.Json

data class CloudflareTunnel(
    val id: String,
    val name: String,
    val status: String,
    @Json(name = "created_at") val createdAt: String,
    @Json(name = "deleted_at") val deletedAt: String?,
    val connections: List<CloudflareConnection>?
)

data class CloudflareConnection(
    val id: String,
    @Json(name = "client_id") val clientId: String,
    val features: List<String>,
    val version: String,
    val arch: String,
    @Json(name = "created_at") val createdAt: String,
    val origin: String
)
