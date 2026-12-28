package com.example.blue.feature.diary

import android.app.Activity
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun DiaryPhotoViewer(
    photos: List<Uri>, initialIndex: Int,
    details: (@Composable (Int) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    if (photos.isEmpty()) return
    val pager = rememberPagerState(initialPage = initialIndex.coerceIn(photos.indices)) { photos.size }
    val context = LocalContext.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    val gallery = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    var confirmation by remember { mutableStateOf<Uri?>(null) }
    var choosingFor by rememberSaveable { mutableStateOf<Uri?>(null) }
    var saving by remember { mutableStateOf(false) }
    fun notify(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    fun save(source: Uri, destination: Uri? = null) {
        if (saving) return
        saving = true
        scope.launch {
            try {
                resolver.saveDiaryPhoto(source, destination)
                notify(if (gallery) "已保存到相册「刘小宝」" else "照片已保存")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notify("保存失败，请检查照片是否可用和手机剩余空间")
            } finally {
                saving = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val source = choosingFor
        choosingFor = null
        val destination = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && source != null && destination != null) {
            save(source, destination)
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                val photo = photos[page]
                DiaryPhotoPage(photo, details != null) {
                    if (!saving && choosingFor == null && !pager.isScrollInProgress) confirmation = photo
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(horizontal = 10.dp)) {
                Text("关闭", color = Color.White)
            }
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                details?.invoke(pager.currentPage.coerceIn(photos.indices))
                Text("${pager.currentPage + 1} / ${photos.size}", color = Color.White)
                Text(
                    if (saving) "正在保存…" else "双指缩放 · 长按保存",
                    style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .72f),
                )
            }
        }
    }
    confirmation?.let { source ->
        AlertDialog(
            onDismissRequest = { confirmation = null },
            title = { Text("保存照片") },
            text = { Text(if (gallery) "将这张原图保存到系统相册「刘小宝」？" else "选择位置保存这张原图。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmation = null
                    if (gallery) {
                        save(source)
                    } else {
                        choosingFor = source
                        scope.launch {
                            try {
                                picker.launch(resolver.diaryPhotoDestination(source))
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                choosingFor = null
                                notify("无法打开保存位置")
                            }
                        }
                    }
                }) { Text(if (gallery) "保存到相册" else "选择位置") }
            },
            dismissButton = { TextButton(onClick = { confirmation = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun DiaryPhotoPage(source: Uri, showDetails: Boolean, onHold: () -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val hold by rememberUpdatedState(onHold)
    val transform = remember(source) { DiaryPhotoTransform() }
    val request = remember(context, source) {
        ImageRequest.Builder(context).data(source)
            .size(2560, 2560).scale(Scale.FIT).precision(Precision.EXACT).crossfade(false).build()
    }
    var failed by remember(source) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().padding(top = 52.dp, bottom = if (showDetails) 146.dp else 62.dp).clipToBounds()
                .onSizeChanged {
                    transform.viewport = it
                    transform.reset()
                }
                .pointerInput(transform) {
                    diaryPhotoGestures(transform) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        hold()
                    }
                }
                .semantics(mergeDescendants = true) {
                    onLongClick("保存照片") { hold(); true }
                    customActions = listOf(
                        CustomAccessibilityAction("放大照片") { transform.transform(1.5f, Offset.Zero); true },
                        CustomAccessibilityAction("缩小照片") { transform.transform(1f / 1.5f, Offset.Zero); true },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = request, contentDescription = "日记照片原图", contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = transform.scale
                    scaleY = transform.scale
                    translationX = transform.offset.x
                    translationY = transform.offset.y
                },
                onSuccess = {
                    failed = false
                    transform.image = it.painter.intrinsicSize
                },
                onError = { failed = true },
            )
            if (failed) Text("无法加载照片", color = Color.White)
        }
        if (transform.scale > 1f) {
            TextButton(onClick = transform::reset, modifier = Modifier.padding(horizontal = 10.dp)) {
                Text("还原", color = Color.White)
            }
        }
    }
}
