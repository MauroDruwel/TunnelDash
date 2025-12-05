package be.maurodruwel.tunneldash.data.api

import be.maurodruwel.tunneldash.data.model.GitHubRelease
import retrofit2.http.GET

interface GitHubApiService {
    
    @GET("repos/cloudflare/cloudflared/releases/latest")
    suspend fun getLatestRelease(): GitHubRelease
    
    @GET("repos/cloudflare/cloudflared/releases")
    suspend fun getAllReleases(): List<GitHubRelease>
}
