package com.offline.catpet

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.LruCache
import kotlin.math.roundToInt

object PixelQuantizer {
    private val cache = LruCache<String, Bitmap>(96)
    private val pixelPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val srcRect = Rect()
    private val dstRect = RectF()
    private val outlineCol = Color.parseColor("#181520")

    fun drawPixelizedPet(
        canvas: Canvas, pixelRes: Int, animal: AnimalType, variant: PetVariant,
        outfit: PetOutfit, headwear: PetHeadwear, pose: PetPose, sizePx: Float,
        facingRight: Boolean, animTime: Float, lookX: Float, lookY: Float,
        isBlinking: Boolean, rotationDeg: Float, flipVertical: Boolean
    ) {
        val res = pixelRes.coerceIn(24, 128)
        val frameStep = ((animTime * 8f).toInt() % 8)
        val lx = (lookX * 2f).roundToInt(); val ly = (lookY * 2f).roundToInt()
        val key = "${res}_${animal.ordinal}_${variant.ordinal}_${outfit.ordinal}_${headwear.ordinal}_${pose.ordinal}_${frameStep}_${lx}_${ly}_${isBlinking}"
        val bmp = cache.get(key) ?: render(res, animal, variant, outfit, headwear, pose, frameStep / 8f, lx / 2f, ly / 2f, isBlinking).also { cache.put(key, it) }

        canvas.save()
        if (rotationDeg != 0f) canvas.rotate(rotationDeg, sizePx * 0.5f, sizePx * 0.5f)
        if (flipVertical) canvas.scale(1f, -1f, sizePx * 0.5f, sizePx * 0.5f)
        if (!facingRight) canvas.scale(-1f, 1f, sizePx * 0.5f, sizePx * 0.5f)
        srcRect.set(0, 0, res, res); dstRect.set(0f, 0f, sizePx, sizePx)
        canvas.drawBitmap(bmp, srcRect, dstRect, pixelPaint)
        canvas.restore()
    }

    private fun render(res: Int, animal: AnimalType, v: PetVariant, o: PetOutfit, hw: PetHeadwear, pose: PetPose, qTime: Float, lx: Float, ly: Float, blink: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(res, res, Bitmap.Config.ARGB_8888)
        HdPetRenderer.drawPet(Canvas(bmp), animal, v, o, hw, pose, res.toFloat(), true, qTime, lx, ly, blink)
        val count = res * res; val px = IntArray(count)
        bmp.getPixels(px, 0, res, 0, 0, res, res)
        for (i in 0 until count) {
            val a = (px[i] ushr 24) and 0xFF
            px[i] = when { a < 70 -> Color.TRANSPARENT; a < 185 -> outlineCol; else -> px[i] or (0xFF shl 24) }
        }
        bmp.setPixels(px, 0, res, 0, 0, res, res)
        return bmp
    }
}
