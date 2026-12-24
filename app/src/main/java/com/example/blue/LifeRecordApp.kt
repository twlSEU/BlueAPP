package com.example.blue

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.rememberNavController
import com.example.blue.core.navigation.LifeRecordNavHost

@Composable
fun LifeRecordApp(
    modifier: Modifier = Modifier,
    paymentRequests: kotlinx.coroutines.flow.Flow<String> = kotlinx.coroutines.flow.emptyFlow(),
) {
    val navController = rememberNavController()
    val application = LocalContext.current.applicationContext as LifeRecordApplication
    val container = application.container

    LaunchedEffect(container) {
        // Default accounting categories are not needed to draw home. Starting this work
        // after the first frame avoids competing with cold-start composition and drawing.
        withFrameNanos { }
        container.initialize()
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
}
