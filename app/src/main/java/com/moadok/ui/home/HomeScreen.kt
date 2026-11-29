package com.moadok.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.data.model.Subscription
import com.moadok.data.repository.mock.MockSubscriptionRepository
import com.moadok.di.AppContainer
import com.moadok.domain.SpendingSummary
import com.moadok.domain.SubscriptionStatusCounts
import com.moadok.ui.common.CategoryChart
import com.moadok.ui.common.CurrencyPicker
import com.moadok.ui.common.ServiceAvatar
import com.moadok.ui.common.ViewModelFactory
import com.moadok.ui.common.money
import com.moadok.ui.theme.MoadokColors.Border
import com.moadok.ui.theme.MoadokColors.Brand
import com.moadok.ui.theme.MoadokColors.BrandSoft
import com.moadok.ui.theme.MoadokColors.TextPrimary
import com.moadok.ui.theme.MoadokColors.TextSecondary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CardShape = RoundedCornerShape(24.dp)
private val HeaderDateFormat = DateTimeFormatter.ofPattern("M월 d일 EEEE", Locale.KOREAN)
private val ItemDateFormat = DateTimeFormatter.ofPattern("M월 d일 · EEEE", Locale.KOREAN)

@Composable
fun HomeScreen(
    appContainer: AppContainer,
    onSeeAllClick: () -> Unit = {},
    onItemClick: (String) -> Unit,
    // 알림 화면/미확인 알림 상태는 아직 연결된 데이터가 없어 기본값으로 둠
    onNotificationClick: () -> Unit = {},
    hasUnreadNotification: Boolean = false
) {
    val viewModel: HomeViewModel = viewModel(factory = ViewModelFactory {
        HomeViewModel(appContainer.authRepository, appContainer.subscriptionRepository, appContainer.statisticsRepository)
    })
    val state by viewModel.uiState.collectAsState()
    // FN-19: 요약 카드의 순수 지출. 둘 다 서버 원화 기준일 때만 사용하고, 아니면 기존처럼 총 지출 표시
    val net by netSpendingViewModel(appContainer).netSpending.collectAsState()
    val netAmount = net.netFor(state.summary.currencyCode)
        ?.takeIf { net.converted && state.fromServer } ?: state.summary.total

    var isUpcomingExpanded by remember { mutableStateOf(false) }
    val displayPayments = if (isUpcomingExpanded) state.upcomingPayments else state.upcomingPayments.take(3)
    val hasMorePayments = state.upcomingPayments.size > 3

    LazyColumn(
        Modifier.fillMaxSize().background(Color.White),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp)
    ) {
        // 인사 + 알림
        item {
            Column {
                if (appContainer.subscriptionRepository is MockSubscriptionRepository) {
                    Text("예시 데이터 · 서버 미연동", fontSize = 11.sp, color = TextSecondary)
                    Spacer(Modifier.height(4.dp))
                }
                HomeHeader(state.userName, hasUnreadNotification, onNotificationClick)
            }
        }

        // 총 지출 카드
        item {
            Column {
                Spacer(Modifier.height(20.dp))
                if (state.currencies.size > 1) {
                    CurrencyPicker(state.currencies, state.currency, viewModel::selectCurrency)
                    Spacer(Modifier.height(12.dp))
                }
                HomeSummaryCard(state.summary, state.counts, netAmount, state.converted, state.unconvertedCount)
            }
        }

        item { NetSpendingCard(appContainer) }

        // 다가오는 결제
        item {
            Column {
                Spacer(Modifier.height(28.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "다가오는 결제",
                        modifier = Modifier.weight(1f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    if (hasMorePayments) {
                        Text(
                            if (isUpcomingExpanded) "접기" else "전체 보기",
                            modifier = Modifier
                                .clickable { isUpcomingExpanded = !isUpcomingExpanded }
                                .padding(vertical = 4.dp),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Brand
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (state.upcomingPayments.isEmpty()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(CardShape)
                            .border(1.dp, Border, CardShape)
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("등록된 구독이 없어요", fontSize = 14.sp, color = TextSecondary)
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = onSeeAllClick,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Brand)
                        ) { Text("구독 추가하러 가기", color = Brand, fontWeight = FontWeight.Bold) }
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(CardShape)
                            .border(1.dp, Border, CardShape)
                    ) {
                        displayPayments.forEachIndexed { index, payment ->
                            val sub = payment.subscription
                            if (index > 0) HorizontalDivider(color = Border)
                            UpcomingPaymentRow(
                                sub = sub,
                                imminent = payment.isImminent,
                                onClick = { onItemClick(sub.id) }
                            )
                        }
                    }
                }
            }
        }

        // 카테고리별 지출
        item {
            Column {
                Spacer(Modifier.height(28.dp))
                CategoryChart(state.summary, state.metric, viewModel::selectMetric, donut = true)
            }
        }
    }
}

@Composable
private fun HomeHeader(userName: String, hasUnread: Boolean, onNotificationClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(LocalDate.now().format(HeaderDateFormat), fontSize = 13.sp, color = TextSecondary)
            Spacer(Modifier.height(4.dp))
            Text(
                "안녕하세요, ${userName}님",
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimary
            )
        }
        IconButton(onClick = onNotificationClick) {
            Box {
                Icon(
                    Icons.Outlined.Notifications,
                    contentDescription = if (hasUnread) "알림, 읽지 않은 알림 있음" else "알림",
                    tint = TextPrimary,
                    modifier = Modifier.size(28.dp)
                )
                if (hasUnread) {
                    Box(
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(8.dp)
                            .background(Color(0xFFE53935), CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSummaryCard(
    summary: SpendingSummary,
    counts: SubscriptionStatusCounts,
    netAmount: Long,
    converted: Boolean = false,
    unconvertedCount: Int = 0
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFF1EFFD))))
            .border(1.dp, Border, CardShape)
            .padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${summary.month.year}년 ${summary.month.monthValue}월 총 지출",
                modifier = Modifier.weight(1f),
                fontSize = 14.sp,
                color = TextSecondary
            )
            summary.changePercent?.let { ChangeBadge(it) }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            money(summary.total, summary.currencyCode),
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimary
        )
        // FN-12: 서버가 외화 결제를 결제 당일 환율로 원화 환산한 경우
        if (converted) {
            Spacer(Modifier.height(4.dp))
            Text(
                "외화 결제는 결제일 환율로 환산한 금액이에요 (참고용)",
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
        if (unconvertedCount > 0) {
            Spacer(Modifier.height(4.dp))
            Text(
                "환율을 불러오지 못한 결제 ${unconvertedCount}건은 합계에서 빠졌어요",
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
        Spacer(Modifier.height(20.dp))
        HorizontalDivider(color = Border)

        // FN-19: 본인 결제 합계 − 받을 금액 + 보낼 금액 (파티가 없으면 총 지출과 같음)
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "파티 정산 반영 순수 지출",
                modifier = Modifier.weight(1f),
                fontSize = 14.sp,
                color = TextPrimary
            )
            Text(
                money(netAmount, summary.currencyCode),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Brand
            )
        }
        HorizontalDivider(color = Border)
        Spacer(Modifier.height(16.dp))

        // 구독 상태: 현재 구독 중(연간 포함 전체) = 이번 달 결제됨 + 결제 예정
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            StatCell("${counts.active}", "현재 구독 중", Modifier.weight(1f).padding(end = 12.dp))
            VerticalDivider(color = Border)
            StatCell("${counts.paidThisMonth}", "이번 달 결제됨", Modifier.weight(1f).padding(horizontal = 12.dp))
            VerticalDivider(color = Border)
            StatCell("${counts.upcoming}", "결제 예정", Modifier.weight(1f).padding(start = 12.dp))
        }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = Border)
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("지난달 지출", modifier = Modifier.weight(1f), fontSize = 14.sp, color = TextSecondary)
            Text(
                money(summary.previousTotal, summary.currencyCode),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun ChangeBadge(changePercent: Double) {
    val sign = if (changePercent > 0) "+" else ""
    Box(
        Modifier
            .clip(CircleShape)
            .background(Color(0xFFEAE8FC))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            "$sign${String.format(Locale.KOREA, "%.1f", changePercent)}% 전월 대비",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Brand
        )
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            value,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 12.sp, color = TextSecondary)
    }
}

@Composable
private fun UpcomingPaymentRow(sub: Subscription, imminent: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ServiceAvatar(sub, 46.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(sub.serviceName, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(Modifier.height(2.dp))
            Text(sub.nextPaymentDate.format(ItemDateFormat), fontSize = 13.sp, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            StatusBadge(imminent)
        }
        Text(
            money(sub.amount, sub.currencyCode),
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextPrimary)
    }
}

@Composable
private fun StatusBadge(imminent: Boolean) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (imminent) Color(0xFFFDECEC) else Color(0xFFF1F1F5))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            if (imminent) "임박" else "예정",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (imminent) Color(0xFFE53935) else TextSecondary
        )
    }
}
