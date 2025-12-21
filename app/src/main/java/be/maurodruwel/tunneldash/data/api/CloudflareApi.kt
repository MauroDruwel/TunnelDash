package be.maurodruwel.tunneldash.data.api

import be.maurodruwel.tunneldash.data.model.CloudflareAccount
import be.maurodruwel.tunneldash.data.model.CloudflareResponse
import be.maurodruwel.tunneldash.data.model.CloudflareTunnel
import be.maurodruwel.tunneldash.data.model.TunnelConfiguration
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query

data class UpdateTunnelRequest(
    val metadata: Map<String, Any>
)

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
     * Port information is retrieved from tunnel metadata (tunneldashPort object).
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

    /**
     * Get configuration for a specific Cloudflare Tunnel.
     * Used to extract service type from ingress rules.
     * 
     * Required Token Permissions: Cloudflare Tunnel:Read
     * 
     * See: https://developers.cloudflare.com/api/resources/zero_trust/subresources/tunnels/
     */
    @GET("accounts/{account_id}/cfd_tunnel/{tunnel_id}/configurations")
    suspend fun getTunnelConfiguration(
        @Header("Authorization") auth: String,
        @Path("account_id") accountId: String,
        @Path("tunnel_id") tunnelId: String
    ): CloudflareResponse<TunnelConfiguration>

    /**
     * Update tunnel metadata.
     * Used to persist auto-assigned ports for hostnames.
     * 
     * Required Token Permissions: Cloudflare Tunnel:Edit
     * 
     * See: https://developers.cloudflare.com/api/resources/zero_trust/subresources/tunnels/
     */
    @PATCH("accounts/{account_id}/cfd_tunnel/{tunnel_id}")
    suspend fun updateTunnelMetadata(
        @Header("Authorization") auth: String,
        @Path("account_id") accountId: String,
        @Path("tunnel_id") tunnelId: String,
        @Body request: UpdateTunnelRequest
    ): CloudflareResponse<CloudflareTunnel>
}
