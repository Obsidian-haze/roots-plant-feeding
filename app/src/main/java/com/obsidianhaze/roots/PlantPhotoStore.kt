package com.obsidianhaze.roots

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object PlantPhotoStore {
    private const val MAX_PHOTO_BYTES = 25L * 1024L * 1024L

    suspend fun import(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val directory = File(context.filesDir, "plant-photos").apply { mkdirs() }
        val extension = when (context.contentResolver.getType(uri)?.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val target = File(directory, "${UUID.randomUUID()}.$extension")
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: error("Не удалось открыть фотографию.")
            input.use { source ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var copied = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        copied += count
                        require(copied <= MAX_PHOTO_BYTES) { "Фотография больше 25 МБ." }
                        output.write(buffer, 0, count)
                    }
                }
            }
            target.absolutePath
        } catch (exception: Exception) {
            target.delete()
            throw exception
        }
    }

    suspend fun delete(context: Context, path: String) = withContext(Dispatchers.IO) {
        val directory = File(context.filesDir, "plant-photos").canonicalFile
        val target = File(path).canonicalFile
        require(target.parentFile == directory) { "Файл не принадлежит хранилищу ROOTS." }
        if (target.exists() && !target.delete()) {
            error("Не удалось удалить фотографию.")
        }
    }
}
