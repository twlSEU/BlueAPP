package com.example.blue.feature.payment

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

internal data class PageServiceCheck(
    val selected: Boolean?,
    val listed: Boolean?,
    val callback: PageServiceStatus,
) {
    val connected: Boolean
        get() = selected == true && listed == true && callback == PageServiceStatus.ACTIVE

    val label: String
        get() = when {
            selected == false && listed == true -> "系统状态不一致"
            selected == false -> "系统未开启"
            selected == true && listed == false -> "已开启，未运行"
            listed == false -> "系统未启用"
            selected == null || listed == null -> "状态待核实"
            callback == PageServiceStatus.DISCONNECTED -> "等待服务连接"
            else -> callback.label
        }

    val detail: String
        get() {
            val setting = when (selected) { true -> "已开启"; false -> "已关闭"; null -> "无法确认" }
            val enabled = when (listed) { true -> "在列"; false -> "不在列"; null -> "无法确认" }
            val last = if (callback == PageServiceStatus.ACTIVE) "曾连接成功" else callback.label
            return "系统开关记录 · $setting\n已启用服务列表 · $enabled\n最近服务回调 · $last"
        }
}

// Compare only our own component. Do not retain other services' identities.
internal fun Context.checkPageService(): PageServiceCheck {
    val target = ComponentName(this, PaymentPageService::class.java)
    val selected = try {
        Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.splitToSequence(':')?.any { ComponentName.unflattenFromString(it.trim()) == target }
    } catch (_: SecurityException) {
        null
    }
    val listed = try {
        getSystemService(AccessibilityManager::class.java)
            ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            ?.any { ComponentName.unflattenFromString(it.id) == target }
    } catch (_: SecurityException) {
        null
    }
    return PageServiceCheck(selected, listed, PaymentPageService.status.value)
}

@Composable
internal fun rememberPageServiceCheck(enhanced: Boolean): PageServiceCheck {
    val context = LocalContext.current
    val callback by PaymentPageService.status.collectAsStateWithLifecycle()
    var check by remember(context, enhanced) {
        mutableStateOf(PageServiceCheck(null, null, callback))
    }
    LifecycleResumeEffect(context, enhanced, callback) {
        fun refresh() {
            if (enhanced) check = context.checkPageService()
        }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = refresh()
        }
        val observing = enhanced && try {
            val uri = Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            context.contentResolver.registerContentObserver(uri, false, observer)
            true
        } catch (_: SecurityException) {
            false
        }
        val stopListening = if (enhanced && Build.VERSION.SDK_INT >= 33) {
            context.getSystemService(AccessibilityManager::class.java)?.let { manager ->
                val listener = AccessibilityManager.AccessibilityServicesStateChangeListener { refresh() }
                manager.addAccessibilityServicesStateChangeListener(listener)
                val remove: () -> Unit = { manager.removeAccessibilityServicesStateChangeListener(listener) }
                remove
            }
        } else null
        refresh()
        onPauseOrDispose {
            if (observing) context.contentResolver.unregisterContentObserver(observer)
            stopListening?.invoke()
        }
    }
    return check
}
