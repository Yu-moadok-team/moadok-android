package com.moadok.domain.party

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PartyCalculatorTest {
    @Test fun 명세_예시_17000원_3명() {
        assertEquals(5667L, PartyCalculator.perPerson(17000, 3))      // 5666.67 → 반올림
        assertEquals(11334L, PartyCalculator.hostReceive(17000, 3))   // 5667 × 2
        assertEquals(5667L, PartyCalculator.memberSend(17000, 3))
    }

    @Test fun 나누어_떨어지는_경우() {
        assertEquals(4000L, PartyCalculator.perPerson(16000, 4))
        assertEquals(12000L, PartyCalculator.hostReceive(16000, 4))
    }

    @Test fun 인원_0이면_계산하지_않음() {
        assertNull(PartyCalculator.perPerson(17000, 0))
    }
}