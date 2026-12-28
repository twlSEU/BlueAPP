package com.example.blue.feature.home

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.blue.R
import com.example.blue.core.navigation.AppDestination
import com.example.blue.feature.common.appPressScale
import com.example.blue.ui.theme.BlueTheme
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val HomeCardShape = RoundedCornerShape(16.dp)
private val FeatureCardShape = RoundedCornerShape(20.dp)

@Composable
fun HomeScreen(
    onActionClick: (HomeActionDestination) -> Unit,
    modifier: Modifier = Modifier,
    onFeatureClick: (AppDestination) -> Unit = {},
    metrics: HomeMetrics = HomeMetrics(),
    date: LocalDate = LocalDate.now(),
) {
    HomeScaffold(modifier) { colors, darkTheme ->
        val gap = (maxHeight / 64).coerceIn(8.dp, 13.dp)
        val cardHeight = (maxHeight * 0.13f).coerceIn(76.dp, 96.dp)
        val margin = if (maxWidth < 360.dp) 12.dp else 16.dp
        LazyColumn(
            modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = margin, top = gap * 2.5f - 13.dp, end = margin, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            item(key = "welcome", contentType = "home-introduction") {
                HomeIntroduction(date, colors, Modifier.padding(start = 4.dp, bottom = gap * 1.7f)) {
                    onFeatureClick(AppDestination.Settings)
                }
            }
            items(
                items = homeFeatures,
                key = { it.destination.route },
                contentType = { "home-feature" },
            ) { feature ->
                FeatureCard(
                    feature = feature,
                    metricLabel = metrics.labelFor(feature.destination),
                    colors = colors,
                    darkTheme = darkTheme,
                    minHeight = cardHeight,
                    onActionClick = { onActionClick(feature.primaryAction.destination) },
                    onOverviewClick = {
                        val secondary = feature.directSecondaryAction
                        if (secondary != null) onActionClick(secondary.destination)
                        else onFeatureClick(feature.destination)
                    },
                )
            }
        }
    }
}

@Composable
internal fun HomeScaffold(
    modifier: Modifier = Modifier,
    content: @Composable BoxWithConstraintsScope.(HomeColors, Boolean) -> Unit,
) {
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val colors = remember(darkTheme) { homeColors(darkTheme) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
                .drawWithCache {
                    // Keep the light fixed behind the scrolling cards, including the system bars.
                    fun glow(x: Float, y: Float, span: Float, light: Long, dark: Long): Brush {
                        val tint = Color(if (darkTheme) dark else light)
                        return Brush.radialGradient(
                            colors = listOf(tint, tint.copy(alpha = 0f)),
                            center = Offset(size.width * x, size.height * y),
                            radius = size.minDimension * span,
                        )
                    }
                    val sky = glow(0.03f, 0.01f, 0.63f, 0xFFDDEEFF, 0xFF192D44)
                    val lilac = glow(0.97f, 0.07f, 0.81f, 0xFFE4DAFF, 0xFF2C2448)
                    val blush = glow(0.74f, 0.24f, 0.39f, 0xFFFFEAF6, 0xFF352237)
                    val mint = glow(0.94f, 1.02f, 0.78f, 0xFFD2F9F1, 0xFF113436)
                    onDrawBehind {
                        drawRect(sky)
                        drawRect(lilac)
                        drawRect(blush)
                        drawRect(mint)
                    }
                }
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            content(colors, darkTheme)
        }
    }
}

@Composable
internal fun HomeIconButton(icon: Int, label: String, colors: HomeColors, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Box(
            Modifier.size(40.dp).background(colors.surface, CircleShape)
                .border(0.7.dp, colors.border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), label, Modifier.size(23.dp), colors.body)
        }
    }
}

internal fun Modifier.homeCardBackground(colors: HomeColors, palette: FeaturePalette) =
    clip(HomeCardShape)
        .background(Brush.horizontalGradient(listOf(colors.surface, palette.cardEnd)))
        .border(0.7.dp, colors.border, HomeCardShape)

@Composable
private fun HomeIntroduction(date: LocalDate, colors: HomeColors, modifier: Modifier, onSettings: () -> Unit) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_home_calendar), null, Modifier.size(22.dp), colors.muted)
            Spacer(Modifier.width(7.dp))
            val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.SIMPLIFIED_CHINESE)
            Text(
                "${date.monthValue}月${date.dayOfMonth}日  $weekday",
                Modifier.weight(1f), color = colors.muted, fontSize = 15.5.sp, lineHeight = 22.sp,
                fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp,
            )
            HomeIconButton(R.drawable.ic_home_settings, "设置", colors, onSettings)
        }
        Text(
            "悟已往之不谏",
            Modifier.fillMaxWidth().semantics { heading() },
            color = colors.title, fontWeight = FontWeight.Bold,
            autoSize = TextAutoSize.StepBased(18.sp, 35.sp, 0.5.sp),
            lineHeight = 44.sp, letterSpacing = 0.6.sp, maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "往日暗沉不可追，来日之路光明灿烂",
            style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
            color = colors.muted, fontSize = 15.5.sp, lineHeight = 23.sp,
            letterSpacing = 0.6.sp, fontWeight = FontWeight.Medium,
        )
    }
}

