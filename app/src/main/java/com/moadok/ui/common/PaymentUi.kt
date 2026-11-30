package com.moadok.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moadok.data.model.Subscription
import com.moadok.data.repository.iconImageUrl
import com.moadok.domain.CategoryMetric
import com.moadok.domain.SpendingSummary
import com.moadok.ui.theme.MoadokColors
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/** 목업 표기에 맞춰 KRW는 "₩17,000" 형태로 표시 (기존: "17,000원") */
fun money(amount: Long, currency: String): String {
    val number = NumberFormat.getIntegerInstance(Locale.KOREA).format(amount)
    return if (currency == "KRW") "₩$number" else "$number $currency"
}

// ---------------------------------------------------------------------------
// 서비스 아바타
// ---------------------------------------------------------------------------

private data class AvatarStyle(val background: Color, val content: Color, val glyph: String)

/** 알려진 서비스는 브랜드 느낌의 색/글자로, 나머지는 브랜드 색 + 첫 글자로 표시. 실제 로고 에셋이 생기면 교체하세요. */
private fun avatarStyleFor(serviceName: String): AvatarStyle {
    val name = serviceName.lowercase()
    return when {
        "netflix" in name || "넷플릭스" in name -> AvatarStyle(Color(0xFF111111), Color(0xFFE50914), "N")
        "youtube" in name || "유튜브" in name -> AvatarStyle(Color(0xFFFDECEC), Color(0xFFE53935), "▶")
        "melon" in name || "멜론" in name -> AvatarStyle(Color(0xFFE3F8D8), Color(0xFF3BB54A), "m")
        "tving" in name || "티빙" in name -> AvatarStyle(Color(0xFF111111), Color(0xFFFF153C), "T")
        "disney" in name || "디즈니" in name -> AvatarStyle(Color(0xFFE8EEFF), Color(0xFF1E3FA8), "D+")
        "claude" in name -> AvatarStyle(Color(0xFFF3E4D8), Color(0xFFC2603A), "AI")
        else -> AvatarStyle(MoadokColors.BrandSoft, MoadokColors.Brand, serviceName.take(1))
    }
}

@Composable
fun ServiceAvatar(subscription: Subscription, size: Dp = 32.dp) =
    ServiceAvatar(subscription.serviceName, subscription.iconUrl, size)

/**
 * FN-23: iconUrl(https)이 있으면 실제 아이콘, 불러오는 중이거나 실패하면 이름 첫 글자 아바타.
 * 투명 배경 로고가 색 배경과 겹치지 않게, 아이콘을 불러오면 흰 배경으로 바꿉니다.
 */
@Composable
fun ServiceAvatar(serviceName: String, iconUrl: String?, size: Dp = 32.dp) {
    val style = avatarStyleFor(serviceName)
    val shape = RoundedCornerShape(size * 0.3f)
    // https 외부 이미지 또는 우리 서버에 직접 올린 아이콘(FN-23)만 불러옴
    val url = iconImageUrl(iconUrl)
    var loaded by remember(url) { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(if (loaded) Color.White else style.background)
            .border(1.dp, style.content.copy(alpha = 0.15f), shape)
            .semantics { contentDescription = "$serviceName 아이콘" }
    ) {
        if (!loaded) {
            Text(
                style.glyph,
                color = style.content,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.4f).sp
            )
        }
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onState = { loaded = it is AsyncImagePainter.State.Success },
                modifier = Modifier.fillMaxSize().padding(size * 0.12f)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 통화 선택
// ---------------------------------------------------------------------------

@Composable
fun CurrencyPicker(currencies: List<String>, selected: String, onSelected: (String) -> Unit) {
    if (currencies.size > 1) {
        Column {
            Text(
                "통화별로 표시해요. 환율 변환 없이 합산해요.",
                fontSize = 12.sp,
                color = MoadokColors.TextSecondary
            )
            currencies.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { code ->
                        FilterChip(
                            selected = code == selected,
                            onClick = { onSelected(code) },
                            label = { Text(code) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MoadokColors.BrandSoft,
                                selectedLabelColor = MoadokColors.Brand
                            )
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 지출 카드 (구독 목록 화면용)
// ---------------------------------------------------------------------------

@Composable
fun SpendingCard(summary: SpendingSummary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MoadokColors.BrandSoft)
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "${summary.month.monthValue}월 지출 예정",
            fontSize = 13.sp,
            color = MoadokColors.Brand
        )
        Spacer(Modifier.width(8.dp))
        Text(
            money(summary.total, summary.currencyCode),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = MoadokColors.Brand,
            modifier = Modifier.weight(1f)
        )
        Text(
            "구독 ${summary.subscriptionCount}개",
            fontSize = 14.sp,
            color = MoadokColors.TextSecondary
        )
    }
}

// ---------------------------------------------------------------------------
// 카테고리 차트
// ---------------------------------------------------------------------------

// 배경색 / 글자색. SubscriptionCategory의 ordinal 순서(영상, AI, 음악, ...)로 사용
private val categoryColors = listOf(
    Color(0xFF03C28F) to Color(0xFF053D2C),
    Color(0xFFC9EE8F) to Color(0xFF2F4A0E),
    Color(0xFFF5B95A) to Color(0xFF4A3410),
    Color(0xFF9B90EE) to Color.White,
    Color(0xFFF28B9B) to Color(0xFF4A1520),
    Color(0xFF6BB4F2) to Color(0xFF0D3354),
    Color(0xFFB5B5C0) to Color(0xFF2A2A30)
)

private fun categoryColor(ordinal: Int) = categoryColors[ordinal % categoryColors.size]

/** donut = false: 가로 막대(구독 목록), donut = true: 도넛 + 범례(홈) */
@Composable
fun CategoryChart(summary: SpendingSummary, metric: CategoryMetric, onMetric: (CategoryMetric) -> Unit, donut: Boolean) {
    if (donut) CategoryDonutChart(summary, metric, onMetric) else CategoryBarChart(summary, metric, onMetric)
}

@Composable
private fun CategoryHeader(
    title: String,
    subtitle: String?,
    metric: CategoryMetric,
    onMetric: (CategoryMetric) -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MoadokColors.TextPrimary)
            if (subtitle != null) {
                Spacer(Modifier.height(6.dp))
                Text(subtitle, fontSize = 13.sp, color = MoadokColors.TextSecondary)
            }
        }
        MetricToggle(metric, onMetric)
    }
}

