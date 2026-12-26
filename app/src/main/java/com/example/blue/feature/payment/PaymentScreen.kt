package com.example.blue.feature.payment

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.repository.AccountRepository
import com.example.blue.feature.accounting.AccountEditorScreen
import com.example.blue.feature.accounting.accountAmountForEditing
import com.example.blue.feature.common.*
import com.example.blue.model.AccountType
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private fun Context.accessGranted() = if (Build.VERSION.SDK_INT >= 27) {
    getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(listenerName())
} else packageName in NotificationManagerCompat.getEnabledListenerPackages(this)

private fun Context.openSettings(intent: Intent) {
    runCatching { startActivity(intent) }.onFailure {
        val message = if (intent.action == Settings.ACTION_ACCESSIBILITY_SETTINGS) {
            "请在系统无障碍设置中管理「刘小宝 · 付款页面识别」"
        } else "请在系统设置中手动管理通知权限"
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun pendingPayments(): List<PendingPayment> {
    val context = LocalContext.current
    val dao = remember { PaymentStore.dao(context) }
    var since by remember { mutableLongStateOf(System.currentTimeMillis() - retention) }
    LifecycleResumeEffect(dao) {
        since = System.currentTimeMillis() - retention
        onPauseOrDispose { }
    }
    LaunchedEffect(since) { dao.purge(since) }
    val drafts by remember(since) { dao.pending(since) }.collectAsStateWithLifecycle(emptyList())
    return drafts
}

@Composable
internal fun PaymentLink(open: () -> Unit) {
    val context = LocalContext.current
    val enhanced = context.paymentPrefs().getBoolean(ENHANCED, false)
    val pageCheck = rememberPageServiceCheck(enhanced)
    val count by remember(context) {
        PaymentStore.dao(context).count(System.currentTimeMillis() - retention)
    }.collectAsStateWithLifecycle(0)
    Surface(onClick = open, shape = MaterialTheme.shapes.large, color = androidx.compose.ui.graphics.Color.White) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("付款记账提醒", Modifier.weight(1f), color = RefinedInk, fontWeight = FontWeight.Medium)
            val status = when {
                count > 0 -> "待记账 $count 笔"
                !context.remindersEnabled() -> "未开启"
                !context.canNotify() -> "检查通知"
                enhanced && !pageCheck.connected -> "检查无障碍"
                context.paymentPrefs().getBoolean(NOTIFICATIONS, true) && !context.accessGranted() -> "检查权限"
                !context.paymentPrefs().getBoolean(NOTIFICATIONS, true) &&
                    !enhanced -> "已暂停"
                else -> "已开启"
            }
            Text("$status  ›", color = RefinedBlue)
        }
    }
}

