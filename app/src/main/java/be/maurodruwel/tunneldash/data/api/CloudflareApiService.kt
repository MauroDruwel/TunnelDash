package be.maurodruwel.tunneldash.data.api

import be.maurodruwel.tunneldash.data.model.*
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface CloudflareApiService {
    
    @GET("accounts")
    suspend fun getAccounts(
        @Header("Authorization") authHeader: String
    ): CloudflareResponse<List<CloudflareAccount>>
    
    @GET("accounts/{account_id}/cfd_tunnel")
    suspend fun getTunnels(
        @Header("Authorization") authHeader: String,
        @Path("account_id") accountId: String,
        @Query("is_deleted") isDeleted: Boolean = false
    ): CloudflareResponse<List<CloudflareTunnel>>
    
    @GET("zones")
    suspend fun getZones(
        @Header("Authorization") authHeader: String
    ): CloudflareResponse<List<CloudflareZone>>
    
    @GET("zones/{zone_id}/dns_records")
    suspend fun getDnsRecords(
        @Header("Authorization") authHeader: String,
        @Path("zone_id") zoneId: String,
        @Query("type") type: String? = null
    ): CloudflareResponse<List<DnsRecord>>
}
