package com.example.blue.feature.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val CalendarInk = Color(0xFF0C1018)
internal val CalendarBlue = Color(0xFF087BFF)
internal val CalendarCellShape = RoundedCornerShape(8.dp)
private val CalendarMuted = Color(0xFF63738C)

@Composable
internal fun CalendarPanel(
    title: String,
    shades: List<Color>,
    low: String,
    high: String,
    legend: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(17.dp))
            .padding(horizontal = 8.dp, vertical = 13.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                title, Modifier.weight(1f), color = CalendarInk, fontWeight = FontWeight.Bold,
                maxLines = 1, autoSize = TextAutoSize.StepBased(12.sp, 19.sp),
            )
            Row(
                Modifier.semantics(mergeDescendants = true) { contentDescription = legend },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(low, Modifier.padding(end = 4.dp), color = CalendarMuted, fontSize = 12.sp)
                shades.forEach { color ->
                    Box(Modifier.size(12.dp).background(color, RoundedCornerShape(3.dp)))
                }
                Text(high, Modifier.padding(start = 4.dp), color = CalendarMuted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(13.dp))
        content()
    }
}

@Composable
internal fun CalendarWeekdays() {
    Row(Modifier.fillMaxWidth().padding(bottom = 9.dp)) {
        "一二三四五六日".forEach { day ->
            Text(
                day.toString(), Modifier.weight(1f), textAlign = TextAlign.Center, color = CalendarMuted,
                fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
internal fun CalendarDayTile(
    number: Int,
    caption: String?,
    modifier: Modifier,
    fill: Color,
    muted: Boolean,
    lightText: Boolean,
    selected: Boolean,
    today: Boolean,
) {
    val dayColor = when {
        selected || lightText -> Color.White
        muted -> Color(0xFF989EAA)
        else -> CalendarInk
    }
    val outline = if (today && !selected) Modifier.border(1.5.dp, CalendarBlue, CalendarCellShape) else Modifier
    // Keep the full slot tappable, including the space around the colored tile.
    Box(modifier.padding(horizontal = 2.dp, vertical = 3.dp)) {
        Column(
            Modifier.fillMaxWidth().background(if (selected) CalendarBlue else fill, CalendarCellShape)
                .then(outline).heightIn(min = if (caption == null) 36.dp else 42.dp)
                .padding(horizontal = 1.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                number.toString(), color = dayColor, fontWeight = FontWeight.Bold,
                lineHeight = 20.sp, letterSpacing = 0.sp, maxLines = 1,
                autoSize = TextAutoSize.StepBased(10.sp, 15.sp),
            )
            if (caption != null) {
                Text(
                    caption, Modifier.fillMaxWidth(), color = if (selected || lightText) Color.White else Color(0xFF425168),
                    lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp,
                    textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
                    autoSize = TextAutoSize.StepBased(5.sp, 11.sp, .5.sp),
                )
            }
        }
    }
}
