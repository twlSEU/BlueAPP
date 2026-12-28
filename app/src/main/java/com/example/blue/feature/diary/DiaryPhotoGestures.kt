package com.example.blue.feature.diary

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.unit.IntSize

internal class DiaryPhotoTransform {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var viewport = IntSize.Zero
    var image = Size.Zero

    fun reset() {
        scale = 1f
        offset = Offset.Zero
    }

    fun transform(zoom: Float, pan: Offset, pivot: Offset = Offset.Zero) {
        if (image.isEmpty() || viewport.width == 0 || viewport.height == 0 || !zoom.isFinite()) return
        val next = (scale * zoom).coerceIn(1f, 5f)
        if (next == 1f) return reset()

        // Scale about the fingers, then constrain the fitted image rather than its black margins.
        val moved = pivot + (offset - pivot) * (next / scale) + pan
        val fit = minOf(viewport.width / image.width, viewport.height / image.height)
        val x = ((image.width * fit * next - viewport.width) / 2f).coerceAtLeast(0f)
        val y = ((image.height * fit * next - viewport.height) / 2f).coerceAtLeast(0f)
        offset = Offset(moved.x.coerceIn(-x, x), moved.y.coerceIn(-y, y))
        scale = next
    }
}

internal suspend fun PointerInputScope.diaryPhotoGestures(
    transform: DiaryPhotoTransform,
    onHold: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val moved = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val changes = awaitPointerEvent().changes
            if (changes.any { it.isConsumed } || changes.none { it.pressed }) return@withTimeoutOrNull false
            if (changes.size > 1 || (changes.first().position - down.position).getDistance() > viewConfiguration.touchSlop) break
        }
        true
    }
    if (moved == null) {
        onHold()
        do {
            val changes = awaitPointerEvent().changes
            changes.forEach { it.consume() }
        } while (changes.any { it.pressed })
        return@awaitEachGesture
    }
    // A one-finger swipe at normal size belongs to the pager. After a pinch, retain
    // the gesture until both fingers are lifted, even when returning to 1x.
    if (!moved || (currentEvent.changes.size == 1 && transform.scale == 1f)) return@awaitEachGesture
    val center = Offset(size.width / 2f, size.height / 2f)
    var event = currentEvent
    while (event.changes.any { it.pressed }) {
        val pivot = event.calculateCentroid(useCurrent = false)
        if (pivot.isSpecified) {
            transform.transform(event.calculateZoom(), event.calculatePan(), pivot - center)
        }
        event.changes.forEach { it.consume() }
        event = awaitPointerEvent()
    }
}
