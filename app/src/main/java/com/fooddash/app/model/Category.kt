package com.fooddash.app.model

import com.google.firebase.Timestamp

data class Category(
    val id: String = "",
    val name: String = "",
    val sortOrder: Int = 0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)