@Composable
internal fun PaymentScreen(onEdit: (String) -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    val drafts = pendingPayments()
    val dao = remember { PaymentStore.dao(context) }
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(context.remindersEnabled()) }
    var access by remember { mutableStateOf(context.accessGranted()) }
    var notify by remember { mutableStateOf(context.canNotify()) }
    var confirmEnable by rememberSaveable { mutableStateOf(false) }
    var reset by rememberSaveable { mutableStateOf("") }
    val connected by PaymentListener.connected.collectAsStateWithLifecycle()
    val diagnostics by PaymentDiagnostics.recent.collectAsStateWithLifecycle()
    val prefs = remember(context) { context.paymentPrefs() }
    var enhanced by remember { mutableStateOf(prefs.getBoolean(ENHANCED, false)) }
    val pageCheck = rememberPageServiceCheck(enhanced)
    var listen by remember { mutableStateOf(prefs.getBoolean(NOTIFICATIONS, true)) }
    var confirmEnhanced by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notify = context.canNotify()
    }
    var lastPageStatus by remember { mutableStateOf(prefs.getString(PaymentPageService.LAST_STATUS, null)) }
    LifecycleResumeEffect(context, pageCheck) {
        // Binding and disconnection can both happen while the system settings cover this screen.
        lastPageStatus = prefs.getString(PaymentPageService.LAST_STATUS, null)
        enabled = context.remindersEnabled()
        access = context.accessGranted()
        notify = context.canNotify()
        onPauseOrDispose { }
    }

    fun pageSettings() {
        if (PaymentPageService.status.value == PageServiceStatus.DISCONNECTED) {
            lastPageStatus = null
            prefs.edit { remove(PaymentPageService.LAST_STATUS) }
        }
        context.openSettings(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun notificationSettings() {
        if (Build.VERSION.SDK_INT >= 33 && !NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            !context.paymentPrefs().getBoolean("asked", false)) {
            context.paymentPrefs().edit { putBoolean("asked", true) }
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (Build.VERSION.SDK_INT >= 26) {
            context.createPaymentChannel()
            val channel = NotificationManagerCompat.from(context).areNotificationsEnabled()
            context.openSettings(Intent(if (channel) Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
                else Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                if (channel) putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL)
            })
        } else context.openSettings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")))
    }

    Scaffold(containerColor = RefinedBackground, topBar = { RefinedTopBar("付款记账提醒", back) }) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 600.dp).fillMaxSize(), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item("access") {
                    RefinedCard {
                        Option("开启付款记账提醒", enabled) {
                            if (it) confirmEnable = true else {
                                prefs.edit {
                                    putBoolean(ENHANCED, false)
                                    putBoolean(NOTIFICATIONS, true)
                                }
                                enhanced = false
                                listen = true
                                PaymentDiagnostics.recent.value = emptyList()
                                context.setRemindersEnabled(false)
                                enabled = false
                            }
                        }
                        Text("标准模式识别系统付款通知。无通知时，可开启增强识别。所有提醒都需要确认保存后才计入账本。",
                            color = RefinedMuted, style = MaterialTheme.typography.bodySmall)
                        if (enabled) {
                            Option("通知监听识别", listen) {
                                listen = it
                                prefs.edit { putBoolean(NOTIFICATIONS, it) }
                            }
                            if (listen) {
                                ActionRow("通知读取权限", if (access) "已授权" else "去授权") {
                                    context.openSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                                ActionRow("通知监听服务", if (connected) "已连接" else if (access) "重新连接" else "未授权") {
                                    if (access && !connected) NotificationListenerService.requestRebind(context.listenerName())
                                    else context.openSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                            }
                            Option("增强识别（无障碍服务）", enhanced) {
                                if (it) confirmEnhanced = true else {
                                    enhanced = false
                                    prefs.edit { putBoolean(ENHANCED, false) }
                                }
                            }
                            if (enhanced) {
                                ActionRow("付款页面识别", pageCheck.label, ::pageSettings)
                                val hint = when {
                                    pageCheck.connected -> "页面受保护、没有明确金额或停留时间过短时可能漏记。"
                                    pageCheck.selected == true -> "系统已记录开启，但尚未确认服务可用。请在系统设置中检查「刘小宝 · 付款页面识别」。"
                                    else -> "请在系统无障碍设置中开启「刘小宝 · 付款页面识别」的主开关。"
                                }
                                Text(hint,
                                    color = RefinedMuted, style = MaterialTheme.typography.bodySmall)
                            }
                            if (!enhanced && !listen) Text("两个识别通道均已关闭。", color = RefinedCoral)
                            ActionRow("发送通知与声音", if (notify) "已允许" else "去开启", ::notificationSettings)
                            OutlinedButton(onClick = {
                                if (notify) {
                                    if (!context.showPayment()) notify = false
                                } else notificationSettings()
                            }, modifier = Modifier.fillMaxWidth()) { Text("发送测试提醒") }
                        }
                    }
                }
                if (enabled) item("diagnostics") {
                    RefinedCard(title = "识别诊断", subtitle = "本次运行最近 6 条，仅显示时间、来源和结果") {
                        if (enhanced) {
                            Text("无障碍服务 · ${pageCheck.label}", style = MaterialTheme.typography.bodySmall,
                                color = if (pageCheck.connected) RefinedMuted else RefinedCoral)
                            if (!pageCheck.connected) {
                                Text(pageCheck.detail, style = MaterialTheme.typography.bodySmall, color = RefinedMuted)
                                lastPageStatus?.let {
                                    Text("历史记录 · $it", style = MaterialTheme.typography.bodySmall, color = RefinedMuted)
                                }
                            }
                        }
                        if (diagnostics.isEmpty()) {
                            Text("暂无付款识别记录。测试提醒只检查通知发送，无法验证付款识别。",
                                style = MaterialTheme.typography.bodySmall, color = RefinedMuted)
                        }
                        diagnostics.forEach { line ->
                            Text(line, style = MaterialTheme.typography.bodySmall, color = RefinedInk)
                        }
                    }
                }
                item("preferences") {
                    RefinedCard(title = "识别与隐私") {
                        Preference(WECHAT, "微信支付")
                        Preference(ALIPAY, "支付宝")
                        Preference(TAOBAO, "淘宝付款", default = false)
                        Preference(PACKETS, "微信发出的红包（需开启微信支付）", default = false)
                        Preference("smart", "智能分类并记住商户分类")
                        Preference("details", "通知显示金额和商户")
                        Preference("private", "锁屏隐藏付款提醒")
                        MinimumAmount()
                        Text("默认静默提醒。声音与振动由系统通知设置管理。不识别转账、退款、收到的红包和还款。",
                            style = MaterialTheme.typography.bodySmall, color = RefinedMuted)
                        TextButton(onClick = { reset = "清除商户分类记忆" }) { Text("清除商户分类记忆") }
                    }
                }
                item("inbox") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("待记账 · ${drafts.size} 笔", Modifier.weight(1f),
                            color = RefinedInk, fontWeight = FontWeight.SemiBold)
                        if (drafts.isNotEmpty()) TextButton(onClick = { reset = "清空待记账" }) { Text("清空") }
                    }
                    Text(if (drafts.isEmpty()) "暂无待记账付款。提醒保留 7 天。" else "仅保留最近 7 天，划掉通知后仍可在此记账。",
                        color = RefinedMuted, style = MaterialTheme.typography.bodySmall)
                }
                items(drafts, key = { it.id }) { draft ->
                    RefinedCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(draft.label(), Modifier.weight(1f), maxLines = 1,
                                overflow = TextOverflow.Ellipsis, color = RefinedInk)
                            Text("¥" + AmountUtils.formatCents(draft.cents), color = RefinedCoral)
                        }
                        Text(sourceLabel(draft.source) + "  " + draft.localTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
                            color = RefinedMuted, style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = {
                                scope.launch { dao.dismiss(draft.id); context.cancelPayment(draft.id) }
                            }) { Text("忽略") }
                            Button(onClick = { onEdit(draft.id) }) { Text("立即记账") }
                        }
                    }
                }
            }
        }
    }
    if (confirmEnhanced) AlertDialog(
        onDismissRequest = { confirmEnhanced = false },
        title = { Text("允许识别付款结果页？") },
        text = {
            Text("无障碍权限允许应用读取屏幕内容。刘小宝仅在你选中的微信、支付宝或淘宝出现疑似付款窗口时，短时读取可见文字，提取金额、商户及识别时间，生成本机待记账提醒。\n\n不读取密码输入框，不截图、不自动点击，不保存页面原文或上传数据。可随时在此关闭。")
        },
        confirmButton = { TextButton(onClick = {
            confirmEnhanced = false
            prefs.edit { putBoolean(ENHANCED, true) }
            enhanced = true
            if (!context.checkPageService().connected) pageSettings()
        }) { Text("同意并开启") } },
        dismissButton = { TextButton(onClick = { confirmEnhanced = false }) { Text("取消") } },
    )
    if (confirmEnable) AlertDialog(
        onDismissRequest = { confirmEnable = false },
        title = { Text("开启付款记账提醒？") },
        text = { Text("系统通知读取权限允许应用接收其他应用的通知。刘小宝仅处理已选支付应用的付款提示，在本机提取金额、商户和通知时间，不保存通知原文。\n\n开启后，请在系统通知使用权中允许「刘小宝 · 付款记账提醒」，并允许发送通知。可随时关闭。") },
        confirmButton = { TextButton(onClick = {
            confirmEnable = false
            context.setRemindersEnabled(true)
            context.createPaymentChannel()
            enabled = true
            if (!context.accessGranted()) context.openSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            else if (!notify) notificationSettings()
        }) { Text("开启并设置") } },
        dismissButton = { TextButton(onClick = { confirmEnable = false }) { Text("取消") } },
    )
    if (reset.isNotEmpty()) AlertDialog(
        onDismissRequest = { reset = "" },
        title = { Text("确认$reset？") },
        text = { Text("已保存的账目不受影响。") },
        confirmButton = { TextButton(onClick = {
            val clearInbox = reset == "清空待记账"
            reset = ""
            scope.launch {
                if (clearInbox) {
                    dao.clear()
                    context.cancelPaymentNotices()
                } else dao.forget()
            }
        }) { Text("确认") } },
        dismissButton = { TextButton(onClick = { reset = "" }) { Text("取消") } },
    )
}

