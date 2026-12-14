package vn.hutech.foodexpress.driver.navigation

import androidx.compose.runtime.Composable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import vn.hutech.foodexpress.driver.ui.auth.DriverAuthPhase
import vn.hutech.foodexpress.driver.ui.auth.DriverAuthUiState
import vn.hutech.foodexpress.driver.ui.auth.DriverAuthViewModel
import vn.hutech.foodexpress.driver.ui.auth.DriverLoginScreen
import vn.hutech.foodexpress.driver.ui.auth.DriverRegisterIntroScreen
import vn.hutech.foodexpress.driver.ui.auth.DriverRegisterScreen
import vn.hutech.foodexpress.driver.ui.auth.DriverRegisterSuccessScreen
import vn.hutech.foodexpress.driver.ui.auth.DriverRegisterViewModel
import vn.hutech.foodexpress.driver.ui.auth.DriverSessionScreen
import vn.hutech.foodexpress.driver.ui.profile.DriverProfileScreen
import vn.hutech.foodexpress.driver.ui.profile.DriverProfileViewModel
import vn.hutech.foodexpress.driver.ui.dashboard.DriverDashboardViewModel
import vn.hutech.foodexpress.driver.ui.dashboard.DriverDashboardUiState
import vn.hutech.foodexpress.driver.ui.dashboard.DriverOrderKnowledge
import vn.hutech.foodexpress.driver.ui.offer.DriverOffersViewModel
import vn.hutech.foodexpress.driver.ui.offer.DriverOffersUiState
import vn.hutech.foodexpress.driver.ui.offer.DriverOfferDialog
import vn.hutech.foodexpress.driver.ui.offer.DriverOfferStatusCard
import vn.hutech.foodexpress.driver.ui.offer.DriverRejectedOfferNotice
import vn.hutech.foodexpress.driver.ui.offer.DriverOfferPhase
import vn.hutech.foodexpress.driver.ui.order.DriverCurrentOrderViewModel
import vn.hutech.foodexpress.driver.ui.order.DriverCurrentOrderCard
import vn.hutech.foodexpress.driver.ui.order.DriverDeliveryRecoveryAction
import vn.hutech.foodexpress.driver.ui.order.DriverCurrentOrderUiState
import vn.hutech.foodexpress.driver.ui.order.DriverOrderDetailScreen
import vn.hutech.foodexpress.driver.ui.order.GoogleMapsDirections
import vn.hutech.foodexpress.driver.ui.order.forDriver
import vn.hutech.foodexpress.driver.ui.order.presentation
import vn.hutech.foodexpress.driver.ui.report.*
import vn.hutech.foodexpress.driver.ui.dashboard.DriverDashboardNavigation
import vn.hutech.foodexpress.driver.data.offer.OfferAction
import vn.hutech.foodexpress.driver.data.location.DriverDeliveryLocationEffect
import vn.hutech.foodexpress.driver.data.location.DriverDeliveryLocationService
import vn.hutech.foodexpress.driver.ui.onboarding.DriverOnboardingScreen
import vn.hutech.foodexpress.driver.ui.onboarding.DriverPermissionIntroScreen
import vn.hutech.foodexpress.driver.ui.onboarding.DriverSplashScreen
import vn.hutech.foodexpress.driver.ui.onboarding.IncomeOnboardingPage
import vn.hutech.foodexpress.driver.ui.onboarding.NavigationOnboardingPage
import vn.hutech.foodexpress.driver.ui.onboarding.OrdersOnboardingPage
import kotlinx.coroutines.flow.StateFlow
import vn.hutech.foodexpress.core.notification.InboxScreen
import vn.hutech.foodexpress.core.notification.InboxSystemNotifications
import vn.hutech.foodexpress.driver.notification.DriverNotificationViewModel

