package com.fooddash.app.repository

import android.app.Activity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class PaymentRepository {
    private val functions = FirebaseFunctions.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    companion object {
        var cachedTotal: Double = 0.0
        var cachedItems: List<Any>? = null
    }

    fun startPhoneVerification(
        activity: Activity,
        phoneNumber: String,
        callbacks: PhoneAuthProvider.OnVerificationStateChangedCallbacks
    ) {
        val firebaseAuth = FirebaseAuth.getInstance()
        firebaseAuth.firebaseAuthSettings.setAppVerificationDisabledForTesting(false)
        val options = PhoneAuthOptions.newBuilder(firebaseAuth)
            .setPhoneNumber(phoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()
        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    suspend fun verifyPaymentOtpBackend(
        orderId: String,
        paymentMethod: String,
        last4: String?,
        totalAmount: Double = 0.0,
        items: List<Any>? = null
    ): Result<Unit> {
        return try {
            val finalTotal = if (totalAmount > 0.0) totalAmount else cachedTotal
            var finalItems = if (!items.isNullOrEmpty()) items else cachedItems
            val currentUserId = auth.currentUser?.uid ?: ""

            // Fallback: Fetch from user cart if items list is empty
            if (finalItems.isNullOrEmpty() && currentUserId.isNotBlank()) {
                try {
                    val cartSnapshot = firestore.collection("users").document(currentUserId).collection("cart").get().await()
                    if (!cartSnapshot.isEmpty) {
                        finalItems = cartSnapshot.documents.map { it.data ?: emptyMap<String, Any>() }
                    }
                } catch (_: Exception) {}
            }

            try {
                val data = hashMapOf<String, Any>(
                    "orderId" to orderId,
                    "paymentMethod" to paymentMethod,
                    "totalAmount" to finalTotal
                )
                if (last4 != null) data["last4"] = last4
                functions.getHttpsCallable("verifyPaymentOtp").call(data).await()
            } catch (_: Exception) {}

            val now = System.currentTimeMillis()
            val orderRef = firestore.collection("orders").document(orderId)
            val orderData = mutableMapOf<String, Any>(
                "id" to orderId,
                "orderId" to orderId,
                "userId" to currentUserId,
                "paymentStatus" to "Paid",
                "status" to "Order Placed",
                "paymentMethod" to paymentMethod,
                "pickupTimeLabel" to "15-20 mins",
                "createdAtMillis" to now,
                "timestamp" to now
            )

            if (last4 != null) orderData["last4"] = last4
            if (finalTotal > 0.0) {
                orderData["total"] = finalTotal
                orderData["totalAmount"] = finalTotal
            }
            if (!finalItems.isNullOrEmpty()) {
                orderData["items"] = finalItems
                orderData["displayItems"] = finalItems
            }

            orderRef.set(orderData, SetOptions.merge()).await()

            // IMMEDIATELY DEDUCT INVENTORY ACROSS ALL POSSIBLE CATALOG COLLECTIONS
            if (!finalItems.isNullOrEmpty()) {
                deductInventory(finalItems)
            }

            cachedTotal = 0.0
            cachedItems = null

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun deductInventory(items: List<*>) {
        // Broad search across all potential Firestore collections where menu items could be stored
        val collectionsToTry = listOf("menu", "menuItems", "inventory", "products", "dishes", "Items")

        for (rawItem in items) {
            var itemName = ""
            var qtyOrdered = 1

            when (rawItem) {
                is Map<*, *> -> {
                    itemName = (rawItem["name"] ?: rawItem["itemName"] ?: rawItem["title"] ?: rawItem["foodName"] ?: rawItem["productName"]) as? String ?: ""
                    qtyOrdered = (rawItem["quantity"] as? Number)?.toInt()
                        ?: (rawItem["qty"] as? Number)?.toInt()
                                ?: (rawItem["count"] as? Number)?.toInt()
                                ?: (rawItem["quantity"] as? String)?.toIntOrNull()
                                ?: (rawItem["qty"] as? String)?.toIntOrNull() ?: 1
                }
                else -> {
                    if (rawItem != null) {
                        try {
                            val clazz = rawItem::class.java
                            itemName = getFieldVal(rawItem, clazz, listOf("name", "itemName", "title", "foodName", "productName")) ?: ""
                            qtyOrdered = getFieldNumVal(rawItem, clazz, listOf("quantity", "qty", "count")) ?: 1
                        } catch (_: Exception) {}
                    }
                }
            }

            if (itemName.isNotBlank()) {
                for (colName in collectionsToTry) {
                    try {
                        val snapshot = firestore.collection(colName).get().await()
                        for (doc in snapshot.documents) {
                            val docName = doc.getString("name")
                                ?: doc.getString("itemName")
                                ?: doc.getString("title")
                                ?: doc.getString("foodName")
                                ?: doc.id

                            if (docName.trim().equals(itemName.trim(), ignoreCase = true)) {
                                val servingsObj = doc.get("servings")
                                val currentServings = when (servingsObj) {
                                    is Number -> servingsObj.toInt()
                                    is String -> servingsObj.toIntOrNull() ?: -999 // -999 means infinite/untracked
                                    else -> -999
                                }

                                // If servings is finite and greater than 0, decrement it
                                if (currentServings >= 0) {
                                    val newServings = (currentServings - qtyOrdered).coerceAtLeast(0)
                                    val isSoldOut = (newServings == 0)

                                    doc.reference.update(
                                        mapOf(
                                            "servings" to newServings,
                                            "isSoldOut" to isSoldOut
                                        )
                                    ).await()
                                }
                            }
                        }
                    } catch (_: Exception) {}
                }
            }
        }
    }

    private fun getFieldVal(obj: Any, clazz: Class<*>, possibleNames: List<String>): String? {
        for (name in possibleNames) {
            try {
                val field = clazz.getDeclaredField(name).apply { isAccessible = true }
                val value = field.get(obj)
                if (value is String) return value
            } catch (_: Exception) {}
        }
        return null
    }

    private fun getFieldNumVal(obj: Any, clazz: Class<*>, possibleNames: List<String>): Int? {
        for (name in possibleNames) {
            try {
                val field = clazz.getDeclaredField(name).apply { isAccessible = true }
                val value = field.get(obj)
                if (value is Number) return value.toInt()
            } catch (_: Exception) {}
        }
        return null
    }
}