@Composable
private fun ActionRow(title: String, state: String, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = click).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = RefinedInk)
        Text("$state ›", color = RefinedBlue)
    }
}

@Composable
private fun Option(title: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = RefinedInk)
        Switch(checked = value, onCheckedChange = change)
    }
}

@Composable
private fun Preference(key: String, title: String, default: Boolean = true) {
    val context = LocalContext.current
    val prefs = context.paymentPrefs()
    var value by remember(key) { mutableStateOf(prefs.getBoolean(key, default)) }
    Option(title, value) {
        value = it
        prefs.edit { putBoolean(key, it) }
        if ((key == "details" && !it) || (key == "private" && it)) context.cancelPaymentNotices()
    }
}

@Composable
private fun MinimumAmount() {
    val context = LocalContext.current
    val prefs = context.paymentPrefs()
    var saved by remember { mutableLongStateOf(prefs.getLong("minimum", 1L)) }
    var value by rememberSaveable { mutableStateOf(accountAmountForEditing(saved)) }
    val cents = AmountUtils.parseToCents(value)
    OutlinedTextField(value, { value = it }, Modifier.fillMaxWidth(),
        label = { Text("最低提醒金额（元）") }, singleLine = true,
        isError = cents == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        trailingIcon = {
            TextButton(enabled = cents != null && cents != saved, onClick = {
                if (cents != null) {
                    saved = cents
                    prefs.edit { putLong("minimum", cents) }
                }
            }) { Text(if (saved == cents) "已保存" else "保存") }
        })
}

