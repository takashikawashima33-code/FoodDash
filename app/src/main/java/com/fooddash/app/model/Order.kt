package com.fooddash.app.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@IgnoreExtraProperties
data class OrderLineItem(
    @get:PropertyName("itemId") @set:PropertyName("itemId")
    var itemId: String = "",

    @get:PropertyName("name") @set:PropertyName("name")
    var name: String = "",

    @get:PropertyName("price") @set:PropertyName("price")
    var price: Double = 0.0,

    @get:PropertyName("quantity") @set:PropertyName("quantity")
    var quantity: Int = 1,

    @get:PropertyName("specialRequest") @set:PropertyName("specialRequest")
    var specialRequest: String = ""
)

@IgnoreExtraProperties
data class Order(
    @get:PropertyName("orderId") @set:PropertyName("orderId")
    var id: String = "",

    @get:PropertyName("userId") @set:PropertyName("userId")
    var userId: String = "",

    @get:PropertyName("customerName") @set:PropertyName("customerName")
    var customerName: String = "",

    @get:PropertyName("items") @set:PropertyName("items")
    var items: List<OrderLineItem> = emptyList(),

    // Flat single-item root properties for legacy or quick order documents
    @get:PropertyName("name") @set:PropertyName("name")
    var singleItemName: String = "",

    @get:PropertyName("price") @set:PropertyName("price")
    var singleItemPrice: Double = 0.0,

    @get:PropertyName("quantity") @set:PropertyName("quantity")
    var singleItemQuantity: Int = 1,

    @get:PropertyName("subtotal") @set:PropertyName("subtotal")
    var subtotal: Double = 0.0,

    @get:PropertyName("totalAmount") @set:PropertyName("totalAmount")
    var total: Double = 0.0,

    @get:PropertyName("pickupTime") @set:PropertyName("pickupTime")
    var pickupTimeLabel: String = "",

    @get:PropertyName("paymentMethod") @set:PropertyName("paymentMethod")
    var paymentMethod: String = "Cash",

    @get:PropertyName("paymentStatus") @set:PropertyName("paymentStatus")
    var paymentStatus: String = "Pending",

    @get:PropertyName("orderStatus") @set:PropertyName("orderStatus")
    var orderStatus: String = "",

    @get:PropertyName("status") @set:PropertyName("status")
    var status: String = "Order Placed",

    // Document-level special request field
    @get:PropertyName("specialRequest") @set:PropertyName("specialRequest")
    var specialRequest: String = "",

    @get:PropertyName("notes") @set:PropertyName("notes")
    var notes: String = "",

    // Maps directly to millisecond timestamp or Firestore Timestamp object
    @get:PropertyName("timestamp") @set:PropertyName("timestamp")
    var createdAtMillis: Long = System.currentTimeMillis()
) {

    @get:Exclude
    val displayStatus: String
        get() = orderStatus.ifBlank { status }

    /**
     * Helper to read 'createdAt' if stored as a Firebase Timestamp object instead of Long.
     */
    @get:PropertyName("createdAt")
    @set:PropertyName("createdAt")
    var createdAtTimestamp: Any?
        get() = createdAtMillis
        set(value) {
            when (value) {
                is Long -> createdAtMillis = value
                is Double -> createdAtMillis = value.toLong()
                is Timestamp -> createdAtMillis = value.toDate().time
            }
        }

    /**
     * Always returns items regardless of whether stored as an array or single root properties.
     */
    @get:Exclude
    val displayItems: List<OrderLineItem>
        get() = items.ifEmpty {
            if (singleItemName.isNotBlank()) {
                listOf(
                    OrderLineItem(
                        name = singleItemName,
                        price = singleItemPrice,
                        quantity = singleItemQuantity,
                        specialRequest = specialRequest
                    )
                )
            } else emptyList()
        }

    /**
     * Resolves and returns any special request/note provided, whether written at the document root or attached to line items.
     */
    @get:Exclude
    val displaySpecialRequest: String
        get() {
            if (specialRequest.isNotBlank()) return specialRequest
            if (notes.isNotBlank()) return notes
            val itemRequests = items.map { it.specialRequest }.filter { it.isNotBlank() }
            return if (itemRequests.isNotEmpty()) itemRequests.joinToString("; ") else ""
        }

    /**
     * Formats the order creation timestamp into a readable date string.
     */
    @get:Exclude
    val formattedDate: String
        get() = try {
            val sdf = SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault())
            sdf.format(Date(createdAtMillis))
        } catch (e: Exception) {
            "N/A"
        }

    @get:Exclude
    val isPending: Boolean
        get() = status.equals("Order Placed", ignoreCase = true) || status.equals("Pending", ignoreCase = true)

    @get:Exclude
    val isPreparing: Boolean
        get() = status.equals("Preparing", ignoreCase = true)

    @get:Exclude
    val isReadyForPickup: Boolean
        get() = status.equals("Ready For Pickup", ignoreCase = true) || status.equals("Ready", ignoreCase = true)

    @get:Exclude
    val isCompleted: Boolean
        get() = status.equals("Completed", ignoreCase = true)
}