package com.moadok.data.mail

data class PaymentMail(
    val id: String,
    val service: SupportedService,
    val sender: String,
    val subject: String,
    val date: String
)