package com.moadok.data.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * 사진 선택기에서 고른 이미지를 서버 업로드 조건(PNG·JPEG, 최대 5MB)에 맞게 변환합니다.
 * HEIC·WebP 등도 디코딩한 뒤 긴 변 [maxSide]px 이하의 JPEG 로 다시 저장합니다.
 */
object ImageCompressor {
    private const val MAX_BYTES = 5 * 1024 * 1024

    suspend fun toJpeg(context: Context, uri: Uri, maxSide: Int = 1024): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decode(context, uri, maxSide) ?: return@runCatching null
            var quality = 90
            var bytes: ByteArray
            do {
                bytes = ByteArrayOutputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    out.toByteArray()
                }
                quality -= 15
            } while (bytes.size > MAX_BYTES && quality > 30)
            bitmap.recycle()
            bytes.takeIf { it.size <= MAX_BYTES }
        }.getOrNull()
    }

    private fun decode(context: Context, uri: Uri, maxSide: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder 는 EXIF 회전도 반영해 줌
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val (w, h) = info.size.width to info.size.height
                val scale = minOf(1f, maxSide.toFloat() / maxOf(w, h))
                decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        // Android 8.x: 크기만 먼저 읽어 축소 비율을 정한 뒤 디코딩
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: return null
        // BitmapFactory 는 EXIF 회전을 무시하므로(세로 사진이 눕는 문제) 직접 회전하고,
        // inSampleSize 는 2의 거듭제곱이라 남은 크기도 여기서 maxSide 에 맞춤
        val orientation = context.contentResolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val (degrees, mirror) = transformFor(orientation)
        val scale = minOf(1f, maxSide.toFloat() / maxOf(decoded.width, decoded.height))
        if (degrees == 0f && !mirror && scale == 1f) return decoded
        val matrix = Matrix().apply {
            postScale(if (mirror) -scale else scale, scale)
            postRotate(degrees)
        }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            .also { if (it !== decoded) decoded.recycle() }
    }

    /** EXIF 방향 → (시계 방향 회전 각도, 좌우 반전 여부). 좌우 반전 후 회전 순서 */
    internal fun transformFor(orientation: Int): Pair<Float, Boolean> = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f to false
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f to false
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f to false
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> 0f to true
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180f to true
        ExifInterface.ORIENTATION_TRANSPOSE -> 270f to true
        ExifInterface.ORIENTATION_TRANSVERSE -> 90f to true
        else -> 0f to false
    }
}
