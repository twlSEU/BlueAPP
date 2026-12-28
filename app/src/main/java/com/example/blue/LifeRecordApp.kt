package com.example.blue

import androidx.compose.runtime.Composable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.rememberNavController
import com.example.blue.core.navigation.LifeRecordNavHost
import com.example.blue.core.navigation.nightlyRoute
import com.example.blue.feature.reminder.NightlyAction

@Composable
internal fun LifeRecordApp(
    modifier: Modifier = Modifier,
    nightlyRequests: kotlinx.coroutines.flow.Flow<NightlyAction> = kotlinx.coroutines.flow.emptyFlow(),
    paymentRequests: kotlinx.coroutines.flow.Flow<String> = kotlinx.coroutines.flow.emptyFlow(),
    recordRequests: kotlinx.coroutines.flow.Flow<String> = kotlinx.coroutines.flow.emptyFlow(),
) {
    val navController = rememberNavController()
    val application = LocalContext.current.applicationContext as LifeRecordApplication
    val container = application.container

    LaunchedEffect(navController, recordRequests) {
        recordRequests.collect { id ->
            val args = navController.currentBackStackEntry?.arguments
            if (args?.getString("typeId") != id || args.getString("recordId") != "new") {
                navController.navigate("records/$id/entry/new")
            }
        }
    }
    LaunchedEffect(navController, nightlyRequests) {
        nightlyRequests.collect { action ->
            navController.navigate(action.nightlyRoute()) { launchSingleTop = true }
        }
    }
    LaunchedEffect(navController, paymentRequests) {
        paymentRequests.collect { id ->
            val route = if (id == com.example.blue.feature.payment.TEST_ID) "payments" else "payments/edit/$id"
            if (navController.currentBackStackEntry?.arguments?.getString("paymentId") != id) {
                navController.navigate(route) { launchSingleTop = route == "payments" }
            }
        }
    }
    LifeRecordNavHost(
        navController = navController,
        container = container,
        modifier = modifier,
    )
    val accounts = container.accountRepository
    val notices by remember(accounts) {
        accounts.observeCategoryNotices()
    }.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    if (notices.isNotEmpty()) {
        val names = notices
        val dismiss: () -> Unit = { scope.launch { accounts.dismissCategoryNotices(names) } }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text("分类已更新") },
            text = { Text("自定义分类「${names.joinToString("」「")}」已合并到同名系统默认分类。原有账目和金额均已保留。") },
            confirmButton = { TextButton(onClick = dismiss) { Text("知道了") } },
        )
    }
}
