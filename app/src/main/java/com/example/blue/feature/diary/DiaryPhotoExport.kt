package com.example.blue.feature.diary

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun ContentResolver.photoType(source: Uri): String {
    val extension = source.lastPathSegment?.substringAfterLast('.', "")?.lowercase(Locale.ROOT)
    val type = getType(source) ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
    return type?.takeIf { it.startsWith("image/") && it != "image/*" } ?: "image/jpeg"
}

private fun photoName(type: String): String {
    val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(type) ?: "jpg"
    return "Diary_${System.currentTimeMillis()}.$extension"
}

// Older Android versions can export through the system file picker without storage permissions.
internal suspend fun ContentResolver.diaryPhotoDestination(source: Uri): Intent = withContext(Dispatchers.IO) {
    val mime = photoType(source)
    Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
        .setType(mime).putExtra(Intent.EXTRA_TITLE, photoName(mime))
}

internal suspend fun ContentResolver.saveDiaryPhoto(source: Uri, destination: Uri? = null) =
    withContext(Dispatchers.IO) {
        if (destination != null) {
            copyPhoto(source, destination)
        } else {
            check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            publishPhoto(source)
        }
    }

private fun ContentResolver.copyPhoto(source: Uri, destination: Uri) {
    check(source != destination)
    val stream = openInputStream(source) ?: error("无法读取照片")
    stream.use { input ->
        val output = openOutputStream(destination, "w") ?: error("无法创建照片")
        output.use { check(input.copyTo(it) > 0) { "照片为空" } }
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun ContentResolver.publishPhoto(source: Uri) {
    val mime = photoType(source)
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, photoName(mime))
        put(MediaStore.Images.Media.MIME_TYPE, mime)
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/刘小宝")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val item = insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("无法写入相册")
    try {
        copyPhoto(source, item)
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        check(update(item, values, null, null) == 1) { "无法完成保存" }
    } catch (e: Exception) {
        runCatching { delete(item, null, null) }
        throw e
    }
}
