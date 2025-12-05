package be.maurodruwel.tunneldash.util

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

class TunnelRunner(private val context: Context) {
    
    private val _runningTunnels = MutableStateFlow<Map<String, TunnelProcess>>(emptyMap())
    val runningTunnels: StateFlow<Map<String, TunnelProcess>> = _runningTunnels
    
    private val cloudflaredPath: File
        get() = File(context.filesDir, "cloudflared/cloudflared")
    
    suspend fun startTunnel(
        hostname: String,
        localPort: Int,
        service: String = "tcp"
    ): Result<TunnelProcess> = withContext(Dispatchers.IO) {
        try {
            if (!cloudflaredPath.exists() || !cloudflaredPath.canExecute()) {
                return@withContext Result.failure(Exception("cloudflared binary not found or not executable"))
            }
            
            // Build the command based on service type
            val command = buildCommand(hostname, localPort, service)
            
            val processBuilder = ProcessBuilder(command)
                .redirectErrorStream(true)
            
            val process = processBuilder.start()
            
            val tunnelProcess = TunnelProcess(
                hostname = hostname,
                localPort = localPort,
                service = service,
                process = process,
                startTime = System.currentTimeMillis()
            )
            
            _runningTunnels.value = _runningTunnels.value + (hostname to tunnelProcess)
            
            Result.success(tunnelProcess)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    private fun buildCommand(hostname: String, localPort: Int, service: String): List<String> {
        val cloudflared = cloudflaredPath.absolutePath
        
        // For RDP, SSH, and other services, use the access command
        return when (service.lowercase()) {
            "rdp" -> listOf(
                cloudflared, "access", "rdp",
                "--hostname", hostname,
                "--url", "localhost:$localPort"
            )
            "ssh" -> listOf(
                cloudflared, "access", "ssh",
                "--hostname", hostname,
                "--url", "localhost:$localPort"
            )
            "tcp", "http", "https" -> listOf(
                cloudflared, "access", "tcp",
                "--hostname", hostname,
                "--url", "localhost:$localPort"
            )
            else -> listOf(
                cloudflared, "access", "tcp",
                "--hostname", hostname,
                "--url", "localhost:$localPort"
            )
        }
    }
    
    suspend fun stopTunnel(hostname: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val tunnelProcess = _runningTunnels.value[hostname]
            tunnelProcess?.process?.destroy()
            _runningTunnels.value = _runningTunnels.value - hostname
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun stopAllTunnels(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            _runningTunnels.value.values.forEach { it.process.destroy() }
            _runningTunnels.value = emptyMap()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    fun isTunnelRunning(hostname: String): Boolean {
        val tunnelProcess = _runningTunnels.value[hostname]
        return tunnelProcess?.process?.isAlive == true
    }
    
    suspend fun getTunnelOutput(hostname: String): String? = withContext(Dispatchers.IO) {
        try {
            val tunnelProcess = _runningTunnels.value[hostname]
            // Read limited output to avoid blocking/memory issues
            tunnelProcess?.process?.inputStream?.bufferedReader()?.use { reader ->
                val buffer = StringBuilder()
                var line: String?
                var lineCount = 0
                val maxLines = 100
                while (reader.readLine().also { line = it } != null && lineCount < maxLines) {
                    buffer.appendLine(line)
                    lineCount++
                }
                buffer.toString()
            }
        } catch (e: Exception) {
            null
        }
    }
}

data class TunnelProcess(
    val hostname: String,
    val localPort: Int,
    val service: String,
    val process: Process,
    val startTime: Long
) {
    val isRunning: Boolean
        get() = process.isAlive
    
    val uptime: Long
        get() = System.currentTimeMillis() - startTime
}
