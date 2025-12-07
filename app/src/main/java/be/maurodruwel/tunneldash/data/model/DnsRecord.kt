package be.maurodruwel.tunneldash.data.model

data class DnsRecord(
    val id: String,
    val type: String,
    val name: String,
    val content: String,
    val comment: String?
)
