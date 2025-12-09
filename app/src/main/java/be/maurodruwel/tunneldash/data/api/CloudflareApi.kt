package be.maurodruwel.tunneldash.data.api

import be.maurodruwel.tunneldash.data.model.CloudflareAccount
import be.maurodruwel.tunneldash.data.model.CloudflareResponse
import be.maurodruwel.tunneldash.data.model.CloudflareTunnel
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface CloudflareApi {
    /**
     * Get Cloudflare accounts for the authenticated user.
     * Used to verify API token and retrieve account ID.
     * 
     * Required Token Permissions: Account.Account Settings:Read
     */
    @GET("accounts")
    suspend fun getAccounts(
        @Header("Authorization") auth: String
    ): CloudflareResponse<List<CloudflareAccount>>

    /**
     * List Cloudflare Tunnels for a specific account.
     * Port information is retrieved from tunnel metadata (tunneldashPort field).
     * 
     * Required Token Permissions: One of:
     * - Cloudflare Tunnel:Read
     * - Cloudflare One Connector: cloudflared:Read
     * 
     * See: https://developers.cloudflare.com/api/resources/zero_trust/subresources/tunnels/
     */
    @GET("accounts/{account_id}/cfd_tunnel")
    suspend fun getTunnels(
        @Header("Authorization") auth: String,
        @Path("account_id") accountId: String,
        @Query("is_deleted") isDeleted: Boolean = false
    ): CloudflareResponse<List<CloudflareTunnel>>
}
