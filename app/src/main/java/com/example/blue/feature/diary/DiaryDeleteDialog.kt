package com.example.blue.feature.diary

import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.blue.data.local.DiaryImageStorage
import com.example.blue.data.local.entity.DiaryWithImages
import com.example.blue.data.repository.DiaryRepository
import com.example.blue.feature.common.DeleteConfirmationDialog
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun Modifier.diaryActions(
    onClick: () -> Unit,
    onDelete: () -> Unit,
    clickLabel: String = "编辑日记",
): Modifier = combinedClickable(
    onClick = onClick,
    onClickLabel = clickLabel,
    onLongClick = onDelete,
    onLongClickLabel = "删除日记",
)

private val diaryTimestamp = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm")

@Composable
internal fun DiaryDeleteDialog(
    diary: DiaryWithImages,
    repository: DiaryRepository,
    imageStorage: DiaryImageStorage,
    onDismiss: () -> Unit,
    onDeleted: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var deleting by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val entry = diary.diary
    val timestamp = entry.diaryDate.atTime(entry.diaryTime).format(diaryTimestamp)
    val photos = if (diary.images.isEmpty()) "" else " · ${diary.images.size} 张照片"
    DeleteConfirmationDialog(
        title = "删除这篇日记？",
        message = "$timestamp$photos\n" + if (failed) "删除失败，请重试。" else "删除后将无法恢复。",
        confirmLabel = if (deleting) "删除中…" else "删除",
        onDismiss = { if (!deleting) onDismiss() },
        onConfirm = {
            if (!deleting) {
                deleting = true
                scope.launch {
                    val paths = try {
                        repository.deleteDiary(entry.id)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        deleting = false
                        failed = true
                        return@launch
                    }
                    // Once Room commits, finish cleaning up even if the list leaves composition.
                    withContext(NonCancellable) {
                        paths.forEach { imageStorage.delete(it) }
                    }
                    onDeleted()
                    onDismiss()
                }
            }
        },
    )
}
