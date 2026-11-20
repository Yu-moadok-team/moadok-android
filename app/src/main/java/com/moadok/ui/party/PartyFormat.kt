package com.moadok.ui.party

fun formatMoney(amount: Long, currency: String): String =
    if (currency == "KRW") "%,d원".format(amount) else "\$%,d".format(amount)