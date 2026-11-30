package com.moadok.ui.subscription.detail

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.moadok.data.model.PaymentCycle
import com.moadok.data.model.Subscription
import com.moadok.data.model.SubscriptionStatus
import com.moadok.data.repository.CancellationPolicy
import com.moadok.data.repository.CancellationResult
import com.moadok.data.repository.OfficialCancellationRepository
import com.moadok.di.AppContainer
import com.moadok.ui.common.ServiceAvatar
import com.moadok.ui.common.ViewModelFactory
import com.moadok.ui.common.money
import com.moadok.ui.theme.MoadokColors.Border
import com.moadok.ui.theme.MoadokColors.Brand
import com.moadok.ui.theme.MoadokColors.BrandSoft
import com.moadok.ui.theme.MoadokColors.TextPrimary
import com.moadok.ui.theme.MoadokColors.TextSecondary
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import kotlin.math.roundToLong

private val CardShape = RoundedCornerShape(24.dp)
private val Positive = Color(0xFF2E9E5B)
private val PositiveBg = Color(0xFFE6F6EC)
private val Negative = Color(0xFFE53935)
private val NegativeBg = Color(0xFFFDECEC)
private val NeutralBg = Color(0xFFF1F1F5)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionDetailScreen(
    appContainer: AppContainer,
    subscriptionId: String,
    onBack: () -> Unit,
    onEditClick: () -> Unit,
    onDeleted: () -> Unit,
    // 파티 화면은 5주차 범위라 기본값은 no-op
    onPartyClick: () -> Unit = {}
) {
    val viewModel: SubscriptionDetailViewModel = viewModel(
        factory = ViewModelFactory { SubscriptionDetailViewModel(subscriptionId, appContainer.subscriptionRepository, appContainer.cancellationRepository) }
    )
    val state by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var resolvingCancellation by remember { mutableStateOf(false) }
    val fullDate = remember { DateTimeFormatter.ofPattern("yyyy년 M월 d일") }
    val dotDate = remember { DateTimeFormatter.ofPattern("yyyy.MM.dd") }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var showCancelGuide by remember { mutableStateOf(false) }

    val sub = state.subscription

    Scaffold(
        containerColor = Color.White,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = { Text("구독 상세", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Filled.ChevronLeft, contentDescription = "뒤로가기", tint = TextPrimary)
                        }
                    },
                    actions = {
                        if (sub != null) {
                            TextButton(onClick = onEditClick) {
                                Text("수정", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Brand)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.White)
                )
                HorizontalDivider(color = Border)
            }
        }
    ) { padding ->
        if (sub == null) {
            Box(modifier = Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                if (!state.isLoading) Text("구독 정보를 찾을 수 없어요", color = TextSecondary)
            }
            return@Scaffold
        }

        val isActive = sub.status == SubscriptionStatus.ACTIVE
        val party = state.party
        val cost = remember(sub.amount, sub.cycle, party?.memberCount) { costBreakdown(sub, party?.memberCount) }

        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(24.dp))

            // 서비스 헤더
            Row(verticalAlignment = Alignment.CenterVertically) {
                ServiceAvatar(sub, 58.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(sub.serviceName, fontSize = 26.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isActive) Pill("구독 중", PositiveBg, Positive) else Pill("해지됨", NegativeBg, Negative)
                        Pill(sub.category.label, NeutralBg, TextSecondary)
                    }
                }
            }

            // 결제 정보 (2열 그리드)
            Spacer(Modifier.height(20.dp))
            val infoRows = buildList {
                add(
                    listOf(
                        InfoItem("결제 금액", "${money(sub.amount, sub.currencyCode)}${cycleUnit(sub.cycle)}"),
                        if (sub.isInTrial) InfoItem("무료 체험 종료일", sub.nextPaymentDate.format(fullDate))
                        else if (isActive) InfoItem("다음 결제일", sub.nextPaymentDate.format(fullDate))
                        else InfoItem("해지일", sub.canceledDate?.format(fullDate) ?: "-")
                    )
                )
                add(listOf(InfoItem("결제 주기", sub.cycle.label), InfoItem("결제 수단", sub.paymentMethod ?: "-")))
                add(listOf(InfoItem("시작일", sub.startDate?.format(fullDate) ?: "-"), InfoItem("카테고리", sub.category.label)))
                sub.memo?.takeIf { it.isNotBlank() }?.let { add(listOf(InfoItem("메모", it))) }
            }
            InfoGrid(infoRows)

            // 파티 (파티 연결된 구독만)
            if (sub.isPartyLinked || party != null) {
                Spacer(Modifier.height(12.dp))
                PartyCard(
                    summary = party?.let { "${if (it.isHost) "파티 호스트" else "파티원"} · ${it.memberCount}명 공유" } ?: "파티 연결됨",
                    onClick = onPartyClick
                )
            }

            // 비용 분석
            Spacer(Modifier.height(28.dp))
            SectionTitle("비용 분석")
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .border(1.dp, Border, CardShape)
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                CostRow("연간 결제액", money(cost.annual, sub.currencyCode))
                cost.saving?.let { CostRow("파티 절약", "-${money(it, sub.currencyCode)}", valueColor = Positive) }
                HorizontalDivider(color = Border)
                CostRow("나의 실제 비용", "월 ${money(cost.monthlyActual, sub.currencyCode)}", emphasized = true)
            }

            // 최근 결제
            Spacer(Modifier.height(28.dp))
            SectionTitle("최근 결제")
            Spacer(Modifier.height(4.dp))
            if (sub.recentPayments.isEmpty()) {
                Text(
                    "최근 결제 내역이 없어요",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                sub.recentPayments.take(3).forEach { payment ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(payment.date.format(dotDate), modifier = Modifier.weight(1f), fontSize = 15.sp, color = TextPrimary)
                        Text(
                            money(payment.amount, sub.currencyCode),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Pill("완료", PositiveBg, Positive)
                    }
                    HorizontalDivider(color = Border)
                }
            }

            // 액션 버튼
            Spacer(Modifier.height(24.dp))
            val cancelGuide = remember(sub) { CancelGuides.forSubscription(sub) }
            if (isActive) {
                // 해지 방법 안내 이미지가 있는 서비스(TVING, Google Play 결제)는 안내를 먼저 보여줌
                if (cancelGuide != null) {
                    Button(
                        onClick = { showCancelGuide = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text("해지 방법 보기", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedButton(
                    onClick = {
                        resolvingCancellation = true
                        scope.launch {
                            try {
                                when (val result = viewModel.cancellationDestination()) {
                                    is CancellationResult.Ready -> {
                                        val safeUrl = CancellationPolicy.safeUrl(result.url)
                                        if (safeUrl == null) snackbar.showSnackbar("올바른 해지 안내 주소가 아니에요")
                                        else try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                                                addCategory(Intent.CATEGORY_BROWSABLE)
                                            })
                                        } catch (_: ActivityNotFoundException) {
                                            snackbar.showSnackbar("페이지를 열 브라우저를 설치해 주세요")
                                        } catch (_: SecurityException) {
                                            snackbar.showSnackbar("페이지를 열지 못했어요. 브라우저 설정을 확인해 주세요")
                                        }
                                    }
                                    CancellationResult.NotAvailable -> snackbar.showSnackbar("해지 방법은 해당 서비스에서 확인해 주세요")
                                    is CancellationResult.Failure -> snackbar.showSnackbar(result.message)
                                }
                            } finally {
                                resolvingCancellation = false
                            }
                        }
                    },
                    enabled = !resolvingCancellation,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, TextPrimary),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (resolvingCancellation) "해지 안내를 불러오고 있어요"
                        else if (CancellationPolicy.isGooglePlay(sub)) "Google Play 구독 관리로 이동"
                        else "해지 페이지로 이동",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "외부 페이지에서 해지를 완료해 주세요. 페이지를 열거나 해지됨으로 표시하는 것만으로 실제 구독이 해지되지는 않아요.",
                    fontSize = 12.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                if (appContainer.cancellationRepository is OfficialCancellationRepository && !CancellationPolicy.isGooglePlay(sub)) {
                    Text(
                        "서버 연결 전에는 서비스의 공식 해지 안내 페이지를 열어요.",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { showCancelDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("해지됨으로 표시", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Brand)
                }
            }
            TextButton(
                onClick = { showDeleteDialog = true },
                colors = ButtonDefaults.textButtonColors(contentColor = Negative),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("구독 삭제", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    val guide = sub?.let { CancelGuides.forSubscription(it) }
    if (showCancelGuide && guide != null) {
        CancelGuideDialog(guide, onDismiss = { showCancelGuide = false })
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("해지됨으로 표시할까요?") },
            text = { Text("결제 알림도 함께 꺼져요") },
            confirmButton = {
                TextButton(onClick = {
                    showCancelDialog = false
                    scope.launch { viewModel.markCanceled() }
                }) { Text("확인", color = Brand, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showCancelDialog = false }) { Text("취소", color = TextSecondary) } }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("이 구독을 삭제할까요?") },
            text = { Text("삭제한 구독 정보는 다시 복구할 수 없어요") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    scope.launch {
                        viewModel.delete()
                        onDeleted()
                    }
                }) { Text("삭제", color = Negative, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("취소", color = TextSecondary) } }
        )
    }
}

// ---------------------------------------------------------------------------
// 계산
// ---------------------------------------------------------------------------

private data class CostBreakdown(val annual: Long, val saving: Long?, val monthlyActual: Long)

/** 연간 결제액 / (파티 시) 절약액 / 나의 월 실제 비용. 월 비용을 먼저 반올림한 뒤 ×12로 절약액을 계산해 화면 숫자끼리 맞아떨어지게 함. */
private fun costBreakdown(sub: Subscription, memberCount: Int?): CostBreakdown {
    val perYear = when (sub.cycle) {
        PaymentCycle.WEEKLY -> 52L
        PaymentCycle.MONTHLY -> 12L
        PaymentCycle.YEARLY -> 1L
    }
    val annual = sub.amount * perYear
    val shared = memberCount != null && memberCount > 1
    val monthly = (annual.toDouble() / 12 / (if (shared) memberCount!! else 1)).roundToLong()
    return CostBreakdown(
        annual = annual,
        saving = if (shared) annual - monthly * 12 else null,
        monthlyActual = monthly
    )
}

private fun cycleUnit(cycle: PaymentCycle): String = when (cycle) {
    PaymentCycle.WEEKLY -> "/주"
    PaymentCycle.MONTHLY -> "/월"
    PaymentCycle.YEARLY -> "/년"
}

// ---------------------------------------------------------------------------
// 구성 요소
// ---------------------------------------------------------------------------

private data class InfoItem(val label: String, val value: String)

@Composable
private fun InfoGrid(rows: List<List<InfoItem>>) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .border(1.dp, Border, CardShape)
            .padding(horizontal = 24.dp, vertical = 4.dp)
    ) {
        rows.forEachIndexed { index, row ->
            if (index > 0) HorizontalDivider(color = Border)
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                row.forEach { item ->
                    // 한 줄에 항목이 하나뿐이면(메모) 전체 너비 사용
                    Column(Modifier.weight(1f)) {
                        Text(item.label, fontSize = 12.sp, color = TextSecondary)
                        Spacer(Modifier.height(6.dp))
                        Text(item.value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                }
                if (row.size == 1 && rows.size > 1 && row[0].label != "메모") Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PartyCard(summary: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .border(1.dp, Border, CardShape)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(BrandSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Group, contentDescription = null, tint = Brand, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text("파티", fontSize = 12.sp, color = TextSecondary)
            Text(summary, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextPrimary)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
}

@Composable
private fun CostRow(
    label: String,
    value: String,
    valueColor: Color = TextPrimary,
    emphasized: Boolean = false
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            fontSize = if (emphasized) 17.sp else 15.sp,
            color = TextPrimary
        )
        Text(
            value,
            fontSize = if (emphasized) 18.sp else 16.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Composable
private fun Pill(text: String, background: Color, content: Color) {
    Box(
        Modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = content)
    }
}