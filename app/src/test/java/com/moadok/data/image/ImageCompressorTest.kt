package com.moadok.data.image

import androidx.exifinterface.media.ExifInterface
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageCompressorTest {

    @Test
    fun exifOrientationToRotationAndMirror() {
        // 세로로 찍은 사진(카메라가 90도 회전 정보만 기록)이 눕지 않도록
        assertEquals(90f to false, ImageCompressor.transformFor(ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(180f to false, ImageCompressor.transformFor(ExifInterface.ORIENTATION_ROTATE_180))
        assertEquals(270f to false, ImageCompressor.transformFor(ExifInterface.ORIENTATION_ROTATE_270))
        // 좌우 반전 후 회전: 전면 카메라·편집 앱 사진
        assertEquals(0f to true, ImageCompressor.transformFor(ExifInterface.ORIENTATION_FLIP_HORIZONTAL))
        assertEquals(180f to true, ImageCompressor.transformFor(ExifInterface.ORIENTATION_FLIP_VERTICAL))
        assertEquals(270f to true, ImageCompressor.transformFor(ExifInterface.ORIENTATION_TRANSPOSE))
        assertEquals(90f to true, ImageCompressor.transformFor(ExifInterface.ORIENTATION_TRANSVERSE))
    }

    @Test
    fun centerSquareCutsLongSideEvenly() {
        assertEquals(Triple(200, 0, 600), ImageCompressor.centerSquare(1000, 600))   // 가로 사진: 좌우 200px씩
        assertEquals(Triple(0, 150, 600), ImageCompressor.centerSquare(600, 900))    // 세로 사진: 위아래 150px씩
        assertEquals(Triple(0, 0, 512), ImageCompressor.centerSquare(512, 512))
    }

    @Test
    fun normalOrUnknownOrientationKeepsImage() {
        assertEquals(0f to false, ImageCompressor.transformFor(ExifInterface.ORIENTATION_NORMAL))
        assertEquals(0f to false, ImageCompressor.transformFor(ExifInterface.ORIENTATION_UNDEFINED))
        assertEquals(0f to false, ImageCompressor.transformFor(99))
    }
}
