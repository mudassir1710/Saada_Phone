package com.saadaphone.app.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * Manages locally stored family photographs and family-recorded confirmation/command audio files
 * inside app-private storage (filesDir). Zero network or external cloud uploads.
 */
class MediaFileManager(
    private val context: Context
) {
    private val photosDir = File(context.filesDir, "photos").apply { mkdirs() }
    private val audioDir = File(context.filesDir, "audio").apply { mkdirs() }

    fun getConfirmationAudioFile(targetId: String): File {
        return File(audioDir, "confirm_${sanitize(targetId)}.wav")
    }

    fun getSampleAudioFile(targetId: String, sampleIndex: Int): File {
        return File(audioDir, "command_${sanitize(targetId)}_${sampleIndex}.wav")
    }

    fun deleteConfirmationAudio(targetId: String) {
        getConfirmationAudioFile(targetId).delete()
    }

    fun deleteSampleAudios(targetId: String) {
        val prefix = "command_${sanitize(targetId)}_"
        audioDir.listFiles()?.forEach { file ->
            if (file.name.startsWith(prefix) && file.name.endsWith(".wav")) {
                file.delete()
            }
        }
    }

    fun deleteContactPhoto(photoPath: String?) {
        if (photoPath.isNullOrBlank()) return
        runCatching { File(photoPath).delete() }
    }

    /**
     * Copies a selected gallery image into app-private storage, downscales it for fast
     * budget-device rendering, and applies EXIF orientation rotation.
     */
    suspend fun saveContactPhotoFromUri(slotIndex: Int, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            val maxDim = 640
            val inSample = calculateInSampleSize(boundsOptions.outWidth, boundsOptions.outHeight, maxDim, maxDim)
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = inSample }

            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext null

            val orientation = resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val rotated = rotateBitmapIfNeeded(decoded, orientation)
            if (rotated !== decoded) decoded.recycle()

            val targetFile = File(photosDir, "contact_slot_${slotIndex}_${System.currentTimeMillis()}.jpg")
            // Remove older photos for this slot
            photosDir.listFiles()?.forEach { existing ->
                if (existing.name.startsWith("contact_slot_${slotIndex}_")) {
                    existing.delete()
                }
            }

            FileOutputStream(targetFile).use { out ->
                rotated.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            rotated.recycle()
            targetFile.absolutePath
        }.getOrNull()
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return max(1, inSampleSize)
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun sanitize(value: String): String = value.replace(Regex("[^a-zA-Z0-9_-]"), "_")
}
