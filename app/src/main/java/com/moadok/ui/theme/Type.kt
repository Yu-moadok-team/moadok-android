package com.moadok.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.moadok.R

// G마켓 산스(SIL Open Font License). Medium과 Bold를 등록한다.
// Normal 이하는 Medium, SemiBold 이상은 Bold 파일로 그린다(가장 가까운 굵기로 매칭).
val GmarketSans = FontFamily(
    Font(R.font.gmarket_sans_medium, FontWeight.Medium),
    Font(R.font.gmarket_sans_bold, FontWeight.Bold)
)

private val Base = Typography()

private fun TextStyle.gmarket() = copy(fontFamily = GmarketSans)

val MoadokTypography = Typography(
    displayLarge = Base.displayLarge.gmarket(),
    displayMedium = Base.displayMedium.gmarket(),
    displaySmall = Base.displaySmall.gmarket(),
    headlineLarge = Base.headlineLarge.gmarket(),
    headlineMedium = TextStyle(fontFamily = GmarketSans, fontWeight = FontWeight.Bold, fontSize = 28.sp),
    headlineSmall = Base.headlineSmall.gmarket(),
    titleLarge = TextStyle(fontFamily = GmarketSans, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = GmarketSans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = Base.titleSmall.gmarket(),
    bodyLarge = TextStyle(fontFamily = GmarketSans, fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = GmarketSans, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    bodySmall = TextStyle(fontFamily = GmarketSans, fontWeight = FontWeight.Normal, fontSize = 12.sp),
    labelLarge = Base.labelLarge.gmarket(),
    labelMedium = Base.labelMedium.gmarket(),
    labelSmall = TextStyle(fontFamily = GmarketSans, fontWeight = FontWeight.Normal, fontSize = 11.sp)
)
