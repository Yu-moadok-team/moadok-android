package com.moadok.data.model

enum class PartyRole { HOST, MEMBER }

data class Party(
    val id: String,
    val subscriptionId: String,
    val serviceName: String,       // 구독이 삭제돼도 카드에 표시할 이름
    val currencyCode: String,
    val totalAmount: Long,
    val role: PartyRole,
    val headcount: Int,            // 본인 포함 2~6
    val names: List<String>        // HOST: 파티원 이름 (인원-1개) / MEMBER: 호스트 이름 1개
)