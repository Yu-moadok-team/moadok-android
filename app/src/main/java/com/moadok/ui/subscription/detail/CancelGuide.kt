package com.moadok.ui.subscription.detail

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moadok.R
import com.moadok.data.model.Subscription
import com.moadok.data.repository.CancellationPolicy
import com.moadok.ui.theme.MoadokColors.Border
import com.moadok.ui.theme.MoadokColors.TextPrimary
import com.moadok.ui.theme.MoadokColors.TextSecondary
import java.util.Locale

/** 해지 방법 안내 한 단계: 캡처 이미지 + 설명 */
data class CancelGuideStep(@DrawableRes val image: Int, val caption: String)

data class CancelGuide(val title: String, val steps: List<CancelGuideStep>)

object CancelGuides {

    private val TVING = CancelGuide(
        title = "TVING 해지 방법",
        steps = listOf(
            CancelGuideStep(R.drawable.cancel_tving_01, "① 마이"),
            CancelGuideStep(R.drawable.cancel_tving_02, "② 스탠다드"),
            CancelGuideStep(R.drawable.cancel_tving_03, "③ 변경·해지"),
            CancelGuideStep(R.drawable.cancel_tving_04, "④ 자동결제 해지"),
            CancelGuideStep(R.drawable.cancel_tving_05, "⑤ 해지하기"),
            CancelGuideStep(R.drawable.cancel_tving_06, "⑥ 다음"),
            CancelGuideStep(R.drawable.cancel_tving_07, "⑦ 확인")
        )
    )

    private val GOOGLE_PLAY = CancelGuide(
        title = "Google Play 정기 결제 해지 방법",
        steps = listOf(
            CancelGuideStep(R.drawable.cancel_googleplay_01, "① 내 페이지"),
            CancelGuideStep(R.drawable.cancel_googleplay_02, "② 결제 및 정기 결제"),
            CancelGuideStep(R.drawable.cancel_googleplay_03, "③ 정기 결제"),
            CancelGuideStep(R.drawable.cancel_googleplay_04, "④ 활성 목록의 앱 (Alight Motion)"),
            CancelGuideStep(R.drawable.cancel_googleplay_05, "⑤ 정기 결제 취소")
        )
    )

    /** 안내가 있는 구독이면 그 안내. Google Play 결제(Alight Motion 포함)는 서비스와 상관없이 Play 안내 */
    fun forSubscription(sub: Subscription): CancelGuide? {
        val name = sub.serviceName.trim().lowercase(Locale.ROOT)
        return when {
            CancellationPolicy.isGooglePlay(sub) || name == "alight motion" -> GOOGLE_PLAY
            name == "tving" || name == "티빙" -> TVING
            else -> null
        }
    }
}

/** 전체 화면 해지 안내. 단계별 이미지를 세로로 보여줌 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CancelGuideDialog(guide: CancelGuide, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = Color.White,
            topBar = {
                Column {
                    CenterAlignedTopAppBar(
                        title = { Text(guide.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary) },
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Filled.Close, contentDescription = "닫기", tint = TextPrimary)
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.White)
                    )
                    HorizontalDivider(color = Border)
                }
            }
        ) { padding ->
            LazyColumn(
                Modifier.padding(padding).fillMaxSize().padding(horizontal = 20.dp),
                contentPadding = PaddingValues(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                item {
                    Text(
                        "아래 순서대로 앱에서 해지를 진행해 주세요. 앱 화면은 업데이트에 따라 조금 다를 수 있어요.",
                        fontSize = 13.sp,
                        color = TextSecondary
                    )
                }
                itemsIndexed(guide.steps) { _, step ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            step.caption,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        val shape = RoundedCornerShape(12.dp)
                        Image(
                            painter = painterResource(step.image),
                            contentDescription = step.caption,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .heightIn(max = 480.dp)
                                .clip(shape)
                                .border(1.dp, Border, shape)
                                .background(Color.White)
                        )
                    }
                }
                item {
                    Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                        Text("확인했어요", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
