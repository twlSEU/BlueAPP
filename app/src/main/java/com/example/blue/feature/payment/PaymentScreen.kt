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
        Toast.makeText(this, "请在系统设置中手动管理通知权限", Toast.LENGTH_LONG).show()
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
                !context.accessGranted() || !context.canNotify() -> "检查权限"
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
    val diagnosis by PaymentListener.diagnostic.collectAsStateWithLifecycle()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notify = context.canNotify()
    }
    LifecycleResumeEffect(context) {
        enabled = context.remindersEnabled()
        access = context.accessGranted()
        notify = context.canNotify()
        onPauseOrDispose { }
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
                                context.setRemindersEnabled(false)
                                enabled = false
                            }
                        }
                        Text("只识别微信和支付宝发出的付款通知。没有系统通知或金额被隐藏时，可能无法提醒。确认保存后才计入账本。",
                            color = RefinedMuted, style = MaterialTheme.typography.bodySmall)
                        if (enabled) {
                            ActionRow("通知读取权限", if (access) "已授权" else "去授权") {
                                context.openSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }
                            ActionRow("发送通知与声音", if (notify) "已允许" else "去开启", ::notificationSettings)
                            ActionRow("监听服务", if (connected) "已连接" else if (access) "重新连接" else "未授权") {
                                if (access && !connected) NotificationListenerService.requestRebind(context.listenerName())
                                else context.openSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }
                            Text(diagnosis, color = RefinedMuted, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = {
                                if (notify) {
                                    if (!context.showPayment()) notify = false
                                } else notificationSettings()
                            }, modifier = Modifier.fillMaxWidth()) { Text("发送测试提醒") }
                        }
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
                item("preferences") {
                    RefinedCard(title = "识别与隐私") {
                        Preference(WECHAT, "微信支付")
                        Preference(ALIPAY, "支付宝")
                        Preference("smart", "智能分类并记住商户分类")
                        Preference("details", "通知显示金额和商户")
                        Preference("private", "锁屏隐藏付款提醒")
                        MinimumAmount()
                        Text("默认静默提醒。声音与振动由系统通知设置管理。排除转账、退款、红包和还款等通知。",
                            style = MaterialTheme.typography.bodySmall, color = RefinedMuted)
                        TextButton(onClick = { reset = "清除商户分类记忆" }) { Text("清除商户分类记忆") }
                    }
                }
            }
        }
    }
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
private fun Preference(key: String, title: String) {
    val context = LocalContext.current
    val prefs = context.paymentPrefs()
    var value by remember(key) { mutableStateOf(prefs.getBoolean(key, true)) }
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
