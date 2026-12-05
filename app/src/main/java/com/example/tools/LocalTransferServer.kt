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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URLEncoder

data class TransferServerState(
    val isRunning: Boolean = false,
    val shareUrl: String = "",
    val fileName: String = "",
    val transferCount: Int = 0,
    val qrBitmap: Bitmap? = null,
    val errorMessage: String? = null
)

/**
 * Lightweight zero-dependency embedded HTTP LAN server for offline P2P media sharing
 * via Wi-Fi / Hotspot with instant ZXing QR code pairing.
 */
class LocalTransferServer(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    private val _state = MutableStateFlow(TransferServerState())
    val state: StateFlow<TransferServerState> = _state.asStateFlow()

    fun startSharing(mediaUri: Uri, fileName: String, mimeType: String) {
        stopSharing()
        acceptJob = scope.launch {
            try {
                val socket = ServerSocket(0)
                serverSocket = socket
                val ip = getLocalIpAddress() ?: "127.0.0.1"
                val safeName = URLEncoder.encode(fileName, "UTF-8").replace("+", "%20")
                val url = "http://$ip:${socket.localPort}/$safeName"
                val qr = generateQrBitmap(url, 512)

                _state.value = TransferServerState(
                    isRunning = true,
                    shareUrl = url,
                    fileName = fileName,
                    transferCount = 0,
                    qrBitmap = qr
                )

                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch {
                        client.use { s ->
                            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                            // Consume HTTP request line & headers
                            var line = reader.readLine()
                            while (!line.isNullOrBlank()) {
                                line = reader.readLine()
                            }
                            val out = s.getOutputStream()
                            val inputStream = context.contentResolver.openInputStream(mediaUri)
                            if (inputStream == null) {
                                out.write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n".toByteArray())
                                out.flush()
                                return@launch
                            }
                            val headers = buildString {
                                append("HTTP/1.1 200 OK\r\n")
                                append("Content-Type: ${mimeType.ifBlank { "application/octet-stream" }}\r\n")
                                append("Content-Disposition: attachment; filename=\"$fileName\"\r\n")
                                append("Connection: close\r\n\r\n")
                            }
                            out.write(headers.toByteArray())
                            inputStream.use { input ->
                                input.copyTo(out, bufferSize = 32 * 1024)
                            }
                            out.flush()
                            _state.value = _state.value.copy(transferCount = _state.value.transferCount + 1)
                        }
                    }
                }
            } catch (t: Throwable) {
                if (isActive) {
                    _state.value = TransferServerState(
                        isRunning = false,
                        errorMessage = t.localizedMessage ?: "Transfer server error"
                    )
                }
            }
        }
    }

    fun stopSharing() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _state.value = TransferServerState()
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
