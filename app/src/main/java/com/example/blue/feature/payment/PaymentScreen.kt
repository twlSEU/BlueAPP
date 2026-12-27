package com.example.blue.feature.payment

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blue.R
import com.example.blue.core.util.AmountUtils
import com.example.blue.data.repository.AccountRepository
import com.example.blue.feature.accounting.AccountEditorScreen
import com.example.blue.feature.accounting.accountAmountForEditing
import com.example.blue.feature.common.*
import com.example.blue.model.AccountType
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private fun Context.openSettings(intent: Intent) {
    runCatching { startActivity(intent) }.onFailure {
        Toast.makeText(this, "请在系统设置中手动管理通知权限", Toast.LENGTH_LONG).show()
    }
}

private fun Context.openListenerSettings() {
    if (Build.VERSION.SDK_INT >= 30) {
        val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listenerName().flattenToString())
        if (runCatching { startActivity(detail) }.isSuccess) return
    }
    openSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
}

@Composable
private fun pendingPayments(): List<PendingPayment> {
    val context = LocalContext.current
    val dao = remember(context) { PaymentStore.dao(context) }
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
    val connection by PaymentListener.connection.state.collectAsStateWithLifecycle()
    val listenerStatus = when {
        !context.remindersEnabled() -> "未开启"
        !context.accessGranted() -> "去授权"
        connection == ListenerState.CONNECTING -> "连接中"
        connection != ListenerState.CONNECTED -> "待连接"
        else -> "已连接"
    }
    val status = when {
        count == 0 -> listenerStatus
        connection == ListenerState.CONNECTED -> "待记账 $count 笔"
        else -> "$count 笔 · $listenerStatus"
    }
    Surface(onClick = open, shape = MaterialTheme.shapes.large, color = androidx.compose.ui.graphics.Color.White) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("付款记账提醒", Modifier.weight(1f), color = RefinedInk, fontWeight = FontWeight.Medium)
            Text("$status  ›", color = RefinedBlue)
        }
    }
}

