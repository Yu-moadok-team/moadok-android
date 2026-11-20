package com.moadok.domain.party

import java.math.BigDecimal
import java.math.RoundingMode

/** FN-17 분담금 계산 */
object PartyCalculator {
    const val MIN_HEADCOUNT = 2
    const val MAX_HEADCOUNT = 6   // D-06

    /** 1인당 금액 = 총 요금 ÷ 인원 (원 단위 반올림). 인원 0 이하면 계산하지 않음 */
    fun perPerson(total: Long, headcount: Int): Long? {
        if (headcount <= 0) return null
        return BigDecimal(total).divide(BigDecimal(headcount), 0, RoundingMode.HALF_UP).toLong()
    }

    /** 호스트가 받을 금액 = 1인당 × (인원 - 1) */
    fun hostReceive(total: Long, headcount: Int): Long? =
        perPerson(total, headcount)?.times(headcount - 1)

    /** 멤버가 보낼 금액 = 1인당 금액 */
    fun memberSend(total: Long, headcount: Int): Long? = perPerson(total, headcount)
}