package com.example.blue.feature.accounting

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.blue.feature.common.RecordTabs
import kotlinx.coroutines.launch

@Composable
internal fun AccountingPager(initialPage: Int = 0, content: @Composable (Int) -> Unit) {
    val pager = rememberPagerState(initialPage) { 3 }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().background(BrowseBackground).systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
            content(page)
        }
        RecordTabs(pager.currentPage, BrowseAccent, BrowseMuted, BrowseAccentSoft) { index ->
            scope.launch { pager.animateScrollToPage(index) }
        }
    }
}
