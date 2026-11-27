package com.moadok.ui.navigation

object Routes {
    const val LOGIN = "login"                                     // SCR-01
    const val SIGN_UP = "sign_up"                                 // SCR-09
    const val HOME = "home"                                       // SCR-03 (2주차: 다가오는 결제만)
    const val SUBSCRIPTION_LIST = "subscription_list"             // SCR-04
    const val SUBSCRIPTION_DETAIL = "subscription_detail/{id}"    // SCR-06
    const val SUBSCRIPTION_ADD = "subscription_form"              // SCR-07 (추가)
    const val SUBSCRIPTION_ADD_FOR_PARTY = "subscription_form_for_party" // SCR-07 (파티 만들기에서 추가 → 저장 후 파티 화면으로 복귀)
    const val SUBSCRIPTION_EDIT = "subscription_form/{id}"        // SCR-07 (수정)
    const val MY_PAGE = "my_page"                                 // SCR-08 (2주차: 로그아웃만)

    fun subscriptionDetail(id: String) = "subscription_detail/$id"
    fun subscriptionEdit(id: String) = "subscription_form/$id"
    const val MAIL_REVIEW = "mail_review"
    const val PARTY_LIST = "party_list"
    const val PARTY_ADD = "party_add"
    const val PARTY_EDIT = "party_edit/{id}"
    fun partyEdit(id: String) = "party_edit/$id"
}
