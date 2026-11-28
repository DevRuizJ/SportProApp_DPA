package com.dpa.sportpro.data.storage

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

internal object CommunityImageEncoder {
    const val MAX_BYTES = 225280
    private const val MAX_INPUT = 10 * 1024 * 1024

    suspend fun encode(resolver: ContentResolver, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        require(uri.scheme == "content") { "Selecciona una imagen desde la galería." }
        val source = resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                require(out.size() + read <= MAX_INPUT) { "La imagen original supera los 10 MB." }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        } ?: throw IllegalArgumentException("No se pudo abrir la imagen.")
        require(source.isNotEmpty()) { "La imagen está vacía." }
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(source))) { decoder, info, _ ->
            val scale = minOf(1.0, 1024.0 / maxOf(info.size.width, info.size.height))
            decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        try {
            val output = ByteArrayOutputStream()
            for (quality in listOf(82, 66, 50, 34)) {
                output.reset()
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output))
                if (output.size() in 1..MAX_BYTES) return@withContext output.toByteArray()
            }
            throw IllegalArgumentException("La imagen es demasiado grande. Selecciona una foto más pequeña.")
        } finally {
            bitmap.recycle()
        }
    }
}
