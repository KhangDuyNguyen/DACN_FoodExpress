package vn.hutech.foodexpress.customer.navigation

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import vn.hutech.foodexpress.core.notification.InboxScreen
import vn.hutech.foodexpress.core.notification.InboxSystemNotifications
import vn.hutech.foodexpress.customer.auth.ui.LoginScreen
import vn.hutech.foodexpress.customer.auth.ui.RegisterScreen
import vn.hutech.foodexpress.customer.common.LoadingBox
import vn.hutech.foodexpress.customer.notification.CustomerNotificationViewModel
import vn.hutech.foodexpress.customer.notification.customerOrderId
import vn.hutech.foodexpress.customer.orders.ui.MyOrdersScreen
import vn.hutech.foodexpress.customer.restaurants.ui.detail.RestaurantDetailScreen
import vn.hutech.foodexpress.customer.restaurants.ui.list.RestaurantListScreen
import vn.hutech.foodexpress.customer.tracking.CustomerOrderTracking

private const val RESTAURANT_LIST_ROUTE = "restaurants"
private const val RESTAURANT_DETAIL_ROUTE = "restaurants/{restaurantId}"
private const val MY_ORDERS_ROUTE = "orders"
private const val NOTIFICATIONS_ROUTE = "notifications"
private const val TRACKING_ROUTE = "orders/{orderId}/tracking"
private const val LOGIN_ROUTE = "login?next={next}"
private const val REGISTER_ROUTE = "register?next={next}"

private fun trackingRoute(orderId: Long) = "orders/$orderId/tracking"
private fun loginRoute(next: String) = "login?next=" + Uri.encode(next)
private fun registerRoute(next: String) = "register?next=" + Uri.encode(next)

/** Mo man can dang nhap: chua co token thi qua man dang nhap, dang nhap xong quay lai [route]. */
private fun NavController.openAuthed(route: String, token: String?) {
    if (token.isNullOrBlank()) navigate(loginRoute(route)) else navigate(route) { launchSingleTop = true }
}

/** Dang nhap/dang ky xong: bo cac man xac thuc khoi back stack roi mo man dich (neu co). */
private fun NavController.finishAuth(next: String) {
    popBackStack(LOGIN_ROUTE, inclusive = true)
    if (next.isNotBlank()) navigate(next) { launchSingleTop = true }
}

/** Boc man can dang nhap: dang xuat hoac het phien khi dang mo man thi chuyen qua dang nhap. */
@Composable
private fun RequireLogin(
    token: String?,
    route: String,
    navController: NavController,
    content: @Composable () -> Unit,
) {
    if (token.isNullOrBlank()) {
        LaunchedEffect(Unit) {
            navController.navigate(loginRoute(route)) { popUpTo(route) { inclusive = true } }
        }
        LoadingBox()
    } else {
        content()
    }
}

@Composable
fun CustomerAppNavigation(
    accessTokens: StateFlow<String?>? = null,
    inboxClick: StateFlow<Long?>? = null,
    onConsumeClick: () -> Unit = {},
    onOpenOrder: ((Long) -> Unit)? = null,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val tokens = accessTokens ?: remember { MutableStateFlow<String?>(null) }
    val notification: CustomerNotificationViewModel = viewModel()
    val inbox by notification.inbox.state.collectAsStateWithLifecycle()
    val clickedId = inboxClick?.collectAsStateWithLifecycle()?.value
    val token by tokens.collectAsStateWithLifecycle()
    val openOrder: (Long) -> Unit = onOpenOrder ?: { id -> navController.navigate(trackingRoute(id)) { launchSingleTop = true } }
    val requestPush = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    DisposableEffect(tokens, notification) {
        notification.connect(tokens)
        onDispose { notification.connect(null) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { notification.inbox.refresh() }
    LaunchedEffect(clickedId, token) {
        if (clickedId != null) {
            if (!token.isNullOrBlank()) {
                navController.navigate(NOTIFICATIONS_ROUTE) { launchSingleTop = true }
                notification.tap(clickedId) { order -> openOrder(order) }
            }
            onConsumeClick()
        }
    }

    NavHost(
        navController = navController,
        startDestination = RESTAURANT_LIST_ROUTE,
    ) {
        // Man 1: Danh sach quan (xem khong can dang nhap)
        composable(RESTAURANT_LIST_ROUTE) {
            RestaurantListScreen(
                onRestaurantClick = { restaurantId -> navController.navigate("restaurants/$restaurantId") },
                onOrdersClick = { navController.openAuthed(MY_ORDERS_ROUTE, token) },
                unreadNotifications = inbox.unreadCount,
                onNotificationsClick = { navController.openAuthed(NOTIFICATIONS_ROUTE, token) },
            )
        }

        // Man 2: Chi tiet quan + menu
        composable(
            route = RESTAURANT_DETAIL_ROUTE,
            arguments = listOf(navArgument("restaurantId") { type = NavType.LongType }),
        ) {
            RestaurantDetailScreen(onBack = { navController.popBackStack() })
        }

        // Dang nhap / dang ky
        composable(LOGIN_ROUTE, arguments = listOf(navArgument("next") { type = NavType.StringType; defaultValue = "" })) { entry ->
            val next = entry.arguments?.getString("next").orEmpty()
            LoginScreen(
                onBack = { navController.popBackStack() },
                onLoggedIn = { navController.finishAuth(next) },
                onRegister = { navController.navigate(registerRoute(next)) },
            )
        }
        composable(REGISTER_ROUTE, arguments = listOf(navArgument("next") { type = NavType.StringType; defaultValue = "" })) { entry ->
            val next = entry.arguments?.getString("next").orEmpty()
            RegisterScreen(
                onBack = { navController.popBackStack() },
                onRegistered = { navController.finishAuth(next) },
            )
        }

        // Man 3: Lich su don + danh gia
        composable(MY_ORDERS_ROUTE) {
            RequireLogin(token, MY_ORDERS_ROUTE, navController) {
                MyOrdersScreen(onBack = { navController.popBackStack() }, onOpenOrder = openOrder)
            }
        }

        // Theo doi don tren ban do (VietMap) + tien trinh
        composable(TRACKING_ROUTE, arguments = listOf(navArgument("orderId") { type = NavType.LongType })) { entry ->
            val orderId = entry.arguments?.getLong("orderId") ?: 0L
            CustomerOrderTracking(
                orderId = orderId,
                accessTokens = tokens,
                onBack = { navController.popBackStack() },
                onSignIn = { navController.navigate(loginRoute(trackingRoute(orderId))) },
            )
        }

        composable(NOTIFICATIONS_ROUTE) {
            RequireLogin(token, NOTIFICATIONS_ROUTE, navController) {
                LaunchedEffect(Unit) { notification.inbox.refresh() }
                InboxScreen(inbox, Color(0xFFDF490F),
                    onBack = { navController.popBackStack() }, onFilter = notification.inbox::filter,
                    onRetry = notification.inbox::refresh, onMore = notification.inbox::more,
                    onOpen = { id -> notification.inbox.open(id) { item, _ -> customerOrderId(item)?.let(openOrder) } },
                    onRequestPush = if (token != null && notification.pushConfigured && Build.VERSION.SDK_INT >= 33 &&
                        !InboxSystemNotifications.canPost(context)) ({ requestPush.launch(Manifest.permission.POST_NOTIFICATIONS) }) else null)
            }
        }
    }
}
