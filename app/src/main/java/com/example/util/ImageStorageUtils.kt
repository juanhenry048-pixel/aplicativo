package com.example.util

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageStorageUtils {
    /**
     * Copies a photo selected via Android Photo Picker (PickVisualMedia) into
     * app-private internal storage so no broad media/storage permissions are required
     * and the image remains readable across app restarts.
     */
    fun copyPickerUriToInternalStorage(
        context: Context,
        uri: Uri,
        subFolder: String = "product_images",
    ): Result<String> {
        return try {
            val dir = File(context.filesDir, subFolder).apply {
                if (!exists()) mkdirs()
            }
            val dest = File(dir, "img_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            } ?: return Result.failure(IllegalStateException("No se pudo leer la imagen seleccionada."))
            Result.success(dest.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
