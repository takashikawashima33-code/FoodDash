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
    private val openRouterApiKey: String = BuildConfig.OPENROUTER_API_KEY
) {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private var pendingItem: MenuEntry? = null
    private var lastItem: MenuEntry? = null
    private var awaitingClearConfirm = false

    private fun userRef(uid: String) =
        firestore.collection("users").document(uid)

    private fun sessionRef(uid: String, sessionId: String) =
        userRef(uid).collection("chatSessions").document(sessionId)

    private fun messagesRef(uid: String, sessionId: String) =
        sessionRef(uid, sessionId).collection("messages")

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

    private suspend fun latestOrder(): DocumentSnapshot? {
        val user = auth.currentUser ?: return null
        return try {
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

    private suspend fun handleLocally(raw: String, menu: List<MenuEntry>): String? {
        val q = norm(raw)
        if (q.isEmpty()) return null
        val tokens = q.split(" ")
        val tl = isTagalogQuery(q)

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

        if (mentions.isNotEmpty() && !isAddVerb(tokens)) {
            val item = mentions.first().item
            lastItem = item
            if (Regex("\\b(how much|price|cost|magkano|presyo)\\b").containsMatchIn(q))
                return t(tl, "${item.name} costs ${peso(item.price)}.", "${peso(item.price)} ang ${item.name}.")
            if (Regex("\\b(available|sold out|out of stock|in stock|stock|still have|do you have|meron|mayroon|ubos|may)\\b").containsMatchIn(q))
                return availabilityReply(item, tl)
            if (Regex("\\b(what is|what s|tell me|describe|ingredients?|included?|spicy|come with|serving|ano ang|sangkap|nutrients?)\\b").containsMatchIn(q))
                return detailsReply(item)
        }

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

        if (Regex("\\b(my cart|order summary|my total|how many items|is my order correct|cart total)\\b").containsMatchIn(q))
            return cartSummary(tl)
        if (Regex("\\b(checkout|check out)\\b").containsMatchIn(q) && !q.startsWith("how"))
            return cartSummary(tl) + "\n\n" + t(tl,
                "Open your Cart and tap Checkout, then choose GCash or card to pay.",
                "Buksan ang Cart at i-tap ang Checkout, tapos pumili ng GCash o card.")

        orderIntent(q)?.let { kind -> return orderReply(kind, latestOrder(), tl) }

        if (Regex("\\b(cheap|cheapest|affordable|lowest priced|mura|pinakamura)\\b").containsMatchIn(q)) {
            val sorted = menu.filter { it.orderable }.sortedBy { it.price }
            if (sorted.isEmpty()) return t(tl, "Nothing is available right now. Please check again later.", "Walang available sa ngayon. Pakisuri ulit mamaya.")
            return if (q.contains("cheapest") || q.contains("lowest") || q.contains("pinakamura"))
                t(tl, "The cheapest available item is ${sorted[0].name} at ${peso(sorted[0].price)}.", "Ang pinakamurang available na pagkain ay ${sorted[0].name} na nagkakahalagang ${peso(sorted[0].price)}.")
            else listText(t(tl, "Here are some affordable options:", "Ito ang ilang abot-kayang pagpipilian:"), sorted.take(5))
        }
        if (Regex("\\b(recommend|best seller|bestseller|best selling|popular|surprise me|hungry|gutom|suggest|know what to order)\\b").containsMatchIn(q)) {
            val picks = menu.filter { it.orderable }
                .sortedWith(compareByDescending<MenuEntry> { it.featured }.thenByDescending { it.rating })
                .take(5)
            if (picks.isEmpty()) return t(tl, "Nothing is available right now. Please check again later.", "Walang available sa ngayon. Pakisuri ulit mamaya.")
            return listText(t(tl, "Here are today's popular and available picks:", "Ito ang mga sikat at available na pagkain ngayon:"), picks)
        }
        if (Regex("\\b(menu|what foods? do you have|what do you have|available foods?|available items|foods? available|what s available)\\b").containsMatchIn(q)) {
            val avail = menu.filter { it.orderable }
            if (avail.isEmpty()) return t(tl, "Nothing is available right now. Please check again later.", "Walang available sa ngayon.")
            val soldOut = menu.size - avail.size
            return listText(t(tl, "Here is what's available today:", "Ito ang mga available ngayon:"), avail) +
                    if (soldOut > 0) t(tl, "\n($soldOut item(s) currently sold out.)", "\n($soldOut na pagkain ang ubos na.)") else ""
        }
        if (Regex("\\b(do you have|do you still have|what .{0,20} do you have|meron|mayroon)\\b").containsMatchIn(q)) {
            val hits = searchMenu(tokens, menu)
            if (hits.isNotEmpty()) {
                val avail = hits.filter { it.orderable }
                return if (avail.isNotEmpty()) listText(t(tl, "Yes! Here's what's available:", "Oo! Ito ang available:"), avail)
                else t(tl, "We have ${hits.joinToString(", ") { it.name }}, but it's currently unavailable.", "Mayroon kaming ${hits.joinToString(", ") { it.name }}, pero hindi ito available ngayon.")
            }
        }

        // Dual-Language Local FAQ Matching
        val faqMatch = FAQ_RULES.firstOrNull { it.first.containsMatchIn(q) }
        if (faqMatch != null) {
            val (enAnswer, tlAnswer) = faqMatch.second
            return t(tl, enAnswer, tlAnswer)
        }

        if (Regex("\\b(less rice|extra rice|no vegetables|no ice|no onions?|separate the sauce|extra sauce|make it spicy|not spicy|special request|walang (gulay|yelo))\\b")
                .containsMatchIn(q)
        ) return specialRequestReply(raw.trim(), tl)

        return null
    }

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
                "For details like ingredients, spice level, or inclusions, please ask the canteen staff."
    }

    private fun orderIntent(q: String): String? = when {
        Regex("\\b(what is my order number|my order number)\\b").containsMatchIn(q) -> "number"
        Regex("\\b(is my payment successful|payment status|did my payment|payment go through|status ng bayad|bayad ko)\\b").containsMatchIn(q) -> "payment"
        Regex("\\b(what time will my order be ready|how long will my order|kailan makukuha|kailan maluluto)\\b").containsMatchIn(q) -> "eta"
        Regex("\\b(where is my order|where s my order|track|order status|status of my order|is my order (confirmed|ready)|my order ready|how do i know if my order is ready|how to know if order is ready|is my food (ready|being prepared)|nasaan (na )?ang order|ready na ba order|paano malalaman kung ready|paano ko malalaman kung ready)\\b").containsMatchIn(q) -> "status"
        else -> null
    }

    private fun orderReply(kind: String, doc: DocumentSnapshot?, tl: Boolean): String {
        if (auth.currentUser == null) return t(tl, "Please log in so I can check your orders.", "Mag-log in muna para ma-check ko ang orders mo.")
        if (doc == null) return t(tl,
            "You will receive a push notification from FoodDash when your order is 'Ready For Pickup'. You can also track your order status in real time on the Orders tab and present your Order QR Code at the SPCBA Canteen counter.",
            "Makakatanggap ka ng push notification mula sa FoodDash kapag 'Ready For Pickup' na ang order mo. Pwede mo ring i-track ang status sa Orders tab at ipakita ang iyong Order QR Code sa SPCBA Canteen counter."
        )
        val id = doc.getString("orderId") ?: doc.id
        val status = doc.getString("status") ?: "Order Placed"
        val s = status.lowercase()
        return when (kind) {
            "number" -> t(tl, "Your latest order number is #$id.", "Ang pinakabagong order number mo ay #$id.")
            "payment" -> {
                val pay = doc.getString("paymentStatus") ?: "Unknown"
                if (pay.equals("paid", true)) t(tl, "Your payment for order #$id is verified (Paid). ✅", "Ang bayad mo para sa order #$id ay nakumpirma na (Paid). ✅")
                else t(tl, "Order #$id payment status: $pay. If it failed, please check your payment details or try another payment method.", "Status ng bayad para sa order #$id: $pay.")
            }
            "eta" -> doc.getString("pickupTimeLabel")?.let { t(tl, "Order #$id is estimated to be ready in $it.", "Ang tantiya para sa order #$id ay handa na sa loob ng $it.") }
                ?: t(tl, "I couldn't find an estimated time for order #$id. Please check with the canteen staff.", "Hindi ko mahanap ang tantiya para sa order #$id. Magtanong sa canteen staff.")
            else -> when {
                "ready" in s -> t(tl, "Yes! Order #$id is ready! Please proceed to the SPCBA canteen pickup counter and present your order number or QR code.", "Oo! Handa na ang Order #$id mo! Pumunta sa SPCBA canteen pickup counter at ipakita ang order number o QR code.")
                "prepar" in s -> t(tl, "Order #$id is currently being prepared by the canteen staff. You'll get a notification when it's ready.", "Kasalukuyang inihahanda ng canteen staff ang Order #$id. Makakatanggap ka ng notification kapag ready na.")
                "complet" in s -> t(tl, "Order #$id is completed (already picked up). Enjoy your meal!", "Kumpletado na ang Order #$id (nakuha na). Enjoy your meal!")
                "cancel" in s -> t(tl, "Order #$id was cancelled. If this is a mistake, please contact the canteen administrator.", "Naka-cancel ang Order #$id.")
                else -> t(tl, "Order #$id is confirmed (status: $status). You'll receive a push notification as soon as it's ready for pickup!", "Kumpirmado na ang Order #$id (status: $status). Makakatanggap ka ng push notification kapag ready na!")
            }
        }
    }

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
                .replace(Regex("(?s)<think>.*?</think>"), "")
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

            CRITICAL LANGUAGE RULE: Detect the exact language of the user's input. If the user asks in Tagalog or Taglish, respond in natural Tagalog/Taglish. If the user asks in English, respond in English. NEVER respond in English if the user asked in Tagalog.

            CURRENT USER: $userName

            LIVE MENU AND STOCK (from Firestore, this is the only source of truth):
            ${menuSummary(menu)}

            USER'S LATEST ORDER:
            $orderSummary

            USER'S CART:
            $cartText

            FACTS (never contradict these):
            - Pickup only at the SPCBA canteen pickup counter. No delivery.
            - Payment is online only: GCash and Credit/Debit Card. No cash, no COD. Payment must be completed at checkout.
            - Operating hours: Monday to Friday, 8:00 AM to 5:00 PM.
            - Order statuses: Order Placed, Preparing, Ready For Pickup, Completed. Users receive a notification when the order is ready and present their Order Number or Order QR Code at Counter 2.
            - Nutrients & Health: Canteen meals offer protein (chicken, pork, beef, shrimp), energizing carbohydrates (rice), and Vitamin C/fiber (Sinigang, vegetables).

            RULES:
            - Keep answers helpful, short, friendly and practical.
        """.trimIndent()
    }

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

    private fun isTagalogQuery(query: String): Boolean {
        val words = query.lowercase().split(Regex("\\W+"))
        val markers = setOf(
            "ano", "paano", "nasaan", "saan", "magkano", "pwede", "ba", "ako", "ko", "mo",
            "ng", "mga", "ang", "sa", "kumain", "kainin", "inumin", "tubig", "bayad",
            "magbayad", "bili", "umorder", "meron", "may", "wala", "gusto", "salamat",
            "po", "opo", "hindi", "oo", "bakit", "kailan", "sino", "hipon", "sinigang",
            "adobo", "malamig", "masarap", "muna", "mismo"
        )
        return words.any { it in markers }
    }

    private fun generateSmartFallbackResponse(query: String): String {
        val q = norm(query)
        val tl = isTagalogQuery(q)

        if (q.contains("nutrient") || q.contains("vitamins") || q.contains("kalusugan") || q.contains("protein") || q.contains("calorie")) {
            return if (tl)
                "🥗 Ang mga pagkain sa SPCBA canteen tulad ng Sinigang, Adobo, at mga gulay ay mayaman sa protina, Vitamin C, at fiber. Pwedeng itanong sa canteen staff ang eksaktong sangkap para sa iyong diet."
            else
                "🥗 Food items at the SPCBA canteen like Sinigang, Adobo, and vegetables provide protein, Vitamin C, and fiber. Feel free to consult canteen staff for specific dietary details."
        }
        if (q.contains("allergy") || q.contains("allergies") || q.contains("allergen") || q.contains("alerhiya")) {
            return if (tl)
                "⚠️ Ang mga pagkain ay pwedeng maglaman ng allergens tulad ng seafood/hipon, soy sauce, o mani. Mangyaring ipagbigay-alam sa canteen staff ang iyong mga alerhiya bago umorder."
            else
                "⚠️ Some dishes may contain allergens like seafood/shrimp, soy, or nuts. Please notify the canteen staff if you have severe food allergies before ordering."
        }

        if (q.contains("ready") || q.contains("handa") || q.contains("kailan")) {
            return if (tl)
                "🔔 Makakatanggap ka ng push notification mula sa FoodDash kapag 'Ready For Pickup' na ang order mo. Tingnan ang 'Orders' tab at ipakita ang Order QR Code sa canteen counter."
            else
                "🔔 You will receive a push notification from FoodDash when your order status changes to 'Ready For Pickup'. Check your 'Orders' tab and present your Order QR Code at the canteen counter."
        }

        if (q.contains("pay") || q.contains("bayad") || q.contains("gcash") || q.contains("card")) {
            return if (tl)
                "💳 Pwedeng magbayad gamit ang GCash o Credit/Debit Card sa checkout. Kailangan munang makumpleto ang online payment bago ihanda ng canteen ang iyong order."
            else
                "💳 You can pay online via GCash or Credit/Debit Card at checkout. Online payment must be completed before the canteen prepares your order."
        }

        if (q.contains("canteen") || q.contains("hours") || q.contains("oras") || q.contains("location") || q.contains("saan")) {
            return if (tl)
                "🏫 Matatagpuan ang SPCBA Canteen sa Main Student Center. Bukas ito Lunes hanggang Biyernes mula 8:00 AM hanggang 5:00 PM para sa order pickup."
            else
                "🏫 The SPCBA Canteen is located at the Main Student Center. Operating hours: Monday to Friday, 8:00 AM to 5:00 PM for order pickups."
        }

        return if (tl)
            "Ako ang FoodDash AI! Tutulungan kita sa menu, pag-order, bayad sa GCash/Card, at pickup sa SPCBA canteen. May gusto ka bang itanong tungkol sa pagkain?"
        else
            "I'm FoodDash AI! I can help you with the menu, placing orders, GCash/Card payments, and order pickups at the SPCBA canteen. How can I help you today?"
    }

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

        private val FAQ_RAW: List<Pair<String, Pair<String, String>>> = listOf(
            "how do i know if my order is ready|how will i know if my order is ready|is my order ready|when is my order ready|how to know if my order is ready|paano ko malalaman kung ready na order|paano malalaman kung ready|ready na ba order|kailan ready order|kailan makukuha order" to Pair(
                "You will receive a push notification from FoodDash when your order is 'Ready For Pickup'. You can also track your order status in real time on the Orders tab and present your Order QR Code at the SPCBA Canteen counter.",
                "Makakatanggap ka ng push notification mula sa FoodDash kapag 'Ready For Pickup' na ang order mo. Pwede mo ring i-track ang status sa Orders tab at ipakita ang iyong Order QR Code sa SPCBA Canteen counter."
            ),

            "how do i pay|how to pay|how can i pay|payment methods?|pay online|paano magbayad|paano ang bayad|paano mag bayad|paano magbayad sa gcash" to Pair(
                "You can pay online during checkout using GCash or Credit/Debit Card. Payment must be completed online before the canteen staff prepares your order.",
                "Pwedeng magbayad sa checkout gamit ang GCash o Credit/Debit Card. Kailangang kumpleto ang online payment bago ihanda ng canteen staff ang order mo."
            ),

            "(nutrients?|nutrition|vitamins|calories|healthy) (of|ng|sa) sinigang|sinigang (nutrients?|nutrition|vitamins|calories)|ano (ang|mga) nutrients ng sinigang|nutrients ng sinigang" to Pair(
                "Sinigang is a nutrient-dense sour soup rich in Vitamin C and antioxidants from tamarind, tomatoes, and kangkong, plus high protein from pork, beef, or shrimp. It is low in calories, hydrating, and great for digestion!",
                "Ang Sinigang ay mayaman sa Vitamin C at antioxidants mula sa sampalok, kamatis, at kangkong, at may mataas na protina mula sa karne o hipon. Mababa ito sa calories, nakakahaydrate, at maganda sa tsina!"
            ),

            "nutrients|nutrition|vitamins|calories|healthy|health benefits|mga nutrients|kalusugan|masustansya" to Pair(
                "SPCBA Canteen meals offer balanced nutrients: rice meals provide energizing carbohydrates, meat dishes (Adobo, Tocino, Menudo) offer protein, and Sinigang & vegetables provide essential vitamins and fiber. Ask canteen staff for specific dietary details!",
                "Ang mga pagkain sa SPCBA Canteen ay may balanseng nutrients: ang kanin ay nagbibigay ng carbohydrates, ang mga ulam (Adobo, Tocino, Menudo) ay may protina, at ang Sinigang at gulay ay may Vitamin C at fiber. Magtanong sa canteen staff para sa detalye!"
            ),

            "allergy|allergies|allergen|allergens|alerhiya|mga alerhiya|may hipon ba|gluten|peanut|pork|shellfish|nuts" to Pair(
                "⚠️ Some canteen dishes contain potential allergens like soy, shrimp/shellfish, eggs, or wheat. If you have severe food allergies, please notify the canteen counter staff before picking up your order.",
                "⚠️ Ang ilang ulam sa canteen ay may allergens tulad ng toyo, hipon/seafood, itlog, o trigo. Kung mayroon kang matinding alerhiya sa pagkain, mangyaring sabihan ang canteen staff bago kunin ang order."
            ),

            "canteen hours|operating hours|what time canteen open|oras ng canteen|kailan bukas ang canteen" to Pair(
                "The SPCBA Canteen is open Monday through Friday, from 8:00 AM to 5:00 PM for advance ordering and pickup.",
                "Bukas ang SPCBA Canteen Lunes hanggang Biyernes, mula 8:00 AM hanggang 5:00 PM para sa advance order at pickup."
            ),

            "canteen location|where is the canteen|location ng canteen|nasaan ang canteen|saan ang canteen" to Pair(
                "The SPCBA Canteen is located at the Main Student Center on campus. Pick up your orders at Counter 2!",
                "Matatagpuan ang SPCBA Canteen sa Main Student Center ng campus. Kunin ang iyong order sa Counter 2!"
            ),

            "pay cash|cash on delivery|pay in cash|may cash ba|pwede cash|pwede ba cash" to Pair(
                "FoodDash supports online payments only (GCash & Credit/Debit Card) to minimize wait times at the canteen counter.",
                "Suportado lamang ng FoodDash ang online payment (GCash at Credit/Debit Card) upang mabilis at walang pila sa canteen counter."
            ),

            "what can you do|what do you do|can you help|ano ang kaya mong gawin|paano ka makakatulong" to Pair(
                "I can help you browse menus, place orders, check food availability & nutrients, and track your pickup orders!",
                "Kaya kitang tulungan mag-browse ng menu, umorder, mag-check ng nutrients at availability ng pagkain, at i-track ang order mo!"
            ),

            "thank you|thanks|salamat|maraming salamat" to Pair(
                "You're welcome! Enjoy your meal!",
                "Walang anuman! Enjoy your meal!"
            )
        )

        val FAQ_RULES: List<Pair<Regex, Pair<String, String>>> =
            FAQ_RAW.map { (pattern, answerPair) -> Regex("\\b($pattern)\\b") to answerPair }
    }
}