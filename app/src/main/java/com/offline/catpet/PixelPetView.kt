package com.offline.catpet

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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
    val kind: Int // 0=heart, 1=star, 2=zzz
)

class PixelPetView(
    context: Context,
    val slot: PetSlot,
    private val onTap: (PixelPetView) -> Unit,
    private val onDoubleTap: (PixelPetView) -> Unit,
    private val onSecondaryAction: (PixelPetView) -> Unit,
    private val onDragStart: (PixelPetView) -> Unit,
    private val onDragMove: (PixelPetView, Float, Float) -> Unit,
    private val onDragEnd: (PixelPetView, Float, Float) -> Unit
) : View(context) {

    var posX = 180f + Random.nextFloat() * 240f
    var posY = 180f
    var vx = 110f
    var vy = 0f
    var facingRight = true
    var state = PetState.FALLING
    var stateTimer = 0f
    var animTime = Random.nextFloat() * 4f
    var happyTimer = 0f
    var spinDeg = 0f
    var cursorHovered = false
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

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(55, 0, 0, 0)
    }
    private val shadowRect = RectF()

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
                MotionEvent.ACTION_HOVER_ENTER -> {
                    cursorHovered = true
                    if (Random.nextFloat() < 0.55f) spawnParticle(0)
                    true
                }
                MotionEvent.ACTION_HOVER_MOVE -> {
                    cursorHovered = true
                    true
                }
                MotionEvent.ACTION_HOVER_EXIT -> {
                    cursorHovered = false
                    true
                }
                else -> false
            }
        }
    }

    fun spawnParticle(kind: Int) {
        particles.add(
            Particle(
                x = 0.5f + (Random.nextFloat() - 0.5f) * 0.35f,
                y = 0.25f,
                vx = (Random.nextFloat() - 0.5f) * 0.16f,
                vy = -0.24f - Random.nextFloat() * 0.16f,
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
        val size = min(width, height).toFloat()
        if (size <= 0f) return

        // Ground shadow when on floor/box
        if (state == PetState.WALK_FLOOR || state == PetState.SIT || state == PetState.SLEEP || state == PetState.DANCE) {
            shadowRect.set(size * 0.22f, size * 0.87f, size * 0.78f, size * 0.94f)
            canvas.drawOval(shadowRect, shadowPaint)
        }

        val pose = when {
            happyTimer > 0f && state != PetState.CLIMB_LEFT && state != PetState.CLIMB_RIGHT -> PetPose.HAPPY
            state == PetState.SLEEP -> PetPose.SLEEP
            state == PetState.SIT -> PetPose.SIT
            state == PetState.FALLING || state == PetState.DRAGGED -> PetPose.JUMP
            state == PetState.CLIMB_LEFT || state == PetState.CLIMB_RIGHT -> {
                if ((animTime * 6f).toInt() % 2 == 0) PetPose.CLIMB_1 else PetPose.CLIMB_2
            }
            state == PetState.ZOOMIES || state == PetState.DANCE -> {
                if ((animTime * 11f).toInt() % 2 == 0) PetPose.WALK_1 else PetPose.WALK_2
            }
            else -> if ((animTime * 6.5f).toInt() % 2 == 0) PetPose.WALK_1 else PetPose.WALK_2
        }

        val rot = when (state) {
            PetState.CLIMB_LEFT -> 90f
            PetState.CLIMB_RIGHT -> -90f
            PetState.DRAGGED -> (-dragVx * 0.025f).coerceIn(-22f, 22f)
            PetState.DANCE -> sin(animTime * 14f) * 14f
            PetState.ZOOMIES -> spinDeg
            else -> 0f
        }

        PixelSpriteRenderer.drawPet(
            canvas = canvas,
            animal = slot.animal,
            variant = slot.variant,
            pose = pose,
            sizePx = size,
            facingRight = if (state == PetState.CLIMB_LEFT || state == PetState.CLIMB_RIGHT) true else facingRight,
            rotationDeg = rot,
            flipVertical = (state == PetState.WALK_CEILING)
        )

        val px = max(2f, size / 34f)
        for (p in particles) {
            val alpha = ((1f - p.life / p.maxLife) * 255).toInt().coerceIn(0, 255)
            val x = p.x * width
            val y = p.y * height
            when (p.kind) {
                0 -> PixelSpriteRenderer.drawPixelHeart(canvas, x, y, px, alpha)
                1 -> PixelSpriteRenderer.drawPixelStar(canvas, x, y, px, alpha)
                else -> PixelSpriteRenderer.drawPixelZzz(canvas, x, y, px, alpha)
            }
        }
    }
}
