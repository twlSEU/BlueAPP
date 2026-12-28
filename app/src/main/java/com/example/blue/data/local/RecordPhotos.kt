package com.example.blue.data.local

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.File
import java.util.UUID

internal const val RECORD_IMAGE_LIMIT = 100L * 1024 * 1024

internal class RecordPhotos(private val context: Context) {
    val directory = File(context.filesDir, "record_images")
    fun file(name: String): File {
        require(validName.matches(name)) { "记录照片名称无效" }
        return File(directory, name)
    }

    // Called on IO. Import a private copy, never modify the user's album.
    fun import(source: Uri): String {
        val resolver = context.contentResolver
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(resolver.getType(source))
            ?.takeIf { it.matches(Regex("[a-zA-Z0-9]{1,10}")) } ?: "jpg"
        val target = file("${UUID.randomUUID()}.$extension")
        check(directory.isDirectory || directory.mkdirs()) { "无法创建照片目录" }
        try {
            val input = resolver.openInputStream(source) ?: error("无法读取照片，请重新选择")
            input.use {
                target.outputStream().use { output ->
                    val buffer = ByteArray(65536)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= RECORD_IMAGE_LIMIT) { "请选用小于 100 MB 的照片" }
                        output.write(buffer, 0, count)
                    }
                }
            }
            verify(target)
            return target.name
        } catch (failure: Throwable) {
            target.delete()
            throw failure
        }
    }

    companion object {
        private val validName = Regex("[a-zA-Z0-9_-]{1,80}\\.[a-zA-Z0-9]{1,10}")
        fun verify(file: File) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) { "照片已损坏或格式不支持" }
        }
    }
}
