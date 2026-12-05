package com.fooddash.app.navigation

import android.app.Activity
import android.app.Application
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fooddash.app.model.PaymentMethod
import com.fooddash.app.screens.AdminApprovalsScreen
import com.fooddash.app.screens.CartScreen
import com.fooddash.app.screens.ChangePasswordScreen
import com.fooddash.app.screens.CheckoutScreen
import com.fooddash.app.screens.ContactSupportScreen
import com.fooddash.app.screens.DashboardScreen
import com.fooddash.app.screens.EditProfileScreen
import com.fooddash.app.screens.FaqScreen
import com.fooddash.app.screens.FavoritesScreen
import com.fooddash.app.screens.FoodDetailsScreen
import com.fooddash.app.screens.ForgotPasswordScreen
import com.fooddash.app.screens.HomeScreen
import com.fooddash.app.screens.LandingItemDetailScreen
import com.fooddash.app.screens.LandingScreen
import com.fooddash.app.screens.LoginScreen
import com.fooddash.app.screens.MenuListScreen
import com.fooddash.app.screens.NotificationsScreen
import com.fooddash.app.screens.OrderPickupQrScreen
import com.fooddash.app.screens.OrderPlacedScreen
import com.fooddash.app.screens.OrderTrackingScreen
import com.fooddash.app.screens.OrdersScreen
import com.fooddash.app.screens.OtpVerificationScreen
import com.fooddash.app.screens.PaymentCardScreen
import com.fooddash.app.screens.PaymentGcashScreen
import com.fooddash.app.screens.PaymentMethodSelectionScreen
import com.fooddash.app.screens.PaymentOtpScreen
import com.fooddash.app.screens.PaymentSuccessScreen
import com.fooddash.app.screens.RatingScreen
import com.fooddash.app.screens.RegisterScreen
import com.fooddash.app.screens.SettingsScreen
import com.fooddash.app.screens.SplashScreen
import com.fooddash.app.screens.SuggestionBoxScreen
import com.fooddash.app.screens.TermsAndPrivacyScreen
import com.fooddash.app.screens.admin.AdminActivityLogScreen
import com.fooddash.app.screens.admin.AdminDashboardScreen
import com.fooddash.app.screens.admin.AdminInventoryScreen
import com.fooddash.app.screens.admin.AdminMenuManagementScreen
import com.fooddash.app.screens.admin.AdminMoreScreen
import com.fooddash.app.screens.admin.AdminNotificationsScreen
import com.fooddash.app.screens.admin.AdminOrderManagementScreen
import com.fooddash.app.screens.admin.AdminSettingsScreen
import com.fooddash.app.screens.admin.AdminTab
import com.fooddash.app.screens.admin.chatbot.ChatbotScreen
import com.fooddash.app.screens.admin.sales.SalesOrderDetailScreen
import com.fooddash.app.screens.admin.sales.SalesScreen
import com.fooddash.app.screens.admin.users.UserDetailScreen
import com.fooddash.app.screens.admin.users.UsersScreen
import com.fooddash.app.screens.common.BottomTab
import com.fooddash.app.viewmodel.AdminDashboardViewModel
import com.fooddash.app.viewmodel.AdminInventoryViewModel
import com.fooddash.app.viewmodel.AdminMenuViewModel
import com.fooddash.app.viewmodel.AdminOrderViewModel
import com.fooddash.app.viewmodel.AuthViewModel
import com.fooddash.app.viewmodel.CartViewModel
import com.fooddash.app.viewmodel.ChatbotViewModel
import com.fooddash.app.viewmodel.CheckoutViewModel
import com.fooddash.app.viewmodel.FavoritesViewModel
import com.fooddash.app.viewmodel.LandingItemDetailViewModel
import com.fooddash.app.viewmodel.LandingViewModel
import com.fooddash.app.viewmodel.MenuViewModel
import com.fooddash.app.viewmodel.NotificationsViewModel
import com.fooddash.app.viewmodel.OrderTrackingViewModel
import com.fooddash.app.viewmodel.OrdersViewModel
import com.fooddash.app.viewmodel.PaymentViewModel
import com.fooddash.app.viewmodel.RatingViewModel
import com.fooddash.app.viewmodel.SalesViewModel
import com.fooddash.app.viewmodel.SettingsViewModel
import com.fooddash.app.viewmodel.SuggestionViewModel
import com.fooddash.app.viewmodel.UserDetailViewModel
import com.fooddash.app.viewmodel.UsersViewModel
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