@Composable
private fun CategoryBarChart(summary: SpendingSummary, metric: CategoryMetric, onMetric: (CategoryMetric) -> Unit) {
    val shares = summary.categories.filter { it.value(metric) > 0 }
    val total = shares.sumOf { it.value(metric) }.toDouble()

    Column {
        CategoryHeader(
            title = "카테고리",
            subtitle = if (metric == CategoryMetric.AMOUNT) "금액 기준" else "개수 기준",
            metric = metric,
            onMetric = onMetric
        )
        Spacer(Modifier.height(12.dp))

        if (shares.isEmpty()) {
            Text("표시할 카테고리 내역이 없어요", fontSize = 14.sp, color = MoadokColors.TextSecondary)
        } else {
            val description = shares.joinToString(", ") {
                "${it.category.label} ${((it.value(metric) / total) * 100).roundToInt()}%"
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .semantics(mergeDescendants = true) { contentDescription = "카테고리 비율. $description" }
            ) {
                shares.forEach { share ->
                    val ratio = (share.value(metric) / total).toFloat()
                    val (background, content) = categoryColor(share.category.ordinal)
                    Box(
                        Modifier.weight(ratio).fillMaxHeight().background(background),
                        contentAlignment = Alignment.Center
                    ) {
                        // 너무 좁은 구간은 글자가 잘리므로 라벨 생략
                        if (ratio >= 0.08f) {
                            Text(
                                "${share.category.label} ${(ratio * 100).roundToInt()}%",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = content,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryDonutChart(summary: SpendingSummary, metric: CategoryMetric, onMetric: (CategoryMetric) -> Unit) {
    val shares = summary.categories.filter { it.value(metric) > 0 }
    val total = shares.sumOf { it.value(metric) }.toDouble()
    val cardShape = RoundedCornerShape(24.dp)

    Column {
        CategoryHeader(title = "카테고리별 지출", subtitle = null, metric = metric, onMetric = onMetric)
        Spacer(Modifier.height(12.dp))

        if (shares.isEmpty()) {
            Text("표시할 카테고리 내역이 없어요", fontSize = 14.sp, color = MoadokColors.TextSecondary)
        } else {
            val description = shares.joinToString(", ") {
                "${it.category.label} ${((it.value(metric) / total) * 100).roundToInt()}%"
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .border(1.dp, MoadokColors.Border, cardShape)
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Box(Modifier.size(172.dp), contentAlignment = Alignment.Center) {
                    Canvas(
                        Modifier
                            .fillMaxSize()
                            .semantics { contentDescription = "카테고리 비율. $description" }
                    ) {
                        val strokeWidth = 28.dp.toPx()
                        val inset = strokeWidth / 2
                        var start = -90f
                        shares.forEach { share ->
                            val sweep = (share.value(metric) / total * 360).toFloat()
                            drawArc(
                                color = categoryColor(share.category.ordinal).first,
                                startAngle = start,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - strokeWidth, size.height - strokeWidth),
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            start += sweep
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (metric == CategoryMetric.AMOUNT) money(shares.sumOf { it.amount }, summary.currencyCode)
                            else "${shares.sumOf { it.count }}개",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MoadokColors.TextPrimary
                        )
                        Text(
                            if (metric == CategoryMetric.AMOUNT) "총 지출" else "구독 수",
                            fontSize = 11.sp,
                            color = MoadokColors.TextHint
                        )
                    }
                }

                // 범례
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    shares.forEach { share ->
                        val percent = ((share.value(metric) / total) * 100).roundToInt()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(categoryColor(share.category.ordinal).first)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                share.category.label,
                                fontSize = 15.sp,
                                color = MoadokColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "$percent%",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MoadokColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 금액 | 개수 세그먼트 토글 */
@Composable
private fun MetricToggle(metric: CategoryMetric, onMetric: (CategoryMetric) -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFF1F1F5))
            .border(1.dp, MoadokColors.Border, RoundedCornerShape(14.dp))
            .padding(4.dp)
    ) {
        listOf(CategoryMetric.AMOUNT to "금액", CategoryMetric.COUNT to "개수").forEach { (value, label) ->
            val selected = metric == value
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) Color.White else Color.Transparent)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onMetric(value) })
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MoadokColors.Brand else MoadokColors.TextPrimary
                )
            }
        }
    }
}