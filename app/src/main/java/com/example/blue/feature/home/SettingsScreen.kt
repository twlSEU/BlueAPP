package com.example.blue.feature.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R
import com.example.blue.feature.backup.BackupAction
import com.example.blue.feature.common.appPressScale
import com.example.blue.feature.payment.paymentSettingsStatus
import com.example.blue.feature.reminder.openReminderSettings
import com.example.blue.feature.reminder.rememberNightlyReminderStatus
import com.example.blue.ui.theme.BlueTheme

@Composable
internal fun SettingsScreen(
    onBack: () -> Unit,
    onOpenPayments: () -> Unit,
    onBackup: (BackupAction) -> Unit,
    onDiaryAnalysis: () -> Unit = {},
) {
    val context = LocalContext.current
    val reminder = rememberNightlyReminderStatus()
    val payments = paymentSettingsStatus()
    AutoSleepSetting { sleep, toggleSleep, openPermission ->
        SettingsContent(
            reminderStatus = reminder.label,
            paymentStatus = payments.label,
            pendingCount = payments.pendingCount,
            onBack = onBack,
            onOpenReminder = { context.openReminderSettings(reminder) },
            onOpenPayments = onOpenPayments,
            onBackup = onBackup,
            onDiaryAnalysis = onDiaryAnalysis,
            sleep = sleep,
            onToggleSleep = toggleSleep,
            onSleepPermission = openPermission,
        )
    }
}

@Composable
internal fun SettingsContent(
    reminderStatus: String,
    paymentStatus: String,
    pendingCount: Int,
    onBack: () -> Unit,
    onOpenReminder: () -> Unit,
    onOpenPayments: () -> Unit,
    onBackup: (BackupAction) -> Unit,
    sleep: AutoSleepStatus = AutoSleepStatus(),
    onToggleSleep: () -> Unit = {},
    onSleepPermission: () -> Unit = {},
    onDiaryAnalysis: () -> Unit = {},
) {
    HomeScaffold { colors, darkTheme ->
        val margin = if (maxWidth < 360.dp) 12.dp else 16.dp
        Column(
            Modifier.widthIn(max = 600.dp).fillMaxSize().align(Alignment.TopCenter)
                .padding(horizontal = margin),
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.align(Alignment.CenterStart)) {
                    HomeIconButton(R.drawable.ic_arrow_back, "返回", colors, onBack)
                }
                Text(
                    "设置", Modifier.semantics { heading() },
                    color = colors.title, fontSize = 21.sp, fontWeight = FontWeight.Bold,
                )
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                    .padding(top = 18.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingsHeading("提醒与记录", colors)
                SettingsRow(
                    title = "每晚记录提醒", detail = "每天 23:30", status = reminderStatus,
                    icon = R.drawable.ic_clock, colors = colors,
                    palette = featurePalette(FeatureAccent.QUATERNARY, darkTheme), onClick = onOpenReminder,
                )
                Column {
                    val moon = featurePalette(FeatureAccent.QUATERNARY, darkTheme)
                    SettingsRow(
                        title = "自动记录睡眠", detail = sleep.detail,
                        icon = R.drawable.ic_home_moon, colors = colors, palette = moon,
                        checked = sleep.enabled, enabled = sleep.supported, onClick = onToggleSleep,
                    )
                    sleep.action?.let { label ->
                        TextButton(onClick = onSleepPermission, modifier = Modifier.align(Alignment.End)) {
                            Text(label, color = moon.onButton)
                        }
                    }
                }
                SettingsRow(
                    title = "自动记账设置", status = paymentStatus,
                    detail = if (pendingCount > 0) "vivo 钱包 · 待记账 $pendingCount 笔" else "vivo 钱包通知",
                    icon = R.drawable.ic_home_wallet, colors = colors,
                    palette = featurePalette(FeatureAccent.SECONDARY, darkTheme), onClick = onOpenPayments,
                )
                Spacer(Modifier.height(4.dp))
                SettingsHeading("数据管理", colors)
                SettingsRow(
                    title = "智能照片分析", detail = "本地识别日记照片，管理分类与进度",
                    icon = R.drawable.ic_search, colors = colors,
                    palette = featurePalette(FeatureAccent.PRIMARY, darkTheme), onClick = onDiaryAnalysis,
                )
                SettingsRow(
                    title = "导出备份", detail = "将数据和图片保存为 ZIP 文件",
                    icon = R.drawable.ic_home_export, colors = colors,
                    palette = featurePalette(FeatureAccent.PRIMARY, darkTheme),
                    onClick = { onBackup(BackupAction.EXPORT) },
                )
                SettingsRow(
                    title = "恢复数据", detail = "选择备份文件，验证后再恢复",
                    icon = R.drawable.ic_home_restore, colors = colors,
                    palette = featurePalette(FeatureAccent.QUINARY, darkTheme),
                    onClick = { onBackup(BackupAction.RESTORE) },
                )
            }
        }
    }
}

@Composable
private fun SettingsHeading(title: String, colors: HomeColors) {
    Text(
        title, Modifier.padding(start = 6.dp).semantics { heading() },
        fontSize = 14.sp, lineHeight = 20.sp, color = colors.muted, fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun SettingsRow(
    title: String,
    detail: String,
    @DrawableRes icon: Int,
    colors: HomeColors,
    palette: FeaturePalette,
    status: String? = null,
    checked: Boolean? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val action = if (checked == null) {
        Modifier.clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
    } else {
        Modifier.toggleable(
            value = checked, interactionSource = interaction, indication = null, enabled = enabled,
            role = Role.Switch, onValueChange = { onClick() },
        )
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().heightIn(min = 88.dp)
            .appPressScale(interaction, pressedScale = 0.99f)
            .homeCardBackground(colors, palette)
            .then(action)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        val fontScale = LocalDensity.current.fontScale
        val below = maxWidth < 96.dp + 217.dp * fontScale
        // Leave room for a large-font title alongside the switch on narrow screens.
        val showIcon = checked == null || maxWidth >= 122.dp + 109.dp * fontScale
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (showIcon) {
                Box(Modifier.size(46.dp).background(palette.iconBackground, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(icon), null, Modifier.size(26.dp), palette.accent)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = colors.title, fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
                Text(detail, color = colors.muted, fontSize = 13.5.sp, lineHeight = 20.sp)
                if (below && status != null) SettingsBadge(status, palette)
            }
            if (!below && status != null) SettingsBadge(status, palette)
            if (checked != null) {
                // Expose the whole card as one switch, including for screen readers.
                Switch(
                    checked, onCheckedChange = null, enabled = enabled,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = palette.onButton,
                        checkedThumbColor = colors.surface,
                        uncheckedTrackColor = palette.button,
                        uncheckedThumbColor = colors.muted,
                        uncheckedBorderColor = colors.muted,
                    ),
                )
            } else {
                Icon(painterResource(R.drawable.ic_home_chevron_right), null, Modifier.size(14.dp, 21.dp), colors.muted)
            }
        }
    }
}

@Composable
private fun SettingsBadge(status: String, palette: FeaturePalette) {
    Text(
        status, Modifier.background(palette.button, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
        color = palette.onButton, fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium,
    )
}

@Preview(name = "设置", widthDp = 390, heightDp = 780, locale = "zh-rCN")
@Composable
private fun SettingsPreview() {
    BlueTheme(darkTheme = false) {
        SettingsContent("已开启", "已连接", 2, {}, {}, {}, {})
    }
}
