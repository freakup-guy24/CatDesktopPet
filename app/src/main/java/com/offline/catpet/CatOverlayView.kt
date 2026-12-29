package com.offline.catpet

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class CatOverlayView(
    context: Context,
    private val onPositionChanged: (x: Int, y: Int) -> Unit
) : View(context), Choreographer.FrameCallback {

    enum class State {
        WALK_FLOOR,
        SIT,
        SLEEP,
        CLIMB_LEFT,
        CLIMB_RIGHT,
        WALK_CEILING,
        FALLING,
        DRAGGED,
        ZOOMIES
    }

    private data class Particle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var life: Float,
        val maxLife: Float,
        val isHeart: Boolean
    )

    private var settings = CatPrefs.load(context)

    private var minX = 0f
    private var maxX = 1080f
    private var minY = 0f
    private var maxY = 720f

    var posX = 200f
    var posY = 400f
    private var vx = 110f
    private var vy = 0f
    private var facingRight = true

    private var state = State.FALLING
    private var stateTimer = 0f
    private var animTime = 0f
    private var happyTimer = 0f
    private var blinkTimer = 3f
    private var isHovered = false
    private var hoverLocalX = 0.5f
    private var hoverLocalY = 0.5f

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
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
    private var lastTapTimeMs = 0L

    private var lastFrameNs = 0L
    private var running = false
    private val particles = mutableListOf<Particle>()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val tailPath = Path()
    private val earPath = Path()
    private val heartPath = Path()
    private val rectF = RectF()

    init {
        isFocusable = false
        setOnGenericMotionListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                    isHovered = true
                    hoverLocalX = (event.x / max(1, width)).coerceIn(0f, 1f)
                    hoverLocalY = (event.y / max(1, height)).coerceIn(0f, 1f)
                    if (event.actionMasked == MotionEvent.ACTION_HOVER_ENTER && Random.nextFloat() < 0.45f) {
                        spawnHeart()
                    }
                    true
                }
                MotionEvent.ACTION_HOVER_EXIT -> {
                    isHovered = false
                    true
                }
                else -> false
            }
        }
    }

    fun updateSettings(newSettings: CatSettings) {
        settings = newSettings
        if (!settings.allowClimbing && (state == State.CLIMB_LEFT || state == State.CLIMB_RIGHT || state == State.WALK_CEILING)) {
            state = State.FALLING
            vy = 0f
        }
        invalidate()
    }

    fun updateBounds(left: Int, top: Int, right: Int, bottom: Int, viewSizePx: Int) {
        minX = left.toFloat()
        minY = top.toFloat()
        maxX = max(left.toFloat(), (right - viewSizePx).toFloat())
        maxY = max(top.toFloat(), (bottom - viewSizePx).toFloat())
        posX = posX.coerceIn(minX, maxX)
        posY = posY.coerceIn(minY, maxY)
        onPositionChanged(posX.toInt(), posY.toInt())
    }

    fun startLoop() {
        if (running) return
        running = true
        lastFrameNs = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stopLoop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        val dt = if (lastFrameNs == 0L) {
            0.016f
        } else {
            ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        }
        lastFrameNs = frameTimeNanos

        stepPhysics(dt)
        invalidate()
        Choreographer.getInstance().postFrameCallback(this)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if ((event.buttonState and MotionEvent.BUTTON_SECONDARY) != 0) {
                    cycleBehaviorFromClick()
                    return true
                }
                isTouching = true
                isDragging = false
                downRawX = event.rawX
                downRawY = event.rawY
                lastRawX = event.rawX
                lastRawY = event.rawY
                downPosX = posX
                downPosY = posY
                dragVx = 0f
                dragVy = 0f
                downTimeMs = SystemClock.uptimeMillis()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isTouching) return false
                val dxTotal = event.rawX - downRawX
                val dyTotal = event.rawY - downRawY
                if (!isDragging && (abs(dxTotal) > touchSlop || abs(dyTotal) > touchSlop)) {
                    isDragging = true
                    state = State.DRAGGED
                    vy = 0f
                    vx = 0f
                }
                if (isDragging) {
                    val stepX = event.rawX - lastRawX
                    val stepY = event.rawY - lastRawY
                    dragVx = dragVx * 0.5f + (stepX / 0.016f) * 0.5f
                    dragVy = dragVy * 0.5f + (stepY / 0.016f) * 0.5f
                    if (abs(stepX) > 1.5f) facingRight = stepX > 0f

                    posX = (downPosX + dxTotal).coerceIn(minX, maxX)
                    posY = (downPosY + dyTotal).coerceIn(minY, maxY)
                    onPositionChanged(posX.toInt(), posY.toInt())
                }
                lastRawX = event.rawX
                lastRawY = event.rawY
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!isTouching) return false
                isTouching = false
                if (isDragging) {
                    isDragging = false
                    vx = dragVx.coerceIn(-900f, 900f)
                    vy = dragVy.coerceIn(-900f, 900f)
                    state = State.FALLING
                } else {
                    val now = SystemClock.uptimeMillis()
                    if (now - downTimeMs < 350L) {
                        if (now - lastTapTimeMs < 340L) {
                            triggerZoomies()
                            lastTapTimeMs = 0L
                        } else {
                            petCat()
                            lastTapTimeMs = now
                        }
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun petCat() {
        happyTimer = 1.6f
        repeat(3) { spawnHeart() }
        if (state == State.SLEEP) {
            state = State.SIT
            stateTimer = 3.0f
        }
    }

    private fun triggerZoomies() {
        happyTimer = 2.0f
        repeat(4) { spawnHeart() }
        if (state == State.CLIMB_LEFT || state == State.CLIMB_RIGHT || state == State.WALK_CEILING) {
            state = State.FALLING
            vy = 150f
        } else {
            state = State.ZOOMIES
            stateTimer = 3.5f
            vx = if (facingRight) 360f else -360f
            if (posY >= maxY - 4f) {
                vy = -340f
            }
        }
    }

    private fun cycleBehaviorFromClick() {
        happyTimer = 0.9f
        spawnHeart()
        state = when (state) {
            State.WALK_FLOOR, State.ZOOMIES -> {
                vx = 0f
                stateTimer = 6f
                State.SIT
            }
            State.SIT -> {
                vx = 0f
                stateTimer = 10f
                State.SLEEP
            }
            else -> {
                stateTimer = 5f
                vx = if (facingRight) 120f else -120f
                State.WALK_FLOOR
            }
        }
    }

    private fun spawnHeart() {
        particles.add(
            Particle(
                x = 0.5f + (Random.nextFloat() - 0.5f) * 0.28f,
                y = 0.28f,
                vx = (Random.nextFloat() - 0.5f) * 0.14f,
                vy = -0.25f - Random.nextFloat() * 0.15f,
                life = 0f,
                maxLife = 1.1f,
                isHeart = true
            )
        )
    }

    private fun spawnZzz() {
        particles.add(
            Particle(
                x = if (facingRight) 0.65f else 0.35f,
                y = 0.38f,
                vx = 0.06f,
                vy = -0.18f,
                life = 0f,
                maxLife = 1.6f,
                isHeart = false
            )
        )
    }

    private fun stepPhysics(dt: Float) {
        animTime += dt
        if (happyTimer > 0f) happyTimer = max(0f, happyTimer - dt)

        blinkTimer -= dt
        if (blinkTimer < -0.14f) {
            blinkTimer = 2.4f + Random.nextFloat() * 3.5f
        }

        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life += dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (p.life >= p.maxLife) it.remove()
        }

        val speedScale = max(0.8f, width / 260f)
        var moved = false

        when (state) {
            State.DRAGGED -> {}

            State.FALLING -> {
                vy += 1750f * speedScale * dt
                posX += vx * dt
                posY += vy * dt
                vx *= 0.985f

                if (posX <= minX) {
                    posX = minX
                    if (settings.allowClimbing && Random.nextFloat() < 0.35f && posY < maxY - 40f) {
                        state = State.CLIMB_LEFT
                        vy = -110f * speedScale
                        stateTimer = 3.5f + Random.nextFloat() * 4f
                    } else {
                        vx = abs(vx) * 0.6f
                    }
                } else if (posX >= maxX) {
                    posX = maxX
                    if (settings.allowClimbing && Random.nextFloat() < 0.35f && posY < maxY - 40f) {
                        state = State.CLIMB_RIGHT
                        vy = -110f * speedScale
                        stateTimer = 3.5f + Random.nextFloat() * 4f
                    } else {
                        vx = -abs(vx) * 0.6f
                    }
                }

                if (posY >= maxY) {
                    posY = maxY
                    vy = 0f
                    state = State.WALK_FLOOR
                    stateTimer = 3f + Random.nextFloat() * 4f
                    vx = (if (facingRight) 1f else -1f) * (95f + Random.nextFloat() * 55f) * speedScale
                } else if (posY < minY) {
                    posY = minY
                    vy = 60f
                }
                moved = true
            }

            State.WALK_FLOOR -> {
                posY = maxY
                posX += vx * dt
                facingRight = vx >= 0f
                stateTimer -= dt

                if (posX <= minX) {
                    posX = minX
                    if (settings.allowClimbing && Random.nextFloat() < 0.52f) {
                        state = State.CLIMB_LEFT
                        vy = -(95f + Random.nextFloat() * 40f) * speedScale
                        stateTimer = 3f + Random.nextFloat() * 5f
                    } else {
                        vx = abs(vx)
                        facingRight = true
                    }
                } else if (posX >= maxX) {
                    posX = maxX
                    if (settings.allowClimbing && Random.nextFloat() < 0.52f) {
                        state = State.CLIMB_RIGHT
                        vy = -(95f + Random.nextFloat() * 40f) * speedScale
                        stateTimer = 3f + Random.nextFloat() * 5f
                    } else {
                        vx = -abs(vx)
                        facingRight = false
                    }
                } else if (stateTimer <= 0f) {
                    val roll = Random.nextFloat()
                    when {
                        roll < 0.42f -> {
                            state = State.SIT
                            stateTimer = 3f + Random.nextFloat() * 5f
                            vx = 0f
                        }
                        roll < 0.62f -> {
                            state = State.SLEEP
                            stateTimer = 5f + Random.nextFloat() * 7f
                            vx = 0f
                        }
                        else -> {
                            val dir = if (Random.nextBoolean()) 1f else -1f
                            vx = dir * (95f + Random.nextFloat() * 65f) * speedScale
                            stateTimer = 3f + Random.nextFloat() * 5f
                        }
                    }
                }
                moved = true
            }

            State.ZOOMIES -> {
                vy += 1600f * speedScale * dt
                posX += vx * dt
                posY += vy * dt
                if (posY >= maxY) {
                    posY = maxY
                    vy = if (Random.nextFloat() < 0.28f) -260f * speedScale else 0f
                }
                if (posX <= minX) {
                    posX = minX
                    vx = abs(vx)
                } else if (posX >= maxX) {
                    posX = maxX
                    vx = -abs(vx)
                }
                facingRight = vx >= 0f
                stateTimer -= dt
                if (stateTimer <= 0f && posY >= maxY - 2f) {
                    posY = maxY
                    vy = 0f
                    state = State.SIT
                    stateTimer = 2.5f
                }
                moved = true
            }

            State.SIT -> {
                posY = maxY
                stateTimer -= dt
                if (stateTimer <= 0f) {
                    if (Random.nextFloat() < 0.35f) {
                        state = State.SLEEP
                        stateTimer = 6f + Random.nextFloat() * 8f
                    } else {
                        state = State.WALK_FLOOR
                        val dir = if (Random.nextBoolean()) 1f else -1f
                        vx = dir * (95f + Random.nextFloat() * 55f) * speedScale
                        stateTimer = 4f + Random.nextFloat() * 5f
                    }
                }
            }

            State.SLEEP -> {
                posY = maxY
                stateTimer -= dt
                if (Random.nextFloat() < dt * 0.9f) {
                    spawnZzz()
                }
                if (stateTimer <= 0f) {
                    state = State.SIT
                    stateTimer = 2.5f
                }
            }

            State.CLIMB_LEFT -> {
                posX = minX
                posY += vy * dt
                stateTimer -= dt
                if (posY <= minY) {
                    posY = minY
                    state = State.WALK_CEILING
                    vx = (95f + Random.nextFloat() * 45f) * speedScale
                    facingRight = true
                    stateTimer = 3.5f + Random.nextFloat() * 4.5f
                } else if (posY >= maxY) {
                    posY = maxY
                    state = State.WALK_FLOOR
                    vx = 110f * speedScale
                    stateTimer = 4f
                } else if (stateTimer <= 0f) {
                    if (Random.nextFloat() < 0.35f) {
                        state = State.FALLING
                        vx = (140f + Random.nextFloat() * 140f) * speedScale
                        vy = -120f * speedScale
                    } else {
                        vy = if (vy < 0f) 90f * speedScale else -105f * speedScale
                        stateTimer = 2.5f + Random.nextFloat() * 3f
                    }
                }
                moved = true
            }

            State.CLIMB_RIGHT -> {
                posX = maxX
                posY += vy * dt
                stateTimer -= dt
                if (posY <= minY) {
                    posY = minY
                    state = State.WALK_CEILING
                    vx = -(95f + Random.nextFloat() * 45f) * speedScale
                    facingRight = false
                    stateTimer = 3.5f + Random.nextFloat() * 4.5f
                } else if (posY >= maxY) {
                    posY = maxY
                    state = State.WALK_FLOOR
                    vx = -110f * speedScale
                    stateTimer = 4f
                } else if (stateTimer <= 0f) {
                    if (Random.nextFloat() < 0.35f) {
                        state = State.FALLING
                        vx = -(140f + Random.nextFloat() * 140f) * speedScale
                        vy = -120f * speedScale
                    } else {
                        vy = if (vy < 0f) 90f * speedScale else -105f * speedScale
                        stateTimer = 2.5f + Random.nextFloat() * 3f
                    }
                }
                moved = true
            }

            State.WALK_CEILING -> {
                posY = minY
                posX += vx * dt
                facingRight = vx >= 0f
                stateTimer -= dt
                if (posX <= minX) {
                    posX = minX
                    state = State.CLIMB_LEFT
                    vy = 100f * speedScale
                    stateTimer = 3f
                } else if (posX >= maxX) {
                    posX = maxX
                    state = State.CLIMB_RIGHT
                    vy = 100f * speedScale
                    stateTimer = 3f
                } else if (stateTimer <= 0f) {
                    state = State.FALLING
                    vy = 40f
                }
                moved = true
            }
        }

        if (moved) {
            onPositionChanged(posX.toInt(), posY.toInt())
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val coat = settings.coat
        val unit = min(w, h) / 100f

        canvas.save()

        when (state) {
            State.CLIMB_LEFT -> {
                canvas.translate(w * 0.5f, h * 0.5f)
                canvas.rotate(90f)
                canvas.translate(-w * 0.5f, -h * 0.5f)
            }
            State.CLIMB_RIGHT -> {
                canvas.translate(w * 0.5f, h * 0.5f)
                canvas.rotate(-90f)
                canvas.translate(-w * 0.5f, -h * 0.5f)
            }
            State.WALK_CEILING -> {
                canvas.translate(w * 0.5f, h * 0.5f)
                canvas.scale(1f, -1f)
                canvas.translate(-w * 0.5f, -h * 0.5f)
            }
            State.DRAGGED -> {
                val tilt = (dragVx * 0.025f).coerceIn(-22f, 22f)
                canvas.translate(w * 0.5f, h * 0.35f)
                canvas.rotate(-tilt)
                canvas.translate(-w * 0.5f, -h * 0.35f)
            }
            else -> {}
        }

        if (state == State.WALK_FLOOR || state == State.SIT || state == State.SLEEP || state == State.ZOOMIES) {
            fillPaint.color = Color.argb(48, 0, 0, 0)
            rectF.set(22f * unit, 86f * unit, 78f * unit, 93f * unit)
            canvas.drawOval(rectF, fillPaint)
        }

        canvas.save()
        if (!facingRight && state != State.CLIMB_LEFT && state != State.CLIMB_RIGHT) {
            canvas.scale(-1f, 1f, w * 0.5f, h * 0.5f)
        }

        when (state) {
            State.SLEEP -> drawSleepingCat(canvas, unit, coat)
            State.SIT -> drawSittingCat(canvas, unit, coat)
            else -> drawWalkingOrActiveCat(canvas, unit, coat)
        }

        canvas.restore()
        canvas.restore()

        drawParticles(canvas, unit)
    }

    private fun drawTail(canvas: Canvas, unit: Float, coat: CatCoat, baseX: Float, baseY: Float, wagSpeed: Float, amp: Float) {
        val wag = sin(animTime * wagSpeed) * amp
        strokePaint.color = coat.primaryColor
        strokePaint.strokeWidth = 6.5f * unit
        tailPath.reset()
        tailPath.moveTo(baseX * unit, baseY * unit)
        tailPath.cubicTo(
            (baseX - 14f) * unit, (baseY - 4f + wag * 0.4f) * unit,
            (baseX - 20f) * unit, (baseY - 22f + wag) * unit,
            (baseX - 11f + wag * 0.3f) * unit, (baseY - 30f + wag * 0.5f) * unit
        )
        canvas.drawPath(tailPath, strokePaint)
    }

    private fun drawWalkingOrActiveCat(canvas: Canvas, unit: Float, coat: CatCoat) {
        val walkSpeed = when (state) {
            State.ZOOMIES -> 18f
            State.CLIMB_LEFT, State.CLIMB_RIGHT -> 11f
            State.FALLING -> 14f
            else -> 9.5f
        }
        val bob = if (state == State.WALK_FLOOR || state == State.WALK_CEILING || state == State.ZOOMIES) {
            abs(sin(animTime * walkSpeed)) * 2.4f
        } else 0f

        val legSwing = when (state) {
            State.DRAGGED -> sin(animTime * 10f) * 5.5f
            State.FALLING -> sin(animTime * 16f) * 6.5f
            else -> sin(animTime * walkSpeed) * 6.0f
        }

        drawTail(canvas, unit, coat, 28f, 64f - bob, if (happyTimer > 0f) 12f else 5f, 7f)

        fillPaint.color = coat.secondaryColor
        drawLeg(canvas, unit, (33f - legSwing * 0.8f), 71f - bob, 7f, 16f)
        drawLeg(canvas, unit, (57f + legSwing * 0.8f), 71f - bob, 7f, 16f)

        fillPaint.color = coat.primaryColor
        rectF.set(27f * unit, (52f - bob) * unit, 67f * unit, (77f - bob) * unit)
        canvas.drawRoundRect(rectF, 13f * unit, 13f * unit, fillPaint)

        if (coat == CatCoat.CALICO || coat == CatCoat.GINGER) {
            fillPaint.color = coat.stripeColor
            rectF.set(34f * unit, (53f - bob) * unit, 48f * unit, (63f - bob) * unit)
            canvas.drawRoundRect(rectF, 6f * unit, 6f * unit, fillPaint)
        }

        fillPaint.color = coat.bellyColor
        rectF.set(42f * unit, (65f - bob) * unit, 65f * unit, (76f - bob) * unit)
        canvas.drawRoundRect(rectF, 8f * unit, 8f * unit, fillPaint)

        fillPaint.color = coat.primaryColor
        drawLeg(canvas, unit, (36f + legSwing), 72f - bob, 7.5f, 17f)
        drawLeg(canvas, unit, (54f - legSwing), 72f - bob, 7.5f, 17f)
        if (coat == CatCoat.TUXEDO || coat == CatCoat.CALICO) {
            fillPaint.color = Color.WHITE
            canvas.drawCircle((39.5f + legSwing) * unit, (87f - bob) * unit, 3.6f * unit, fillPaint)
            canvas.drawCircle((57.5f - legSwing) * unit, (87f - bob) * unit, 3.6f * unit, fillPaint)
        }

        drawHead(canvas, unit, coat, 63f, 45f - bob)
    }

    private fun drawSittingCat(canvas: Canvas, unit: Float, coat: CatCoat) {
        val breathe = sin(animTime * 2.5f) * 0.9f
        drawTail(canvas, unit, coat, 32f, 76f, if (happyTimer > 0f || isHovered) 9f else 3.5f, 6f)

        fillPaint.color = coat.primaryColor
        rectF.set(31f * unit, (50f + breathe * 0.4f) * unit, 67f * unit, 86f * unit)
        canvas.drawRoundRect(rectF, 18f * unit, 18f * unit, fillPaint)

        fillPaint.color = coat.bellyColor
        rectF.set(46f * unit, 57f * unit, 65f * unit, 84f * unit)
        canvas.drawRoundRect(rectF, 10f * unit, 10f * unit, fillPaint)

        fillPaint.color = if (coat == CatCoat.TUXEDO) Color.WHITE else coat.primaryColor
        canvas.drawRoundRect(RectF(47f * unit, 76f * unit, 54f * unit, 88f * unit), 4f * unit, 4f * unit, fillPaint)
        canvas.drawRoundRect(RectF(56f * unit, 76f * unit, 63f * unit, 88f * unit), 4f * unit, 4f * unit, fillPaint)

        drawHead(canvas, unit, coat, 56f, 41f + breathe * 0.5f)
    }

    private fun drawSleepingCat(canvas: Canvas, unit: Float, coat: CatCoat) {
        val breathe = sin(animTime * 2.0f) * 1.4f

        fillPaint.color = coat.primaryColor
        rectF.set(22f * unit, (58f - breathe) * unit, 76f * unit, 88f * unit)
        canvas.drawRoundRect(rectF, 16f * unit, 16f * unit, fillPaint)

        if (coat == CatCoat.CALICO || coat == CatCoat.GINGER) {
            fillPaint.color = coat.stripeColor
            rectF.set(32f * unit, (59f - breathe) * unit, 49f * unit, 70f * unit)
            canvas.drawRoundRect(rectF, 6f * unit, 6f * unit, fillPaint)
        }

        strokePaint.color = coat.secondaryColor
        strokePaint.strokeWidth = 6f * unit
        tailPath.reset()
        tailPath.moveTo(27f * unit, 77f * unit)
        tailPath.quadTo(44f * unit, 92f * unit, 65f * unit, 84f * unit)
        canvas.drawPath(tailPath, strokePaint)

        val hx = 63f
        val hy = 62f - breathe * 0.6f
        fillPaint.color = coat.primaryColor
        canvas.drawCircle(hx * unit, hy * unit, 14f * unit, fillPaint)
        drawEars(canvas, unit, coat, hx, hy, 0f)

        strokePaint.color = Color.parseColor("#2A1D18")
        strokePaint.strokeWidth = 2.1f * unit
        canvas.drawArc(RectF((hx - 2f) * unit, (hy - 1f) * unit, (hx + 4f) * unit, (hy + 4f) * unit), 15f, 150f, false, strokePaint)
        canvas.drawArc(RectF((hx + 6f) * unit, (hy - 1f) * unit, (hx + 12f) * unit, (hy + 4f) * unit), 15f, 150f, false, strokePaint)
    }

    private fun drawLeg(canvas: Canvas, unit: Float, x: Float, y: Float, w: Float, h: Float) {
        rectF.set(x * unit, y * unit, (x + w) * unit, (y + h) * unit)
        canvas.drawRoundRect(rectF, 4f * unit, 4f * unit, fillPaint)
    }

    private fun drawEars(canvas: Canvas, unit: Float, coat: CatCoat, hx: Float, hy: Float, perk: Float) {
        val earTop = hy - 23f - perk
        fillPaint.color = if (coat == CatCoat.SIAMESE) coat.secondaryColor else coat.primaryColor
        earPath.reset()
        earPath.moveTo((hx - 14f) * unit, (hy - 6f) * unit)
        earPath.lineTo((hx - 15f) * unit, earTop * unit)
        earPath.lineTo((hx - 3f) * unit, (hy - 13f) * unit)
        earPath.close()
        canvas.drawPath(earPath, fillPaint)

        if (coat == CatCoat.CALICO) fillPaint.color = coat.secondaryColor
        earPath.reset()
        earPath.moveTo((hx + 3f) * unit, (hy - 13f) * unit)
        earPath.lineTo((hx + 13f) * unit, earTop * unit)
        earPath.lineTo((hx + 14f) * unit, (hy - 6f) * unit)
        earPath.close()
        canvas.drawPath(earPath, fillPaint)

        fillPaint.color = coat.earInnerColor
        earPath.reset()
        earPath.moveTo((hx - 12f) * unit, (hy - 8f) * unit)
        earPath.lineTo((hx - 12.5f) * unit, (earTop + 4f) * unit)
        earPath.lineTo((hx - 6f) * unit, (hy - 12f) * unit)
        earPath.close()
        canvas.drawPath(earPath, fillPaint)

        earPath.reset()
        earPath.moveTo((hx + 5f) * unit, (hy - 12f) * unit)
        earPath.lineTo((hx + 11f) * unit, (earTop + 4f) * unit)
        earPath.lineTo((hx + 12f) * unit, (hy - 8f) * unit)
        earPath.close()
        canvas.drawPath(earPath, fillPaint)
    }

    private fun drawHead(canvas: Canvas, unit: Float, coat: CatCoat, hx: Float, hy: Float) {
        val perk = if (isHovered || happyTimer > 0f) 2.2f else 0f
        drawEars(canvas, unit, coat, hx, hy, perk)

        fillPaint.color = coat.primaryColor
        rectF.set((hx - 17f) * unit, (hy - 15f) * unit, (hx + 17f) * unit, (hy + 15f) * unit)
        canvas.drawRoundRect(rectF, 15f * unit, 14f * unit, fillPaint)

        if (coat == CatCoat.SIAMESE) {
            fillPaint.color = coat.secondaryColor
            rectF.set((hx - 7f) * unit, (hy - 6f) * unit, (hx + 14f) * unit, (hy + 11f) * unit)
            canvas.drawRoundRect(rectF, 9f * unit, 8f * unit, fillPaint)
        }

        fillPaint.color = coat.bellyColor
        canvas.drawCircle((hx + 2f) * unit, (hy + 7f) * unit, 4.2f * unit, fillPaint)
        canvas.drawCircle((hx + 8f) * unit, (hy + 7f) * unit, 4.2f * unit, fillPaint)

        if (happyTimer > 0f || isHovered) {
            fillPaint.color = Color.argb(150, 255, 118, 150)
            canvas.drawOval(RectF((hx - 10f) * unit, (hy + 3f) * unit, (hx - 4f) * unit, (hy + 7f) * unit), fillPaint)
            canvas.drawOval(RectF((hx + 11f) * unit, (hy + 3f) * unit, (hx + 16f) * unit, (hy + 7f) * unit), fillPaint)
        }

        val eye1X = hx - 2f
        val eye2X = hx + 9.5f
        val eyeY = hy - 1f
        if (happyTimer > 0f) {
            strokePaint.color = Color.parseColor("#241B17")
            strokePaint.strokeWidth = 2.3f * unit
            canvas.drawArc(RectF((eye1X - 3.5f) * unit, (eyeY - 2.5f) * unit, (eye1X + 3.5f) * unit, (eyeY + 3.5f) * unit), 195f, 150f, false, strokePaint)
            canvas.drawArc(RectF((eye2X - 3.5f) * unit, (eyeY - 2.5f) * unit, (eye2X + 3.5f) * unit, (eyeY + 3.5f) * unit), 195f, 150f, false, strokePaint)
        } else if (blinkTimer <= 0f) {
            strokePaint.color = Color.parseColor("#241B17")
            strokePaint.strokeWidth = 2.1f * unit
            canvas.drawLine((eye1X - 3f) * unit, eyeY * unit, (eye1X + 3f) * unit, eyeY * unit, strokePaint)
            canvas.drawLine((eye2X - 3f) * unit, eyeY * unit, (eye2X + 3f) * unit, eyeY * unit, strokePaint)
        } else {
            val lookX = if (isHovered) ((hoverLocalX - 0.5f) * 2.2f).coerceIn(-1.2f, 1.2f) else 0.4f
            val lookY = if (isHovered) ((hoverLocalY - 0.4f) * 2.0f).coerceIn(-1.0f, 1.0f) else 0f
            fillPaint.color = coat.eyeColor
            canvas.drawCircle((eye1X + lookX) * unit, (eyeY + lookY) * unit, 3.2f * unit, fillPaint)
            canvas.drawCircle((eye2X + lookX) * unit, (eyeY + lookY) * unit, 3.2f * unit, fillPaint)
            fillPaint.color = Color.WHITE
            canvas.drawCircle((eye1X + lookX - 0.9f) * unit, (eyeY + lookY - 1.0f) * unit, 1.1f * unit, fillPaint)
            canvas.drawCircle((eye2X + lookX - 0.9f) * unit, (eyeY + lookY - 1.0f) * unit, 1.1f * unit, fillPaint)
        }

        fillPaint.color = Color.parseColor("#FF85A1")
        canvas.drawOval(RectF((hx + 3.2f) * unit, (hy + 2.8f) * unit, (hx + 7.0f) * unit, (hy + 5.6f) * unit), fillPaint)

        strokePaint.color = Color.argb(130, 80, 70, 70)
        strokePaint.strokeWidth = 1.2f * unit
        canvas.drawLine((hx - 11f) * unit, (hy + 4f) * unit, (hx - 19f) * unit, (hy + 2f) * unit, strokePaint)
        canvas.drawLine((hx - 11f) * unit, (hy + 7f) * unit, (hx - 19f) * unit, (hy + 8f) * unit, strokePaint)
        canvas.drawLine((hx + 14f) * unit, (hy + 4f) * unit, (hx + 21f) * unit, (hy + 2f) * unit, strokePaint)
        canvas.drawLine((hx + 14f) * unit, (hy + 7f) * unit, (hx + 21f) * unit, (hy + 8f) * unit, strokePaint)
    }

    private fun drawParticles(canvas: Canvas, unit: Float) {
        for (p in particles) {
            val alpha = ((1f - (p.life / p.maxLife)) * 255).toInt().coerceIn(0, 255)
            val px = p.x * width
            val py = p.y * height
            if (p.isHeart) {
                fillPaint.color = Color.argb(alpha, 255, 92, 138)
                val s = 4.2f * unit
                heartPath.reset()
                heartPath.moveTo(px, py + s * 0.45f)
                heartPath.cubicTo(px - s * 1.1f, py - s * 0.4f, px - s * 0.55f, py - s * 1.25f, px, py - s * 0.45f)
                heartPath.cubicTo(px + s * 0.55f, py - s * 1.25f, px + s * 1.1f, py - s * 0.4f, px, py + s * 0.45f)
                canvas.drawPath(heartPath, fillPaint)
            } else {
                textPaint.color = Color.argb(alpha, 120, 175, 255)
                textPaint.textSize = 9.5f * unit
                canvas.drawText("z", px, py, textPaint)
            }
        }
    }
}
