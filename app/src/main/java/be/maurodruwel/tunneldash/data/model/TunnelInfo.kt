package be.maurodruwel.tunneldash.data.model

data class TunnelInfo(
    val tunnel: CloudflareTunnel,
    val hostname: String,
    val port: Int?,
    val service: String,
    val isConnected: Boolean
)
