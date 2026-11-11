package com.moadok.data.model

data class User(
    val id: String,
    val email: String,
    val name: String,
    val provider: AuthProvider,
    val profileImageUrl: String? = null
)

enum class AuthProvider { EMAIL, GOOGLE }
