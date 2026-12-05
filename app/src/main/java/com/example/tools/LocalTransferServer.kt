package com.example.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.coroutines.coroutineContext

data class SharedTransferFile(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long
)

data class TransferServerState(
    val isRunning: Boolean = false,
    val shareUrl: String = "",
    val sessionToken: String = "",
    val fileNames: List<String> = emptyList(),
    val transferCount: Int = 0,
    val qrBitmap: Bitmap? = null,
    val errorMessage: String? = null,
    val isReceiving: Boolean = false,
    val receiveProgress: Float = 0f,
    val receiveStatus: String = ""
)

/**
 * Authenticated local Wi-Fi HTTP file sharing engine with temporary per-session token,
 * multi-file transfer, ZXing QR pairing, and MS Player Receive client mode.
 */
class LocalTransferServer(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var receiveJob: Job? = null

    private val _state = MutableStateFlow(TransferServerState())
    val state: StateFlow<TransferServerState> = _state.asStateFlow()

    fun startSharing(
        files: List<SharedTransferFile>,
        onFileSent: (fileName: String, sizeBytes: Long, peerAddress: String, status: String) -> Unit = { _, _, _, _ -> }
    ) {
        if (files.isEmpty()) return
        stopSharing()
        acceptJob = scope.launch {
            try {
                val socket = ServerSocket(0)
                serverSocket = socket
                val ip = getLocalIpAddress() ?: "127.0.0.1"
                val token = generateSessionToken()
                val baseUrl = "http://$ip:${socket.localPort}"
                val shareUrl = "$baseUrl/?token=$token"
                val qr = generateQrBitmap(shareUrl, 512)

                _state.value = _state.value.copy(
                    isRunning = true,
                    shareUrl = shareUrl,
                    sessionToken = token,
                    fileNames = files.map { it.fileName },
                    transferCount = 0,
                    qrBitmap = qr,
                    errorMessage = null
                )

                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch {
                        val peerIp = client.inetAddress?.hostAddress ?: "LAN Peer"
                        client.use { s ->
                            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                            val requestLine = reader.readLine() ?: return@launch
                            var line = reader.readLine()
                            while (!line.isNullOrBlank()) {
                                line = reader.readLine()
                            }

                            val out = s.getOutputStream()
                            val pathAndQuery = requestLine.split(" ").getOrNull(1).orEmpty()
                            val path = pathAndQuery.substringBefore('?')
                            val query = pathAndQuery.substringAfter('?', "")
                            val queryToken = query.split("&")
                                .mapNotNull { kv ->
                                    val parts = kv.split("=", limit = 2)
                                    if (parts.size == 2 && parts[0] == "token") parts[1] else null
                                }
                                .firstOrNull()

                            // Constant-time session token verification
                            if (queryToken == null || !MessageDigest.isEqual(
                                    queryToken.toByteArray(),
                                    token.toByteArray()
                                )
                            ) {
                                val body = "403 Forbidden - Valid MS Player session token required."
                                val resp = "HTTP/1.1 403 Forbidden\r\nContent-Type: text/plain\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"
                                out.write(resp.toByteArray())
                                out.flush()
                                return@launch
                            }

                            when {
                                path == "/manifest.json" -> {
                                    val arr = JSONArray()
                                    files.forEachIndexed { idx, f ->
                                        arr.put(
                                            JSONObject()
                                                .put("index", idx)
                                                .put("fileName", f.fileName)
                                                .put("mimeType", f.mimeType)
                                                .put("sizeBytes", f.sizeBytes)
                                                .put("path", "/file/$idx?token=$token")
                                        )
                                    }
                                    val json = JSONObject().put("files", arr).toString().toByteArray()
                                    val headers = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${json.size}\r\nConnection: close\r\n\r\n"
                                    out.write(headers.toByteArray())
                                    out.write(json)
                                    out.flush()
                                }

                                path.startsWith("/file/") -> {
                                    val idx = path.removePrefix("/file/").substringBefore('/').toIntOrNull()
                                    val target = idx?.let { files.getOrNull(it) }
                                    if (target == null) {
                                        out.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n".toByteArray())
                                        out.flush()
                                        return@launch
                                    }
                                    streamFileToOutput(target, out, peerIp, onFileSent)
                                }

                                else -> {
                                    // Serve clean HTML transfer landing page with authenticated links
                                    val html = buildShareLandingHtml(files, token).toByteArray()
                                    val headers = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${html.size}\r\nConnection: close\r\n\r\n"
                                    out.write(headers.toByteArray())
                                    out.write(html)
                                    out.flush()
                                }
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                if (isActive) {
                    _state.value = _state.value.copy(
                        isRunning = false,
                        errorMessage = t.localizedMessage ?: "Transfer server error"
                    )
                }
            }
        }
    }

    private fun streamFileToOutput(
        target: SharedTransferFile,
        out: java.io.OutputStream,
        peerIp: String,
        onFileSent: (String, Long, String, String) -> Unit
    ) {
        val inputStream = context.contentResolver.openInputStream(target.uri)
        if (inputStream == null) {
            out.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n".toByteArray())
            out.flush()
            onFileSent(target.fileName, target.sizeBytes, peerIp, "FAILED")
            return
        }
        val safeDisposition = target.fileName.replace("\"", "_")
        val headers = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: ${target.mimeType.ifBlank { "application/octet-stream" }}\r\n")
            if (target.sizeBytes > 0) append("Content-Length: ${target.sizeBytes}\r\n")
            append("Content-Disposition: attachment; filename=\"$safeDisposition\"\r\n")
            append("Connection: close\r\n\r\n")
        }
        try {
            out.write(headers.toByteArray())
            inputStream.use { input ->
                input.copyTo(out, bufferSize = 32 * 1024)
            }
            out.flush()
            _state.value = _state.value.copy(transferCount = _state.value.transferCount + 1)
            onFileSent(target.fileName, target.sizeBytes, peerIp, "COMPLETED")
        } catch (_: Throwable) {
            onFileSent(target.fileName, target.sizeBytes, peerIp, "CANCELLED")
        }
    }

    /**
     * Connects to another MS Player sender over local Wi-Fi using its share URL (with ?token=...)
     * or base URL + manual session token, downloads all shared files non-destructively.
     */
    fun receiveFromSender(
        rawUrl: String,
        manualToken: String,
        destDir: File,
        onFileReceived: (File, String) -> Unit,
        onFinished: (Result<Int>) -> Unit
    ) {
        cancelReceive()
        receiveJob = scope.launch {
            try {
                val trimmed = rawUrl.trim()
                val parsedUri = Uri.parse(trimmed)
                val scheme = parsedUri.scheme?.lowercase()
                if (scheme != "http" && scheme != "https") {
                    throw IllegalArgumentException("Enter a valid http:// local Wi-Fi URL")
                }
                val token = parsedUri.getQueryParameter("token")?.takeIf { it.isNotBlank() }
                    ?: manualToken.trim()
                if (token.isBlank()) {
                    throw IllegalArgumentException("Session token is required for authenticated transfer.")
                }

                val baseAuthority = "${parsedUri.scheme}://${parsedUri.authority}"
                val peerHost = parsedUri.host ?: "LAN Sender"

                _state.value = _state.value.copy(
                    isReceiving = true,
                    receiveProgress = 0.05f,
                    receiveStatus = "Connecting to $peerHost...",
                    errorMessage = null
                )

                val manifestUrl = URL("$baseAuthority/manifest.json?token=${URLEncoder.encode(token, "UTF-8")}")
                val conn = (manifestUrl.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    requestMethod = "GET"
                }
                val code = conn.responseCode
                if (code == 403) {
                    conn.disconnect()
                    throw SecurityException("Invalid or expired session token.")
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IllegalStateException("Sender returned HTTP $code")
                }
                val manifestText = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val filesArray = JSONObject(manifestText).optJSONArray("files") ?: JSONArray()
                if (filesArray.length() == 0) {
                    throw IllegalStateException("No files available from sender.")
                }

                var receivedCount = 0
                for (i in 0 until filesArray.length()) {
                    coroutineContext.ensureActive()
                    val obj = filesArray.getJSONObject(i)
                    val remoteName = obj.optString("fileName", "received_${i + 1}.mp4")
                    val remotePath = obj.optString("path", "/file/$i?token=$token")
                    val totalSize = obj.optLong("sizeBytes", -1L)

                    val base = remoteName.substringBeforeLast('.').ifBlank { "received_media" }
                    val ext = remoteName.substringAfterLast('.', "mp4")
                    val destFile = VideoToAudioConverter.buildUniqueFile(destDir, base, ext)

                    _state.value = _state.value.copy(
                        receiveStatus = "Receiving ${i + 1}/${filesArray.length()}: $remoteName"
                    )

                    val fileConn = (URL("$baseAuthority$remotePath").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 30_000
                    }
                    try {
                        if (fileConn.responseCode !in 200..299) {
                            throw IllegalStateException("Failed to fetch $remoteName (HTTP ${fileConn.responseCode})")
                        }
                        val expectedBytes = if (fileConn.contentLengthLong > 0) fileConn.contentLengthLong else totalSize
                        var downloaded = 0L
                        val buf = ByteArray(32 * 1024)
                        fileConn.inputStream.use { input ->
                            FileOutputStream(destFile).use { fos ->
                                while (true) {
                                    coroutineContext.ensureActive()
                                    val read = input.read(buf)
                                    if (read == -1) break
                                    fos.write(buf, 0, read)
                                    downloaded += read
                                    val fileFrac = if (expectedBytes > 0) {
                                        (downloaded.toFloat() / expectedBytes.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        0.5f
                                    }
                                    val overall = (i + fileFrac) / filesArray.length().toFloat()
                                    _state.value = _state.value.copy(receiveProgress = overall.coerceIn(0f, 1f))
                                }
                            }
                        }
                        receivedCount++
                        onFileReceived(destFile, peerHost)
                    } catch (t: Throwable) {
                        runCatching { destFile.delete() }
                        throw t
                    } finally {
                        fileConn.disconnect()
                    }
                }

                _state.value = _state.value.copy(
                    isReceiving = false,
                    receiveProgress = 1f,
                    receiveStatus = "Received $receivedCount file(s)"
                )
                onFinished(Result.success(receivedCount))
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    isReceiving = false,
                    receiveProgress = 0f,
                    receiveStatus = "",
                    errorMessage = t.localizedMessage ?: "Receive cancelled"
                )
                onFinished(Result.failure(t))
            }
        }
    }

    fun cancelReceive() {
        receiveJob?.cancel()
        receiveJob = null
        _state.value = _state.value.copy(isReceiving = false, receiveProgress = 0f, receiveStatus = "")
    }

    fun stopSharing() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _state.value = _state.value.copy(
            isRunning = false,
            shareUrl = "",
            sessionToken = "",
            fileNames = emptyList(),
            transferCount = 0,
            qrBitmap = null
        )
    }

    private fun buildShareLandingHtml(files: List<SharedTransferFile>, token: String): String {
        val rows = files.mapIndexed { idx, file ->
            val escapedName = file.fileName
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
            "<li><a href=\"/file/$idx?token=$token\">$escapedName</a></li>"
        }.joinToString("\n")
        return """
            <!doctype html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <meta name="viewport" content="width=device-width,initial-scale=1"/>
              <title>MS Player Wi-Fi Share</title>
              <style>
                body{font-family:system-ui,sans-serif;background:#090E1A;color:#F8FAFC;padding:24px;}
                .card{background:#121A2D;border-radius:16px;padding:20px;max-width:520px;margin:0 auto;}
                a{color:#00E5FF;text-decoration:none;font-weight:600;}
                li{margin:12px 0;}
              </style>
            </head>
            <body>
              <div class="card">
                <h2>MS Player 2.0 • Local Wi-Fi Share</h2>
                <p>Authenticated session • Tap a file to download:</p>
                <ul>$rows</ul>
              </div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun getLocalIpAddress(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return@runCatching addr.hostAddress
                    }
                }
            }
            null
        }.getOrNull()
    }

    companion object {
        private const val TOKEN_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun generateSessionToken(length: Int = 6): String {
            val rng = SecureRandom()
            return buildString(length) {
                repeat(length) {
                    append(TOKEN_CHARS[rng.nextInt(TOKEN_CHARS.length)])
                }
            }
        }

        fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
            return runCatching {
                val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
                val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                for (x in 0 until sizePx) {
                    for (y in 0 until sizePx) {
                        bitmap.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                    }
                }
                bitmap
            }.getOrNull()
        }
    }
}
