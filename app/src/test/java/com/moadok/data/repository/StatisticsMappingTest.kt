package com.moadok.data.repository

import com.moadok.data.model.SubscriptionCategory
import com.moadok.data.remote.CategoryStatDto
import com.moadok.data.remote.MonthlyStatisticsDto
import com.moadok.data.remote.SubscriptionStatDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class StatisticsMappingTest {
    private val month = YearMonth.of(2026, 12)

    @Test
    fun mapsKrwStatisticsWithAllCategories() {
        val dto = MonthlyStatisticsDto(
            yearMonth = "2026-12", currency = "KRW", totalAmount = 30_000, previousAmount = 28_000,
            changeRate = 7.14, converted = true, unconvertedCount = 0,
            categories = listOf(CategoryStatDto("AI", 29_000, 1), CategoryStatDto("VIDEO", 1_000, 1)),
            subscriptions = listOf(SubscriptionStatDto(10, "USD", 1, 20, 29_000))
        )
        val model = dto.toModel(month)!!

        assertEquals(30_000, model.total)
        assertEquals(28_000, model.previousTotal)
        assertTrue(model.converted)
        assertEquals(SubscriptionCategory.entries.size, model.categories.size)
        assertEquals(29_000, model.categories.first { it.category == SubscriptionCategory.AI }.amount)
        assertEquals(0, model.categories.first { it.category == SubscriptionCategory.GAME }.amount)
        assertEquals(SubscriptionMonthly(1, 20, 29_000), model.bySubscription["10"])
    }

    @Test
    fun ignoresOldServerResponseWithoutCurrency() {
        val dto = MonthlyStatisticsDto("2026-12", null, 17_022, null, null, null, null, emptyList())
        assertNull(dto.toModel(month))
    }
}