private fun Modifier.featureGlass(colors: HomeColors, palette: FeaturePalette, dark: Boolean): Modifier {
    val edge = Brush.linearGradient(
        0f to Color.White.copy(alpha = if (dark) .22f else .98f),
        .55f to Color.White.copy(alpha = if (dark) .08f else .58f),
        1f to Color.White.copy(alpha = if (dark) .13f else .81f),
    )
    return dropShadow(
        FeatureCardShape,
        Shadow(
            radius = 10.dp, spread = (-1).dp, offset = DpOffset(0.dp, 4.dp),
            color = if (dark) Color(0x29040917) else Color(0x16496393),
        ),
    ).clip(FeatureCardShape).drawWithCache {
        // Let the soft background glow through the card without blurring the text or controls.
        val tint = Brush.horizontalGradient(
            0f to colors.surface.copy(alpha = .82f),
            .45f to colors.surface.copy(alpha = .63f),
            1f to palette.cardEnd.copy(alpha = .84f),
        )
        val sheen = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (dark) .055f else .34f), Color.White.copy(alpha = 0f)),
        )
        onDrawBehind {
            drawRect(tint)
            drawRect(sheen)
        }
    }.border(.85.dp, edge, FeatureCardShape)
}

@Composable
private fun FeatureCard(
    feature: HomeFeature,
    metricLabel: String,
    colors: HomeColors,
    darkTheme: Boolean,
    minHeight: Dp,
    onActionClick: () -> Unit,
    onOverviewClick: () -> Unit,
) {
    val palette = remember(feature.accent, darkTheme) { featurePalette(feature.accent, darkTheme) }
    val interaction = remember { MutableInteractionSource() }
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = minHeight)
            .appPressScale(interaction, pressedScale = 0.99f)
            .featureGlass(colors, palette, darkTheme)
            .clickable(
                interactionSource = interaction, indication = null, role = Role.Button,
                onClickLabel = feature.directSecondaryAction?.title ?: "查看${feature.destination.title}",
                onClick = onOverviewClick,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val compact = maxWidth < 300.dp
        val scale = LocalDensity.current.fontScale
        val separateMetric = maxWidth < 246.dp * scale
        val iconSize = if (compact) 44.dp else 52.dp
        val buttonWidth = (if (compact) 76.dp else 84.dp) * scale.coerceIn(1f, 1.4f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(iconSize).background(palette.iconBackground, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(feature.iconRes), null, Modifier.size(iconSize * 0.65f), palette.accent)
            }
            Spacer(Modifier.width(if (compact) 9.dp else 14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            feature.destination.title,
                            Modifier.semantics { heading() },
                            fontSize = 20.sp, lineHeight = 26.sp, color = colors.title,
                            fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp,
                        )
                        if (!separateMetric) FeatureMetric(metricLabel, colors)
                    }
                    Spacer(Modifier.width(6.dp))
                    FeatureActionButton(
                        label = feature.primaryAction.title,
                        onClick = onActionClick,
                        containerColor = palette.button,
                        contentColor = palette.onButton,
                        modifier = Modifier.width(buttonWidth),
                    )
                }
                if (separateMetric) FeatureMetric(metricLabel, colors)
            }
        }
    }
}

@Composable
private fun FeatureMetric(label: String, colors: HomeColors) {
    Spacer(Modifier.height(3.dp))
    Text(
        label, fontSize = 14.sp, lineHeight = 20.sp, color = colors.muted,
        fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp,
    )
}

