package com.example.blue.feature.common

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.blue.R

private val OverviewShape = RoundedCornerShape(22.dp)
private val Ink = Color(0xFF080D16)
private val Muted = Color(0xFF555F70)

internal fun Modifier.overviewSurface() = clip(OverviewShape).drawWithCache {
    val base = Brush.linearGradient(
        listOf(Color(0xFFF8FCFF), Color(0xFFE4F0FF), Color(0xFFD9E1FF)),
        end = Offset(size.width, size.height),
    )
    val sky = Brush.radialGradient(
        listOf(Color(0xFFBDE9FF), Color(0x00C8EDFF)),
        center = Offset(size.width, 0f), radius = size.width * .63f,
    )
    val lilac = Brush.radialGradient(
        listOf(Color(0xFFDBDEFF), Color(0x00DFE2FF)),
        center = Offset(size.width, size.height), radius = size.height * .85f,
    )
    onDrawBehind {
        drawRect(base)
        drawRect(sky)
        drawRect(lilac)
    }
}.border(.8.dp, Color.White.copy(alpha = .75f), OverviewShape)

@Composable
internal fun OverviewCard(
    title: String,
    value: String,
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
    detail: String? = null,
    hidden: Boolean = false,
    onToggle: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth().overviewSurface().padding(horizontal = 20.dp, vertical = 16.dp)) {
        val action = if (onToggle != null) Modifier.clickable(role = Role.Button, onClick = onToggle) else Modifier
        Row(action.heightIn(min = 26.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = Muted, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
            if (onToggle != null) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    painterResource(if (hidden) R.drawable.ic_browse_hidden else R.drawable.ic_browse_eye),
                    if (hidden) "显示概览金额" else "隐藏概览金额", Modifier.size(19.dp), Muted,
                )
            }
        }
        if (detail != null) Text(detail, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        Text(
            buildAnnotatedString {
                append(value)
                val symbol = value.indexOf('¥')
                if (symbol >= 0) addStyle(SpanStyle(fontSize = .77.em), 0, symbol + 1)
            },
            Modifier.fillMaxWidth(), color = Ink, fontWeight = FontWeight.Bold,
            letterSpacing = (-.9).sp, lineHeight = 51.sp, maxLines = 1,
            autoSize = TextAutoSize.StepBased(9.sp, 43.sp, .5.sp),
        )
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            OverviewMetric(leftLabel, leftValue, Modifier.weight(1f))
            OverviewMetric(rightLabel, rightValue, Modifier.weight(1f))
        }
    }
}

@Composable
private fun OverviewMetric(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, color = Muted, fontSize = 13.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium)
        Text(
            if (value.length > 14) value.replace(",", ",\u200B") else value,
            Modifier.fillMaxWidth(), color = Ink, fontWeight = FontWeight.SemiBold,
            maxLines = if (value.length > 14) 2 else 1, lineHeight = 27.sp, letterSpacing = (-.3).sp,
            autoSize = TextAutoSize.StepBased(8.sp, 21.sp, .5.sp),
        )
    }
}
