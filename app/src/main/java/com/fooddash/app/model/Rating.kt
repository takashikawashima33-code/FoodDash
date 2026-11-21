package com.fooddash.app.model

/** Firestore: /ratings/{id} */
data class Rating(
    val id: String = "",
    val userId: String = "",
    val orderId: String = "",
    val itemName: String = "",
    val foodRating: Int = 0,
    val vendorRating: Int = 0,
    val comment: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)