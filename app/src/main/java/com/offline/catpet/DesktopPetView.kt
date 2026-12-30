package com.offline.catpet

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class PetState { WALK_FLOOR, SIT, SLEEP, YAWN, GROOM, WAVE, CLIMB_LEFT, CLIMB_RIGHT, WALK_CEILING, FALLING, DRAGGED, ZOOMIES, DANCE }
data class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val maxLife: Float, val kind: Int)

class DesktopPetView(
    context: Context, var slot: PetSlot,
    private val onTap: (DesktopPetView) -> Unit, private val onDoubleTap: (DesktopPetView) -> Unit,
    private val onSecondaryAction: (DesktopPetView) -> Unit, private val onDragStart: (DesktopPetView) -> Unit,
    private val onDragMove: (DesktopPetView, Float, Float) -> Unit, private val onDragEnd: (DesktopPetView, Float, Float) -> Unit
) : View(context) {
    var renderStyle = RenderStyle.HD_SMOOTH; var pixelResolution = 64; var showNameplate = false
    var insideHouse = false; var goingHome = false
    var speechText: String? = null; var speechTimer = 0f; var isWaterPrompt = false
    var posX = 240f; var posY = 240f; var vx = 110f; var vy = 0f; var facingRight = true
    var state = PetState.FALLING; var stateTimer = 0f; var animTime = Random.nextFloat() * 4f
    var blinkTimer = 2.5f; var happyTimer = 0f; var spinDeg = 0f; var cursorHovered = false
    var lookX = 0f; var lookY = 0f; var greetCooldown = 0f; var standingBox: PlatformRect? = null
    val particles = mutableListOf<Particle>()

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val longPressHandler = Handler(Looper.getMainLooper())
    private var longPressTriggered = false; private var isTouching = false; private var isDragging = false
    private var downRawX = 0f; private var downRawY = 0f; private var downPosX = 0f; private var downPosY = 0f
    private var lastRawX = 0f; private var lastRawY = 0f; private var dragVx = 0f; private var dragVy = 0f
    private var downTimeMs = 0L; private var lastTapMs = 0L

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(52, 0, 0, 0) }
    private val plateBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 16, 16, 24) }
    private val bubbleBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(242, 250, 250, 255) }
    private val bubbleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f; color = Color.parseColor("#181520") }
    private val bubbleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#181520"); textAlign = Paint.Align.CENTER; typeface = Typeface.MONOSPACE; isFakeBoldText = true }
    private val plateBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.argb(110, 255, 255, 255) }
    private val plateTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; typeface = Typeface.MONOSPACE }
    private val shadowRect = RectF(); private val plateRect = RectF()
    private val longPressRunnable = Runnable { if (isTouching && !isDragging) { longPressTriggered = true; isTouching = false; onSecondaryAction(this) } }

    init {
        isFocusable = false
        setOnGenericMotionListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                    cursorHovered = true
                    val nx = ((ev.x / max(1, width)) - 0.5f) * 2f; val ny = ((ev.y / max(1, height)) - 0.45f) * 2f
                    lookX = (if (facingRight) nx else -nx).coerceIn(-1f, 1f); lookY = ny.coerceIn(-1f, 1f)
                    if (ev.actionMasked == MotionEvent.ACTION_HOVER_ENTER && Random.nextFloat() < 0.45f) spawnParticle(0)
                    true
                }
                MotionEvent.ACTION_HOVER_EXIT -> { cursorHovered = false; lookX = 0f; lookY = 0f; true }
                else -> false
            }
        }
    }

    fun showBubble(msg: String, seconds: Float = 4.5f, waterPrompt: Boolean = false) { speechText = msg; speechTimer = seconds; isWaterPrompt = waterPrompt }
    fun spawnParticle(kind: Int) {
        particles.add(Particle(0.5f + (Random.nextFloat() - 0.5f) * 0.34f, if (kind == 3) 0.8f else 0.25f,
            if (kind == 3) 0f else (Random.nextFloat() - 0.5f) * 0.16f, if (kind == 3) 0f else -0.25f - Random.nextFloat() * 0.15f,
            0f, if (kind == 2 || kind == 3) 1.7f else 1.0f, kind))
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if ((event.buttonState and MotionEvent.BUTTON_SECONDARY) != 0) { onSecondaryAction(this); return true }
                isTouching = true; isDragging = false; longPressTriggered = false
                downRawX = event.rawX; downRawY = event.rawY; lastRawX = event.rawX; lastRawY = event.rawY
                downPosX = posX; downPosY = posY; dragVx = 0f; dragVy = 0f; downTimeMs = SystemClock.uptimeMillis()
                longPressHandler.postDelayed(longPressRunnable, 520L); return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!isTouching || longPressTriggered) return false
                val dx = event.rawX - downRawX; val dy = event.rawY - downRawY
                if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) { isDragging = true; longPressHandler.removeCallbacks(longPressRunnable); onDragStart(this) }
                if (isDragging) {
                    val sx = event.rawX - lastRawX; val sy = event.rawY - lastRawY
                    dragVx = dragVx * 0.5f + (sx / 0.016f) * 0.5f; dragVy = dragVy * 0.5f + (sy / 0.016f) * 0.5f
                    if (abs(sx) > 1.5f) facingRight = sx > 0f; onDragMove(this, downPosX + dx, downPosY + dy)
                }
                lastRawX = event.rawX; lastRawY = event.rawY; return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                longPressHandler.removeCallbacks(longPressRunnable)
                if (!isTouching || longPressTriggered) { isTouching = false; return true }
                isTouching = false
                if (isDragging) { isDragging = false; onDragEnd(this, dragVx.coerceIn(-950f, 950f), dragVy.coerceIn(-950f, 950f)) }
                else {
                    val now = SystemClock.uptimeMillis()
                    if (now - downTimeMs < 380L) {
                        if (now - lastTapMs < 340L) { lastTapMs = 0L; onDoubleTap(this) } else { lastTapMs = now; onTap(this) }
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas); if (insideHouse) return
        val size = min(width, height).toFloat(); if (size <= 0f) return
        if (state == PetState.WALK_FLOOR || state == PetState.SIT || state == PetState.SLEEP || state == PetState.YAWN || state == PetState.GROOM || state == PetState.WAVE || state == PetState.DANCE) {
            shadowRect.set(size * 0.22f, size * 0.87f, size * 0.78f, size * 0.93f); canvas.drawOval(shadowRect, shadowPaint)
        }
        val pose = when {
            happyTimer > 0f && state != PetState.CLIMB_LEFT && state != PetState.CLIMB_RIGHT -> PetPose.HAPPY
            state == PetState.SLEEP -> PetPose.SLEEP; state == PetState.SIT -> PetPose.SIT; state == PetState.YAWN -> PetPose.YAWN
            state == PetState.GROOM -> PetPose.GROOM; state == PetState.WAVE -> PetPose.WAVE
            state == PetState.FALLING || state == PetState.DRAGGED -> PetPose.JUMP
            state == PetState.CLIMB_LEFT || state == PetState.CLIMB_RIGHT -> PetPose.CLIMB
            state == PetState.DANCE -> PetPose.DANCE; else -> PetPose.WALK
        }
        val rot = when (state) {
            PetState.CLIMB_LEFT -> 90f; PetState.CLIMB_RIGHT -> -90f; PetState.DRAGGED -> (-dragVx * 0.025f).coerceIn(-22f, 22f)
            PetState.DANCE -> sin(animTime * 14f) * 14f; PetState.ZOOMIES -> spinDeg; else -> 0f
        }
        val faceR = if (state == PetState.CLIMB_LEFT || state == PetState.CLIMB_RIGHT) true else facingRight
        if (renderStyle == RenderStyle.PIXEL_CUSTOM) {
            PixelQuantizer.drawPixelizedPet(canvas, pixelResolution, slot.animal, slot.variant, slot.outfit, slot.headwear, pose, size, faceR, animTime, lookX, lookY, blinkTimer <= 0f, rot, state == PetState.WALK_CEILING)
        } else {
            HdPetRenderer.drawPet(canvas, slot.animal, slot.variant, slot.outfit, slot.headwear, pose, size, faceR, animTime, lookX, lookY, blinkTimer <= 0f, rot, state == PetState.WALK_CEILING)
        }
        val msg = speechText
        if (!msg.isNullOrBlank() && speechTimer > 0f) {
            bubbleTextPaint.textSize = max(15f, size * 0.092f)
            val tw = (bubbleTextPaint.measureText(msg) + size * 0.16f).coerceAtMost(size * 0.96f); val th = bubbleTextPaint.textSize * 1.6f
            val cx = size * 0.5f; val top = size * 0.01f
            plateRect.set(cx - tw * 0.5f, top, cx + tw * 0.5f, top + th)
            canvas.drawRoundRect(plateRect, th * 0.45f, th * 0.45f, bubbleBgPaint); canvas.drawRoundRect(plateRect, th * 0.45f, th * 0.45f, bubbleBorderPaint)
            canvas.drawText(msg, cx, top + th * 0.7f, bubbleTextPaint)
        } else if ((cursorHovered || showNameplate) && slot.name.isNotBlank()) {
            plateTextPaint.textSize = max(16f, size * 0.105f)
            val tw = plateTextPaint.measureText(slot.name) + size * 0.16f; val th = plateTextPaint.textSize * 1.45f
            val cx = size * 0.5f; val top = size * 0.03f
            plateRect.set(cx - tw * 0.5f, top, cx + tw * 0.5f, top + th)
            canvas.drawRoundRect(plateRect, th * 0.45f, th * 0.45f, plateBgPaint); canvas.drawRoundRect(plateRect, th * 0.45f, th * 0.45f, plateBorderPaint)
            canvas.drawText(slot.name, cx, top + th * 0.72f, plateTextPaint)
        }
        val unit = size / 18f
        for (p in particles) {
            val alpha = ((1f - p.life / p.maxLife) * 255).toInt().coerceIn(0, 255)
            val x = p.x * width; val y = p.y * height
            when (p.kind) {
                0 -> HdPetRenderer.drawHeart(canvas, x, y, unit * 0.9f, alpha)
                1 -> HdPetRenderer.drawStar(canvas, x, y, unit * 0.9f, alpha)
                3 -> HdPetRenderer.drawPawPrint(canvas, x, y, unit * 0.9f, alpha)
                else -> HdPetRenderer.drawZzz(canvas, x, y, unit * 0.9f, alpha)
            }
        }
    }
}
