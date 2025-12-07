package be.maurodruwel.tunneldash.data.api

import be.maurodruwel.tunneldash.data.model.CloudflareAccount
import be.maurodruwel.tunneldash.data.model.CloudflareResponse
import be.maurodruwel.tunneldash.data.model.CloudflareTunnel
import be.maurodruwel.tunneldash.data.model.CloudflareZone
import be.maurodruwel.tunneldash.data.model.DnsRecord
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface CloudflareApi {
    @GET("accounts")
    suspend fun getAccounts(
        @Header("Authorization") auth: String
    ): CloudflareResponse<List<CloudflareAccount>>

    // Fixed: Use correct Cloudflare Tunnel API endpoint
    // See: https://developers.cloudflare.com/api/operations/cloudflare-tunnel-list-cloudflare-tunnels
    @GET("accounts/{account_id}/tunnels")
    suspend fun getTunnels(
        @Header("Authorization") auth: String,
        @Path("account_id") accountId: String,
        @Query("is_deleted") isDeleted: Boolean = false
    ): CloudflareResponse<List<CloudflareTunnel>>

    @GET("zones")
    suspend fun getZones(
        @Header("Authorization") auth: String
    ): CloudflareResponse<List<CloudflareZone>>

    @GET("zones/{zone_id}/dns_records")
    suspend fun getDnsRecords(
        @Header("Authorization") auth: String,
        @Path("zone_id") zoneId: String,
        @Query("type") type: String? = null
    ): CloudflareResponse<List<DnsRecord>>
}