private const val SPLASH_ROUTE = "splash"
private const val ONBOARDING_ORDERS_ROUTE = "onboarding-orders"
private const val ONBOARDING_NAVIGATION_ROUTE = "onboarding-navigation"
private const val ONBOARDING_INCOME_ROUTE = "onboarding-income"
private const val PERMISSION_INTRO_ROUTE = "permission-intro"
private const val LOGIN_ROUTE = "login"
private const val SESSION_ROUTE = "driver-session"
private const val NOTIFICATIONS_ROUTE = "driver-notifications"
private const val PROFILE_ROUTE = "driver-profile"
private const val ORDER_DETAIL_ROUTE = "driver-order-detail"
private const val EARNINGS_ROUTE = "driver-earnings"
private const val EARNING_DETAIL_ROUTE = "driver-earning-detail"
private const val ORDERS_ROUTE = "driver-orders"
private const val HISTORY_DETAIL_ROUTE = "driver-history-detail"
private val REPORT_ROUTES = setOf(EARNINGS_ROUTE, EARNING_DETAIL_ROUTE, ORDERS_ROUTE, HISTORY_DETAIL_ROUTE)
private const val REGISTER_INTRO_ROUTE = "register-intro"
private const val REGISTER_ACCOUNT_ROUTE = "register-account"
private const val REGISTER_VEHICLE_ROUTE = "register-vehicle"
private const val REGISTER_SUCCESS_ROUTE = "register-success"
private val REGISTER_ROUTES = setOf(REGISTER_INTRO_ROUTE, REGISTER_ACCOUNT_ROUTE, REGISTER_VEHICLE_ROUTE, REGISTER_SUCCESS_ROUTE)

// Presentation only. Never infer OFF from a switch snapshot or an unverified/error response.
internal fun confirmedOfflineForCurrentOrder(
    session: DriverAuthUiState,
    dashboard: DriverDashboardUiState,
    current: DriverCurrentOrderUiState,
    offers: DriverOffersUiState,
): Boolean = session.phase == DriverAuthPhase.AUTHENTICATED && !session.loading &&
    session.user?.id?.let { it > 0 && current.ownerId == it } == true &&
    current.verified && !current.loading && !current.sessionExpired && current.error == null && current.order == null &&
    dashboard.profile?.isOnline == false && dashboard.orderKnowledge == DriverOrderKnowledge.IDLE &&
    !dashboard.loading && !dashboard.saving && !dashboard.enablingOnline && !dashboard.statusUnknown &&
    !dashboard.sessionExpired && !dashboard.messageIsError && !dashboard.offlineConflict && !dashboard.acceptPending &&
    offers.pending == null && offers.acceptedOrderId == null && !offers.sending && !offers.sessionExpired

