package com.moadok.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 화면 공통 디자인 토큰.
 * 스크린샷에서 추정한 값이므로 Figma Dev Mode 값으로 확인 후 맞춰 주세요.
 * 나중에 MaterialTheme의 ColorScheme으로 옮기는 것을 권장합니다.
 */
object MoadokColors {
    // 로고 그라데이션(#03C28F → #F5FEAD) 기반. 흰 배경 위 글자 대비를 위해 로고 초록보다 한 톤 진하게
    val Brand = Color(0xFF00A97C)
    val BrandLogo = Color(0xFF03C28F)
    val BrandLime = Color(0xFFF5FEAD)
    val BrandSoft = Color(0xFFE3F7EE)
    val TextPrimary = Color(0xFF1F1F23)
    val TextSecondary = Color(0xFF6B6B73)
    val TextHint = Color(0xFF9A9AA2)
    val Border = Color(0xFFE2E2E8)
    val Surface = Color.White
}
