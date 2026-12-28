package com.example.blue.feature.records

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.blue.data.local.RecordPhotos
import com.example.blue.feature.common.*
import com.example.blue.feature.diary.DiaryPhotoViewer
import java.io.File
import java.util.UUID

@Composable
internal fun PhotoInput(
    source: Uri?, previous: String?, guide: Boolean, enabled: Boolean, onPick: (Uri) -> Unit,
) {
    val context = LocalContext.current
    var camera by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        camera = it
        denied = !it
    }
    val album = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { selected ->
        selected?.let(onPick)
    }
    if (camera) RecordCamera(previous, guide, { camera = false }) {
        camera = false
        onPick(it)
    }
    if (preview && source != null) DiaryPhotoViewer(listOf(source), 0) { preview = false }
    RefinedCard(title = "记录照片", subtitle = "照片保存在应用内，不会自动写入相册") {
        if (source != null) {
            AsyncImage(source, "查看记录照片", Modifier.fillMaxWidth().height(224.dp)
                .clip(RoundedCornerShape(16.dp)).background(RefinedBackground).clickable { preview = true },
                contentScale = ContentScale.Fit)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    camera = true
                    denied = false
                } else permission.launch(Manifest.permission.CAMERA)
            }, enabled = enabled, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RefinedTeal)) {
                Text(if (source == null) "拍照" else "重新拍照")
            }
            FilledTonalButton(onClick = {
                album.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, enabled = enabled, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = RefinedTeal.copy(.09f), contentColor = RefinedTeal)) {
                Text("从相册选")
            }
        }
        if (denied) Text("拍照需要相机权限。可在系统设置中允许相机，或直接从相册选择。", color = RefinedCoral)
    }
}

@Composable
private fun RecordCamera(previous: String?, guide: Boolean, dismiss: () -> Unit, captured: (Uri) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    val controller = remember(context) {
        LifecycleCameraController(context).apply { setEnabledUseCases(CameraController.IMAGE_CAPTURE) }
    }
    var front by rememberSaveable { mutableStateOf(true) }
    var overlay by rememberSaveable { mutableStateOf(guide) }
    var busy by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var canSwitch by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var active by remember { mutableStateOf(true) }
    DisposableEffect(controller, lifecycle) {
        active = true
        val initialized = controller.initializationFuture
        initialized.addListener({
            if (active) {
                runCatching {
                    initialized.get()
                    val selfie = controller.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                    val back = controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    check(selfie || back)
                    canSwitch = selfie && back
                    front = selfie && (front || !back)
                    controller.cameraSelector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                    controller.bindToLifecycle(lifecycle)
                    ready = true
                }.onFailure { failure = "相机暂不可用，请返回后重试或从相册选择。" }
            }
        }, executor)
        onDispose {
            active = false
            controller.unbind()
        }
    }
    Dialog(onDismissRequest = { if (!busy) dismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = dismiss, enabled = !busy) { Text("取消", color = Color.White) }
                Spacer(Modifier.weight(1f))
                if (previous != null) {
                    Text("对齐上次", color = Color.White, fontSize = 14.sp)
                    Switch(checked = overlay, onCheckedChange = { overlay = it }, modifier = Modifier.padding(start = 8.dp))
                } else Text("首次拍照", color = Color.LightGray)
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.aspectRatio(3f / 4f)) {
                    AndroidView(factory = { ctx ->
                        PreviewView(ctx).also {
                            it.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            it.scaleType = PreviewView.ScaleType.FILL_CENTER
                            it.controller = controller
                        }
                    }, modifier = Modifier.fillMaxSize())
                    if (overlay && previous != null) {
                        AsyncImage(RecordPhotos(context).file(previous), "上一次照片对齐参考", Modifier.fillMaxSize(),
                            alpha = .36f, contentScale = ContentScale.Crop)
                    }
                }
                failure?.let { Text(it, Modifier.background(Color.Black.copy(.7f)).padding(16.dp), color = Color.White) }
            }
            if (overlay && previous != null) Text("参考图不会保存到新照片中", color = Color.LightGray, fontSize = 12.sp)
            Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                Button(enabled = ready && !busy, modifier = Modifier.size(76.dp), shape = CircleShape,
                    contentPadding = PaddingValues(0.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                    onClick = {
                        busy = true
                        failure = null
                        val target = File(context.cacheDir, "capture_${UUID.randomUUID()}.jpg")
                        val output = ImageCapture.OutputFileOptions.Builder(target)
                            .setMetadata(ImageCapture.Metadata().apply { isReversedHorizontal = front }).build()
                        fun failed() {
                            target.delete()
                            busy = false
                            failure = "拍照失败，请重试"
                        }
                        runCatching {
                            controller.takePicture(output, executor, object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                                    busy = false
                                    if (active) captured(Uri.fromFile(target)) else target.delete()
                                }
                                override fun onError(exception: ImageCaptureException) = failed()
                            })
                        }.onFailure { failed() }
                    }) { Text(if (busy) "拍摄中" else "拍摄", color = Color.Black) }
                if (canSwitch) TextButton(enabled = !busy, modifier = Modifier.align(Alignment.CenterEnd), onClick = {
                    runCatching {
                        controller.cameraSelector = if (front) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                        front = !front
                        failure = null
                    }.onFailure { failure = "暂时无法切换镜头" }
                }) { Text("切换镜头", color = Color.White) }
            }
        }
    }
}
