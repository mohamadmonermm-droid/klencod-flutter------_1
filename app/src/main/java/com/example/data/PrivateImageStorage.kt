package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID

/**
 * Manages private internal storage for weld photographs, camera temp URIs,
 * TFLite model files, generated PDF reports, and backup archives.
 */
class PrivateImageStorage(private val context: Context) {

    val imagesDir: File
        get() = File(context.filesDir, "weld_images").apply { mkdirs() }

    val modelsDir: File
        get() = File(context.filesDir, "models").apply { mkdirs() }

    val reportsDir: File
        get() = File(context.filesDir, "reports").apply { mkdirs() }

    val backupsDir: File
        get() = File(context.filesDir, "backups").apply { mkdirs() }

    val datasetsDir: File
        get() = File(context.filesDir, "datasets").apply { mkdirs() }

    private val cameraCacheDir: File
        get() = File(context.cacheDir, "camera_capture").apply { mkdirs() }

    fun createCameraCaptureUri(prefix: String): Pair<Uri, File> {
        val file = File(cameraCacheDir, "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        return uri to file
    }

    /**
     * Copies and normalizes (EXIF rotation + max 1600px) an image URI into private storage.
     * Returns a safe relative filename inside weld_images/.
     */
    suspend fun saveImageFromUri(sourceUri: Uri, tag: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = decodeNormalizedBitmap(sourceUri, maxDimension = 1600)
                    ?: error("تعذر قراءة الصورة المختارة.")
                val safeTag = tag.replace(Regex("[^a-zA-Z0-9_]"), "_").take(20)
                val fileName = "weld_${safeTag}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
                val destFile = File(imagesDir, fileName)
                FileOutputStream(destFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                bitmap.recycle()
                fileName
            }
        }

    fun resolveImageFile(relativeName: String): File? {
        if (relativeName.isBlank()) return null
        val sanitized = File(relativeName).name
        val candidate = File(imagesDir, sanitized)
        val canonicalBase = imagesDir.canonicalPath
        val canonicalTarget = candidate.canonicalPath
        if (!canonicalTarget.startsWith(canonicalBase + File.separator)) return null
        return candidate
    }

    fun resolveModelFile(relativeName: String): File? {
        if (relativeName.isBlank()) return null
        val sanitized = File(relativeName).name
        val candidate = File(modelsDir, sanitized)
        val canonicalBase = modelsDir.canonicalPath
        val canonicalTarget = candidate.canonicalPath
        if (!canonicalTarget.startsWith(canonicalBase + File.separator)) return null
        return candidate
    }

    fun deleteImage(relativeName: String) {
        val file = resolveImageFile(relativeName) ?: return
        if (file.exists()) {
            file.delete()
        }
    }

    fun deleteModel(relativeName: String) {
        val file = resolveModelFile(relativeName) ?: return
        if (file.exists()) {
            file.delete()
        }
    }

    suspend fun loadBitmap(relativeName: String, maxDimension: Int = 800): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = resolveImageFile(relativeName) ?: return@withContext null
            if (!file.exists()) return@withContext null
            decodeFileDownsampled(file, maxDimension)
        }

    suspend fun loadBitmapFromUri(uri: Uri, maxDimension: Int = 800): Bitmap? =
        withContext(Dispatchers.IO) {
            decodeNormalizedBitmap(uri, maxDimension)
        }

    fun calculateStorageUsedBytes(): Long {
        fun dirSize(dir: File): Long {
            if (!dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        return dirSize(imagesDir) + dirSize(modelsDir) + dirSize(reportsDir)
    }

    fun getFileProviderUri(file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun decodeFileDownsampled(file: File, maxDimension: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null
        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
        val rotation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        return applyExifRotation(decoded, rotation)
    }

    private fun decodeNormalizedBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { stream: InputStream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val rotated = applyExifRotation(decoded, orientation)
        val largest = maxOf(rotated.width, rotated.height)
        if (largest <= maxDimension) return rotated
        val scale = maxDimension.toFloat() / largest.toFloat()
        val targetW = (rotated.width * scale).toInt().coerceAtLeast(1)
        val targetH = (rotated.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
        if (scaled !== rotated) rotated.recycle()
        return scaled
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        var halfW = width
        var halfH = height
        while (maxOf(halfW, halfH) > maxDim * 2) {
            halfW /= 2
            halfH /= 2
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }
}