@Composable
private fun FeatureActionButton(
    label: String,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    // Keep the full 48 dp touch target around the slimmer visible capsule.
    Box(
        modifier.heightIn(min = 48.dp)
            .appPressScale(interaction, pressedScale = 0.975f)
            .clickable(
                interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            Modifier.fillMaxWidth().background(containerColor, CircleShape)
                .padding(horizontal = 6.dp, vertical = 9.dp),
            color = contentColor, fontWeight = FontWeight.SemiBold,
            autoSize = TextAutoSize.StepBased(10.sp, 15.5.sp, 0.5.sp),
            lineHeight = 22.sp, letterSpacing = 0.5.sp, textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Immutable
internal data class HomeColors(
    val background: Color,
    val surface: Color,
    val title: Color,
    val body: Color,
    val muted: Color,
    val border: Color,
)

private fun homeColors(darkTheme: Boolean): HomeColors = if (darkTheme) {
    HomeColors(
        background = Color(0xFF111722),
        surface = Color(0xFF1B2432),
        title = Color(0xFFF3F5FF),
        body = Color(0xFFD0D8EB),
        muted = Color(0xFFB0BCD4),
        border = Color.White.copy(alpha = 0.09f),
    )
} else {
    HomeColors(
        background = Color(0xFFF5F6FD),
        surface = Color(0xFFFAFAFE),
        title = Color(0xFF0B0E17),
        body = Color(0xFF404962),
        muted = Color(0xFF5F6983),
        border = Color.White.copy(alpha = 0.72f),
    )
}

@Immutable
internal data class FeaturePalette(
    val accent: Color,
    val cardEnd: Color,
    val iconBackground: Color,
    val button: Color,
    val onButton: Color,
)

internal fun featurePalette(accent: FeatureAccent, darkTheme: Boolean): FeaturePalette {
    val light = when (accent) {
        FeatureAccent.PRIMARY -> FeaturePalette(
            Color(0xFF619EFF), Color(0xFFE7F0FF), Color(0xFFE9EFFF), Color(0xFFDFEAFF), Color(0xFF0057D9),
        )
        FeatureAccent.SECONDARY -> FeaturePalette(
            Color(0xFFFF8751), Color(0xFFFFF0F0), Color(0xFFFFECE7), Color(0xFFFFE8E3), Color(0xFFBE3F00),
        )
        FeatureAccent.QUATERNARY -> FeaturePalette(
            Color(0xFFA065FC), Color(0xFFF1EBFD), Color(0xFFF1EBFF), Color(0xFFECE3FF), Color(0xFF6D27DC),
        )
        FeatureAccent.QUINARY -> FeaturePalette(
            Color(0xFF39BFC0), Color(0xFFE3F8FB), Color(0xFFE4F5F4), Color(0xFFD8F3F3), Color(0xFF00736D),
        )
        FeatureAccent.TERTIARY -> FeaturePalette(
            Color(0xFF5EB961), Color(0xFFE9FAF1), Color(0xFFE8F6EC), Color(0xFFE0F7E8), Color(0xFF08742D),
        )
    }
    if (!darkTheme) return light
    val ink = Color.White.copy(alpha = 0.42f).compositeOver(light.accent)
    return FeaturePalette(
        accent = ink,
        cardEnd = light.accent.copy(alpha = 0.12f).compositeOver(Color(0xFF1B2432)),
        iconBackground = light.accent.copy(alpha = 0.14f),
        button = light.accent.copy(alpha = 0.13f),
        onButton = ink,
    )
}

private val HomePreviewMetrics = HomeMetrics(
    diaryMonthCount = 1,
    accountingMonthCount = 104,
    sleepMonthCount = 26,
    timeEventCount = 1,
    recordTypeCount = 1,
)
private val HomePreviewDate = LocalDate.of(2026, 12, 27)

@Preview(name = "首页 · 设计稿", showBackground = true, widthDp = 390, heightDp = 686, locale = "zh-rCN")
@Preview(name = "首页 · 浅色", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Preview(name = "首页 · 窄屏", showBackground = true, showSystemUi = true, widthDp = 320, heightDp = 740, locale = "zh-rCN")
@Preview(name = "首页 · 手机", showBackground = true, showSystemUi = true, widthDp = 360, heightDp = 800, fontScale = 1.15f, locale = "zh-rCN")
@Preview(name = "首页 · 窄屏大字体", showBackground = true, showSystemUi = true, widthDp = 320, heightDp = 740, fontScale = 1.5f, locale = "zh-rCN")
@Preview(name = "首页 · 大字体", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 844, fontScale = 1.5f, locale = "zh-rCN")
@Preview(name = "首页 · 平板", showBackground = true, showSystemUi = true, widthDp = 800, heightDp = 1100, locale = "zh-rCN")
@Composable
private fun HomeScreenPreview() {
    BlueTheme(darkTheme = false) {
        HomeScreen(onActionClick = {}, metrics = HomePreviewMetrics, date = HomePreviewDate)
    }
}

@Preview(name = "首页 · 窄屏极大字体长日期", showBackground = true, showSystemUi = true, widthDp = 320, heightDp = 800, fontScale = 2f, locale = "zh-rCN")
@Composable
private fun HomeScreenLargeDatePreview() {
    BlueTheme(darkTheme = false) {
        HomeScreen(onActionClick = {}, metrics = HomePreviewMetrics, date = LocalDate.of(2026, 12, 31))
    }
}

@Preview(
    name = "首页 · 深色",
    showBackground = true,
    showSystemUi = true,
    widthDp = 390,
    heightDp = 844,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    locale = "zh-rCN",
)
@Composable
private fun HomeScreenDarkPreview() {
    BlueTheme(darkTheme = true) {
        HomeScreen(onActionClick = {}, metrics = HomePreviewMetrics, date = HomePreviewDate)
    }
}
