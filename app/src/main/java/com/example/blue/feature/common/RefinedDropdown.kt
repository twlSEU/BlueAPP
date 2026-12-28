package com.example.blue.feature.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R

private val MenuShape = RoundedCornerShape(21.dp)
private val MenuBorder = BorderStroke(.75.dp, Color(0xFFE7EDF6))
private val MenuSurface = Color(0xFCFCFDFF)
private val MenuAccent = Color(0xFF0066D6)
private val MenuElevation = 5.dp

@Composable
internal fun RefinedDropdown(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded, onDismissRequest = onDismissRequest,
        modifier = modifier.widthIn(min = 156.dp, max = 280.dp),
        shape = MenuShape, containerColor = MenuSurface, border = MenuBorder,
        tonalElevation = 0.dp, shadowElevation = MenuElevation, content = content,
    )
}

// The diary year list is lazy and needs a bounded surface outside the scrolling menu.
@Composable
internal fun RefinedDropdownPanel(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(modifier, shape = MenuShape, color = MenuSurface, border = MenuBorder,
        shadowElevation = MenuElevation, content = content)
}

@Composable
internal fun RefinedMenuItem(
    label: String,
    selected: Boolean? = null,
    icon: Int? = null,
    iconTint: Color? = null,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val active = selected == true
    val ink = when {
        destructive -> Color(0xFFCE3039)
        active -> MenuAccent
        else -> Color(0xFF171D28)
    }
    val action = if (selected == null) Modifier.clickable(role = Role.Button, onClick = onClick)
        else Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Color(0xFFE9F2FF) else Color.Transparent)
            .then(action).heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) {
            val painter = painterResource(icon)
            if (iconTint == null) {
                Image(painter, null, Modifier.size(28.dp))
            } else {
                Box(Modifier.size(30.dp).background(iconTint.copy(alpha = .09f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(painter, null, Modifier.size(19.dp), iconTint)
                }
            }
        }
        Text(label, Modifier.weight(1f), color = ink, fontSize = 16.sp, lineHeight = 22.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (selected != null) {
            if (active) Icon(painterResource(R.drawable.ic_browse_check), null, Modifier.size(20.dp), MenuAccent)
            else Spacer(Modifier.width(20.dp))
        }
    }
}

@Composable
internal fun RefinedMenuDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 19.dp, vertical = 4.dp), .5.dp, Color(0xFFDDE3ED))
}