object PaymentRoutes {
    const val PAYMENT_SELECTION = "payment_selection/{orderTotal}/{orderId}"
    const val PAYMENT_GCASH = "payment_gcash/{orderTotal}/{orderId}"
    const val PAYMENT_CARD = "payment_card/{orderTotal}/{orderId}"
    const val PAYMENT_GCASH_OTP = "payment_gcash_otp/{phone}/{orderTotal}/{orderId}"
    const val PAYMENT_CARD_OTP = "payment_card_otp/{phone}/{maskedCard}/{orderTotal}/{orderId}"
    const val PAYMENT_SUCCESS = "payment_success/{orderId}/{amount}/{method}/{pickup}"

    fun selection(orderTotal: String, orderId: String) = "payment_selection/$orderTotal/$orderId"
    fun gcash(orderTotal: String, orderId: String) = "payment_gcash/$orderTotal/$orderId"
    fun card(orderTotal: String, orderId: String) = "payment_card/$orderTotal/$orderId"
    fun gcashOtp(phone: String, orderTotal: String, orderId: String) = "payment_gcash_otp/$phone/$orderTotal/$orderId"
    fun cardOtp(phone: String, maskedCard: String, orderTotal: String, orderId: String) = "payment_card_otp/$phone/$maskedCard/$orderTotal/$orderId"
    fun success(orderId: String, amount: String, method: String, pickup: String) = "payment_success/$orderId/$amount/$method/$pickup"
}

