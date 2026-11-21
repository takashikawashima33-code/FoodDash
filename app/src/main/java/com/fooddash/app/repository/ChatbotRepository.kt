package com.fooddash.app.repository

import android.util.Log
import com.fooddash.app.BuildConfig
import com.fooddash.app.model.ChatMessage
import com.fooddash.app.model.SenderRole
import com.fooddash.app.viewmodel.ChatSession
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

// ─────────────────────────────────────────────────────────────────────────────
// Cart bridge. The chatbot never touches your cart storage directly; implement
// this interface on top of your existing CartRepository / CartViewModel and pass
// it to ChatbotRepository(cart = ...). If you pass null, cart intents reply with
// "tap the + button" instead of failing.
// ─────────────────────────────────────────────────────────────────────────────
data class ChatCartLine(
    val itemId: String,
    val name: String,
    val price: Double,
    val quantity: Int,
    val specialRequest: String = ""
)

interface ChatCartGateway {
    suspend fun lines(): List<ChatCartLine>
    suspend fun add(itemId: String, name: String, price: Double, quantity: Int)
    suspend fun setQuantity(itemId: String, quantity: Int)
    suspend fun remove(itemId: String)
    suspend fun clear()
    suspend fun setSpecialRequest(itemId: String, text: String)
}

internal data class MenuEntry(
    val id: String,
    val name: String,
    val price: Double,
    val category: String,
    val description: String,
    val stock: Long?,            // null or negative = unlimited
    val orderable: Boolean,
    val unavailableReason: String?,
    val featured: Boolean,
    val rating: Double
)

private data class Mention(val item: MenuEntry, val start: Int, val end: Int)

