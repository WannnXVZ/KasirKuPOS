package com.kasirkupos.app.core.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalImageStorage @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun imagesDir(): File = File(context.filesDir, IMAGES_DIR_NAME).apply { mkdirs() }

    fun resolveFile(relativePath: String?): File? {
        if (relativePath.isNullOrBlank()) return null
        val baseDir = imagesDir().canonicalFile
        val candidate = File(context.filesDir, relativePath).canonicalFile
        if (!candidate.path.startsWith(baseDir.path + File.separator)) return null
        return candidate.takeIf { it.exists() && it.isFile }
    }

    suspend fun importFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: error("Gambar tidak dapat dibaca.")
            require(bounds.outWidth > 0 && bounds.outHeight > 0) {
                "Berkas bukan gambar yang valid."
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_DIMENSION)
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: error("Gambar tidak dapat dibaca.")

            var resized: Bitmap? = null
            try {
                resized = scaleDownIfNeeded(decoded, MAX_IMAGE_DIMENSION)
                val fileName = "${UUID.randomUUID()}.jpg"
                val destFile = File(imagesDir(), fileName)
                FileOutputStream(destFile).use { out ->
                    if (!resized.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                        error("Gagal menyimpan gambar ke penyimpanan lokal.")
                    }
                }
                "$IMAGES_DIR_NAME/$fileName"
            } finally {
                if (resized != null && resized !== decoded) resized.recycle()
                decoded.recycle()
            }
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, targetMax: Int): Int {
        var sampleSize = 1
        var maxSide = maxOf(width, height)
        while (maxSide / 2 >= targetMax) {
            sampleSize *= 2
            maxSide /= 2
        }
        return sampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val width = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    suspend fun ensureSeedImagesCopied() = withContext(Dispatchers.IO) {
        val targetDir = imagesDir()
        SEED_MENU_IMAGES.values.forEach { relativePath ->
            val fileName = relativePath.removePrefix("$IMAGES_DIR_NAME/")
            val destFile = File(targetDir, fileName)
            if (!destFile.exists()) {
                runCatching {
                    context.assets.open("$SEED_ASSETS_DIR/$fileName").use { input ->
                        FileOutputStream(destFile).use { output -> input.copyTo(output) }
                    }
                }
            }
        }
    }

    companion object {
        const val IMAGES_DIR_NAME = "images"
        const val SEED_ASSETS_DIR = "seed_images"
        private const val MAX_IMAGE_DIMENSION = 1024
        private const val JPEG_QUALITY = 85

        val SEED_MENU_IMAGES: Map<String, String> = mapOf(
            "Kopi Susu Aren" to "images/menu_kopi_susu_aren.jpg",
            "Americano" to "images/menu_americano.jpg",
            "Cappuccino" to "images/menu_cappuccino.jpg",
            "Matcha Latte" to "images/menu_matcha_latte.jpg",
            "Es Cokelat" to "images/menu_es_cokelat.jpg",
            "Lemon Tea" to "images/menu_lemon_tea.jpg",
            "Roti Bakar Cokelat" to "images/menu_roti_bakar_cokelat.jpg",
            "Kentang Goreng" to "images/menu_kentang_goreng.jpg",
            "Nasi Goreng Kampung" to "images/menu_nasi_goreng_kampung.jpg",
            "Mie Goreng Spesial" to "images/menu_mie_goreng_spesial.jpg",
        )
    }
}
