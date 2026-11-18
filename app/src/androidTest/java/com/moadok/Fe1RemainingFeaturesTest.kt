package com.moadok

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.moadok.di.AppContainer
import com.moadok.ui.subscription.list.SubscriptionListScreen
import com.moadok.ui.theme.MoadokTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Run on the team's emulator/device; this sandbox cannot run Android instrumentation. */
class Fe1RemainingFeaturesTest {
    @get:Rule val compose = createComposeRule()

    @Before fun showSubscriptions() {
        val container = AppContainer(InstrumentationRegistry.getInstrumentation().targetContext)
        compose.setContent {
            MoadokTheme { SubscriptionListScreen(container, onItemClick = {}, onAddClick = {}) }
        }
        compose.waitForIdle()
    }

    @Test fun weeklyMonthlyToggleWorks() {
        compose.onNodeWithText("펼쳐서 월간 보기").performScrollTo().performClick()
        compose.onNodeWithText("접어서 주간 보기").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("펼쳐서 월간 보기").performScrollTo().assertIsDisplayed()
    }

    @Test fun categoryMetricCanBeSwitchedBothWays() {
        compose.onNodeWithText("개수").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("금액").performScrollTo().performClick().assertIsSelected()
    }

    @Test fun stateTabsKeepGlobalCounts() {
        compose.onNodeWithText("해지됨 1").performScrollTo().performClick()
        compose.onNodeWithText("구독 중 4").performScrollTo().assertExists().performClick()
        compose.onNodeWithText("해지됨 1").assertExists()
    }

    @Test fun selectingDateCanBeCleared() {
        val dateCell = hasContentDescription("일, 결제", substring = true) and hasClickAction()
        compose.onAllNodes(dateCell).onFirst().performScrollTo().performClick()
        compose.onNodeWithText("날짜 필터 해제").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("날짜 필터 해제").assertDoesNotExist()
    }
}
