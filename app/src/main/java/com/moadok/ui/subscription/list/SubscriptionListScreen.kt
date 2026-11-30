package com.moadok.ui.subscription.list

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.data.model.Subscription
import com.moadok.data.model.SubscriptionStatus
import com.moadok.data.repository.mock.MockSubscriptionRepository
import com.moadok.di.AppContainer
import com.moadok.domain.PaymentOccurrence
import com.moadok.ui.common.CategoryChart
import com.moadok.ui.common.CurrencyPicker
import com.moadok.ui.common.ServiceAvatar
import com.moadok.ui.common.SpendingCard
import com.moadok.ui.common.ViewModelFactory
import com.moadok.ui.common.money
import com.moadok.ui.theme.MoadokColors.Border
import com.moadok.ui.theme.MoadokColors.Brand
import com.moadok.ui.theme.MoadokColors.BrandSoft
import com.moadok.ui.theme.MoadokColors.Surface as SurfaceColor
import com.moadok.ui.theme.MoadokColors.TextHint
import com.moadok.ui.theme.MoadokColors.TextPrimary
import com.moadok.ui.theme.MoadokColors.TextSecondary
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val CardShape = RoundedCornerShape(20.dp)
private val DateFormat = DateTimeFormatter.ofPattern("M월 d일")

/** LocalDate면 "11월 18일" 형태로, 그 외 타입이면 toString()으로 표시 */
private fun formatDate(value: Any?): String =
    (value as? LocalDate)?.format(DateFormat) ?: value?.toString().orEmpty()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionListScreen(appContainer: AppContainer, onItemClick: (String) -> Unit, onAddClick: () -> Unit) {
    val viewModel: SubscriptionListViewModel = viewModel(factory = ViewModelFactory {
        SubscriptionListViewModel(appContainer.subscriptionRepository, appContainer.statisticsRepository)
    })
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = SurfaceColor,
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = { Text("구독", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary) },
                    actions = {
                        IconButton(onClick = viewModel::today) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = "오늘로 이동", tint = TextPrimary)
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = SurfaceColor)
                )
                HorizontalDivider(color = Border)
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = Brand,
                contentColor = Color.White,
                shape = RoundedCornerShape(20.dp),
                elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)
            ) { Icon(Icons.Filled.Add, contentDescription = "구독 추가", modifier = Modifier.size(28.dp)) }
        }
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 96.dp)
        ) {
            // 월 이동 헤더
            item {
                Column {
                    if (appContainer.subscriptionRepository is MockSubscriptionRepository) {
                        Spacer(Modifier.height(8.dp))
                        Text("예시 데이터 · 서버 미연동", fontSize = 11.sp, color = TextHint)
                    }
                    MonthHeader(
                        year = state.selection.focus.year,
                        month = state.selection.focus.monthValue,
                        onPrevious = { viewModel.move(-1) },
                        onNext = { viewModel.move(1) }
                    )
                }
            }

            // 통화 선택(통화가 2개 이상일 때만) + 지출 카드
            item {
                Column {
                    if (state.currencies.size > 1) {
                        CurrencyPicker(state.currencies, state.selection.currency, viewModel::selectCurrency)
                        Spacer(Modifier.height(8.dp))
                    }
                    SpendingCard(state.summary)
                    if (state.converted) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "외화 결제는 결제일 환율로 환산한 금액이에요 (참고용)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 결제 캘린더
            item {
                Column {
                    Spacer(Modifier.height(12.dp))
                    PaymentCalendar(state, viewModel)
                }
            }

            // 카테고리 차트
            item {
                Column {
                    Spacer(Modifier.height(20.dp))
                    CategoryChart(state.summary, state.selection.metric, viewModel::selectMetric, donut = false)
                }
            }

            // 구독 중 / 해지됨 탭
            item {
                Column {
                    Spacer(Modifier.height(16.dp))
                    SubscriptionTabs(state, viewModel)
                }
            }

            // 날짜 필터 안내
            state.selection.selectedDate?.let { date ->
                item {
                    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${date.format(DateFormat)} 결제",
                            modifier = Modifier.weight(1f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        TextButton(onClick = viewModel::clearDate) {
                            Text("날짜 필터 해제", fontSize = 13.sp, color = Brand)
                        }
                    }
                }
            }

            // 빈 상태
            if (state.items.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            when {
                                state.selection.selectedDate != null -> "이 날은 결제 예정인 구독이 없어요"
                                state.tab == SubscriptionTab.ACTIVE -> "등록된 구독이 없어요"
                                else -> "해지된 구독이 없어요"
                            },
                            fontSize = 14.sp,
                            color = TextSecondary
                        )
                        if (state.tab == SubscriptionTab.ACTIVE) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onAddClick,
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Brand)
                            ) { Text("구독 추가하기", color = Brand, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }

            // 구독 목록
            itemsIndexed(state.items, key = { _, sub -> sub.id }) { index, sub ->
                val selectedPayment = state.selection.selectedDate?.let { date ->
                    state.payments[date]?.firstOrNull { it.subscription.id == sub.id }
                }
                SubscriptionRow(
                    sub = sub,
                    selectedPayment = selectedPayment,
                    showDivider = index > 0,
                    onClick = { onItemClick(sub.id) }
                )
            }
        }
    }
}

@Composable
private fun MonthHeader(year: Int, month: Int, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.Filled.ChevronLeft, contentDescription = "이전", tint = TextPrimary)
        }
        Text(
            "${year}년 ${month}월",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        IconButton(onClick = onNext) {
            Icon(Icons.Filled.ChevronRight, contentDescription = "다음", tint = TextPrimary)
        }
    }
}

