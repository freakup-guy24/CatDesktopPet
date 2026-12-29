package com.offline.catpet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.min

class ToyOverlayView(
    context: Context,
    var toyType: ToyType
) : View(context) {

    var posX = 300f
    var posY = 120f
    var vx = 210f
    var vy = 0f
    var rotDeg = 0f
    var lifeLeft = 18f
    var laserPhase = 0f

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(40, 0, 0, 0)
    }
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        if (toyType != ToyType.LASER) {
            rect.set(size * 0.2f, size * 0.78f, size * 0.8f, size * 0.9f)
            canvas.drawOval(rect, shadowPaint)
        }
        HdPetRenderer.drawToy(canvas, toyType, size, rotDeg)
    }
}
