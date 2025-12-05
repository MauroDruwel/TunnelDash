package be.maurodruwel.tunneldash.data.repository

import android.content.Context
import android.os.Build
import be.maurodruwel.tunneldash.data.api.ApiClient
import be.maurodruwel.tunneldash.data.model.CloudflaredVersion
import be.maurodruwel.tunneldash.data.model.GitHubRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

class CloudflaredRepository(private val context: Context) {
    
    private val githubApi = ApiClient.githubApi
    
    suspend fun getLatestVersion(): Result<CloudflaredVersion> = withContext(Dispatchers.IO) {
        try {
            val release = githubApi.getLatestRelease()
            val arch = getDeviceArchitecture()
            val asset = findAssetForArchitecture(release, arch)
            
            if (asset != null) {
                Result.success(
                    CloudflaredVersion(
                        version = release.tagName,
                        publishedAt = release.publishedAt,
                        downloadUrl = asset.browserDownloadUrl,
                        fileSize = asset.size
                    )
                )
            } else {
                Result.failure(Exception("No compatible cloudflared binary found for architecture: $arch"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun downloadCloudflared(
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val client = ApiClient.getDownloadClient()
            val request = Request.Builder().url(downloadUrl).build()
            
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("Download failed: ${response.code}"))
            }
            
            val body = response.body ?: return@withContext Result.failure(Exception("Empty response body"))
            val contentLength = body.contentLength()
            
            val cloudflaredDir = File(context.filesDir, "cloudflared")
            if (!cloudflaredDir.exists()) {
                cloudflaredDir.mkdirs()
            }
            
            val cloudflaredFile = File(cloudflaredDir, "cloudflared")
            
            FileOutputStream(cloudflaredFile).use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Long = 0
                    var read: Int
                    
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        bytesRead += read
                        if (contentLength > 0) {
                            onProgress(bytesRead.toFloat() / contentLength.toFloat())
                        }
                    }
                }
            }
            
            // Make executable (owner only for security)
            cloudflaredFile.setExecutable(true, true)
            
            Result.success(cloudflaredFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    fun getCloudflaredPath(): File {
        return File(context.filesDir, "cloudflared/cloudflared")
    }
    
    fun isCloudflaredInstalled(): Boolean {
        val file = getCloudflaredPath()
        return file.exists() && file.canExecute()
    }
    
    suspend fun getInstalledVersion(): String? = withContext(Dispatchers.IO) {
        try {
            val cloudflaredPath = getCloudflaredPath()
            if (!cloudflaredPath.exists()) return@withContext null
            
            val process = ProcessBuilder(cloudflaredPath.absolutePath, "version")
                .redirectErrorStream(true)
                .start()
            
            val output = process.inputStream.bufferedReader().readText()
            process.waitFor()
            
            // Parse version from output like "cloudflared version 2025.1.0 (built 2025-01-01-xxxx)"
            val versionRegex = """cloudflared version (\S+)""".toRegex()
            val match = versionRegex.find(output)
            match?.groupValues?.get(1)
        } catch (e: Exception) {
            null
        }
    }
    
    suspend fun getDetailedVersionInfo(): CloudflaredDetails? = withContext(Dispatchers.IO) {
        try {
            val cloudflaredPath = getCloudflaredPath()
            if (!cloudflaredPath.exists()) return@withContext null
            
            val process = ProcessBuilder(cloudflaredPath.absolutePath, "version")
                .redirectErrorStream(true)
                .start()
            
            val output = process.inputStream.bufferedReader().readText()
            process.waitFor()
            
            parseVersionDetails(output)
        } catch (e: Exception) {
            null
        }
    }
    
    private fun parseVersionDetails(output: String): CloudflaredDetails {
        // Example: "cloudflared version 2025.1.0 (built 2025-01-01-1234)"
        val versionRegex = """cloudflared version (\S+)""".toRegex()
        val builtRegex = """\(built ([^)]+)\)""".toRegex()
        
        val version = versionRegex.find(output)?.groupValues?.get(1) ?: "Unknown"
        val builtDate = builtRegex.find(output)?.groupValues?.get(1) ?: "Unknown"
        
        return CloudflaredDetails(
            version = version,
            builtDate = builtDate,
            architecture = getDeviceArchitecture(),
            fullOutput = output.trim()
        )
    }
    
    private fun getDeviceArchitecture(): String {
        val supportedAbis = Build.SUPPORTED_ABIS
        return when {
            supportedAbis.any { it.contains("arm64") || it.contains("aarch64") } -> "arm64"
            supportedAbis.any { it.contains("arm") } -> "arm"
            supportedAbis.any { it.contains("x86_64") } -> "amd64"
            supportedAbis.any { it.contains("x86") } -> "386"
            else -> "arm64" // Default fallback
        }
    }
    
    private fun findAssetForArchitecture(release: GitHubRelease, arch: String): be.maurodruwel.tunneldash.data.model.GitHubAsset? {
        val androidArch = when (arch) {
            "arm64" -> "linux-arm64"
            "arm" -> "linux-arm"
            "amd64" -> "linux-amd64"
            "386" -> "linux-386"
            else -> "linux-arm64"
        }
        
        return release.assets.find { asset ->
            asset.name.contains(androidArch) && !asset.name.endsWith(".deb") && !asset.name.endsWith(".rpm")
        }
    }
}

data class CloudflaredDetails(
    val version: String,
    val builtDate: String,
    val architecture: String,
    val fullOutput: String
)
