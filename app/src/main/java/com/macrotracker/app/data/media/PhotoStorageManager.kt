package com.macrotracker.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

class PhotoStorageManager(private val context: Context) {
    private val photosDir: File
        get() = File(context.filesDir, PHOTOS_DIR_NAME).apply { mkdirs() }

    private val cameraCacheDir: File
        get() = File(context.cacheDir, CAMERA_CACHE_DIR_NAME).apply { mkdirs() }

    fun createTempCameraUri(): Uri {
        val tempFile = File(cameraCacheDir, "capture_${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
    }

    suspend fun saveImageFromUri(uri: Uri): String = withContext(Dispatchers.IO) {
        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, SAVED_MAX_DIM_PX)
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw IllegalStateException("Could not decode image from URI")

        val rotated = applyExifRotation(decoded, orientation)
        val scaled = scaleDownIfNeeded(rotated, SAVED_MAX_DIM_PX)

        val fileName = "${UUID.randomUUID()}.jpg"
        val outFile = File(photosDir, fileName)
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, SAVED_JPEG_QUALITY, fos)
        }

        if (scaled !== rotated) scaled.recycle()
        if (rotated !== decoded) rotated.recycle()
        decoded.recycle()

        fileName
    }

    fun resolvePhotoFile(fileName: String): File {
        val safeName = File(fileName).name
        return File(photosDir, safeName)
    }

    suspend fun encodeForGeminiBase64(fileName: String): String = withContext(Dispatchers.IO) {
        val file = resolvePhotoFile(fileName)
        require(file.exists()) { "Photo file not found: $fileName" }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, GEMINI_MAX_DIM_PX)
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        ) ?: throw IllegalStateException("Could not decode photo: $fileName")

        val scaled = scaleDownIfNeeded(decoded, GEMINI_MAX_DIM_PX)
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, GEMINI_JPEG_QUALITY, output)

        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()

        Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    suspend fun deletePhotoFiles(fileNames: List<String>) = withContext(Dispatchers.IO) {
        fileNames.forEach { name ->
            runCatching {
                val file = resolvePhotoFile(name)
                if (file.exists()) file.delete()
            }
        }
    }

    suspend fun clearAllPhotos() = withContext(Dispatchers.IO) {
        photosDir.listFiles()?.forEach { file ->
            runCatching { file.delete() }
        }
        cameraCacheDir.listFiles()?.forEach { file ->
            runCatching { file.delete() }
        }
    }

    suspend fun getStorageBytes(): Long = withContext(Dispatchers.IO) {
        photosDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        if (largest > maxDim) {
            while ((largest / inSampleSize) > maxDim * 2) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    companion object {
        const val PHOTOS_DIR_NAME = "meal_photos"
        const val CAMERA_CACHE_DIR_NAME = "camera_captures"
        private const val SAVED_MAX_DIM_PX = 1024
        private const val SAVED_JPEG_QUALITY = 80
        private const val GEMINI_MAX_DIM_PX = 768
        private const val GEMINI_JPEG_QUALITY = 75
    }
}