@Composable
fun FoodDashNavGraph(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val activity = context as? Activity
    val coroutineScope = rememberCoroutineScope()

    val androidVmFactory = ViewModelProvider.AndroidViewModelFactory(application)
    val cartViewModel: CartViewModel = viewModel(factory = androidVmFactory)
    val ordersViewModel: OrdersViewModel = viewModel()
    val menuViewModel: MenuViewModel = viewModel()
    val paymentViewModel: PaymentViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel(factory = androidVmFactory)

    fun navigateToTab(tab: BottomTab) {
        val dest = when (tab) {
            BottomTab.HOME    -> Routes.HOME
            BottomTab.ORDERS  -> {
                ordersViewModel.reloadOrders()
                Routes.ORDERS
            }
            BottomTab.CART    -> Routes.CART
            BottomTab.PROFILE -> Routes.DASHBOARD
        }
        if (navController.currentDestination?.route == dest) return

        navController.navigate(dest) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateToAdminTab(tab: AdminTab) {
        val dest = when (tab) {
            AdminTab.DASHBOARD -> Routes.ADMIN_DASHBOARD
            AdminTab.MENU      -> Routes.ADMIN_MENU
            AdminTab.ORDERS    -> Routes.ADMIN_ORDERS
            AdminTab.INVENTORY -> Routes.ADMIN_INVENTORY
            AdminTab.MORE      -> Routes.ADMIN_MORE
        }
        if (navController.currentDestination?.route == dest) return

        navController.navigate(dest) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    NavHost(navController = navController, startDestination = Routes.SPLASH) {

        composable(Routes.SPLASH) {
            val authViewModel: AuthViewModel = viewModel(factory = androidVmFactory)
            var authCheckDone by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                val firebaseUser = FirebaseAuth.getInstance().currentUser
                if (firebaseUser != null) {
                    try {
                        firebaseUser.reload().await()
                    } catch (_: Exception) {
                    }
                    authViewModel.needsEmailVerification = false
                    authViewModel.pendingVerificationEmail = null
                    authViewModel.refreshCurrentUserName()
                    settingsViewModel.loadUserProfile()
                    ordersViewModel.reloadOrders()
                    cartViewModel.loadUserCart()
                }
                authCheckDone = true
            }

            SplashScreen(
                onNavigateToLanding = {
                    coroutineScope.launch {
                        while (!authCheckDone) {
                            delay(50L)
                        }
                        navController.navigate(Routes.LANDING) {
                            popUpTo(Routes.SPLASH) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                onNavigateToHome = {
                    coroutineScope.launch {
                        while (!authCheckDone) {
                            delay(50L)
                        }
                        authViewModel.refreshCurrentUserName()
                        settingsViewModel.loadUserProfile()
                        ordersViewModel.reloadOrders()
                        cartViewModel.loadUserCart()
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.SPLASH) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
                onNavigateToAdmin = {
                    coroutineScope.launch {
                        while (!authCheckDone) {
                            delay(50L)
                        }
                        authViewModel.refreshCurrentUserName()
                        settingsViewModel.loadUserProfile()
                        navController.navigate(Routes.ADMIN_DASHBOARD) {
                            popUpTo(Routes.SPLASH) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            )
        }

        composable(Routes.LANDING) {
            val landingViewModel: LandingViewModel = viewModel()
            LandingScreen(
                viewModel = landingViewModel,
                onNavigateToLogin = {
                    try {
                        navController.navigate(Routes.LOGIN) { launchSingleTop = true }
                    } catch (e: Exception) {
                        Toast.makeText(context, "Navigation error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                },
                onNavigateToItemDetail = { itemId ->
                    try {
                        navController.navigate(Routes.landingItemDetail(itemId)) { launchSingleTop = true }
                    } catch (e: Exception) {
                        Toast.makeText(context, "Navigation error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                },
                onExitApp = { activity?.finish() }
            )
        }

        composable(
            route = Routes.LANDING_ITEM_DETAIL,
            arguments = listOf(navArgument("itemId") { type = NavType.StringType })
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getString("itemId").orEmpty()
            val landingItemDetailViewModel: LandingItemDetailViewModel = viewModel()
            LandingItemDetailScreen(
                itemId = itemId,
                viewModel = landingItemDetailViewModel,
                onBack = { navController.popBackStack() },
                onNavigateToLogin = {
                    try {
                        navController.navigate(Routes.LOGIN) { launchSingleTop = true }
                    } catch (e: Exception) {
                        Toast.makeText(context, "Navigation error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                },
                onNavigateToRegister = {
                    try {
                        navController.navigate(Routes.REGISTER) { launchSingleTop = true }
                    } catch (e: Exception) {
                        Toast.makeText(context, "Navigation error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        composable(Routes.LOGIN) {
            val authViewModel: AuthViewModel = viewModel(factory = androidVmFactory)
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = { isAdmin ->
                    if (isAdmin) {
                        settingsViewModel.loadUserProfile()
                        navController.navigate(Routes.ADMIN_DASHBOARD) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    } else {
                        val user = FirebaseAuth.getInstance().currentUser
                        if (user != null && !user.isEmailVerified) {
                            navController.navigate(Routes.OTP_VERIFICATION) {
                                launchSingleTop = true
                            }
                            return@LoginScreen
                        }
                        authViewModel.refreshCurrentUserName()
                        settingsViewModel.loadUserProfile()
                        cartViewModel.loadUserCart()
                        ordersViewModel.reloadOrders()
                        coroutineScope.launch {
                            authViewModel.handlePostAuthRouting { dest, message ->
                                if (!message.isNullOrBlank()) {
                                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                }
                                navController.navigate(dest) {
                                    popUpTo(Routes.LANDING) { inclusive = true }
                                }
                            }
                        }
                    }
                },
                onNavigateToRegister = {
                    navController.navigate(Routes.REGISTER) { launchSingleTop = true }
                },
                onNavigateToForgotPassword = {
                    navController.navigate(Routes.FORGOT_PASSWORD) { launchSingleTop = true }
                }
            )
        }

        composable(Routes.REGISTER) {
            val authViewModel: AuthViewModel = viewModel(factory = androidVmFactory)
            RegisterScreen(
                viewModel = authViewModel,
                onRegisterSuccess = {
                    navController.navigate(Routes.OTP_VERIFICATION) {
                        popUpTo(Routes.REGISTER) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToLogin = { navController.popBackStack() }
            )
        }

        composable(Routes.FORGOT_PASSWORD) {
            val authViewModel: AuthViewModel = viewModel(factory = androidVmFactory)
            ForgotPasswordScreen(
                viewModel = authViewModel,
                onBackToLogin = { navController.popBackStack() }
            )
        }

        composable(Routes.OTP_VERIFICATION) {
            val authViewModel: AuthViewModel = viewModel(factory = androidVmFactory)
            OtpVerificationScreen(
                viewModel = authViewModel,
                onVerified = { isAdmin ->
                    if (isAdmin) {
                        settingsViewModel.loadUserProfile()
                        navController.navigate(Routes.ADMIN_DASHBOARD) {
                            popUpTo(0) { inclusive = true }
                        }
                    } else {
                        authViewModel.refreshCurrentUserName()
                        settingsViewModel.loadUserProfile()
                        cartViewModel.loadUserCart()
                        ordersViewModel.reloadOrders()
                        coroutineScope.launch {
                            authViewModel.handlePostAuthRouting { dest, message ->
                                if (!message.isNullOrBlank()) {
                                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                }
                                navController.navigate(dest) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        }
                    }
                },
                onBackToLogin = {
                    cartViewModel.clearOnLogout()
                    settingsViewModel.clearProfileState()
                    authViewModel.logout()
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                menuViewModel = menuViewModel,
                cartViewModel = cartViewModel,
                onCategorySelected = { /* categories removed */ },
                onItemClick = { item -> navController.navigate(Routes.foodDetails(item.id)) },
                onTabSelected = { tab -> navigateToTab(tab) },
                onNotificationsClick = { navController.navigate(Routes.NOTIFICATIONS) },
                onChatbotClick = { navController.navigate(Routes.CHATBOT) }
            )
        }

        composable(Routes.MENU_LIST) {
            MenuListScreen(
                menuViewModel = menuViewModel,
                cartViewModel = cartViewModel,
                onBack = { navController.popBackStack() },
                onItemClick = { item -> navController.navigate(Routes.foodDetails(item.id)) },
                onTabSelected = { tab -> navigateToTab(tab) }
            )
        }

        composable(
            route = Routes.FOOD_DETAILS,
            arguments = listOf(navArgument("itemId") { type = NavType.StringType })
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getString("itemId")
            val favoritesViewModel: FavoritesViewModel = viewModel()
            val item = menuViewModel.allItems.find { it.id == itemId }
            when {
                item != null -> {
                    FoodDetailsScreen(
                        item = item,
                        cartViewModel = cartViewModel,
                        favoritesViewModel = favoritesViewModel,
                        onBack = { navController.popBackStack() },
                        onAddedToCart = { navController.navigate(Routes.CART) }
                    )
                }
                menuViewModel.isLoading || menuViewModel.allItems.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                else -> {
                    LaunchedEffect(Unit) {
                        Toast.makeText(context, "Item not found", Toast.LENGTH_SHORT).show()
                        navController.popBackStack()
                    }
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        composable(Routes.CART) {
            CartScreen(
                cartViewModel = cartViewModel,
                onBack = { navController.popBackStack() },
                onAddMoreItems = { navController.navigate(Routes.MENU_LIST) },
                onProceedToPayment = { orderTotal, orderId ->
                    navController.navigate(PaymentRoutes.selection(orderTotal, orderId))
                },
                onTabSelected = { tab -> navigateToTab(tab) }
            )
        }

        composable(Routes.CHECKOUT) {
            val checkoutViewModel: CheckoutViewModel = viewModel()
            CheckoutScreen(
                cartViewModel = cartViewModel,
                checkoutViewModel = checkoutViewModel,
                onBack = { navController.popBackStack() },
                onProceedToPayment = {
                    val totalFormatted = "₱${cartViewModel.total.toInt()}"
                    val generatedOrderId = "ORD-" + UUID.randomUUID().toString().take(8).uppercase()
                    navController.navigate(PaymentRoutes.selection(totalFormatted, generatedOrderId))
                }
            )
        }

        composable(
            route = PaymentRoutes.PAYMENT_SELECTION,
            arguments = listOf(
                navArgument("orderTotal") { type = NavType.StringType },
                navArgument("orderId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val orderTotal = backStackEntry.arguments?.getString("orderTotal") ?: "₱0"
            val orderId = backStackEntry.arguments?.getString("orderId") ?: ""
            PaymentMethodSelectionScreen(
                orderTotal = orderTotal,
                onBackClick = { navController.popBackStack() },
                onContinueClick = { method ->
                    if (method == PaymentMethod.GCASH) {
                        navController.navigate(PaymentRoutes.gcash(orderTotal, orderId))
                    } else {
                        navController.navigate(PaymentRoutes.card(orderTotal, orderId))
                    }
                },
                viewModel = paymentViewModel
            )
        }

        composable(
            route = PaymentRoutes.PAYMENT_GCASH,
            arguments = listOf(
                navArgument("orderTotal") { type = NavType.StringType },
                navArgument("orderId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val orderTotal = backStackEntry.arguments?.getString("orderTotal") ?: "₱0"
            val orderId = backStackEntry.arguments?.getString("orderId") ?: ""
            PaymentGcashScreen(
                orderTotal = orderTotal,
                viewModel = paymentViewModel,
                onBack = { navController.popBackStack() },
                onProceedToOtp = { phone ->
                    navController.navigate(PaymentRoutes.gcashOtp(phone, orderTotal, orderId))
                }
            )
        }

        composable(
            route = PaymentRoutes.PAYMENT_CARD,
            arguments = listOf(
                navArgument("orderTotal") { type = NavType.StringType },
                navArgument("orderId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val orderTotal = backStackEntry.arguments?.getString("orderTotal") ?: "₱0"
            val orderId = backStackEntry.arguments?.getString("orderId") ?: ""
            PaymentCardScreen(
                orderTotal = orderTotal,
                viewModel = paymentViewModel,
                onBack = { navController.popBackStack() },
                onProceedToOtp = { maskedCard, phone ->
                    navController.navigate(PaymentRoutes.cardOtp(phone, maskedCard, orderTotal, orderId))
                }
            )
        }

        composable(
            route = PaymentRoutes.PAYMENT_GCASH_OTP,
            arguments = listOf(
                navArgument("phone") { type = NavType.StringType },
                navArgument("orderTotal") { type = NavType.StringType },
                navArgument("orderId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val phone = backStackEntry.arguments?.getString("phone") ?: ""
            val orderTotal = backStackEntry.arguments?.getString("orderTotal") ?: "₱0"
            val orderId = backStackEntry.arguments?.getString("orderId") ?: ""
            val numericTotal = orderTotal.filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 0.0
            PaymentOtpScreen(
                phoneNumber = phone,
                orderId = orderId,
                paymentMethodName = "gcash",
                totalAmount = numericTotal,
                cartViewModel = cartViewModel,
                ordersViewModel = ordersViewModel,
                viewModel = paymentViewModel,
                onBack = { navController.popBackStack() },
                onPaymentSuccess = { createdOrderId ->
                    cartViewModel.clearCart()
                    ordersViewModel.reloadOrders()
                    navController.navigate(
                        PaymentRoutes.success(createdOrderId, orderTotal, "GCash", "15 mins")
                    ) { popUpTo(Routes.CART) { inclusive = true } }
                }
            )
        }

        composable(
            route = PaymentRoutes.PAYMENT_CARD_OTP,
            arguments = listOf(
                navArgument("phone") { type = NavType.StringType },
                navArgument("maskedCard") { type = NavType.StringType },
                navArgument("orderTotal") { type = NavType.StringType },
                navArgument("orderId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val phone = backStackEntry.arguments?.getString("phone") ?: ""
            val maskedCard = backStackEntry.arguments?.getString("maskedCard") ?: ""
            val orderTotal = backStackEntry.arguments?.getString("orderTotal") ?: "₱0"
            val orderId = backStackEntry.arguments?.getString("orderId") ?: ""
            val numericTotal = orderTotal.filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 0.0
            PaymentOtpScreen(
                phoneNumber = phone,
                orderId = orderId,
                paymentMethodName = "card",
                maskedCard = maskedCard,
                totalAmount = numericTotal,
                cartViewModel = cartViewModel,
                ordersViewModel = ordersViewModel,
                viewModel = paymentViewModel,
                onBack = { navController.popBackStack() },
                onPaymentSuccess = { createdOrderId ->
                    cartViewModel.clearCart()
                    ordersViewModel.reloadOrders()
                    val last4 = maskedCard.takeLast(4)
                    navController.navigate(
                        PaymentRoutes.success(createdOrderId, orderTotal, "Card ending in $last4", "15 mins")
                    ) { popUpTo(Routes.CART) { inclusive = true } }
                }
            )
        }

        composable(
            route = PaymentRoutes.PAYMENT_SUCCESS,
            arguments = listOf(
                navArgument("orderId") { type = NavType.StringType },
                navArgument("amount") { type = NavType.StringType },
                navArgument("method") { type = NavType.StringType },
                navArgument("pickup") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val orderId = backStackEntry.arguments?.getString("orderId") ?: ""
            val amount = backStackEntry.arguments?.getString("amount") ?: "₱0"
            val method = backStackEntry.arguments?.getString("method") ?: ""
            val pickup = backStackEntry.arguments?.getString("pickup") ?: "15 mins"
            PaymentSuccessScreen(
                orderId = orderId,
                amountPaid = amount,
                paymentMethodDesc = method,
                estimatedPickup = pickup,
                onTrackOrderClick = {
                    ordersViewModel.reloadOrders()
                    navController.navigate(Routes.orderTracking(orderId)) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onHomeClick = {
                    ordersViewModel.reloadOrders()
                    navController.navigate(Routes.HOME) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Routes.ORDER_PLACED,
            arguments = listOf(navArgument("orderId") { type = NavType.StringType })
        ) { back ->
            val orderId = back.arguments?.getString("orderId").orEmpty()
            OrderPlacedScreen(
                orderId = orderId,
                onBackToHome = {
                    ordersViewModel.reloadOrders()
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                },
                onTrackOrder = {
                    ordersViewModel.reloadOrders()
                    navController.navigate(Routes.orderTracking(orderId))
                }
            )
        }

        composable(
            route = Routes.ORDER_TRACKING,
            arguments = listOf(navArgument("orderId") { type = NavType.StringType })
        ) { back ->
            val orderId = back.arguments?.getString("orderId").orEmpty()
            val orderTrackingViewModel: OrderTrackingViewModel = viewModel()
            OrderTrackingScreen(
                orderId = orderId,
                viewModel = orderTrackingViewModel,
                onBack = {
                    ordersViewModel.reloadOrders()
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                },
                onRateOrder = { navController.navigate(Routes.rating(orderId)) },
                onShowPickupQr = { id -> navController.navigate(Routes.orderPickupQr(id)) }
            )
        }

        composable(
            route = Routes.ORDER_PICKUP_QR,
            arguments = listOf(navArgument("orderId") { type = NavType.StringType })
        ) { back ->
            val orderId = back.arguments?.getString("orderId").orEmpty()
            val order = ordersViewModel.orders.find { it.id == orderId }
            OrderPickupQrScreen(
                orderId = orderId,
                orderStatus = order?.status ?: "Ready for Pickup",
                canteenLocation = "Main Student Center Canteen (Counter 2)",
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.ORDERS) {
            LaunchedEffect(Unit) {
                ordersViewModel.reloadOrders()
            }
            OrdersScreen(
                ordersViewModel = ordersViewModel,
                menuItems = menuViewModel.allItems,
                onTrackOrder = { orderId -> navController.navigate(Routes.orderTracking(orderId)) },
                onOrderAgain = { /* TODO: re-add items to cart */ },
                onLeaveReview = { order -> navController.navigate(Routes.rating(order.id)) },
                onTabSelected = { tab -> navigateToTab(tab) }
            )
        }

        composable(
            route = Routes.RATING,
            arguments = listOf(navArgument("orderId") { type = NavType.StringType })
        ) { back ->
            val orderId = back.arguments?.getString("orderId").orEmpty()
            val orderTrackingViewModel: OrderTrackingViewModel = viewModel()
            val ratingViewModel: RatingViewModel = viewModel()
            RatingScreen(
                orderId = orderId,
                orderTrackingViewModel = orderTrackingViewModel,
                ratingViewModel = ratingViewModel,
                onBack = { navController.popBackStack() },
                onSubmitted = {
                    ordersViewModel.reloadOrders()
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.ADMIN_NOTIFICATIONS) {
            AdminNotificationsScreen(
                navController = navController,
                onTabSelected = { tab -> navigateToAdminTab(tab) }
            )
        }

        composable(Routes.NOTIFICATIONS) {
            val notificationsViewModel: NotificationsViewModel = viewModel()
            NotificationsScreen(
                viewModel = notificationsViewModel,
                cartViewModel = cartViewModel,
                onBack = { navController.popBackStack() },
                onTabSelected = { tab -> navigateToTab(tab) },
                onAdminTabSelected = { route ->
                    navController.navigate(route) {
                        popUpTo(Routes.ADMIN_DASHBOARD) { inclusive = false }
                    }
                },
                onNotificationClick = { orderId ->
                    if (orderId.isNotBlank()) {
                        navController.navigate(Routes.orderTracking(orderId))
                    } else {
                        navController.navigate(Routes.ORDERS)
                    }
                }
            )
        }

        composable(Routes.CHATBOT) {
            val chatbotViewModel: ChatbotViewModel = viewModel()
            ChatbotScreen(viewModel = chatbotViewModel, navController = navController)
        }

        composable(Routes.SUGGESTIONS) {
            val suggestionViewModel: SuggestionViewModel = viewModel()
            SuggestionBoxScreen(
                viewModel = suggestionViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.DASHBOARD) {
            val authViewModel: AuthViewModel = viewModel(factory = androidVmFactory)
            LaunchedEffect(Unit) {
                authViewModel.refreshCurrentUserName()
                settingsViewModel.loadUserProfile()
                ordersViewModel.reloadOrders()
            }
            val doLogout = {
                cartViewModel.clearOnLogout()
                settingsViewModel.clearProfileState()
                authViewModel.logout()
                navController.navigate(Routes.LOGIN) {
                    popUpTo(0) { inclusive = true }
                }
            }
            DashboardScreen(
                userName = authViewModel.currentDisplayName(),
                userRole = "Student",
                cartViewModel = cartViewModel,
                ordersViewModel = ordersViewModel,
                settingsViewModel = settingsViewModel,
                onMyOrdersClick = { navController.navigate(Routes.ORDERS) },
                onFavoritesClick = { navController.navigate(Routes.FAVORITES) },
                onCartClick = { navController.navigate(Routes.CART) },
                onSuggestionsClick = { navController.navigate(Routes.SUGGESTIONS) },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                onLogout = { doLogout() },
                onSwitchAccount = { doLogout() },
                onTabSelected = { tab -> navigateToTab(tab) }
            )
        }

        composable(Routes.FAVORITES) {
            val favoritesViewModel: FavoritesViewModel = viewModel()
            FavoritesScreen(
                menuViewModel = menuViewModel,
                favoritesViewModel = favoritesViewModel,
                onBack = { navController.popBackStack() },
                onItemClick = { item -> navController.navigate(Routes.foodDetails(item.id)) }
            )
        }

        composable(Routes.SETTINGS) {
            val authViewModel: AuthViewModel = viewModel(factory = androidVmFactory)
            val doLogout = {
                cartViewModel.clearOnLogout()
                settingsViewModel.clearProfileState()
                authViewModel.logout()
                navController.navigate(Routes.LOGIN) {
                    popUpTo(0) { inclusive = true }
                }
            }
            SettingsScreen(
                settingsViewModel = settingsViewModel,
                onBack = { navController.popBackStack() },
                onLogout = { doLogout() },
                onNavigateToLanding = {
                    navController.navigate(Routes.LANDING) { popUpTo(0) { inclusive = true } }
                },
                onNavigateToEditProfile = { navController.navigate(Routes.EDIT_PROFILE) },
                onNavigateToChangePassword = { navController.navigate(Routes.CHANGE_PASSWORD) },
                onNavigateToFaq = { navController.navigate(Routes.FAQ) },
                onNavigateToSupport = { navController.navigate(Routes.SUPPORT) },
                onNavigateToTerms = { navController.navigate(Routes.TERMS) }
            )
        }

        composable(Routes.EDIT_PROFILE) {
            EditProfileScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() },
                onNavigateToChatbot = { navController.navigate(Routes.CHATBOT) }
            )
        }

        composable(Routes.CHANGE_PASSWORD) {
            ChangePasswordScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.FAQ) { FaqScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.SUPPORT) { ContactSupportScreen(onBack = { navController.popBackStack() }) }
        composable(Routes.TERMS) { TermsAndPrivacyScreen(onBack = { navController.popBackStack() }) }

        // ── Admin screens ─────────────────────────────────────────────────────

        composable(Routes.ADMIN_DASHBOARD) {
            val adminDashboardViewModel: AdminDashboardViewModel = viewModel()
            val authViewModel: AuthViewModel = viewModel(factory = androidVmFactory)
            AdminDashboardScreen(
                viewModel = adminDashboardViewModel,
                authViewModel = authViewModel,
                navController = navController,
                onTabSelected = { tab -> navigateToAdminTab(tab) }
            )
        }

        composable(Routes.ADMIN_APPROVALS) {
            val authViewModel: AuthViewModel = viewModel(factory = androidVmFactory)
            AdminApprovalsScreen(
                authViewModel = authViewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable("activity_log") {
            AdminActivityLogScreen(
                navController = navController,
                onTabSelected = { tab -> navigateToAdminTab(tab) }
            )
        }

        composable(Routes.ADMIN_MENU) {
            val adminMenuViewModel: AdminMenuViewModel = viewModel()
            AdminMenuManagementScreen(
                viewModel = adminMenuViewModel,
                onBack = { navController.popBackStack() },
                onNavigateToAddItem = { adminMenuViewModel.openAddDialog() },
                onNavigateToEditItem = { itemId ->
                    val item = adminMenuViewModel.items.find { it.id == itemId }
                    if (item != null) adminMenuViewModel.openEditDialog(item)
                },
                onTabSelected = { tab -> navigateToAdminTab(tab) }
            )
        }

        composable(
            route = "admin_inventory?tab={tab}",
            arguments = listOf(navArgument("tab") { defaultValue = "0" })
        ) { backStackEntry ->
            val tabArg = backStackEntry.arguments?.getString("tab")?.toIntOrNull() ?: 0
            val adminInventoryViewModel: AdminInventoryViewModel = viewModel()
            LaunchedEffect(tabArg) {
                adminInventoryViewModel.selectedTab = tabArg
            }
            AdminInventoryScreen(
                viewModel = adminInventoryViewModel,
                onTabSelected = { tab -> navigateToAdminTab(tab) }
            )
        }

        composable(
            route = "admin_orders?filter={filter}",
            arguments = listOf(navArgument("filter") { defaultValue = "This Week" })
        ) { _ ->
            val adminOrderViewModel: AdminOrderViewModel = viewModel()
            AdminOrderManagementScreen(
                viewModel = adminOrderViewModel,
                onTabSelected = { tab -> navigateToAdminTab(tab) }
            )
        }

        composable(Routes.ADMIN_MORE) {
            val authViewModel: AuthViewModel = viewModel(factory = androidVmFactory)
            val doLogout = {
                cartViewModel.clearOnLogout()
                settingsViewModel.clearProfileState()
                authViewModel.logout()
                navController.navigate(Routes.LOGIN) {
                    popUpTo(0) { inclusive = true }
                }
            }
            AdminMoreScreen(
                onAdminApprovalsClick = { navController.navigate(Routes.ADMIN_APPROVALS) },
                onSettingsClick = { navController.navigate(Routes.ADMIN_SETTINGS) },
                onLogout = { doLogout() },
                onTabSelected = { tab -> navigateToAdminTab(tab) }
            )
        }

        composable(Routes.ADMIN_SETTINGS) {
            val authViewModel: AuthViewModel = viewModel(factory = androidVmFactory)
            val doLogout = {
                cartViewModel.clearOnLogout()
                settingsViewModel.clearProfileState()
                authViewModel.logout()
                navController.navigate(Routes.LOGIN) {
                    popUpTo(0) { inclusive = true }
                }
            }
            AdminSettingsScreen(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() },
                onLogout = { doLogout() },
                onNavigateToEditProfile = { navController.navigate(Routes.EDIT_PROFILE) }
            )
        }

        composable(
            route = "sales_screen/{period}",
            arguments = listOf(navArgument("period") { type = NavType.StringType })
        ) { backStackEntry ->
            val period = backStackEntry.arguments?.getString("period") ?: "This Week"
            val salesViewModel: SalesViewModel = viewModel()
            SalesScreen(
                viewModel = salesViewModel,
                navController = navController,
                initialPeriod = period
            )
        }

        composable(
            route = "sales_order_detail/{orderId}",
            arguments = listOf(navArgument("orderId") { type = NavType.StringType })
        ) { backStackEntry ->
            val orderId = backStackEntry.arguments?.getString("orderId").orEmpty()
            val salesViewModel: SalesViewModel = viewModel()
            SalesOrderDetailScreen(
                orderId = orderId,
                viewModel = salesViewModel,
                navController = navController
            )
        }

        composable(
            route = "users_screen/{period}",
            arguments = listOf(navArgument("period") { type = NavType.StringType })
        ) { backStackEntry ->
            val period = backStackEntry.arguments?.getString("period") ?: "This Week"
            val usersViewModel: UsersViewModel = viewModel()
            UsersScreen(
                viewModel = usersViewModel,
                navController = navController,
                periodFilter = period
            )
        }

        composable(
            route = "user_detail/{userId}",
            arguments = listOf(navArgument("userId") { type = NavType.StringType })
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString("userId").orEmpty()
            val usersViewModel: UsersViewModel = viewModel()
            val detailViewModel: UserDetailViewModel = viewModel()
            UserDetailScreen(
                userId = userId,
                usersViewModel = usersViewModel,
                detailViewModel = detailViewModel,
                navController = navController
            )
        }
    }
}