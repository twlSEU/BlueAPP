package com.example.blue.feature.payment

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
import android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.edit
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

class PaymentPageService : AccessibilityService(), SharedPreferences.OnSharedPreferenceChangeListener {
    internal companion object {
        val status = MutableStateFlow(PageServiceStatus.DISCONNECTED)
        const val LAST_STATUS = "last_page_service_status"
        private val clock = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs by lazy { paymentPrefs() }
    private var window: PaymentWindow? = null
    private var timeout: Job? = null
    private var reader: Job? = null
    private var lastWindow: PaymentWindow? = null

    private fun enabled() = prefs.getBoolean(ENHANCED, false) && remindersEnabled()

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Binding can precede the in-app opt-in. Stay idle without revoking the system grant.
        report(PageServiceStatus.CONNECTING)
        prefs.registerOnSharedPreferenceChangeListener(this)
        configureEvents()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?) {
        if (key != ENHANCED && key != PACKETS && key !in paymentSources) return
        clearWindow()
        lastWindow = null
        configureEvents()
        // Only an explicit opt-out in the app should turn the system switch off.
        if (key == ENHANCED && !prefs.getBoolean(ENHANCED, false)) disableSelf()
    }

    private fun report(next: PageServiceStatus) {
        val previous = status.value
        if (previous == next) return
        val detail = if (next == PageServiceStatus.DISCONNECTED) {
            "${previous.label} → 服务断开"
        } else next.label
        val line = "${LocalDateTime.now().format(clock)}  $detail"
        prefs.edit { putString(LAST_STATUS, line) }
        status.value = next
    }

    private fun configureEvents() {
        try {
            val sources = paymentSources.filter { prefs.watches(it) }
            val next = pageServiceStatus(remindersEnabled(), prefs.getBoolean(ENHANCED, false), sources.isNotEmpty())
            val types = when {
                next != PageServiceStatus.ACTIVE -> 0
                window == null -> TYPE_WINDOW_STATE_CHANGED
                else -> TYPE_WINDOW_STATE_CHANGED or TYPE_WINDOW_CONTENT_CHANGED
            }
            val config = serviceInfo ?: return configurationFailed()
            if (config.eventTypes != types || config.packageNames?.toList() != sources) {
                config.packageNames = sources.toTypedArray()
                config.eventTypes = types
                serviceInfo = config
            }
            report(next)
        } catch (_: RuntimeException) {
            // A rejected service configuration must not crash the app or allow page reads.
            configurationFailed()
        }
    }

    private fun configurationFailed() {
        clearWindow()
        report(PageServiceStatus.CONFIG_FAILED)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val source = event.packageName?.toString() ?: return
        if (status.value != PageServiceStatus.ACTIVE || !prefs.watches(source) || !enabled()) return
        val now = SystemClock.elapsedRealtime()
        if (event.eventType == TYPE_WINDOW_STATE_CHANGED) {
            val name = event.className?.toString().orEmpty()
            if (!paymentWindow(source, name, prefs.getBoolean(PACKETS, false))) {
                if (window?.id != event.windowId || window?.source != source) stopReading()
                return
            }
            if (event.windowId < 0) return
            val previous = lastWindow
            if (previous?.id == event.windowId && previous.source == source && now - previous.started < WINDOW_MS) return
            stopReading()
            val candidate = PaymentWindow(source, event.windowId, now)
            window = candidate
            lastWindow = candidate
            configureEvents()
            if (window !== candidate) return
            timeout = scope.launch {
                delay(WINDOW_MS)
                if (window === candidate) stopReading()
            }
            inspect(candidate)
        } else if (event.eventType == TYPE_WINDOW_CONTENT_CHANGED) {
            val candidate = window ?: return
            if (candidate.id == event.windowId && candidate.source == source) inspect(candidate)
        }
    }

    private fun inspect(candidate: PaymentWindow) {
        if (reader?.isActive == true || !candidate.canRead(SystemClock.elapsedRealtime())) return
        if (!getSystemService(PowerManager::class.java).isInteractive ||
            getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
            stopReading()
            return
        }
        val source = candidate.source
        val packets = prefs.getBoolean(PACKETS, false)
        reader = scope.launch {
            val (match, readable) = withContext(Dispatchers.IO) {
                val lines = try {
                    readVisibleText(candidate)
                } catch (_: IllegalStateException) {
                    emptyList()
                } catch (_: SecurityException) {
                    emptyList()
                }
                PaymentParser.parsePage(source, lines, packets) to lines.isNotEmpty()
            }
            if (window !== candidate || !enabled() || !prefs.watches(source)) return@launch
            if (match == null) {
                if (candidate.attempts == 1) PaymentDiagnostics.record(source, CaptureChannel.PAGE,
                    if (readable) "未找到付款成功标志或明确金额" else "页面内容不可读取")
                if (candidate.attempts >= 3) stopReading()
                return@launch
            }
            val time = System.currentTimeMillis()
            stopReading()
            scope.launch(Dispatchers.IO) {
                PaymentCapture.submit(applicationContext, source, CaptureChannel.PAGE, "page:${candidate.id}", time, match)
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun readVisibleText(candidate: PaymentWindow): List<String> {
        val root = if (Build.VERSION.SDK_INT >= 33) getRootInActiveWindow(0) else rootInActiveWindow
        if (root == null) return emptyList()
        val result = mutableListOf<String>()
        var remaining = NODE_LIMIT
        val job = currentCoroutineContext().job
        fun visit(node: AccessibilityNodeInfo) {
            try {
                if (remaining-- <= 0 || !job.isActive || node.windowId != candidate.id ||
                    node.packageName?.toString() != candidate.source || !node.isVisibleToUser ||
                    node.isPassword || node.isEditable ||
                    (Build.VERSION.SDK_INT >= 34 && node.isAccessibilityDataSensitive)) return
                val text = node.text?.takeIf { it.isNotBlank() } ?: node.contentDescription
                if (text != null && text.length in 1..120) result.add(text.toString().trim())
                for (i in 0 until node.childCount) {
                    if (!job.isActive || remaining <= 0) break
                    val child = if (Build.VERSION.SDK_INT >= 33) node.getChild(i, 0) else node.getChild(i)
                    if (child != null) visit(child) else remaining--
                }
            } finally {
                if (Build.VERSION.SDK_INT < 33) node.recycle()
            }
        }
        visit(root)
        return result
    }

    private fun stopReading() {
        if (window == null) return
        clearWindow()
        configureEvents()
    }

    private fun clearWindow() {
        window = null
        reader?.cancel()
        timeout?.cancel()
    }

    override fun onInterrupt() = stopReading()

    private fun disconnect() {
        prefs.unregisterOnSharedPreferenceChangeListener(this)
        clearWindow()
        lastWindow = null
        report(PageServiceStatus.DISCONNECTED)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        scope.cancel()
        super.onDestroy()
    }
}
