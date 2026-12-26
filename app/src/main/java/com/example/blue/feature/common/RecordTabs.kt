package com.example.blue.feature.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R

private val archiveTab = "年月" to R.drawable.ic_calendar
private val summaryTab = "总结" to R.drawable.ic_browse_chart
private val recordTabs = listOf(archiveTab, "浏览" to R.drawable.ic_browse_list, summaryTab)
private val archiveAndSummary = listOf(archiveTab, summaryTab)

@Composable
internal fun RecordTabs(
    selectedPage: Int,
    accent: Color,
    muted: Color,
    highlight: Color,
    showBrowse: Boolean = true,
    onSelect: (Int) -> Unit,
) {
    val tabs = if (showBrowse) recordTabs else archiveAndSummary
    Row(
        Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            .dropShadow(CircleShape, Shadow(18.dp, color = Color(0x1484A7CF), offset = DpOffset(0.dp, 5.dp)))
            .background(Color(0xF5F7FBFF), CircleShape).border(1.dp, Color.White, CircleShape)
            .selectableGroup().padding(vertical = 6.dp),
    ) {
        tabs.forEachIndexed { index, (label, icon) ->
            val selected = index == selectedPage
            val tint = if (selected) accent else muted
            Box(
                Modifier.weight(1f).clip(CircleShape).selectable(selected, role = Role.Tab) {
                    onSelect(index)
                },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.fillMaxWidth(0.74f).background(
                        if (selected) highlight else Color.Transparent, CircleShape,
                    ).padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(painterResource(icon), null, Modifier.size(23.dp), tint)
                    Text(label, color = tint, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