@Composable
internal fun PaymentEditor(
    id: String,
    repository: AccountRepository,
    manage: (AccountType) -> Unit,
    message: (String, Boolean) -> Unit,
    back: () -> Unit,
) {
    val context = LocalContext.current
    val dao = remember { PaymentStore.dao(context) }
    var loaded by remember(id) { mutableStateOf(false) }
    var payment by remember(id) { mutableStateOf<PendingPayment?>(null) }
    LaunchedEffect(id) {
        context.cancelPayment(id)
        val draft = dao.find(id, System.currentTimeMillis() - retention)
        if (draft != null) {
            repository.ensureDefaultCategories()
            val valid = repository.getAllCategories().any { it.id == draft.categoryId && it.isActive && it.type == AccountType.EXPENSE }
            payment = if (valid) draft else draft.copy(categoryId = "default-expense-9")
        }
        loaded = true
    }
    val draft = payment
    if (draft == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (!loaded) CircularProgressIndicator() else Button(onClick = back) { Text("提醒已处理或已过期，返回") }
        }
        return
    }
    AccountEditorScreen(
        repository = repository, entryId = null, initialDate = draft.localTime().toLocalDate(),
        payment = draft, onManageCategories = manage, onShowMessage = message, onSaved = back, onBack = back,
        confirmPayment = { entry ->
            if (dao.find(id, System.currentTimeMillis() - retention) == null) false else {
                // A stable primary key prevents double entry even after an interrupted save.
                val inserted = repository.insertPaymentEntry(entry)
                dao.dismiss(id)
                context.cancelPayment(id)
                if (inserted && draft.merchant.isNotBlank() && entry.type == AccountType.EXPENSE &&
                    context.paymentPrefs().getBoolean("smart", true)) {
                    dao.learn(MerchantCategory(draft.merchant, entry.categoryId))
                }
                inserted
            }
        },
    )
}
