package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import com.example.domain.AnikaConstants
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.net.Inet4Address
import java.net.NetworkInterface

object LocalNetworkQrUtils {
    fun discoverLocalIpv4Address(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = interfaces
                .filter { it.isUp && !it.isLoopback }
                .flatMap { iface ->
                    iface.inetAddresses.toList()
                        .filterIsInstance<Inet4Address>()
                        .filter { !it.isLoopbackAddress && it.isSiteLocalAddress }
                        .map { iface.name to it.hostAddress.orEmpty() }
                }
            val wifiFirst = candidates.firstOrNull { (name, _) ->
                name.startsWith("wlan", ignoreCase = true) || name.startsWith("eth", ignoreCase = true)
            }
            (wifiFirst ?: candidates.firstOrNull())?.second?.takeIf { it.isNotBlank() }
                ?: "10.0.0.245"
        } catch (_: Exception) {
            "10.0.0.245"
        }
    }

    fun buildLocalPayUrl(
        ipAddress: String,
        paymentTag: String = AnikaConstants.PAYMENT_TAG,
        amountUsd: String = "500"
    ): String = "http://$ipAddress:8080/pay?to=$paymentTag&amount=$amountUsd"

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }
}