@Composable
private fun SubscriptionTabs(state: SubscriptionListUiState, viewModel: SubscriptionListViewModel) {
    val index = if (state.tab == SubscriptionTab.ACTIVE) 0 else 1
    TabRow(
        selectedTabIndex = index,
        containerColor = Color.Transparent,
        contentColor = Brand,
        indicator = { positions ->
            TabRowDefaults.SecondaryIndicator(
                modifier = Modifier.tabIndicatorOffset(positions[index]),
                height = 3.dp,
                color = Brand
            )
        },
        divider = { HorizontalDivider(color = Border) }
    ) {
        listOf(
            SubscriptionTab.ACTIVE to "구독 중 ${state.activeCount}",
            SubscriptionTab.CANCELED to "해지됨 ${state.canceledCount}"
        ).forEach { (tab, label) ->
            val isSelected = state.tab == tab
            Tab(
                selected = isSelected,
                onClick = { viewModel.onTabSelected(tab) },
                modifier = Modifier.height(52.dp),
                selectedContentColor = Brand,
                unselectedContentColor = TextSecondary,
                text = {
                    Text(
                        label,
                        fontSize = 16.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            )
        }
    }
}

@Composable
private fun SubscriptionRow(
    sub: Subscription,
    selectedPayment: PaymentOccurrence?,
    showDivider: Boolean,
    onClick: () -> Unit
) {
    val subtitle = when {
        selectedPayment != null ->
            "${sub.category.label} · ${formatDate(selectedPayment.date)} · ${if (selectedPayment.completed) "결제 완료" else "결제 예정"}"
        sub.isInTrial ->
            "${sub.category.label} · ${formatDate(sub.nextPaymentDate)} 체험 종료"
        sub.status == SubscriptionStatus.ACTIVE ->
            "${sub.category.label} · ${formatDate(sub.nextPaymentDate)} · ${sub.cycle.label}"
        else -> "${formatDate(sub.canceledDate)} 해지됨"
    }

    Column {
        if (showDivider) HorizontalDivider(color = Border)
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ServiceAvatar(sub, 46.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(sub.serviceName, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 13.sp, color = TextSecondary)
                if (sub.isPartyLinked || sub.isInTrial) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (sub.isInTrial) TextBadge("무료 체험")
                        if (sub.isPartyLinked) PartyBadge()
                    }
                }
            }
            Text(
                money(selectedPayment?.amount ?: sub.amount, sub.currencyCode),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextPrimary)
        }
    }
}

@Composable
private fun PartyBadge() = TextBadge("파티")

@Composable
private fun TextBadge(label: String) {
    Box(
        Modifier.clip(CircleShape).background(BrandSoft).padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Brand)
    }
}

@Composable
private fun PaymentCalendar(state: SubscriptionListUiState, viewModel: SubscriptionListViewModel) {
    val selection = state.selection
    val today = LocalDate.now()

    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .border(1.dp, Border, CardShape)
            .padding(top = 12.dp)
    ) {
        // 요일 헤더
        Row(Modifier.padding(horizontal = 8.dp)) {
            listOf("일", "월", "화", "수", "목", "금", "토").forEach { label ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(label, fontSize = 12.sp, color = TextHint)
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // 날짜 그리드 (좌우 스와이프로 이전/다음 이동)
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .pointerInput(selection.focus, selection.monthly) {
                    var drag = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { drag = 0f },
                        onDragCancel = { drag = 0f },
                        onDragEnd = {
                            if (kotlin.math.abs(drag) > 48.dp.toPx()) viewModel.move(if (drag < 0) 1 else -1)
                        }
                    ) { change, amount ->
                        change.consume()
                        drag += amount
                    }
                }
        ) {
            state.days.chunked(7).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        val payments = state.payments[day].orEmpty()
                        val isSelected = selection.selectedDate == day
                        val inMonth = day.month == selection.focus.month
                        DayCell(
                            day = day,
                            payments = payments,
                            isSelected = isSelected,
                            isToday = day == today,
                            inMonth = inMonth,
                            onClick = { viewModel.selectDate(day) },
                            modifier = Modifier
                                .weight(1f)
                                .semantics {
                                    contentDescription = "${day.year}년 ${day.monthValue}월 ${day.dayOfMonth}일, 결제 ${payments.size}건"
                                    this.selected = isSelected
                                }
                        )
                    }
                }
            }
        }

        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = Border)
        TextButton(
            onClick = viewModel::toggleMonthly,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.textButtonColors(contentColor = TextSecondary)
        ) {
            Icon(
                if (selection.monthly) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(if (selection.monthly) "접어서 주간 보기" else "펼쳐서 월간 보기", fontSize = 13.sp)
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    payments: List<PaymentOccurrence>,
    isSelected: Boolean,
    isToday: Boolean,
    inMonth: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (isSelected) Brand else Color.Transparent)
                .then(if (isToday && !isSelected) Modifier.border(1.dp, Brand, CircleShape) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Text(
                day.dayOfMonth.toString(),
                fontSize = 16.sp,
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isSelected -> Color.White
                    inMonth -> TextPrimary
                    else -> TextHint
                }
            )
        }
        Spacer(Modifier.height(6.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            payments.take(2).forEach { ServiceAvatar(it.subscription, 24.dp) }
            if (payments.size > 2) {
                Text("+${payments.size - 2}", fontSize = 11.sp, color = TextSecondary)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}