package com.example.blue.feature.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R

@Composable
internal fun RecordPeriodHeader(
    addLabel: String,
    onAdd: (() -> Unit)?,
    onBack: (() -> Unit)? = null,
    periodSelector: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), "返回", tint = CalendarInk)
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { periodSelector() }
        if (onAdd != null) {
            IconButton(onClick = onAdd, modifier = Modifier.size(48.dp)) {
                Box(Modifier.size(36.dp).background(CalendarBlue, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_home_add), addLabel, Modifier.size(26.dp), Color.White)
                }
            }
        }
    }
}

@Composable
internal fun RecordPeriodButton(period: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = "选择时间范围", onClick = onClick)
            .heightIn(min = 48.dp).padding(start = 4.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            period, Modifier.weight(1f, fill = false),
            color = CalendarInk, fontWeight = FontWeight.Bold, letterSpacing = (-.5).sp,
            maxLines = 1, autoSize = TextAutoSize.StepBased(16.sp, 28.sp),
        )
        Icon(painterResource(R.drawable.ic_arrow_down), null, Modifier.size(24.dp), CalendarInk)
    }
}