@Composable
internal fun PaymentScreen(onEdit: (String) -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    val drafts = pendingPayments()
    val dao = remember(context) { PaymentStore.dao(context) }
    val hasLegacyRules by remember(dao) { dao.hasLegacyRules() }.collectAsStateWithLifecycle(false)
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(context.remindersEnabled()) }
    var access by remember { mutableStateOf(context.accessGranted()) }
    var notify by remember { mutableStateOf(context.canNotify()) }
    var confirmEnable by rememberSaveable { mutableStateOf(false) }
    var reset by rememberSaveable { mutableStateOf("") }
    val connection by PaymentListener.connection.state.collectAsStateWithLifecycle()
    val foreground by WalletListeningService.active.collectAsStateWithLifecycle()
    LaunchedEffect(connection, enabled) {
        if (enabled) access = context.accessGranted()
    }
    val diagnostics by PaymentDiagnostics.recent.collectAsStateWithLifecycle()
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
                        Option("识别 vivo 钱包新通知", enabled) {
                            if (it) confirmEnable = true else {
                                context.setRemindersEnabled(false)
                                PaymentDiagnostics.recent.value = emptyList()
                                enabled = false
                            }
                        }
                        Text("请先在 vivo 钱包开启自动记账，再到「记账 → 设置 → 记账通知」开启单笔自动记账通知，选择通知条提醒。重连时会补查首次连接后仍留在通知栏里的钱包账单，已消失的通知无法补回。",
                            color = RefinedInk, style = MaterialTheme.typography.bodyMedium)
                        if (enabled) {
                            ActionRow("通知使用权", if (access) "已授权" else "去授权") {
                                context.openListenerSettings()
                            }
                            if (access) {
                                WalletConnectionStatus(
                                    state = connection,
                                    retry = {
                                        access = context.accessGranted()
                                        if (access) context.reconnectWalletListener(manual = true)
                                        else context.openListenerSettings()
                                    },
                                    settings = { context.openListenerSettings() },
                                )
                                Option("持续监听", foreground) { on ->
                                    if (on && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                                        notificationSettings()
                                    } else if (on && Build.VERSION.SDK_INT >= 26 && !context.statusVisible()) {
                                        context.openSettings(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            putExtra(Settings.EXTRA_CHANNEL_ID, STATUS_CHANNEL)
                                        })
                                    } else {
                                        context.setWalletForeground(on)
                                    }
                                }
                                Text(
                                    "开启后在通知栏显示连接状态，有助于减少后台清理，可能增加耗电。关闭后仍可普通监听。若经常断开，可允许${stringResource(R.string.app_name)}自启动，并在最近任务中加锁。",
                                    color = RefinedInk, style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
                item("inbox") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("待记账 · ${drafts.size} 笔", Modifier.weight(1f),
                            color = RefinedInk, fontWeight = FontWeight.SemiBold)
                        if (drafts.isNotEmpty()) TextButton(onClick = { reset = "清空待记账" }) { Text("清空") }
                    }
                    Text("待记账保留 7 天。可核对收支方向、补充商户，确认保存后才计入账本。",
                        color = RefinedInk, style = MaterialTheme.typography.bodySmall)
                }
                items(drafts, key = { it.id }) { draft ->
                    RefinedCard {
                        Text(draft.label(), color = RefinedInk, fontWeight = FontWeight.Medium)
                        Text("¥" + AmountUtils.formatCents(draft.cents), color = RefinedInk,
                            style = MaterialTheme.typography.titleLarge)
                        val time = draft.localTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
                        val origin = if (draft.walletCategory.isNotBlank()) "vivo 钱包通知" else sourceLabel(draft.source)
                        Text("$origin · $time", color = RefinedInk, style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = {
                                scope.launch { dao.dismiss(draft.id); context.cancelPayment(draft.id) }
                            }) { Text("忽略") }
                            Button(onClick = { onEdit(draft.id) }) { Text("核对记账") }
                        }
                    }
                }
                if (enabled) {
                    item("preferences") {
                        RefinedCard(title = "提醒与隐私") {
                            ActionRow("发送待记账提醒", if (notify) "已允许" else "去开启", ::notificationSettings)
                            if (!notify) {
                                Text("未允许发送提醒时，仍可在待记账列表中查看识别结果。",
                                    color = RefinedInk, style = MaterialTheme.typography.bodySmall)
                            }
                            Preference("details", "提醒显示金额和钱包分类")
                            Preference("private", "锁屏隐藏提醒")
                            Preference("smart", "根据钱包分类推荐账本分类")
                            MinimumAmount()
                            OutlinedButton(onClick = {
                                if (!notify) notificationSettings()
                                else if (!context.showPayment()) notify = false
                            }, modifier = Modifier.fillMaxWidth()) { Text("发送测试提醒") }
                            Text("测试仅检查提醒能否显示。关闭识别可停止处理新通知，已存账目不受影响。",
                                style = MaterialTheme.typography.bodySmall, color = RefinedInk)
                        }
                    }
                    if (diagnostics.isNotEmpty()) item("diagnostics") {
                        RefinedCard(title = "最近识别记录") {
                            diagnostics.forEach { line ->
                                Text(line, style = MaterialTheme.typography.bodySmall, color = RefinedInk)
                            }
                        }
                    }
                }
                if (hasLegacyRules) item("legacy") {
                    TextButton(onClick = { reset = "清除旧版商户分类记忆" }) { Text("清除旧版商户分类记忆") }
                }
            }
        }
    }
    if (confirmEnable) AlertDialog(
        onDismissRequest = { confirmEnable = false },
        title = { Text("允许识别 vivo 钱包通知？") },
        text = {
            Text(
                "系统通知使用权允许应用接收其他应用的通知。请在系统设置中允许「${stringResource(R.string.payment_listener)}」。\n\n" +
                    "本功能只在本机解析 vivo 钱包新发的自动记账通知，提取金额、来源、分类和通知时间，生成待确认记录。重连时会补查首次连接后仍在通知栏里的钱包账单。不保存通知原文，不上传数据。可随时在此关闭。",
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = { TextButton(onClick = {
            confirmEnable = false
            context.setRemindersEnabled(true)
            context.createPaymentChannel()
            enabled = true
            access = context.accessGranted()
            if (!access) context.openListenerSettings()
            else if (!notify) notificationSettings()
        }) { Text("同意并开启") } },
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
                    PaymentCapture.clearInbox(context)
                } else dao.forget()
            }
        }) { Text("确认") } },
        dismissButton = { TextButton(onClick = { reset = "" }) { Text("取消") } },
    )
}

@Composable
internal fun WalletConnectionStatus(state: ListenerState, retry: () -> Unit, settings: () -> Unit) {
    val message = when (state) {
        ListenerState.CONNECTED -> "已连接，等待钱包发送记账通知。"
        ListenerState.CONNECTING -> "正在连接通知服务，请稍候…"
        ListenerState.DISCONNECTED -> "通知服务暂未连接，可能漏掉新账单。"
        ListenerState.FAILED -> "仍未连接。请在系统通知使用权中关闭再开启「${stringResource(R.string.payment_listener)}」，然后返回。"
    }
    Text(
        message,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = RefinedInk,
        style = MaterialTheme.typography.bodyMedium,
    )
    when (state) {
        ListenerState.CONNECTED -> Unit
        ListenerState.CONNECTING -> LinearProgressIndicator(Modifier.fillMaxWidth())
        ListenerState.DISCONNECTED, ListenerState.FAILED -> {
            Button(onClick = retry, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("重新连接")
            }
            if (state == ListenerState.FAILED) {
                OutlinedButton(onClick = settings, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("打开通知使用权设置")
                }
            }
        }
    }
}

@Composable
private fun ActionRow(title: String, state: String, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = click).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = RefinedInk)
        Text("$state ›", color = RefinedBlue)
    }
}

@Composable
private fun Option(title: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .toggleable(value, role = Role.Switch, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = RefinedInk)
        Switch(checked = value, onCheckedChange = null)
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
        supportingText = { Text(if (cents == null) "请输入大于 0 的金额，最多两位小数" else "低于此金额的通知不会生成待记账记录") },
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
                inserted
            }
        },
    )
}
