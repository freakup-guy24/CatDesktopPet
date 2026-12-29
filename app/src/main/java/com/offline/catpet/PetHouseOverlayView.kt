package com.offline.catpet

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.min

class PetHouseOverlayView(
    context: Context,
    var houseStyle: HouseStyle,
    private val onTapHouse: () -> Unit,
    private val onSecondaryHouse: () -> Unit,
    private val onDragHouse: (Float) -> Unit
) : View(context) {

    var posX = 900f
    var posY = 600f
    var occupants = 0
    var animTime = 0f
    var cursorHovered = false

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val handler = Handler(Looper.getMainLooper())
    private var longPressed = false
    private var touching = false
    private var dragging = false
    private var downRawX = 0f
    private var downPosX = 0f
    private var downTime = 0L

    private val longPressRunnable = Runnable {
        if (touching && !dragging) {
            longPressed = true
            touching = false
            onSecondaryHouse()
        }
    }

    init {
        isFocusable = false
        setOnGenericMotionListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                    cursorHovered = true; true
                }
                MotionEvent.ACTION_HOVER_EXIT -> {
                    cursorHovered = false; true
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if ((event.buttonState and MotionEvent.BUTTON_SECONDARY) != 0) {
                    onSecondaryHouse()
                    return true
                }
                touching = true
                dragging = false
                longPressed = false
                downRawX = event.rawX
                downPosX = posX
                downTime = SystemClock.uptimeMillis()
                handler.postDelayed(longPressRunnable, 520L)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!touching || longPressed) return false
                val dx = event.rawX - downRawX
                if (!dragging && abs(dx) > touchSlop) {
                    dragging = true
                    handler.removeCallbacks(longPressRunnable)
                }
                if (dragging) {
                    onDragHouse(downPosX + dx)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                if (!touching || longPressed) {
                    touching = false
                    return true
                }
                touching = false
                if (!dragging && SystemClock.uptimeMillis() - downTime < 380L) {
                    onTapHouse()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        HdPetRenderer.drawPetHouse(canvas, houseStyle, size, animTime, occupants, cursorHovered)
    }
}
