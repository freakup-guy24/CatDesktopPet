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

enum class PetState {
    WALK_FLOOR,
    SIT,
    SLEEP,
    YAWN,
    GROOM,
    WAVE,
    CLIMB_LEFT,
    CLIMB_RIGHT,
    WALK_CEILING,
    FALLING,
    DRAGGED,
    ZOOMIES,
    DANCE
}

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val kind: Int
)

class DesktopPetView(
    context: Context,
    var slot: PetSlot,
    private val onTap: (DesktopPetView) -> Unit,
    private val onDoubleTap: (DesktopPetView) -> Unit,
    private val onSecondaryAction: (DesktopPetView) -> Unit,
    private val onDragStart: (DesktopPetView) -> Unit,
    private val onDragMove: (DesktopPetView, Float, Float) -> Unit,
    private val onDragEnd: (DesktopPetView, Float, Float) -> Unit
) : View(context) {

    var renderStyle = RenderStyle.HD_SMOOTH
    var showNameplate = false
    var insideHouse = false
    var goingHome = false

    var posX = 240f
    var posY = 240f
    var vx = 110f
    var vy = 0f
    var facingRight = true
    var state = PetState.FALLING
    var stateTimer = 0f
    var animTime = Random.nextFloat() * 4f
    var blinkTimer = 2.5f
    var happyTimer = 0f
    var spinDeg = 0f
    var cursorHovered = false
    var lookX = 0f
    var lookY = 0f
    var greetCooldown = 0f
    var standingBox: PlatformRect? = null

    val particles = mutableListOf<Particle>()

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val longPressHandler = Handler(Looper.getMainLooper())
    private var longPressTriggered = false
    private var isTouching = false
    private var isDragging = false
    private var downRawX = 0f
    private var downRawY = 0f
    private var downPosX = 0f
    private var downPosY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var dragVx = 0f
    private var dragVy = 0f
    private var downTimeMs = 0L
    private var lastTapMs = 0L

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(52, 0, 0, 0) }
    private val plateBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(210, 16, 16, 24) }
    private val plateBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.argb(110, 255, 255, 255)
    }
    private val plateTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.MONOSPACE
    }
    private val shadowRect = RectF()
    private val plateRect = RectF()

    private val longPressRunnable = Runnable {
        if (isTouching && !isDragging) {
            longPressTriggered = true
            isTouching = false
            onSecondaryAction(this)
        }
    }

    init {
        isFocusable = false
        setOnGenericMotionListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                    cursorHovered = true
                    val nx = ((event.x / max(1, width)) - 0.5f) * 2f
                    val ny = ((event.y / max(1, height)) - 0.45f) * 2f
                    lookX = (if (facingRight) nx else -nx).coerceIn(-1f, 1f)
                    lookY = ny.coerceIn(-1f, 1f)
                    if (event.actionMasked == MotionEvent.ACTION_HOVER_ENTER && Random.nextFloat() < 0.45f) {
                        spawnParticle(0)
                    }
                    true
                }
                MotionEvent.ACTION_HOVER_EXIT -> {
                    cursorHovered = false
                    lookX = 0f
                    lookY = 0f
                    true
                }
                else -> false
            }
        }
    }

    fun spawnParticle(kind: Int) {
        particles.add(
            Particle(
                x = 0.5f + (Random.nextFloat() - 0.5f) * 0.32f,
                y = 0.25f,
                vx = (Random.nextFloat() - 0.5f) * 0.16f,
                vy = -0.25f - Random.nextFloat() * 0.15f,
                life = 0f,
                maxLife = if (kind == 2) 1.5f else 1.0f,
                kind = kind
            )
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if ((event.buttonState and MotionEvent.BUTTON_SECONDARY) != 0) {
                    onSecondaryAction(this)
                    return true
                }
                isTouching = true
                isDragging = false
                longPressTriggered = false
                downRawX = event.rawX
                downRawY = event.rawY
                lastRawX = event.rawX
                lastRawY = event.rawY
                downPosX = posX
                downPosY = posY
                dragVx = 0f
                dragVy = 0f
                downTimeMs = SystemClock.uptimeMillis()
                longPressHandler.postDelayed(longPressRunnable, 520L)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isTouching || longPressTriggered) return false
                val dxTotal = event.rawX - downRawX
                val dyTotal = event.rawY - downRawY
                if (!isDragging && (abs(dxTotal) > touchSlop || abs(dyTotal) > touchSlop)) {
                    isDragging = true
                    longPressHandler.removeCallbacks(longPressRunnable)
                    onDragStart(this)
                }
                if (isDragging) {
                    val stepX = event.rawX - lastRawX
                    val stepY = event.rawY - lastRawY
                    dragVx = dragVx * 0.5f + (stepX / 0.016f) * 0.5f
                    dragVy = dragVy * 0.5f + (stepY / 0.016f) * 0.5f
                    if (abs(stepX) > 1.5f) facingRight = stepX > 0f
                    onDragMove(this, downPosX + dxTotal, downPosY + dyTotal)
                }
                lastRawX = event.rawX
                lastRawY = event.rawY
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                longPressHandler.removeCallbacks(longPressRunnable)
                if (!isTouching || longPressTriggered) {
                    isTouching = false
                    return true
                }
                isTouching = false
                if (isDragging) {
                    isDragging = false
                    onDragEnd(this, dragVx.coerceIn(-950f, 950f), dragVy.coerceIn(-950f, 950f))
                } else {
                    val now = SystemClock.uptimeMillis()
                    if (now - downTimeMs < 380L) {
                        if (now - lastTapMs < 340L) {
                            lastTapMs = 0L
                            onDoubleTap(this)
                        } else {
                            lastTapMs = now
                            onTap(this)
                        }
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (insideHouse) return
        val size = min(width, height).toFloat()
        if (size <= 0f) return

        if (state == PetState.WALK_FLOOR || state == PetState.SIT || state == PetState.SLEEP ||
            state == PetState.YAWN || state == PetState.GROOM || state == PetState.WAVE || state == PetState.DANCE
        ) {
            shadowRect.set(size * 0.22f, size * 0.87f, size * 0.78f, size * 0.93f)
            canvas.drawOval(shadowRect, shadowPaint)
        }

        val pose = when {
            happyTimer > 0f && state != PetState.CLIMB_LEFT && state != PetState.CLIMB_RIGHT -> PetPose.HAPPY
            state == PetState.SLEEP -> PetPose.SLEEP
            state == PetState.SIT -> PetPose.SIT
            state == PetState.YAWN -> PetPose.YAWN
            state == PetState.GROOM -> PetPose.GROOM
            state == PetState.WAVE -> PetPose.WAVE
            state == PetState.FALLING || state == PetState.DRAGGED -> PetPose.JUMP
            state == PetState.CLIMB_LEFT || state == PetState.CLIMB_RIGHT -> PetPose.CLIMB
            state == PetState.DANCE -> PetPose.DANCE
            else -> PetPose.WALK
        }

        val rot = when (state) {
            PetState.CLIMB_LEFT -> 90f
            PetState.CLIMB_RIGHT -> -90f
            PetState.DRAGGED -> (-dragVx * 0.025f).coerceIn(-22f, 22f)
            PetState.DANCE -> sin(animTime * 14f) * 14f
            PetState.ZOOMIES -> spinDeg
            else -> 0f
        }

        if (renderStyle == RenderStyle.PIXEL_RETRO) {
            PixelPetRenderer.drawPet(
                canvas = canvas,
                animal = slot.animal,
                variant = slot.variant,
                outfit = slot.outfit,
                headwear = slot.headwear,
                pose = pose,
                sizePx = size,
                facingRight = if (state == PetState.CLIMB_LEFT || state == PetState.CLIMB_RIGHT) true else facingRight,
                animTime = animTime,
                rotationDeg = rot,
                flipVertical = (state == PetState.WALK_CEILING)
            )
        } else {
            HdPetRenderer.drawPet(
                canvas = canvas,
                animal = slot.animal,
                variant = slot.variant,
                outfit = slot.outfit,
                headwear = slot.headwear,
                pose = pose,
                sizePx = size,
                facingRight = if (state == PetState.CLIMB_LEFT || state == PetState.CLIMB_RIGHT) true else facingRight,
                animTime = animTime,
                lookX = lookX,
                lookY = lookY,
                isBlinking = blinkTimer <= 0f,
                rotationDeg = rot,
                flipVertical = (state == PetState.WALK_CEILING)
            )
        }

        // Nameplate on hover or when toggled on
        if ((cursorHovered || showNameplate) && slot.name.isNotBlank()) {
            plateTextPaint.textSize = max(18f, size * 0.11f)
            val tw = plateTextPaint.measureText(slot.name) + size * 0.16f
            val th = plateTextPaint.textSize * 1.45f
            val cx = size * 0.5f
            val top = size * 0.03f
            plateRect.set(cx - tw * 0.5f, top, cx + tw * 0.5f, top + th)
            canvas.drawRoundRect(plateRect, th * 0.45f, th * 0.45f, plateBgPaint)
            canvas.drawRoundRect(plateRect, th * 0.45f, th * 0.45f, plateBorderPaint)
            canvas.drawText(slot.name, cx, top + th * 0.72f, plateTextPaint)
        }

        val unit = size / 18f
        for (p in particles) {
            val alpha = ((1f - p.life / p.maxLife) * 255).toInt().coerceIn(0, 255)
            val x = p.x * width
            val y = p.y * height
            when (p.kind) {
                0 -> HdPetRenderer.drawHeart(canvas, x, y, unit * 0.9f, alpha)
                1 -> HdPetRenderer.drawStar(canvas, x, y, unit * 0.9f, alpha)
                else -> HdPetRenderer.drawZzz(canvas, x, y, unit * 0.9f, alpha)
            }
        }
    }
}