class ChatbotRepository(
    private val cart: ChatCartGateway? = null,
    // Put OPENROUTER_API_KEY in local.properties and expose it via buildConfigField.
    // Never hardcode it in source (anyone can extract it from the APK).
    private val openRouterApiKey: String = BuildConfig.OPENROUTER_API_KEY
) {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    // Conversation state for multi-turn flows ("how many servings?", "clear cart? yes")
    private var pendingItem: MenuEntry? = null
    private var lastItem: MenuEntry? = null
    private var awaitingClearConfirm = false

    // ── Firestore path helpers ────────────────────────────────────────────────

    private fun userRef(uid: String) =
        firestore.collection("users").document(uid)

    private fun sessionRef(uid: String, sessionId: String) =
        userRef(uid).collection("chatSessions").document(sessionId)

    private fun messagesRef(uid: String, sessionId: String) =
        sessionRef(uid, sessionId).collection("messages")

    // ── Active session persistence ────────────────────────────────────────────

    suspend fun saveActiveSessionId(sessionId: String) {
        val uid = auth.currentUser?.uid ?: return
        try {
            userRef(uid).set(
                mapOf("activeSessionId" to sessionId),
                SetOptions.merge()
            ).await()
        } catch (_: Exception) {}
    }

    suspend fun loadActiveSessionId(): String {
        val uid = auth.currentUser?.uid ?: return "default_session"
        return try {
            val doc = userRef(uid).get().await()
            doc.getString("activeSessionId") ?: "default_session"
        } catch (_: Exception) { "default_session" }
    }

    // ═════════════════════════════════════════════════════════════════════════
    // PUBLIC ENTRY POINT  (signature unchanged, so your ViewModel keeps working)
    // 1) deterministic rules + live Firestore data + cart actions
    // 2) otherwise the LLM, grounded with live menu / stock / order / cart
    // ═════════════════════════════════════════════════════════════════════════

    suspend fun sendMessage(history: List<ChatMessage>, currentMessage: String): String =
        withContext(Dispatchers.IO) {
            try {
                val menu = loadMenu()
                handleLocally(currentMessage, menu)?.let { return@withContext it }
                askLlm(history, currentMessage, menu)
            } catch (e: Exception) {
                Log.e("ChatbotRepo", "sendMessage error: ${e.message}", e)
                generateSmartFallbackResponse(currentMessage)
            }
        }

    // ── Menu loading ──────────────────────────────────────────────────────────

    private suspend fun loadMenu(): List<MenuEntry> = try {
        firestore.collection("menuItems").get().await().documents.mapNotNull { d ->
            val name = d.getString("name") ?: return@mapNotNull null
            val stock = d.getLong("stock")
            val flagsOk = listOf("available", "isAvailable", "availableToday", "isAvailableToday", "inStock")
                .all { d.getBoolean(it) != false }
            val soldOutFlag = d.getBoolean("soldOut") == true || d.getBoolean("isSoldOut") == true
            val outOfStock = stock != null && stock == 0L
            val reason = when {
                soldOutFlag || outOfStock -> "sold out"
                !flagsOk -> "not available today"
                else -> null
            }
            MenuEntry(
                id = d.id,
                name = name,
                price = d.getDouble("price") ?: d.getDouble("amount") ?: 0.0,
                category = d.getString("category") ?: "Meal",
                description = d.getString("description") ?: "",
                stock = stock,
                orderable = reason == null,
                unavailableReason = reason,
                featured = d.getBoolean("featured") == true,
                rating = d.getDouble("rating") ?: 0.0
            )
        }
    } catch (e: Exception) {
        Log.e("ChatbotRepo", "loadMenu failed: ${e.message}", e)
        emptyList()
    }

    // ── Latest order ──────────────────────────────────────────────────────────

    private suspend fun latestOrder(): DocumentSnapshot? {
        val user = auth.currentUser ?: return null
        return try {
            // No orderBy on purpose: avoids needing a composite index.
            val snap = firestore.collection("orders")
                .whereEqualTo("userId", user.uid).get().await()
            snap.documents.maxByOrNull {
                it.getLong("createdAtMillis") ?: it.getLong("timestamp") ?: 0L
            }
        } catch (_: Exception) { null }
    }

    suspend fun getLatestUserOrderSummary(): String {
        if (auth.currentUser == null) return "User is not logged in."
        val doc = latestOrder() ?: return "No recent orders found for this account."
        val status = doc.getString("status") ?: "Pending"
        val total = doc.getDouble("total") ?: doc.getDouble("totalAmount") ?: 0.0
        val items = (doc.get("items") as? List<*>)?.mapNotNull {
            (it as? Map<*, *>)?.get("name")?.toString()
        }?.joinToString(", ") ?: "Ordered items"
        return "Order #${doc.id} | Status: $status | Items: $items | Total: ${peso(total)}"
    }

    suspend fun getMenuItemsSummary(): String = menuSummary(loadMenu())

    private fun menuSummary(menu: List<MenuEntry>): String {
        if (menu.isEmpty()) return "No menu items listed currently."
        return menu.joinToString("\n") { m ->
            val state = if (m.orderable) {
                val s = m.stock
                if (s != null && s in 1..5) "Available, only $s left" else "Available"
            } else "Unavailable (${m.unavailableReason})"
            "- ${m.name} (${m.category}) - ${peso(m.price)} [$state]" +
                    if (m.description.isNotBlank()) " - ${m.description}" else ""
        }
    }

    private suspend fun getUserName(): String = try {
        val uid = auth.currentUser?.uid
        if (uid == null) "Student" else {
            val doc = userRef(uid).get().await()
            doc.getString("fullName") ?: doc.getString("name") ?: "Student"
        }
    } catch (_: Exception) { "Student" }

    // ═════════════════════════════════════════════════════════════════════════
    // LOCAL INTENT ENGINE
    // ═════════════════════════════════════════════════════════════════════════

    private suspend fun handleLocally(raw: String, menu: List<MenuEntry>): String? {
        val q = norm(raw)
        if (q.isEmpty()) return null
        val tokens = q.split(" ")
        val tl = isTagalogQuery(q)

        // 0. Multi-turn state ────────────────────────────────────────────────
        if (awaitingClearConfirm) {
            awaitingClearConfirm = false
            if (q in YES) {
                cart?.clear()
                return t(tl, "Done! Your cart is now empty.", "Tapos na! Wala nang laman ang cart mo.")
            }
            if (q in NO) return t(tl, "Okay, I kept your cart as is.", "Sige, hindi ko ginalaw ang cart mo.")
        }
        pendingItem?.let { item ->
            pendingItem = null
            val qty = tokens.firstNotNullOfOrNull { parseQty(it) }
            if (qty != null) return addToCart(listOf(item to qty), tl)
            if (q in NO || q.contains("never mind") || q.contains("nevermind") || q.contains("cancel"))
                return t(tl, "No problem! Let me know whenever you need assistance.", "Sige, sabihin mo lang kung may kailangan ka.")
        }

        // 1. Greetings / small talk ─────────────────────────────────────────
        when (q) {
            "hi", "hello", "hey", "hi there", "hello there" ->
                return if (q.startsWith("hello")) "Hi there! What would you like to order today?"
                else "Hello! Welcome to FoodDash! How can I help you today?"
            "kumusta", "kamusta" -> return "Kumusta! Welcome sa FoodDash. Ano ang gusto mong i-order ngayon?"
            "good morning" -> return "Good morning! Ready to order something delicious?"
            "good afternoon" -> return "Good afternoon! What can I get for you today?"
            "good evening" -> return "Good evening! Welcome to FoodDash."
            "what" -> return "I'm here to help! What would you like to know about FoodDash?"
        }

        val mentions = findMentions(tokens, menu)

        // 2. Cart: clear / more / change quantity / remove ─────────────────
        if (Regex("\\b(clear|empty|alisin lahat)\\b.*\\bcart\\b").containsMatchIn(q)) {
            awaitingClearConfirm = true
            return t(tl, "Are you sure you want to remove all items from your cart? (yes / no)",
                "Sigurado ka bang gusto mong alisin lahat ng laman ng cart? (oo / hindi)")
        }
        val last = lastItem
        if (last != null && Regex("\\b(add (one|1) more|one more|another one|isa pa)\\b").containsMatchIn(q)) {
            return addToCart(listOf(last to 1), tl)
        }
        if (last != null && Regex("\\b(change|update|make)\\b.*\\bto (\\d+|one|two|three|four|five)\\b").containsMatchIn(q)) {
            val qty = tokens.reversed().firstNotNullOfOrNull { parseQty(it) }
            if (qty != null) return setCartQuantity(last, qty, tl)
        }
        if (mentions.isNotEmpty() && tokens.any { it in setOf("remove", "delete", "tanggalin", "alisin") }) {
            return removeFromCart(mentions.first().item, tl)
        }

        // 3. Questions about a specific item: price / details / availability ──
        if (mentions.isNotEmpty() && !isAddVerb(tokens)) {
            val item = mentions.first().item
            lastItem = item
            if (Regex("\\b(how much|price|cost|magkano|presyo)\\b").containsMatchIn(q))
                return t(tl, "${item.name} costs ${peso(item.price)}.", "${peso(item.price)} ang ${item.name}.")
            if (Regex("\\b(available|sold out|out of stock|in stock|stock|still have|do you have|meron|mayroon|ubos|may)\\b").containsMatchIn(q))
                return availabilityReply(item, tl)
            if (Regex("\\b(what is|what s|tell me|describe|ingredients?|included?|spicy|come with|serving|ano ang)\\b").containsMatchIn(q))
                return detailsReply(item)
        }

        // 4. Add to cart ───────────────────────────────────────────────────
        if (mentions.isNotEmpty() && isAddVerb(tokens)) {
            val wanted = mentions.map { m -> m to quantityBefore(tokens, m.start) }
            if (wanted.size == 1 && wanted[0].second == null) {
                val item = wanted[0].first.item
                lastItem = item
                if (!item.orderable) return notOrderableReply(item, tl)
                pendingItem = item
                return t(tl, "Sure! How many servings of ${item.name} would you like?",
                    "Sige! Ilang serving ng ${item.name} ang gusto mo?")
            }
            return addToCart(wanted.map { it.first.item to (it.second ?: 1) }, tl)
        }

        // 5. Cart summary / checkout ───────────────────────────────────────
        if (Regex("\\b(my cart|order summary|my total|how many items|is my order correct|cart total)\\b").containsMatchIn(q))
            return cartSummary(tl)
        if (Regex("\\b(checkout|check out)\\b").containsMatchIn(q) && !q.startsWith("how"))
            return cartSummary(tl) + "\n\n" + t(tl,
                "Open your Cart and tap Checkout, then choose GCash or card to pay.",
                "Buksan ang Cart at i-tap ang Checkout, tapos pumili ng GCash o card.")

        // 6. Live order tracking ──────────────────────────────────────────
        orderIntent(q)?.let { kind -> return orderReply(kind, latestOrder(), tl) }

        // 7. Menu browsing ─────────────────────────────────────────────────
        if (Regex("\\b(cheap|cheapest|affordable|lowest priced|mura|pinakamura)\\b").containsMatchIn(q)) {
            val sorted = menu.filter { it.orderable }.sortedBy { it.price }
            if (sorted.isEmpty()) return "Nothing is available right now. Please check again later."
            return if (q.contains("cheapest") || q.contains("lowest") || q.contains("pinakamura"))
                "The cheapest available item is ${sorted[0].name} at ${peso(sorted[0].price)}."
            else listText("Here are some affordable options:", sorted.take(5))
        }
        if (Regex("\\b(recommend|best seller|bestseller|best selling|popular|surprise me|hungry|gutom|suggest|know what to order)\\b").containsMatchIn(q)) {
            val picks = menu.filter { it.orderable }
                .sortedWith(compareByDescending<MenuEntry> { it.featured }.thenByDescending { it.rating })
                .take(5)
            if (picks.isEmpty()) return "Nothing is available right now. Please check again later."
            return listText("Here are today's popular and available picks:", picks)
        }
        if (Regex("\\b(menu|what foods? do you have|what do you have|available foods?|available items|foods? available|what s available)\\b").containsMatchIn(q)) {
            val avail = menu.filter { it.orderable }
            if (avail.isEmpty()) return "Nothing is available right now. Please check again later."
            val soldOut = menu.size - avail.size
            return listText("Here is what's available today:", avail) +
                    if (soldOut > 0) "\n($soldOut item(s) currently sold out.)" else ""
        }
        if (Regex("\\b(do you have|do you still have|what .{0,20} do you have|meron|mayroon)\\b").containsMatchIn(q)) {
            val hits = searchMenu(tokens, menu)
            if (hits.isNotEmpty()) {
                val avail = hits.filter { it.orderable }
                return if (avail.isNotEmpty()) listText("Yes! Here's what's available:", avail)
                else "We have ${hits.joinToString(", ") { it.name }}, but it's currently unavailable."
            }
            // no hit -> let the LLM answer from the live menu (e.g. "vegetarian")
        }

        // 8. Static FAQ (English only; Tagalog messages go to the LLM) ──────
        if (!tl) {
            FAQ_RULES.firstOrNull { it.first.containsMatchIn(q) }?.let { return it.second }
        }

        // 9. Special requests ──────────────────────────────────────────────
        if (Regex("\\b(less rice|extra rice|no vegetables|no ice|no onions?|separate the sauce|extra sauce|make it spicy|not spicy|special request|walang (gulay|yelo))\\b")
                .containsMatchIn(q)
        ) return specialRequestReply(raw.trim(), tl)

        return null   // not handled locally -> LLM
    }

    // ── Intent actions ────────────────────────────────────────────────────────

    private suspend fun addToCart(wanted: List<Pair<MenuEntry, Int>>, tl: Boolean): String {
        val gw = cart ?: return t(tl,
            "I can't edit your cart from here yet. Please tap the + button on the item in Home or Menu.",
            "Hindi ko pa ma-edit ang cart mo dito. I-tap ang + button sa item sa Home o Menu.")
        val inCart = gw.lines().associate { it.itemId to it.quantity }
        val added = mutableListOf<String>()
        val problems = mutableListOf<String>()
        for ((item, qty) in wanted) {
            val s = item.stock
            when {
                qty !in 1..20 -> problems += "I can add 1 to 20 servings at a time"
                !item.orderable -> problems += "${item.name} is currently ${item.unavailableReason}, so it can't be added to your cart"
                s != null && s >= 0 && qty + (inCart[item.id] ?: 0) > s -> problems += "only $s ${item.name} left"
                else -> {
                    gw.add(item.id, item.name, item.price, qty)
                    added += "$qty × ${item.name}"
                    lastItem = item
                }
            }
        }
        val sb = StringBuilder()
        if (added.isNotEmpty()) sb.append(t(tl, "I've added ${added.joinToString(", ")} to your cart.",
            "Naidagdag ko na ang ${added.joinToString(", ")} sa cart mo."))
        if (problems.isNotEmpty()) {
            if (sb.isNotEmpty()) sb.append("\n")
            sb.append(t(tl, "Sorry, ${problems.joinToString("; ")}.", "Pasensya na, ${problems.joinToString("; ")}."))
        }
        if (added.isNotEmpty()) sb.append("\n\n").append(cartSummary(tl)).append("\n")
            .append(t(tl, "Would you like to order anything else?", "May gusto ka pa bang i-order?"))
        return sb.toString()
    }

    private suspend fun setCartQuantity(item: MenuEntry, qty: Int, tl: Boolean): String {
        val gw = cart ?: return t(tl, "I can't edit your cart from here yet.", "Hindi ko pa ma-edit ang cart mo dito.")
        if (qty !in 1..20) return t(tl, "Please choose a quantity from 1 to 20.", "Pumili ng 1 hanggang 20.")
        val s = item.stock
        if (s != null && s >= 0 && qty > s) return t(tl, "Sorry, only $s ${item.name} left.", "Pasensya na, $s na lang ang ${item.name}.")
        if (gw.lines().none { it.itemId == item.id })
            return t(tl, "${item.name} isn't in your cart yet. Want me to add it?", "Wala pa ang ${item.name} sa cart mo. Idagdag ko ba?")
        gw.setQuantity(item.id, qty)
        return t(tl, "Sure! I've updated ${item.name} to $qty.", "Sige! Ginawa kong $qty ang ${item.name}.") + "\n\n" + cartSummary(tl)
    }

    private suspend fun removeFromCart(item: MenuEntry, tl: Boolean): String {
        val gw = cart ?: return t(tl, "I can't edit your cart from here yet.", "Hindi ko pa ma-edit ang cart mo dito.")
        if (gw.lines().none { it.itemId == item.id })
            return t(tl, "${item.name} isn't in your cart.", "Wala ang ${item.name} sa cart mo.")
        gw.remove(item.id)
        return t(tl, "No problem! I've removed ${item.name} from your cart.", "Sige! Inalis ko na ang ${item.name} sa cart mo.") +
                "\n\n" + cartSummary(tl)
    }

    private suspend fun cartSummary(tl: Boolean): String {
        val gw = cart ?: return t(tl, "Open the Cart tab to see your current order summary.", "Buksan ang Cart tab para makita ang order summary mo.")
        val lines = gw.lines()
        if (lines.isEmpty()) return t(tl, "Your cart is empty. Want to see the menu?", "Walang laman ang cart mo. Gusto mo bang makita ang menu?")
        val total = lines.sumOf { it.price * it.quantity }
        val body = lines.joinToString("\n") {
            "• ${it.quantity} × ${it.name} – ${peso(it.price * it.quantity)}" +
                    if (it.specialRequest.isNotBlank()) " (${it.specialRequest})" else ""
        }
        return t(tl, "Here is your current order summary:", "Ito ang order summary mo:") +
                "\n$body\n" + t(tl, "Total: ", "Kabuuan: ") + peso(total) +
                " (${lines.sumOf { it.quantity }} item(s))"
    }

    private suspend fun specialRequestReply(text: String, tl: Boolean): String {
        val gw = cart
        val target = lastItem
        if (gw != null && target != null && gw.lines().any { it.itemId == target.id }) {
            gw.setSpecialRequest(target.id, text)
            return t(tl,
                "I've noted \"$text\" on your ${target.name}. The canteen will confirm if they can accommodate it when preparing your order.",
                "Naitala ko ang \"$text\" sa ${target.name} mo. Kokumpirmahin ng canteen kung maaari ito.")
        }
        return t(tl,
            "Of course! Tell me which item it's for (add it to your cart first), and I'll include your request. The canteen will confirm whether they can accommodate it.",
            "Sige! Sabihin mo kung para saan na item (idagdag muna sa cart), at isasama ko ang request mo. Kokumpirmahin ng canteen kung maaari.")
    }

    private fun availabilityReply(item: MenuEntry, tl: Boolean): String {
        if (!item.orderable) return notOrderableReply(item, tl)
        val s = item.stock
        return when {
            s != null && s in 1..5 -> t(tl, "Yes, ${item.name} is available, but only $s left!", "Meron pang ${item.name}, pero $s na lang!")
            else -> t(tl, "Yes! ${item.name} is available today (${peso(item.price)}).", "Oo! Available ang ${item.name} ngayon (${peso(item.price)}).")
        }
    }

    private fun notOrderableReply(item: MenuEntry, tl: Boolean) = t(tl,
        "Sorry, ${item.name} is currently ${item.unavailableReason}, so it can't be added to your cart. Please check with the canteen staff for restocking.",
        "Pasensya na, ${item.name} ay ${if (item.unavailableReason == "sold out") "ubos na" else "hindi available ngayon"}. Magtanong sa canteen staff tungkol sa restock.")

    private fun detailsReply(item: MenuEntry): String {
        val desc = if (item.description.isNotBlank()) " ${item.description}." else ""
        val state = if (item.orderable) "Currently available." else "Currently ${item.unavailableReason}."
        return "${item.name} (${item.category}) – ${peso(item.price)}.$desc $state " +
                "For details like spice level or inclusions, please ask the canteen staff."
    }

    // ── Order tracking ────────────────────────────────────────────────────────

    private fun orderIntent(q: String): String? = when {
        Regex("\\b(what is my order number|my order number)\\b").containsMatchIn(q) -> "number"
        Regex("\\b(is my payment successful|payment status|did my payment|payment go through)\\b").containsMatchIn(q) -> "payment"
        Regex("\\b(what time will my order be ready|how long will my order)\\b").containsMatchIn(q) -> "eta"
        Regex("\\b(where is my order|where s my order|track|order status|status of my order|is my order (confirmed|ready)|my order ready|is my food (ready|being prepared)|nasaan (na )?ang order)\\b").containsMatchIn(q) -> "status"
        else -> null
    }

    private fun orderReply(kind: String, doc: DocumentSnapshot?, tl: Boolean): String {
        if (auth.currentUser == null) return t(tl, "Please log in so I can check your orders.", "Mag-log in muna para ma-check ko ang orders mo.")
        if (doc == null) return t(tl, "I couldn't find a recent order for your account.", "Wala akong makitang recent order sa account mo.")
        val id = doc.getString("orderId") ?: doc.id
        val status = doc.getString("status") ?: "Order Placed"
        val s = status.lowercase()
        return when (kind) {
            "number" -> "Your latest order number is #$id."
            "payment" -> {
                val pay = doc.getString("paymentStatus") ?: "Unknown"
                if (pay.equals("paid", true)) "Your payment for order #$id is verified (Paid). ✅"
                else "Order #$id payment status: $pay. If it failed, please check your payment details or try another payment method."
            }
            "eta" -> doc.getString("pickupTimeLabel")?.let { "Order #$id is estimated to be ready in $it." }
                ?: "I couldn't find an estimated time for order #$id. Please check with the canteen staff."
            else -> when {
                "ready" in s -> "Yes! Order #$id is ready. Please proceed to the SPCBA canteen pickup counter and present your order number or QR code."
                "prepar" in s -> "Order #$id is currently being prepared by the canteen staff. You'll get a notification when it's ready."
                "complet" in s -> "Order #$id is completed (already picked up). Enjoy your meal!"
                "cancel" in s -> "Order #$id was cancelled. If this is a mistake, please contact the canteen administrator."
                else -> "Order #$id is confirmed (status: $status). The canteen hasn't started preparing it yet. You'll get a pickup notification when it's ready."
            }
        }
    }

    // ── Matching helpers ──────────────────────────────────────────────────────

    private fun findMentions(tokens: List<String>, menu: List<MenuEntry>): List<Mention> {
        val found = mutableListOf<Mention>()
        for (item in menu) {
            val nameTokens = norm(item.name).split(" ").filter { it.isNotEmpty() }
            if (nameTokens.isEmpty()) continue
            var i = 0
            while (i + nameTokens.size <= tokens.size) {
                if (nameTokens.indices.all { j -> tokensMatch(tokens[i + j], nameTokens[j]) }) {
                    found += Mention(item, i, i + nameTokens.size); break
                }
                i++
            }
        }
        // keep the longest mention when one contains another ("fried chicken" vs "chicken")
        return found.filter { m ->
            found.none { o -> o !== m && o.start <= m.start && o.end >= m.end && (o.end - o.start) > (m.end - m.start) }
        }.sortedBy { it.start }
    }

    private fun tokensMatch(a: String, b: String): Boolean =
        a == b ||
                (b.length >= 3 && a.removeSuffix("s") == b.removeSuffix("s")) ||
                (a.length >= 5 && b.length >= 5 && levenshtein(a, b) <= 1)

    private fun quantityBefore(tokens: List<String>, start: Int): Int? {
        var i = start - 1
        while (i >= 0 && tokens[i] in FILLER) i--
        if (i < 0) return null
        val tok = tokens[i].removeSuffix("x")
        return parseQty(tok, allowArticles = true)
    }

    private fun parseQty(token: String, allowArticles: Boolean = false): Int? {
        token.toIntOrNull()?.let { return it }
        if (allowArticles && (token == "a" || token == "an")) return 1
        return NUMBER_WORDS[token]
    }

    private fun isAddVerb(tokens: List<String>) =
        tokens.any { it in setOf("add", "order", "want", "get", "buy", "gusto", "umorder", "idagdag", "bili") } ||
                tokens.take(2) == listOf("i", "ll") || tokens.take(3) == listOf("i", "ll", "have")

    private fun searchMenu(tokens: List<String>, menu: List<MenuEntry>): List<MenuEntry> {
        val terms = tokens.filter { it.length >= 3 && it !in SEARCH_STOP }.map { it.removeSuffix("s") }
        if (terms.isEmpty()) return emptyList()
        return menu.filter { m ->
            val hay = "${m.name} ${m.category} ${m.description}".lowercase()
            terms.any { hay.contains(it) }
        }
    }

    private fun listText(title: String, items: List<MenuEntry>): String =
        title + "\n" + items.take(15).joinToString("\n") { "• ${it.name} (${it.category}) – ${peso(it.price)}" }

    // ── Small utilities ───────────────────────────────────────────────────────

    private fun norm(s: String) = s.lowercase()
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ").trim()

    private fun peso(v: Double) = if (v % 1.0 == 0.0) "₱${v.toLong()}" else "₱%.2f".format(v)

    private fun t(tagalog: Boolean, en: String, fil: String) = if (tagalog) fil else en

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]; dp[0] = i
            for (j in 1..b.length) {
                val tmp = dp[j]
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = tmp
            }
        }
        return dp[b.length]
    }

    // ═════════════════════════════════════════════════════════════════════════
    // LLM (only for what the rules above can't answer)
    // ═════════════════════════════════════════════════════════════════════════

    private suspend fun askLlm(history: List<ChatMessage>, currentMessage: String, menu: List<MenuEntry>): String {
        val systemPrompt = buildSystemInstructions(menu)
        val messages = JSONArray()
        messages.put(JSONObject().apply { put("role", "system"); put("content", systemPrompt) })

        val prior = if (history.isNotEmpty()) history.dropLast(1) else emptyList()
        for (msg in prior.takeLast(12)) {
            messages.put(JSONObject().apply {
                put("role", if (msg.role == SenderRole.USER) "user" else "assistant")
                put("content", msg.text)
            })
        }
        messages.put(JSONObject().apply { put("role", "user"); put("content", currentMessage) })

        val body = JSONObject().apply {
            put("models", JSONArray().apply {
                put("inclusionai/ling-3.2-flash:free")
                put("deepseek/deepseek-r1-0528:free")
                put("google/gemma-3-27b-it:free")
            })
            put("messages", messages)
            put("max_tokens", 1024)
            put("temperature", 0.5)
        }.toString().toRequestBody("application/json".toMediaType())

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .post(body)
            .addHeader("Authorization", "Bearer $openRouterApiKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("HTTP-Referer", "https://fooddash.app")
            .addHeader("X-Title", "FoodDash AI")
            .build()

        client.newCall(request).execute().use { response ->
            val responseString = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                Log.e("ChatbotRepo", "OpenRouter failed: ${response.code} - $responseString")
                return generateSmartFallbackResponse(currentMessage)
            }
            val text = JSONObject(responseString)
                .optJSONArray("choices")?.optJSONObject(0)
                ?.optJSONObject("message")?.optString("content", "").orEmpty()
                .replace(Regex("(?s)<think>.*?</think>"), "")   // strip reasoning from deepseek-r1
                .trim()
            return if (text.isNotBlank()) text else generateSmartFallbackResponse(currentMessage)
        }
    }

    private suspend fun buildSystemInstructions(menu: List<MenuEntry>): String {
        val orderSummary = getLatestUserOrderSummary()
        val userName = getUserName()
        val cartText = try { cartSummary(false) } catch (_: Exception) { "Cart unavailable." }
        return """
            You are FoodDash AI, a friendly assistant for FoodDash, a pickup-only campus food ordering app at San Pedro College of Business Administration (SPCBA), Laguna, Philippines.

            LANGUAGE RULE: Reply in the same language as the user's latest message (English, Tagalog, or Taglish). Do not mix languages unless the user does.

            CURRENT USER: $userName

            LIVE MENU AND STOCK (from Firestore, this is the only source of truth):
            ${menuSummary(menu)}

            USER'S LATEST ORDER:
            $orderSummary

            USER'S CART:
            $cartText

            FIXED FACTS (never contradict these):
            - Pickup only at the SPCBA canteen pickup counter. There is NO delivery.
            - Payment is online only: GCash and credit/debit card. No cash, no pay-later. Payment must be completed at checkout.
            - Operating hours: Monday to Friday, 8:00 AM to 5:00 PM.
            - Order statuses: Order Placed, Preparing, Ready, Completed. Users get a notification when the order is ready and must show the order number or QR code.
            - Refunds, cancellations, double charges and pickup problems: direct the user to the canteen staff or FoodDash administrator.

            RULES:
            - Only mention menu items, prices and stock that appear in the live menu above. Never invent items or prices.
            - Never say an unavailable or sold-out item can be ordered.
            - You cannot change the cart yourself in this reply. If the user wants to add or remove something, tell them to say e.g. "Add 2 <item name>" using an exact menu item name.
            - For dietary or allergy questions, use only the menu descriptions and advise confirming with canteen staff.
            - Keep answers short, friendly and practical. If the question is out of scope, politely steer back to FoodDash, menu, orders, payment, or pickup.
        """.trimIndent()
    }

    // ── Firestore session CRUD (unchanged) ────────────────────────────────────

    suspend fun saveMessage(message: ChatMessage, sessionId: String = "default_session") {
        val uid = auth.currentUser?.uid ?: return
        try {
            sessionRef(uid, sessionId).set(
                mapOf("sessionId" to sessionId, "updatedAt" to message.timestamp),
                SetOptions.merge()
            ).await()

            messagesRef(uid, sessionId)
                .document(message.id)
                .set(mapOf(
                    "role" to if (message.role == SenderRole.USER) "user" else "bot",
                    "text" to message.text,
                    "timestamp" to message.timestamp
                )).await()
        } catch (_: Exception) {}
    }

    suspend fun loadHistory(sessionId: String = "default_session"): List<ChatMessage> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        return try {
            val snapshot = messagesRef(uid, sessionId)
                .orderBy("timestamp", Query.Direction.ASCENDING)
                .get().await()
            snapshot.documents.map { doc ->
                ChatMessage(
                    id = doc.id,
                    role = if (doc.getString("role") == "user") SenderRole.USER else SenderRole.BOT,
                    text = doc.getString("text") ?: "",
                    timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                )
            }
        } catch (_: Exception) { emptyList() }
    }

    suspend fun clearHistory(sessionId: String = "default_session") {
        val uid = auth.currentUser?.uid ?: return
        try {
            val snapshot = messagesRef(uid, sessionId).get().await()
            val batch = firestore.batch()
            snapshot.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            sessionRef(uid, sessionId).delete().await()
        } catch (_: Exception) {}
    }

    suspend fun loadAllSessions(): List<ChatSession> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        return try {
            val sessionsSnap = userRef(uid).collection("chatSessions").get().await()
            sessionsSnap.documents.mapNotNull { sessionDoc ->
                val lastMsgSnap = sessionDoc.reference.collection("messages")
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(1).get().await()
                val lastMsg = lastMsgSnap.documents.firstOrNull() ?: return@mapNotNull null
                val msgCount = sessionDoc.reference.collection("messages").get().await().size()
                ChatSession(
                    sessionId = sessionDoc.id,
                    preview = lastMsg.getString("text")?.take(80) ?: "",
                    timestamp = lastMsg.getLong("timestamp") ?: 0L,
                    messageCount = msgCount
                )
            }.sortedByDescending { it.timestamp }
        } catch (_: Exception) { emptyList() }
    }

    // ── Offline / API-down fallback ───────────────────────────────────────────

    private fun isTagalogQuery(query: String): Boolean {
        val words = query.lowercase().split(Regex("\\W+"))
        val markers = setOf(
            "ano", "paano", "nasaan", "saan", "magkano", "pwede", "ba", "ako", "ko", "mo",
            "ng", "mga", "ang", "sa", "kumain", "kainin", "inumin", "tubig", "bayad",
            "magbayad", "bili", "umorder", "meron", "may", "wala", "gusto", "salamat",
            "po", "opo", "hindi", "oo", "bakit", "kailan", "sino", "hipon"
        )
        return words.any { it in markers }
    }

    private fun generateSmartFallbackResponse(query: String): String =
        if (isTagalogQuery(query))
            "⚠️ Pasensya na, hindi ko maintindihan o mahina ang koneksyon ngayon. Subukan mong itanong ulit, o tingnan ang 'Menu' at 'Orders' tab. Ako ang FoodDash AI para sa SPCBA canteen."
        else
            "⚠️ Sorry, I didn't understand that, or the AI service is temporarily unavailable. Could you rephrase your question? I can help with the menu, orders, payments, and pickups."

    // ═════════════════════════════════════════════════════════════════════════
    // Static data
    // ═════════════════════════════════════════════════════════════════════════

    private companion object {
        val YES = setOf("yes", "y", "yep", "yeah", "sure", "ok", "okay", "confirm", "oo", "opo", "sige")
        val NO = setOf("no", "n", "nope", "cancel", "hindi", "wag", "huwag", "ayoko")
        val FILLER = setOf("servings", "serving", "orders", "order", "pcs", "piece", "pieces", "of", "x", "more")
        val NUMBER_WORDS = mapOf(
            "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
            "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
            "isa" to 1, "dalawa" to 2, "tatlo" to 3, "apat" to 4, "lima" to 5
        )
        val SEARCH_STOP = setOf(
            "do", "you", "have", "any", "still", "with", "food", "foods", "menu", "meals", "meal",
            "available", "today", "some", "there", "the", "are", "what", "show", "got", "your",
            "meron", "mayroon", "kayo", "ba", "po", "ng", "may", "mga"
        )

        // phrase alternatives are regex fragments over normalized text (lowercase, punctuation -> space)
        private val FAQ_RAW: List<Pair<String, String>> = listOf(
            "what can you do|what do you do|can you help" to
                    "I can help you browse menus, place orders, check food availability, and track your pickup orders.",
            "help me|i need help" to "Of course! I can help you with menus, orders, payments, and pickups.",
            "how does fooddash work" to
                    "Simply browse the menu, add your favorite items to your cart, pay online, and pick up your order when it's ready!",
            "are you a real person|are you a robot|are you human|real person" to
                    "I'm FoodDash's AI assistant, here to help you with your food orders!",
            "thank you|thanks|salamat" to "You're welcome! Enjoy your meal!",
            "bye|goodbye|see you" to "Thank you for using FoodDash. See you again!",
            "never mind|nevermind" to "No problem! Let me know whenever you need assistance.",
            "can you do something else" to "I specialize in helping with FoodDash food ordering and pickup services.",

            // payments
            "pay cash|pay in cash|cash on pickup|cash payment" to "FoodDash currently supports online payments only.",
            "pay later|pay after" to "Sorry, payment must be completed during checkout.",
            "pay using gcash|pay with gcash|use gcash" to "Yes! Select GCash at checkout to proceed with payment.",
            "credit card|debit card|use my card" to "Yes! You can select credit or debit card if available.",
            "payment methods?|how do i pay|how to pay" to
                    "You can pay using the available online payment methods, such as GCash and credit or debit cards.",
            "payment failed|my payment failed|payment didn t go through" to
                    "Sorry about that! Please check your payment details or try another available payment method.",
            "charged twice|double charged|charged two times" to
                    "Please contact the FoodDash administrator for payment verification and assistance.",
            "pay before pickup|need to pay" to
                    "Yes! Your order must be successfully paid before it can be processed.",
            "how do i check ?out|how to check ?out" to
                    "Open your cart, review your order, select your payment method, and confirm your order.",
            "how do i order|how to order|how can i place an order|place an order" to
                    "Browse the menu, add items to your cart (or just tell me, e.g. \"Add 2 tocino\"), then open your cart and checkout to pay.",

            // pickup
            "do you deliver|delivery|deliver" to "FoodDash currently supports pickup only. Delivery is not available.",
            "schedule my order|schedule my pickup|pickup schedule" to
                    "Yes! You can select an available pickup schedule during checkout.",
            "pick it up later|pick up later|pickup later" to
                    "You can select a supported pickup schedule, subject to availability.",
            "friend pick up|someone else pick up|somebody else pick up" to
                    "Please coordinate with the canteen staff and provide your order confirmation details.",
            "pick ?up my order early|pick it up early|pickup early" to
                    "Please check with the canteen staff if your order is already prepared.",
            "late for pickup|i m late|im late" to "Please contact the canteen staff to coordinate your pickup.",
            "pickup counter|where can i pick ?up|where do i pick ?up|pickup area|where to pick ?up" to
                    "You can pick up your order at the designated SPCBA canteen pickup counter.",
            "show my order number|show order number|qr code|show the order number" to
                    "Yes! Present your order number or QR code when claiming your order.",

            // notifications / statuses
            "what does preparing mean" to "It means the canteen staff is currently preparing your food.",
            "what does completed mean" to "It means your order has already been successfully picked up or completed.",
            "how will i know when my order is ready|pickup notification" to
                    "FoodDash will send you a pickup notification when your order is ready.",
            "didn t receive a notification|no notification|not receiving notifications?|didn t get a notification" to
                    "Please check your app notifications and notification permissions.",

            // cancel / modify / refund
            "cancel my order|cancel order|cancel the order" to
                    "Please contact the canteen staff right away. Cancellation is only possible while your order hasn't been prepared yet, and refunds follow FoodDash's refund policy.",
            "ordered the wrong|wrong food|wrong order" to "Please check if your order can still be modified with the canteen staff.",
            "change my pickup time|change pickup time" to "Please ask the canteen staff whether your pickup schedule can still be updated.",
            "refund" to "Refund requests are subject to payment verification and FoodDash's refund policy.",
            "accidentally placed" to "Please contact the canteen administrator immediately for assistance.",
            "reorder|order again|previous order|last order" to
                    "Yes! You can use your previous order as a reference and add the items again if they're available. Just tell me, e.g. \"Add 2 tocino\".",

            // availability (generic)
            "why can t i order|why cant i order" to "This item may currently be unavailable or out of stock.",
            "when will it be available|available again|restock" to "Please check with the canteen staff for its restocking schedule.",
            "order a sold out|sold out item" to "Sorry, unavailable items cannot be added to your cart.",
            "is this available|is this item|is this out of stock" to "Which item would you like me to check? Tell me the name and I'll look at the live stock.",
            "can i see the food picture|see the picture|food image|food photo" to "Of course! You can view the food image in the menu.",
            "how big is the serving|serving size|does it come with rice|what is included|what s included" to
                    "Tell me which item you mean and I'll show its details. For inclusions and serving size, the canteen staff can confirm.",

            // ordering misc
            "multiple foods?|more than one food|multiple items" to "Absolutely! You can add multiple food items to your cart.",
            "can i change my order|change my order" to "Of course! You can update or remove items before checkout.",
            "add more food|can i add more" to "Yes! You can continue browsing and adding items before checkout.",
            "customi[sz]e" to "Yes! You can add special instructions if the food item supports customization.",

            // feedback
            "rate my order|want to rate|leave a rating|rate the food" to "Sure! You can submit a rating after completing your order.",
            "leave feedback|where can i give feedback|feedback" to
                    "You can submit feedback through the FoodDash ratings and suggestions section.",
            "delicious|yummy|tasty|masarap" to "We're happy you enjoyed your meal! Thank you for your feedback.",
            "was cold|food was cold|came cold|malamig" to
                    "We're sorry about your experience. Please submit feedback so the canteen can review it.",
            "suggestion" to "We'd love to hear it! Please share your suggestion.",
            "service was slow|too slow|so slow|slow service" to "We're sorry for the delay. Your feedback helps us improve.",
            "report a problem|report problem|i have a problem" to
                    "Please describe the issue so we can guide you on what to do next.",

            // account
            "create an account|register|sign up|how do i sign up" to
                    "Register using your SPCBA institutional email and complete the required information.",
            "can t log ?in|cannot log ?in|login problem|can t login" to
                    "Please verify your email and password. You can also use the forgot password feature.",
            "forgot my password|forgot password|reset password" to
                    "Select Forgot Password on the login screen to reset your password.",
            "change my account|update my profile|change my information" to
                    "Yes! You can update supported information through your profile settings.",
            "log ?out|sign out" to "Open your profile and select Log Out.",
            "spcba email" to "It helps verify that FoodDash is being used by authorized SPCBA users.",
            "account secure|account safe|is my account" to
                    "FoodDash uses account authentication to help protect your account."
        )

        val FAQ_RULES: List<Pair<Regex, String>> =
            FAQ_RAW.map { (pattern, answer) -> Regex("\\b($pattern)\\b") to answer }
    }
}