@Composable
fun DriverAppNavigation(notificationClick: StateFlow<Long?>? = null, onConsumeClick: () -> Unit = {}) {
    val navController = rememberNavController()
    val context = LocalContext.current
    // Activity owner supplies Hilt's default factory; no extra Hilt Navigation dependency.
    val auth: DriverAuthViewModel = viewModel()
    val state by auth.state.collectAsStateWithLifecycle()
    val notification: DriverNotificationViewModel = viewModel()
    val inbox by notification.inbox.state.collectAsStateWithLifecycle()
    val notice by notification.notice.collectAsStateWithLifecycle()
    val clickedId = notificationClick?.collectAsStateWithLifecycle()?.value
    val pushPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val register: DriverRegisterViewModel = viewModel()
    val registration by register.state.collectAsStateWithLifecycle()
    val profile: DriverProfileViewModel = viewModel()
    val profileState by profile.state.collectAsStateWithLifecycle()
    val avatarState by profile.avatar.collectAsStateWithLifecycle()
    val visibleAvatar = avatarState.visibleFor(state.user?.id, state.phase == DriverAuthPhase.AUTHENTICATED)
    val dashboard: DriverDashboardViewModel = viewModel()
    val dashboardState by dashboard.state.collectAsStateWithLifecycle()
    val offers: DriverOffersViewModel = viewModel()
    val offerState by offers.state.collectAsStateWithLifecycle()
    val orders: DriverCurrentOrderViewModel = viewModel()
    val details: vn.hutech.foodexpress.driver.ui.order.DriverOrderDetailsViewModel = viewModel()
    val orderState by orders.state.collectAsStateWithLifecycle()
    val reports: DriverReportsViewModel = viewModel()
    val reportState by reports.state.collectAsStateWithLifecycle()
    val reportOfferContent: (@Composable () -> Unit)? = if (state.phase == DriverAuthPhase.AUTHENTICATED &&
        offerState.acceptedOrderId == null && offerState.offer == null && offerState.message != null && offerState.phase != DriverOfferPhase.REJECTED)
        { { DriverOfferStatusCard(offerState, offers::retryPending, offers::refresh) } } else null
    var foreground by androidx.compose.runtime.remember { mutableStateOf(false) }
    DriverDeliveryLocationEffect(state, dashboardState, foreground)
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var rejectOrigin by androidx.compose.runtime.remember(state.user?.id) { mutableStateOf<String?>(null) }
    var profileSessionNotice by rememberSaveable { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    // Read live VM values at lifecycle/logout boundaries, not the last rendered frame.
    val syncDeliveryKnowledge: () -> Unit = {
        val session = auth.state.value
        session.user?.id?.takeIf { session.phase == DriverAuthPhase.AUTHENTICATED }?.let { id ->
            val current = orders.state.value
            val decision = offers.state.value
            val knowledge = when {
                current.ownerId != id || !current.verified -> DriverOrderKnowledge.UNKNOWN
                current.order != null -> DriverOrderKnowledge.ACTIVE
                else -> DriverOrderKnowledge.IDLE
            }
            dashboard.updateDeliveryKnowledge(id, knowledge,
                decision.pending?.action == OfferAction.ACCEPT || decision.acceptedOrderId != null, current.order?.status)
        }
    }
    val logout: () -> Unit = {
        notification.authenticated(false)
        DriverDeliveryLocationService.stop(context)
        syncDeliveryKnowledge()
        dashboard.clear() // Capture the old owner's policy/JWT before clearing other state.
        profile.endAvatarSession()
        reports.clear(); orders.clear(); offers.clear(); auth.logout()
    }

    DisposableEffect(orders, offers) {
        orders.connectOffers(offers)
        onDispose { }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) { notification.foreground(true); foreground = true; orders.setForeground(true); syncDeliveryKnowledge(); dashboard.setForeground(true); offers.setForeground(true) }
            if (event == Lifecycle.Event.ON_STOP) { notification.foreground(false); syncDeliveryKnowledge(); foreground = false; orders.setForeground(false); dashboard.setForeground(false); offers.setForeground(false) }
            if (event == Lifecycle.Event.ON_START) reports.setForeground(true)
            if (event == Lifecycle.Event.ON_STOP) reports.setForeground(false)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        dashboard.setForeground(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        foreground = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        offers.setForeground(foreground)
        orders.setForeground(foreground)
        reports.setForeground(foreground)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            syncDeliveryKnowledge()
            dashboard.setForeground(false)
            foreground = false
            offers.setForeground(false)
            orders.setForeground(false)
            reports.setForeground(false)
        }
    }

    LaunchedEffect(foreground) { notification.foreground(foreground) }
    DisposableEffect(notification) { onDispose { notification.foreground(false) } }
    LaunchedEffect(state.phase) { notification.authenticated(state.phase == DriverAuthPhase.AUTHENTICATED) }
    LaunchedEffect(notification, offers) { notification.offerSignal.collect { offers.refresh() } }
    LaunchedEffect(notification) {
        notification.openVerifiedOffer.collect {
            if (auth.state.value.phase == DriverAuthPhase.AUTHENTICATED) {
                if (!navController.popBackStack(SESSION_ROUTE, false)) {
                    navController.navigate(SESSION_ROUTE) { launchSingleTop = true }
                }
            }
        }
    }
    LaunchedEffect(clickedId, state.phase) {
        if (clickedId != null && state.phase == DriverAuthPhase.AUTHENTICATED) {
            navController.navigate(NOTIFICATIONS_ROUTE) { launchSingleTop = true }
            notification.tap(clickedId)
            onConsumeClick()
        } else if (clickedId != null && state.phase == DriverAuthPhase.SIGNED_OUT) onConsumeClick()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { auth.onResume() }

    LaunchedEffect(state.phase, state.user?.id) {
        when (state.phase) {
            DriverAuthPhase.AUTHENTICATED -> state.user?.id?.let { profile.activateAvatarSession(it); offers.activateSession(it); orders.activateSession(it); dashboard.activateSession(it); reports.activateSession(it); syncDeliveryKnowledge() }
            DriverAuthPhase.SIGNED_OUT -> { profile.endAvatarSession(); dashboard.clear(); orders.clear(); offers.clear(); reports.clear() }
            else -> { profile.pauseAvatarVerification(); dashboard.pauseSessionVerification(); orders.pauseSessionVerification(); offers.pauseSessionVerification(); reports.pauseSessionVerification() }
        }
    }

    LaunchedEffect(state.phase, state.user?.id, orderState.ownerId, orderState.verified, orderState.order?.orderId, orderState.order?.status,
        offerState.pending, offerState.acceptedOrderId) { syncDeliveryKnowledge() }

    LaunchedEffect(dashboardState.offlineConflict) {
        if (dashboardState.offlineConflict) orders.refresh()
    }

    LaunchedEffect(dashboardState.profile?.isOnline, dashboardState.profile?.status, dashboardState.statusUnknown,
        dashboardState.saving, dashboardState.loading, dashboardState.orderKnowledge,
        dashboardState.acceptPending, dashboardState.offlineConflict) {
        offers.setOnline(dashboardState.profile?.isOnline == true && dashboardState.profile?.status == "APPROVED"
            && !dashboardState.statusUnknown && !dashboardState.saving && !dashboardState.loading
            && dashboardState.orderKnowledge == DriverOrderKnowledge.IDLE && !dashboardState.acceptPending
            && !dashboardState.offlineConflict)
    }
    LaunchedEffect(offerState.sessionExpired, orderState.sessionExpired) {
        if (offerState.sessionExpired || orderState.sessionExpired) auth.checkSession()
    }
    LaunchedEffect(reportState.sessionExpired) { if (reportState.sessionExpired) auth.checkSession() }
    LaunchedEffect(currentRoute) {
        reports.show(when (currentRoute) { EARNINGS_ROUTE -> DriverReportsPage.EARNINGS; ORDERS_ROUTE -> DriverReportsPage.ORDERS; else -> DriverReportsPage.NONE })
    }
    LaunchedEffect(orderState.completion?.orderId) {
        if (orderState.completion != null) reports.invalidateAfterDelivery()
    }

    LaunchedEffect(currentRoute, state.phase) {
        if (currentRoute == PROFILE_ROUTE && state.phase == DriverAuthPhase.AUTHENTICATED) profile.load()
        else profile.clear()
        if (currentRoute == SESSION_ROUTE && state.phase == DriverAuthPhase.AUTHENTICATED) dashboard.load()
    }
    LaunchedEffect(profileState.sessionExpired, dashboardState.sessionExpired) {
        if (profileState.sessionExpired || dashboardState.sessionExpired) {
            profileSessionNotice = "Phiên đăng nhập không còn hợp lệ. Vui lòng đăng nhập lại."
            logout()
        }
    }
    LaunchedEffect(state.phase) {
        if (state.phase == DriverAuthPhase.AUTHENTICATED) profileSessionNotice = null
    }

    LaunchedEffect(registration.registered, registration.errorStep, currentRoute) {
        when {
            currentRoute == REGISTER_VEHICLE_ROUTE && registration.registered -> {
                navController.navigate(REGISTER_SUCCESS_ROUTE) {
                    popUpTo(REGISTER_INTRO_ROUTE) { inclusive = true }
                    launchSingleTop = true
                }
            }
            currentRoute == REGISTER_VEHICLE_ROUTE && (registration.errorStep == 1 || !register.hasValidAccount()) -> {
                if (!navController.popBackStack(REGISTER_ACCOUNT_ROUTE, false)) {
                    navController.navigate(REGISTER_ACCOUNT_ROUTE) {
                        popUpTo(REGISTER_VEHICLE_ROUTE) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            currentRoute == REGISTER_SUCCESS_ROUTE && !registration.registered -> navController.finishRegistration()
            currentRoute != null && currentRoute !in REGISTER_ROUTES -> register.reset()
        }
    }

    LaunchedEffect(state.phase, currentRoute) {
        val destination = when {
            currentRoute == LOGIN_ROUTE && state.phase == DriverAuthPhase.AUTHENTICATED -> SESSION_ROUTE
            (currentRoute in setOf(SESSION_ROUTE, PROFILE_ROUTE, ORDER_DETAIL_ROUTE, NOTIFICATIONS_ROUTE) || currentRoute in REPORT_ROUTES) &&
                state.phase == DriverAuthPhase.SIGNED_OUT -> LOGIN_ROUTE
            else -> null
        }
        if (destination != null) {
            navController.navigate(destination) {
                popUpTo(navController.graph.id)
                launchSingleTop = true
            }
        }
    }

    DriverReportsSystemBars(currentRoute in REPORT_ROUTES, backStackEntry?.lifecycle)
    NavHost(
        navController = navController,
        startDestination = SPLASH_ROUTE,
    ) {
        composable(SPLASH_ROUTE) {
            DriverSplashScreen(
                onFinished = {
                    val destination = when {
                        state.phase != DriverAuthPhase.SIGNED_OUT -> SESSION_ROUTE
                        state.skipOnboarding -> LOGIN_ROUTE
                        else -> ONBOARDING_ORDERS_ROUTE
                    }
                    navController.navigate(destination) {
                        popUpTo(SPLASH_ROUTE) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(ONBOARDING_ORDERS_ROUTE) {
            DriverOnboardingScreen(
                page = OrdersOnboardingPage,
                onSkip = { navController.navigateToPermissionIntro() },
                onBack = null,
                onContinue = {
                    navController.navigate(ONBOARDING_NAVIGATION_ROUTE) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(ONBOARDING_NAVIGATION_ROUTE) {
            DriverOnboardingScreen(
                page = NavigationOnboardingPage,
                onSkip = { navController.navigateToPermissionIntro() },
                onBack = { navController.popBackStack() },
                onContinue = {
                    navController.navigate(ONBOARDING_INCOME_ROUTE) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(ONBOARDING_INCOME_ROUTE) {
            DriverOnboardingScreen(
                page = IncomeOnboardingPage,
                onSkip = { navController.navigateToPermissionIntro() },
                onBack = { navController.popBackStack() },
                onContinue = { navController.navigateToPermissionIntro() },
            )
        }
        composable(PERMISSION_INTRO_ROUTE) {
            DriverPermissionIntroScreen(
                onAgree = { navController.navigateToLogin() },
                onLater = { navController.navigateToLogin() },
            )
        }
        composable(LOGIN_ROUTE) {
            DriverLoginScreen(state = state.copy(message = state.message ?: profileSessionNotice),
                onLogin = { identifier, password, remember ->
                    profileSessionNotice = null
                    auth.login(identifier, password, remember)
                },
                onInputChanged = { profileSessionNotice = null; auth.clearInputErrors() },
                onRegister = {
                    register.reset()
                    navController.navigate(REGISTER_INTRO_ROUTE) { launchSingleTop = true }
                })
        }
        composable(REGISTER_INTRO_ROUTE) {
            DriverRegisterIntroScreen(
                onBegin = { navController.navigate(REGISTER_ACCOUNT_ROUTE) { launchSingleTop = true } },
                onLogin = { navController.finishRegistration() },
            )
        }
        composable(REGISTER_ACCOUNT_ROUTE) {
            DriverRegisterScreen(step = 1, state = registration, onChange = register::update, onVehicle = register::selectVehicle,
                onBack = { navController.popBackStack() },
                onNext = { if (register.continueToVehicle()) navController.navigate(REGISTER_VEHICLE_ROUTE) { launchSingleTop = true } },
                onSubmit = register::submit)
        }
        composable(REGISTER_VEHICLE_ROUTE) {
            DriverRegisterScreen(step = 2, state = registration, onChange = register::update, onVehicle = register::selectVehicle,
                onBack = { navController.popBackStack() }, onNext = {}, onSubmit = register::submit)
        }
        composable(REGISTER_SUCCESS_ROUTE) {
            if (registration.registered) DriverRegisterSuccessScreen(onLogin = { navController.finishRegistration() })
        }
        composable(
            SESSION_ROUTE,
            enterTransition = { if (initialState.destination.route == PROFILE_ROUTE) EnterTransition.None else null },
            exitTransition = { if (targetState.destination.route == PROFILE_ROUTE) ExitTransition.None else null },
            popEnterTransition = { if (initialState.destination.route == PROFILE_ROUTE) EnterTransition.None else null },
            popExitTransition = { if (targetState.destination.route == PROFILE_ROUTE) ExitTransition.None else null },
        ) {
            DriverSessionScreen(state = state, onRetry = auth::checkSession, onLogout = logout,
                onProfile = { navController.navigate(PROFILE_ROUTE) { launchSingleTop = true } },
                avatarState = visibleAvatar,
                orderReadNotice = orderState.forDriver(state.user?.id?.takeIf { state.phase == DriverAuthPhase.AUTHENTICATED }).presentation(),
                dashboardState = dashboardState, onDashboardRetry = { dashboard.load(); orders.refresh() },
                onReceivingOrders = dashboard::changeReceivingOrders, onGpsRetry = dashboard::refreshGps,
                offerContent = { if (offerState.acceptedOrderId == null) DriverOfferStatusCard(offerState, offers::retryPending, offers::refresh) },
                currentOrderContent = {
                    val visible = orderState.forDriver(state.user?.id?.takeIf { state.phase == DriverAuthPhase.AUTHENTICATED })
                    DriverDeliveryRecoveryAction(orderState, state.user?.id?.takeIf { state.phase == DriverAuthPhase.AUTHENTICATED }) {
                        val session = auth.state.value
                        val current = orders.state.value.forDriver(session.user?.id?.takeIf { session.phase == DriverAuthPhase.AUTHENTICATED })
                        if (current.deliveryPending != null || current.completion != null)
                            navController.navigate(ORDER_DETAIL_ROUTE) { launchSingleTop = true }
                    }
                    DriverCurrentOrderCard(if (offerState.pending?.action == OfferAction.ACCEPT && visible.order == null)
                        visible.copy(verified = false, error = "Kết quả Nhận đơn vẫn cần được xác minh bằng đúng thao tác trước đó.")
                        else visible, orders::refresh, onOpenDetails = {
                            val session = auth.state.value
                            val current = orders.state.value.forDriver(session.user?.id?.takeIf { session.phase == DriverAuthPhase.AUTHENTICATED })
                            if (current.verified && current.order != null && current.error == null)
                                navController.navigate(ORDER_DETAIL_ROUTE) { launchSingleTop = true }
                        }, receivingOrdersOfflineConfirmed = confirmedOfflineForCurrentOrder(state, dashboardState, visible, offerState))
                },
                orderRefreshing = orderState.loading,
                onOrders = { navController.openDriverTab(ORDERS_ROUTE) },
                onEarnings = { navController.openDriverTab(EARNINGS_ROUTE) },
                unreadNotifications = inbox.unreadCount,
                onNotifications = { navController.navigate(NOTIFICATIONS_ROUTE) { launchSingleTop = true } })
        }
        composable(NOTIFICATIONS_ROUTE) {
            LaunchedEffect(Unit) { notification.inbox.refresh() }
            InboxScreen(inbox, Color(0xFFD5142C), onBack = { navController.popBackStack() },
                onFilter = notification.inbox::filter, onRetry = notification.inbox::refresh,
                onMore = notification.inbox::more, onOpen = notification::open, notice = notice,
                onRequestPush = if (notification.pushConfigured && Build.VERSION.SDK_INT >= 33 &&
                    !InboxSystemNotifications.canPost(context)) ({ pushPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }) else null)
        }
        composable(ORDER_DETAIL_ROUTE) {
            val detailsState by details.state.collectAsStateWithLifecycle()
            val detailOwner = state.user?.id?.takeIf { state.phase == DriverAuthPhase.AUTHENTICATED }
            val detailOrderId = orderState.forDriver(detailOwner).order?.orderId
            val detailPending = orderState.forDriver(detailOwner).deliveryPending
            val verifiedOrder = orderState.forDriver(detailOwner).let { s -> s.order.takeIf {
                s.verified && s.error == null && !s.sessionExpired && s.deliveryPending == null && !s.deliverySending
            } }
            val detailContext = if (foreground && detailOwner != null && verifiedOrder != null)
                vn.hutech.foodexpress.driver.ui.order.OrderDetailsContext(detailOwner, verifiedOrder.orderId,
                    verifiedOrder.status, verifiedOrder.updatedAt.toString()) else null
            LaunchedEffect(detailContext) { details.bind(detailContext) }
            DisposableEffect(details) { onDispose { details.bind(null) } }
            LaunchedEffect(detailsState.blockedCode) {
                when (detailsState.blockedCode) {
                    401 -> auth.checkSession()
                    403, 404, 409 -> orders.refresh()
                }
            }
            BackHandler { orders.dismissCompletion(); navController.popBackStack() }
            DriverOrderDetailScreen(orderState,
                details = details,
                authenticatedUserId = detailOwner,
                onBack = {
                    val completed = orders.state.value.completion != null
                    orders.dismissCompletion()
                    if (completed) navController.popBackStack(SESSION_ROUTE, false) else navController.popBackStack()
                },
                onRetry = { if (auth.state.value.phase == DriverAuthPhase.AUTHENTICATED) orders.refresh() else auth.checkSession() },
                onDirections = { target ->
                    val session = auth.state.value
                    val current = orders.state.value
                    if (current.deliverySending || current.deliveryPending != null) vn.hutech.foodexpress.driver.ui.order.MapsOpenResult.UNVERIFIED
                    else GoogleMapsDirections.openCurrentOrder(context, current,
                        session.user?.id?.takeIf { session.phase == DriverAuthPhase.AUTHENTICATED }, target)
                }, onDelivery = { target ->
                    val session = auth.state.value
                    val current = orders.state.value
                    if (detailOwner != null && session.phase == DriverAuthPhase.AUTHENTICATED && session.user?.id == detailOwner &&
                        current.ownerId == detailOwner && current.order?.orderId == detailOrderId)
                        orders.changeDeliveryStatus(target)
                }, onRetryDelivery = {
                    val session = auth.state.value
                    val current = orders.state.value
                    if (detailOwner != null && session.phase == DriverAuthPhase.AUTHENTICATED && session.user?.id == detailOwner &&
                        current.ownerId == detailOwner && detailPending != null && current.deliveryPending == detailPending)
                        orders.retryPendingDelivery()
                })
        }
        composable(EARNINGS_ROUTE) {
            val owner = state.user?.id?.takeIf { state.phase == DriverAuthPhase.AUTHENTICATED }
            DriverEarningsScreen(reportState, owner, reports::selectPeriod, reports::refreshEarnings,
                onSelect = { id ->
                    if (owner != null && auth.state.value.user?.id == owner && auth.state.value.phase == DriverAuthPhase.AUTHENTICATED &&
                        reports.state.value.ownerId == owner && reports.selectEarning(id)) navController.navigate(EARNING_DETAIL_ROUTE) { launchSingleTop = true }
                }, offerContent = reportOfferContent, bottomBar = {
                    DriverDashboardNavigation(onProfile = { navController.navigate(PROFILE_ROUTE) { launchSingleTop = true } }, selectedTab = 2,
                        onHome = { navController.popBackStack(SESSION_ROUTE, false) }, onOrders = { navController.openDriverTab(ORDERS_ROUTE) },
                        onEarnings = { navController.openDriverTab(EARNINGS_ROUTE) })
                })
        }
        composable(EARNING_DETAIL_ROUTE) {
            DriverEarningDetailScreen(reportState, state.user?.id?.takeIf { state.phase == DriverAuthPhase.AUTHENTICATED },
                onBack = { navController.popBackStack() }, offerContent = reportOfferContent)
        }
        composable(ORDERS_ROUTE) {
            val owner = state.user?.id?.takeIf { state.phase == DriverAuthPhase.AUTHENTICATED }
            DriverOrdersScreen(reportState, orderState, owner, offerState.pending?.action == OfferAction.ACCEPT,
                reports::selectHistory, orders::refresh, reports::refreshHistory, reports::loadMoreHistory,
                onCurrent = {
                    val session = auth.state.value
                    val current = orders.state.value.forDriver(session.user?.id?.takeIf { session.phase == DriverAuthPhase.AUTHENTICATED })
                    if (owner != null && session.user?.id == owner && (current.verified && current.order != null && current.error == null ||
                        current.deliveryPending != null || current.completion != null)) navController.navigate(ORDER_DETAIL_ROUTE) { launchSingleTop = true }
                }, onHistory = { id ->
                    if (owner != null && auth.state.value.user?.id == owner && auth.state.value.phase == DriverAuthPhase.AUTHENTICATED &&
                        reports.state.value.ownerId == owner && reports.selectHistoryOrder(id)) navController.navigate(HISTORY_DETAIL_ROUTE) { launchSingleTop = true }
                }, offerContent = reportOfferContent, bottomBar = {
                    DriverDashboardNavigation(onProfile = { navController.navigate(PROFILE_ROUTE) { launchSingleTop = true } }, selectedTab = 1,
                        onHome = { navController.popBackStack(SESSION_ROUTE, false) }, onOrders = { navController.openDriverTab(ORDERS_ROUTE) },
                        onEarnings = { navController.openDriverTab(EARNINGS_ROUTE) })
                })
        }
        composable(HISTORY_DETAIL_ROUTE) {
            DriverHistoryDetailScreen(reportState, state.user?.id?.takeIf { state.phase == DriverAuthPhase.AUTHENTICATED },
                onBack = { navController.popBackStack() }, offerContent = reportOfferContent)
        }
        composable(
            PROFILE_ROUTE,
            enterTransition = { if (initialState.destination.route == SESSION_ROUTE) EnterTransition.None else null },
            exitTransition = { if (targetState.destination.route == SESSION_ROUTE) ExitTransition.None else null },
            popEnterTransition = { if (initialState.destination.route == SESSION_ROUTE) EnterTransition.None else null },
            popExitTransition = { if (targetState.destination.route == SESSION_ROUTE) ExitTransition.None else null },
        ) {
            // Keep ActivityResult launchers alive while onResume verifies the session.
            // Writes remain disabled until authentication, orders and permission are verified.
            if (state.phase == DriverAuthPhase.AUTHENTICATED || state.phase == DriverAuthPhase.CHECKING) {
                DriverProfileScreen(
                    state = profileState, avatarState = visibleAvatar,
                    bottomBar = { DriverDashboardNavigation(onProfile = {}, selectedTab = 3, enabled = !profileState.saving, onHome = { navController.popBackStack(SESSION_ROUTE, false) }, onOrders = { navController.openDriverTab(ORDERS_ROUTE) }, onEarnings = { navController.openDriverTab(EARNINGS_ROUTE) }) },
                    onRetry = { dashboard.load(); orders.refresh(); offers.refresh(); profile.load() },
                    onEdit = profile::startEditing,
                    onCancel = profile::cancelEditing, onVehicle = profile::selectVehicle,
                    onPlate = profile::updatePlate, onSave = profile::save,
                    onHome = { navController.popBackStack(SESSION_ROUTE, false) }, onLogout = logout,
                    onPersonal = profile::personal, onPassword = profile::password,
                    onFieldEdited = profile::clearAccountFieldError,
                    onUpload = profile::upload, onDeleteAvatar = profile::deleteAvatar,
                    onAccountUpdated = { auth.refreshDisplayedUser(); dashboard.load() },
                    viewOnly = orderState.order != null || offerState.offer != null || dashboardState.profile?.isOnline == true,
                    verificationRequired = state.phase != DriverAuthPhase.AUTHENTICATED ||
                        dashboardState.loading || dashboardState.saving || dashboardState.statusUnknown ||
                        dashboardState.orderKnowledge == DriverOrderKnowledge.UNKNOWN ||
                        dashboardState.acceptPending || dashboardState.offlineConflict ||
                        !orderState.verified || orderState.ownerId != state.user?.id ||
                        offerState.pending != null || offerState.acceptedOrderId != null || offerState.sending ||
                        offerState.phase == vn.hutech.foodexpress.driver.ui.offer.DriverOfferPhase.NETWORK_ERROR ||
                        dashboardState.profile?.isOnline == null,
                    editBlockReason = when {
                        state.phase != DriverAuthPhase.AUTHENTICATED -> "Đang xác minh phiên đăng nhập, chưa thể chỉnh sửa."
                        dashboardState.loading || dashboardState.saving || dashboardState.statusUnknown ||
                            dashboardState.orderKnowledge == DriverOrderKnowledge.UNKNOWN -> "Đang xác minh trạng thái tài xế và đơn hàng, chưa thể chỉnh sửa."
                        dashboardState.acceptPending || dashboardState.offlineConflict -> "Chưa xác minh được kết quả nhận đơn hoặc chuyển Offline."
                        !orderState.verified || orderState.ownerId != state.user?.id -> "Chưa xác minh được trạng thái đơn hàng. Vui lòng tải lại."
                        orderState.order != null -> "Bạn đang có đơn hàng hoạt động, chỉ có thể xem hồ sơ."
                        offerState.pending != null || offerState.acceptedOrderId != null || offerState.sending -> "Chưa xác minh được kết quả thao tác nhận đơn."
                        offerState.offer != null -> "Bạn đang có lời mời nhận đơn chờ xử lý."
                        dashboardState.profile?.isOnline != false -> "Vui lòng xác minh trạng thái Offline trước khi chỉnh sửa."
                        offerState.phase == vn.hutech.foodexpress.driver.ui.offer.DriverOfferPhase.NETWORK_ERROR -> "Mất kết nối, chưa thể xác minh quyền chỉnh sửa."
                        else -> null
                    },
                )
            } else {
                DriverSessionScreen(state = state, onRetry = auth::checkSession, onLogout = logout, onProfile = {},
                    dashboardState = dashboardState, onDashboardRetry = dashboard::load,
                    onReceivingOrders = dashboard::changeReceivingOrders, onGpsRetry = dashboard::refreshGps)
            }
        }
    }
    if ((currentRoute == SESSION_ROUTE || currentRoute in REPORT_ROUTES) && state.phase == DriverAuthPhase.AUTHENTICATED && foreground) {
        DriverOfferDialog(offerState, offers::accept, { rejectOrigin = currentRoute; offers.reject() }, offers::refresh)
    }
    DriverRejectedOfferNotice(offerState, currentRoute, rejectOrigin,
        state.user?.id?.takeIf { state.phase == DriverAuthPhase.AUTHENTICATED }, foreground,
        offers::dismissRejectedNotice)
}

private fun androidx.navigation.NavHostController.openDriverTab(route: String) {
    navigate(route) { popUpTo(SESSION_ROUTE) { inclusive = false }; launchSingleTop = true }
}

private fun androidx.navigation.NavHostController.finishRegistration() {
    navigate(LOGIN_ROUTE) {
        popUpTo(LOGIN_ROUTE) { inclusive = true }
        launchSingleTop = true
    }
}

private fun androidx.navigation.NavHostController.navigateToPermissionIntro() {
    navigate(PERMISSION_INTRO_ROUTE) {
        popUpTo(ONBOARDING_ORDERS_ROUTE) { inclusive = true }
        launchSingleTop = true
    }
}

private fun androidx.navigation.NavHostController.navigateToLogin() {
    navigate(LOGIN_ROUTE) {
        popUpTo(PERMISSION_INTRO_ROUTE) { inclusive = true }
        launchSingleTop = true
    }
}
