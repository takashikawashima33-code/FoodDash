package com.fooddash.app.navigation

object Routes {
    // ── Pre-Authentication & Onboarding ─────────────────────────────
    const val SPLASH = "splash"
    const val LANDING = "landing"
    const val LANDING_ITEM_DETAIL = "landing_item_detail/{itemId}"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val FORGOT_PASSWORD = "forgot_password"
    const val OTP_VERIFICATION = "otp_verification"

    // ── Main Customer Routes ─────────────────────────────────────────
    const val HOME = "home"
    const val DASHBOARD = "dashboard"
    const val MENU_LIST = "menu_list"
    const val FOOD_DETAILS = "food_details/{itemId}"
    const val CART = "cart"
    const val CHECKOUT = "checkout"
    const val ORDER_PLACED = "order_placed/{orderId}"
    const val FAVORITES = "favorites"
    const val ORDERS = "orders"
    const val ORDER_TRACKING = "order_tracking/{orderId}"
    const val ORDER_PICKUP_QR = "order_pickup_qr/{orderId}"
    const val NOTIFICATIONS = "notifications"
    const val RATING = "rating/{orderId}"
    const val CHATBOT = "chatbot"
    const val SUGGESTIONS = "suggestions"
    const val SETTINGS = "settings"

    // ── Settings Sub-Routes ──────────────────────────────────────────
    const val EDIT_PROFILE = "edit_profile"
    const val CHANGE_PASSWORD = "change_password"
    const val FAQ = "faq"
    const val SUPPORT = "support"
    const val TERMS = "terms"

    // ── Admin Routes ──────────────────────────────────────────────────
    const val ADMIN_DASHBOARD = "admin_dashboard"
    const val ADMIN_APPROVALS = "admin_approvals"
    const val ADMIN_MENU = "admin_menu"
    const val ADMIN_INVENTORY = "admin_inventory"
    const val ADMIN_ORDERS = "admin_orders"
    const val ADMIN_NOTIFICATIONS = "admin_notifications"
    const val ADMIN_MORE = "admin_more"
    const val ADMIN_SETTINGS = "admin_settings"

    // ── Navigation Helper Functions ──────────────────────────────────
    fun landingItemDetail(itemId: String) = "landing_item_detail/$itemId"
    fun foodDetails(itemId: String) = "food_details/$itemId"
    fun orderTracking(orderId: String) = "order_tracking/$orderId"
    fun orderPickupQr(orderId: String) = "order_pickup_qr/$orderId"
    fun rating(orderId: String) = "rating/$orderId"
}