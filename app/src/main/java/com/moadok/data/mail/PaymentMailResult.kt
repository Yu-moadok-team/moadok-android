package com.moadok.data.mail

sealed interface PaymentMailResult {
    data object Loading : PaymentMailResult
    data class Success(val mails: List<PaymentMail>) : PaymentMailResult   // → FN-06
    data object Empty : PaymentMailResult
    data object NetworkError : PaymentMailResult
    data object NotLinked : PaymentMailResult
}

object PaymentMailMessages {
    const val LOADING = "결제 메일을 찾고 있어요 (최근 12개월)"
    const val ERROR_TITLE = "메일을 불러오지 못했어요"
    const val ERROR_DESC = "네트워크 연결을 확인하고 다시 시도해 주세요"
    const val RETRY = "다시 시도"
    const val EMPTY_TITLE = "찾은 결제 메일이 없어요"
    const val EMPTY_ACTION = "직접 추가하기"
}