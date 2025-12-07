package be.maurodruwel.tunneldash.data.model

import com.squareup.moshi.Json

data class CloudflareResponse<T>(
    val success: Boolean,
    val errors: List<CloudflareError>,
    val messages: List<String>,
    val result: T?
)

data class CloudflareError(
    val code: Int,
    val message: String
)
