package com.example.network

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.net.InetAddress

object QrCodeUtility {
    
    /**
     * Generates a square QR Code as an Android [Bitmap] from text content
     */
    fun createQrCode(content: String, size: Int = 450): Bitmap? {
        return try {
            val writer = QRCodeWriter()
            val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, size, size)
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            for (x in 0 until size) {
                for (y in 0 until size) {
                    bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        } catch (e: Exception) {
            Log.e("QrCodeUtility", "Error generating QR Code: ${e.message}", e)
            null
        }
    }

    /**
     * Encodes connection parameters into a URI string
     */
    fun encodeConnection(ip: String, port: Int, name: String): String {
        return "swiftdrop://$ip:$port/${name.replace(" ", "%20")}"
    }

    /**
     * Decodes connection URI string back into a [PeerDevice]
     */
    fun parseQrCodePayload(payload: String): PeerDevice? {
        if (!payload.startsWith("swiftdrop://")) {
            Log.d("QrCodeUtility", "Invalid schema prefix: $payload")
            return null
        }
        return try {
            val clean = payload.removePrefix("swiftdrop://")
            val slashIndex = clean.indexOf('/')
            val addressPart = if (slashIndex != -1) clean.substring(0, slashIndex) else clean
            val nameEscaped = if (slashIndex != -1) clean.substring(slashIndex + 1) else "Direct Peer"
            val namePart = nameEscaped.replace("%20", " ")
            
            val parts = addressPart.split(":")
            val ip = parts[0]
            val port = parts[1].toInt()
            
            val inetAddress = InetAddress.getByName(ip)
            PeerDevice(
                id = namePart,
                name = namePart,
                hostAddress = inetAddress,
                port = port
            )
        } catch (e: Exception) {
            Log.e("QrCodeUtility", "Error parsing QR payload string: ${e.message}", e)
            null
        }
    }
}
