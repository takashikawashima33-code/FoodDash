package com.fooddash.app.model

data class UserProfile(
    val uid: String = "",
    val fullName: String = "",
    val email: String = "",
    val role: String = "Student", // Student, Faculty, Admin
    val fcmToken: String = ""
)