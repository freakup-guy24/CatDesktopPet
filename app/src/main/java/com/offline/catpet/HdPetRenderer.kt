package com.offline.catpet

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class PetPose {
    WALK,
    SIT,
    SLEEP,
    JUMP,
    HAPPY,
    CLIMB,
    DANCE,
    YAWN,
    GROOM,
    POUNCE,
    WAVE
}

object HdPetRenderer {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#181520")
    }
    private val path = Path()
    private val rect = RectF()
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    fun drawPet(
        canvas: Canvas,
        animal: AnimalType,
        variant: PetVariant,
        outfit: PetOutfit,
        headwear: PetHeadwear,
        pose: PetPose,
        sizePx: Float,
        facingRight: Boolean,
        animTime: Float,
        lookX: Float = 0f,
        lookY: Float = 0f,
        isBlinking: Boolean = false,
        rotationDeg: Float = 0f,
        flipVertical: Boolean = false
    ) {
        val u = sizePx / 100f
        outline.strokeWidth = 2.0f * u

        canvas.save()
        if (rotationDeg != 0f) canvas.rotate(rotationDeg, sizePx * 0.5f, sizePx * 0.5f)
        if (flipVertical) canvas.scale(1f, -1f, sizePx * 0.5f, sizePx * 0.5f)
        if (!facingRight) canvas.scale(-1f, 1f, sizePx * 0.5f, sizePx * 0.5f)

        when (pose) {
            PetPose.SLEEP -> drawSleeping(canvas, u, animal, variant, outfit, headwear, animTime)
            PetPose.SIT, PetPose.GROOM, PetPose.WAVE ->
                drawSitting(canvas, u, animal, variant, outfit, headwear, pose, animTime, lookX, lookY, isBlinking)
            else ->
                drawActive(canvas, u, animal, variant, outfit, headwear, pose, animTime, lookX, lookY, isBlinking)
        }

        canvas.restore()
    }

    private fun drawActive(
        canvas: Canvas,
        u: Float,
        animal: AnimalType,
        v: PetVariant,
        outfit: PetOutfit,
        headwear: PetHeadwear,
        pose: PetPose,
        t: Float,
        lookX: Float,
        lookY: Float,
        isBlinking: Boolean
    ) {
        val walkSpeed = if (pose == PetPose.DANCE) 14f else 10.5f
        val isMoving = pose == PetPose.WALK || pose == PetPose.CLIMB || pose == PetPose.DANCE
        val bob = when (pose) {
            PetPose.WALK, PetPose.CLIMB, PetPose.DANCE -> abs(sin(t * walkSpeed)) * 2.3f
            PetPose.JUMP -> -3.5f
            PetPose.POUNCE -> -4.5f + sin(t * 20f) * 1.1f
            PetPose.YAWN -> -1.5f
            else -> 0f
        }
        val leg = when (pose) {
            PetPose.JUMP -> 7f
            PetPose.POUNCE -> -3f
            PetPose.YAWN -> 4f
            PetPose.CLIMB -> sin(t * 11f) * 6.5f
            PetPose.WALK, PetPose.DANCE -> sin(t * walkSpeed) * 6.8f
            else -> 0f
        }

        // Tail behind body
        drawTail(canvas, u, animal, v, 27f, 64f - bob, t, pose == PetPose.HAPPY || pose == PetPose.DANCE)

        // Dragon / Duck / Penguin back wing
        if (animal == AnimalType.DRAGON) {
            drawDragonWing(canvas, u, v, 40f, 52f - bob, t, pose == PetPose.JUMP)
        }

        // Far legs
        fill.color = v.c2
        val isWeb = animal == AnimalType.DUCK || animal == AnimalType.PENGUIN || animal == AnimalType.FROG
        drawPawLeg(canvas, u, 33f - leg * 0.85f, 70f - bob, 7.2f, 17f, v.c3, isWeb, v.c4)
        drawPawLeg(canvas, u, 57f + leg * 0.85f, 70f - bob, 7.2f, 17f, v.c3, isWeb, v.c4)

        // Body
        val bodyLeft = if (animal == AnimalType.PENGUIN || animal == AnimalType.DUCK || animal == AnimalType.HAMSTER) 30f else 26f
        val bodyTop = if (animal == AnimalType.CAPYBARA || animal == AnimalType.FROG) 50f else 52f
        fill.color = v.c1
        rect.set(bodyLeft * u, (bodyTop - bob) * u, 68f * u, (77f - bob) * u)
        canvas.drawRoundRect(rect, 14f * u, 14f * u, fill)
        canvas.drawRoundRect(rect, 14f * u, 14f * u, outline)

        // Coat patches / wings
        when (animal) {
            AnimalType.CAT, AnimalType.DOG, AnimalType.RED_PANDA -> {
                fill.color = v.c2
                rect.set(34f * u, (52.5f - bob) * u, 47f * u, (62f - bob) * u)
                canvas.drawRoundRect(rect, 5f * u, 5f * u, fill)
            }
            AnimalType.DUCK, AnimalType.PENGUIN -> {
                val flap = if (pose == PetPose.JUMP || pose == PetPose.HAPPY) -4f else sin(t * 7f) * 2.2f
                fill.color = v.c2
                rect.set(38f * u, (57f - bob + flap * 0.3f) * u, 56f * u, (71f - bob + flap * 0.3f) * u)
                canvas.drawRoundRect(rect, 8f * u, 8f * u, fill)
                canvas.drawRoundRect(rect, 8f * u, 8f * u, outline)
            }
            else -> {}
        }

        // Belly highlight
        fill.color = v.c3
        rect.set(42f * u, (64f - bob) * u, 66f * u, (76f - bob) * u)
        canvas.drawRoundRect(rect, 9f * u, 9f * u, fill)

        // Outfit on torso!
        drawOutfit(canvas, u, outfit, bodyLeft, bodyTop - bob, 68f, 77f - bob, sitting = false)

        // Near legs
        fill.color = v.c1
        drawPawLeg(canvas, u, 36f + leg, 71f - bob, 7.6f, 17.5f, v.c3, isWeb, v.c4)
        drawPawLeg(canvas, u, 54f - leg, 71f - bob, 7.6f, 17.5f, v.c3, isWeb, v.c4)

        // Head
        val hx = if (animal == AnimalType.CAPYBARA || animal == AnimalType.HAMSTER) 62f else 63f
        val hy = 44f - bob + (if (pose == PetPose.POUNCE) 3f else 0f)
        drawHead(canvas, u, animal, v, headwear, hx, hy, pose == PetPose.HAPPY || pose == PetPose.DANCE, pose == PetPose.YAWN, t, lookX, lookY, isBlinking)
    }

    private fun drawSitting(
        canvas: Canvas,
        u: Float,
        animal: AnimalType,
        v: PetVariant,
        outfit: PetOutfit,
        headwear: PetHeadwear,
        pose: PetPose,
        t: Float,
        lookX: Float,
        lookY: Float,
        isBlinking: Boolean
    ) {
        val breathe = sin(t * 2.5f) * 0.9f
        drawTail(canvas, u, animal, v, 31f, 75f, t, pose == PetPose.WAVE)

        if (animal == AnimalType.DRAGON) {
            drawDragonWing(canvas, u, v, 35f, 56f, t, false)
        }

        fill.color = v.c1
        rect.set(30f * u, (49f + breathe * 0.4f) * u, 68f * u, 86f * u)
        canvas.drawRoundRect(rect, 18f * u, 18f * u, fill)
        canvas.drawRoundRect(rect, 18f * u, 18f * u, outline)

        fill.color = v.c3
        rect.set(45f * u, 57f * u, 66f * u, 84f * u)
        canvas.drawRoundRect(rect, 11f * u, 11f * u, fill)

        drawOutfit(canvas, u, outfit, 30f, 49f + breathe * 0.4f, 68f, 86f, sitting = true)

        // Paws (one raised if Grooming or Waving!)
        val pawCol = if (animal == AnimalType.DUCK || animal == AnimalType.PENGUIN || animal == AnimalType.FROG) v.c4 else v.c3
        fill.color = pawCol
        rect.set(47f * u, 77f * u, 54.5f * u, 88f * u)
        canvas.drawRoundRect(rect, 4f * u, 4f * u, fill); canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)

        if (pose == PetPose.GROOM) {
            val rub = sin(t * 10f) * 2.5f
            rect.set(59f * u, (45f + rub) * u, 66f * u, (54f + rub) * u)
            canvas.drawRoundRect(rect, 4f * u, 4f * u, fill); canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)
        } else if (pose == PetPose.WAVE) {
            val wave = sin(t * 12f) * 4f
            rect.set(65f * u, (48f + wave) * u, 73f * u, (56f + wave) * u)
            canvas.drawRoundRect(rect, 4f * u, 4f * u, fill); canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)
        } else {
            rect.set(56.5f * u, 77f * u, 64f * u, 88f * u)
            canvas.drawRoundRect(rect, 4f * u, 4f * u, fill); canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)
        }

        // Hamster holds a cute sunflower seed!
        if (animal == AnimalType.HAMSTER && pose == PetPose.SIT) {
            fill.color = Color.parseColor("#3E3B3F")
            canvas.drawOval(RectF(62f * u, 67f * u, 69f * u, 75f * u), fill)
            fill.color = Color.parseColor("#E5E5E5")
            canvas.drawLine(65.5f * u, 68f * u, 65.5f * u, 74f * u, stroke.apply { strokeWidth = 1.2f * u; color = Color.LTGRAY })
        }

        drawHead(canvas, u, animal, v, headwear, 56f, 40f + breathe * 0.5f, pose == PetPose.WAVE, false, t, lookX, lookY, isBlinking || pose == PetPose.GROOM)
    }

    private fun drawSleeping(
        canvas: Canvas,
        u: Float,
        animal: AnimalType,
        v: PetVariant,
        outfit: PetOutfit,
        headwear: PetHeadwear,
        t: Float
    ) {
        val breathe = sin(t * 2.1f) * 1.4f
        fill.color = v.c1
        rect.set(22f * u, (58f - breathe) * u, 77f * u, 88f * u)
        canvas.drawRoundRect(rect, 16f * u, 16f * u, fill)
        canvas.drawRoundRect(rect, 16f * u, 16f * u, outline)

        fill.color = v.c2
        rect.set(32f * u, (59f - breathe) * u, 48f * u, 70f * u)
        canvas.drawRoundRect(rect, 6f * u, 6f * u, fill)

        drawOutfit(canvas, u, outfit, 22f, 58f - breathe, 77f, 88f, sitting = false)

        stroke.color = v.c2
        stroke.strokeWidth = 6f * u
        path.reset()
        path.moveTo(27f * u, 78f * u)
        path.quadTo(44f * u, 92f * u, 65f * u, 84f * u)
        canvas.drawPath(path, stroke)

        val hx = 63f
        val hy = 61f - breathe * 0.6f
        drawEars(canvas, u, animal, v, hx, hy, 0f, t)
        fill.color = v.c1
        canvas.drawCircle(hx * u, hy * u, 14.5f * u, fill)
        canvas.drawCircle(hx * u, hy * u, 14.5f * u, outline)

        if (animal == AnimalType.CAPYBARA) drawYuzuOrange(canvas, u, hx - 2f, hy - 14.5f)
        drawHeadwearTop(canvas, u, headwear, hx, hy)

        stroke.color = Color.parseColor("#241B18")
        stroke.strokeWidth = 2.1f * u
        canvas.drawArc(RectF((hx - 2f) * u, (hy - 1f) * u, (hx + 4f) * u, (hy + 4f) * u), 15f, 150f, false, stroke)
        canvas.drawArc(RectF((hx + 6f) * u, (hy - 1f) * u, (hx + 12f) * u, (hy + 4f) * u), 15f, 150f, false, stroke)
    }

    private fun drawOutfit(canvas: Canvas, u: Float, outfit: PetOutfit, l: Float, t: Float, r: Float, b: Float, sitting: Boolean) {
        if (outfit == PetOutfit.NONE) return
        val w = r - l
        val h = b - t
        when (outfit) {
            PetOutfit.HOODIE -> {
                fill.color = Color.parseColor("#E5484D")
                rect.set((l + w * 0.14f) * u, (t + h * 0.08f) * u, (r - w * 0.05f) * u, (b - h * 0.06f) * u)
                canvas.drawRoundRect(rect, 10f * u, 10f * u, fill)
                canvas.drawRoundRect(rect, 10f * u, 10f * u, outline)
                // Pocket
                fill.color = Color.parseColor("#B91C1C")
                rect.set((l + w * 0.35f) * u, (t + h * 0.48f) * u, (r - w * 0.18f) * u, (b - h * 0.15f) * u)
                canvas.drawRoundRect(rect, 4f * u, 4f * u, fill)
            }
            PetOutfit.OVERALLS -> {
                fill.color = Color.parseColor("#3B82F6")
                rect.set((l + w * 0.18f) * u, (t + h * 0.36f) * u, (r - w * 0.06f) * u, (b - h * 0.04f) * u)
                canvas.drawRoundRect(rect, 8f * u, 8f * u, fill)
                canvas.drawRoundRect(rect, 8f * u, 8f * u, outline)
                // Straps & Gold buttons
                stroke.color = Color.parseColor("#2563EB")
                stroke.strokeWidth = 3f * u
                canvas.drawLine((l + w * 0.25f) * u, (t + h * 0.08f) * u, (l + w * 0.30f) * u, (t + h * 0.4f) * u, stroke)
                canvas.drawLine((r - w * 0.22f) * u, (t + h * 0.08f) * u, (r - w * 0.20f) * u, (t + h * 0.4f) * u, stroke)
                fill.color = Color.parseColor("#FFD23F")
                canvas.drawCircle((l + w * 0.30f) * u, (t + h * 0.44f) * u, 1.8f * u, fill)
                canvas.drawCircle((r - w * 0.20f) * u, (t + h * 0.44f) * u, 1.8f * u, fill)
            }
            PetOutfit.WIZARD_CAPE -> {
                fill.color = Color.parseColor("#5B21B6")
                path.reset()
                path.moveTo((l + w * 0.06f) * u, (t + h * 0.72f) * u)
                path.lineTo((l + w * 0.22f) * u, (t + h * 0.05f) * u)
                path.lineTo((r - w * 0.12f) * u, (t + h * 0.08f) * u)
                path.lineTo((r - w * 0.22f) * u, (t + h * 0.78f) * u)
                path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
                fill.color = Color.parseColor("#FBBF24")
                canvas.drawCircle((l + w * 0.48f) * u, (t + h * 0.42f) * u, 2.5f * u, fill)
            }
            PetOutfit.RIBBON_VEST -> {
                fill.color = Color.parseColor("#181820")
                rect.set((l + w * 0.2f) * u, (t + h * 0.12f) * u, (r - w * 0.08f) * u, (b - h * 0.12f) * u)
                canvas.drawRoundRect(rect, 9f * u, 9f * u, fill)
                fill.color = Color.WHITE
                rect.set((l + w * 0.45f) * u, (t + h * 0.16f) * u, (r - w * 0.15f) * u, (b - h * 0.2f) * u)
                canvas.drawRoundRect(rect, 5f * u, 5f * u, fill)
                fill.color = Color.parseColor("#FF5C8A")
                canvas.drawCircle((r - w * 0.28f) * u, (t + h * 0.24f) * u, 2.5f * u, fill)
            }
            PetOutfit.SWEATER -> {
                fill.color = Color.parseColor("#10B981")
                rect.set((l + w * 0.15f) * u, (t + h * 0.10f) * u, (r - w * 0.06f) * u, (b - h * 0.10f) * u)
                canvas.drawRoundRect(rect, 9f * u, 9f * u, fill)
                canvas.drawRoundRect(rect, 9f * u, 9f * u, outline)
                stroke.color = Color.parseColor("#FEF3C7")
                stroke.strokeWidth = 2.4f * u
                canvas.drawLine((l + w * 0.18f) * u, (t + h * 0.42f) * u, (r - w * 0.08f) * u, (t + h * 0.42f) * u, stroke)
                canvas.drawLine((l + w * 0.18f) * u, (t + h * 0.65f) * u, (r - w * 0.08f) * u, (t + h * 0.65f) * u, stroke)
            }
            PetOutfit.NINJA -> {
                fill.color = Color.parseColor("#1F202B")
                rect.set((l + w * 0.14f) * u, (t + h * 0.08f) * u, (r - w * 0.05f) * u, (b - h * 0.06f) * u)
                canvas.drawRoundRect(rect, 9f * u, 9f * u, fill)
                canvas.drawRoundRect(rect, 9f * u, 9f * u, outline)
                // Red shinobi sash
                fill.color = Color.parseColor("#E5484D")
                rect.set((l + w * 0.14f) * u, (t + h * (if (sitting) 0.56f else 0.50f)) * u, (r - w * 0.05f) * u, (t + h * (if (sitting) 0.68f else 0.65f)) * u)
                canvas.drawRoundRect(rect, 3f * u, 3f * u, fill)
            }
            PetOutfit.NONE -> {}
        }
    }

    private fun drawDragonWing(canvas: Canvas, u: Float, v: PetVariant, x: Float, y: Float, t: Float, flying: Boolean) {
        val flap = sin(t * (if (flying) 18f else 5f)) * 5f
        fill.color = v.c2
        path.reset()
        path.moveTo(x * u, y * u)
        path.lineTo((x - 16f) * u, (y - 16f + flap) * u)
        path.lineTo((x - 8f) * u, (y - 4f + flap * 0.5f) * u)
        path.lineTo((x - 14f) * u, (y + 3f + flap * 0.4f) * u)
        path.close()
        canvas.drawPath(path, fill); canvas.drawPath(path, outline)
    }

    private fun drawTail(canvas: Canvas, u: Float, animal: AnimalType, v: PetVariant, bx: Float, by: Float, t: Float, excited: Boolean) {
        val wag = sin(t * (if (excited) 13f else 5.5f)) * 7f
        when (animal) {
            AnimalType.BUNNY, AnimalType.HAMSTER -> {
                fill.color = v.c3
                canvas.drawCircle((bx - 2f) * u, (by + 4f) * u, 5.2f * u, fill)
                canvas.drawCircle((bx - 2f) * u, (by + 4f) * u, 5.2f * u, outline)
            }
            AnimalType.CAPYBARA, AnimalType.PENGUIN, AnimalType.FROG -> {
                fill.color = v.c2
                canvas.drawCircle((bx - 1f) * u, (by + 5f) * u, 3.2f * u, fill)
            }
            AnimalType.AXOLOTL -> {
                // Cute rounded aquatic fin tail
                fill.color = v.c2
                path.reset()
                path.moveTo(bx * u, (by + 2f) * u)
                path.quadTo((bx - 20f) * u, (by - 10f + wag * 0.5f) * u, (bx - 22f) * u, (by + 5f + wag * 0.3f) * u)
                path.quadTo((bx - 12f) * u, (by + 12f) * u, bx * u, (by + 8f) * u)
                path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
            }
            AnimalType.DRAGON -> {
                stroke.color = v.c2
                stroke.strokeWidth = 5.5f * u
                path.reset()
                path.moveTo(bx * u, (by + 4f) * u)
                path.cubicTo((bx - 14f) * u, (by + 2f + wag * 0.4f) * u, (bx - 20f) * u, (by - 16f + wag) * u, (bx - 11f) * u, (by - 23f + wag * 0.5f) * u)
                canvas.drawPath(path, stroke)
                fill.color = Color.parseColor("#FF7B00")
                canvas.drawCircle((bx - 11f) * u, (by - 24f + wag * 0.5f) * u, 4.2f * u, fill)
            }
            AnimalType.FOX, AnimalType.RED_PANDA -> {
                stroke.color = v.c1
                stroke.strokeWidth = 9.5f * u
                path.reset()
                path.moveTo(bx * u, by * u)
                path.cubicTo((bx - 15f) * u, (by - 3f + wag * 0.4f) * u, (bx - 22f) * u, (by - 22f + wag) * u, (bx - 11f + wag * 0.3f) * u, (by - 28f + wag * 0.4f) * u)
                canvas.drawPath(path, stroke)
                fill.color = v.c3
                canvas.drawCircle((bx - 11f + wag * 0.3f) * u, (by - 28f + wag * 0.4f) * u, 5.0f * u, fill)
            }
            AnimalType.DOG -> {
                stroke.color = v.c1
                stroke.strokeWidth = 7f * u
                path.reset()
                path.moveTo(bx * u, by * u)
                path.cubicTo((bx - 12f) * u, (by - 10f) * u, (bx - 16f) * u, (by - 24f + wag * 0.4f) * u, (bx - 5f) * u, (by - 20f + wag * 0.4f) * u)
                canvas.drawPath(path, stroke)
            }
            else -> {
                stroke.color = v.c1
                stroke.strokeWidth = 6.2f * u
                path.reset()
                path.moveTo(bx * u, by * u)
                path.cubicTo((bx - 14f) * u, (by - 4f + wag * 0.4f) * u, (bx - 20f) * u, (by - 21f + wag) * u, (bx - 11f + wag * 0.3f) * u, (by - 29f + wag * 0.5f) * u)
                canvas.drawPath(path, stroke)
            }
        }
    }

    private fun drawPawLeg(canvas: Canvas, u: Float, x: Float, y: Float, w: Float, h: Float, pawCol: Int, isWeb: Boolean, webCol: Int) {
        rect.set(x * u, y * u, (x + w) * u, (y + h) * u)
        canvas.drawRoundRect(rect, 4f * u, 4f * u, fill)
        canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)
        fill.color = if (isWeb) webCol else pawCol
        canvas.drawOval(RectF((x - 0.5f) * u, (y + h - 5f) * u, (x + w + 2.2f) * u, (y + h + 0.5f) * u), fill)
    }

    private fun drawEars(canvas: Canvas, u: Float, animal: AnimalType, v: PetVariant, hx: Float, hy: Float, perk: Float, t: Float) {
        val twitch = sin(t * 3.2f) * 1.2f
        when (animal) {
            AnimalType.BUNNY -> {
                fill.color = v.c1
                val leftR = RectF((hx - 12f) * u, (hy - 36f - perk) * u, (hx - 4f) * u, (hy - 10f) * u)
                val rightR = RectF((hx + 3f) * u, (hy - 37f - perk + twitch) * u, (hx + 11f) * u, (hy - 10f) * u)
                canvas.drawRoundRect(leftR, 4f * u, 4f * u, fill); canvas.drawRoundRect(leftR, 4f * u, 4f * u, outline)
                canvas.drawRoundRect(rightR, 4f * u, 4f * u, fill); canvas.drawRoundRect(rightR, 4f * u, 4f * u, outline)
                fill.color = v.c4
                canvas.drawRoundRect(RectF((hx - 10f) * u, (hy - 33f - perk) * u, (hx - 6f) * u, (hy - 14f) * u), 2f * u, 2f * u, fill)
                canvas.drawRoundRect(RectF((hx + 5f) * u, (hy - 34f - perk + twitch) * u, (hx + 9f) * u, (hy - 14f) * u), 2f * u, 2f * u, fill)
            }
            AnimalType.RED_PANDA, AnimalType.CAPYBARA, AnimalType.HAMSTER -> {
                val r = if (animal == AnimalType.CAPYBARA) 4.2f else 5.4f
                fill.color = if (animal == AnimalType.RED_PANDA) v.c2 else v.c1
                canvas.drawCircle((hx - 11f) * u, (hy - 12f - perk * 0.4f) * u, r * u, fill)
                canvas.drawCircle((hx - 11f) * u, (hy - 12f - perk * 0.4f) * u, r * u, outline)
                canvas.drawCircle((hx + 10f) * u, (hy - 12f - perk * 0.4f) * u, r * u, fill)
                canvas.drawCircle((hx + 10f) * u, (hy - 12f - perk * 0.4f) * u, r * u, outline)
                if (animal == AnimalType.HAMSTER) {
                    fill.color = v.c4
                    canvas.drawCircle((hx - 11f) * u, (hy - 12f) * u, 2.7f * u, fill)
                    canvas.drawCircle((hx + 10f) * u, (hy - 12f) * u, 2.7f * u, fill)
                }
            }
            AnimalType.AXOLOTL -> {
                // Iconic 3 frilly gills on left & right of head!
                stroke.color = v.c4
                stroke.strokeWidth = 3.2f * u
                for (i in -1..1) {
                    val yy = hy - 2f + i * 5f
                    canvas.drawLine((hx - 15f) * u, yy * u, (hx - 23f) * u, (yy - 2f + i * 1.5f) * u, stroke)
                    canvas.drawLine((hx + 15f) * u, yy * u, (hx + 23f) * u, (yy - 2f + i * 1.5f) * u, stroke)
                }
            }
            AnimalType.FROG -> {
                // Big frog eye-bumps on top of head!
                fill.color = v.c1
                canvas.drawCircle((hx - 6f) * u, (hy - 13f) * u, 6.2f * u, fill); canvas.drawCircle((hx - 6f) * u, (hy - 13f) * u, 6.2f * u, outline)
                canvas.drawCircle((hx + 9f) * u, (hy - 13f) * u, 6.2f * u, fill); canvas.drawCircle((hx + 9f) * u, (hy - 13f) * u, 6.2f * u, outline)
            }
            AnimalType.DRAGON -> {
                // Cute golden/cream horns
                fill.color = Color.parseColor("#FFD23F")
                path.reset()
                path.moveTo((hx - 11f) * u, (hy - 11f) * u); path.lineTo((hx - 15f) * u, (hy - 23f - perk) * u); path.lineTo((hx - 5f) * u, (hy - 13f) * u); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
                path.reset()
                path.moveTo((hx + 5f) * u, (hy - 13f) * u); path.lineTo((hx + 14f) * u, (hy - 23f - perk) * u); path.lineTo((hx + 11f) * u, (hy - 11f) * u); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
            }
            AnimalType.DUCK, AnimalType.PENGUIN -> {
                fill.color = v.c1
                path.reset()
                path.moveTo((hx - 2f) * u, (hy - 14f) * u)
                path.quadTo((hx - 6f) * u, (hy - 22f) * u, (hx + 2f) * u, (hy - 18f) * u)
                path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
            }
            else -> {
                val earTop = hy - (if (animal == AnimalType.FOX) 26f else 23f) - perk
                fill.color = if (animal == AnimalType.FOX || v == PetVariant.SIAMESE) v.c2 else v.c1
                path.reset()
                path.moveTo((hx - 14f) * u, (hy - 6f) * u)
                path.lineTo((hx - 15f) * u, earTop * u)
                path.lineTo((hx - 3f) * u, (hy - 13f) * u)
                path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)

                path.reset()
                path.moveTo((hx + 3f) * u, (hy - 13f) * u)
                path.lineTo((hx + 13f) * u, (earTop + twitch * 0.5f) * u)
                path.lineTo((hx + 14f) * u, (hy - 6f) * u)
                path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)

                fill.color = v.c4
                path.reset()
                path.moveTo((hx - 11.5f) * u, (hy - 8f) * u)
                path.lineTo((hx - 12f) * u, (earTop + 4.5f) * u)
                path.lineTo((hx - 6f) * u, (hy - 11.5f) * u)
                path.close()
                canvas.drawPath(path, fill)

                path.reset()
                path.moveTo((hx + 5f) * u, (hy - 11.5f) * u)
                path.lineTo((hx + 11f) * u, (earTop + 4.5f + twitch * 0.5f) * u)
                path.lineTo((hx + 11.5f) * u, (hy - 8f) * u)
                path.close()
                canvas.drawPath(path, fill)
            }
        }
    }

    private fun drawHead(
        canvas: Canvas,
        u: Float,
        animal: AnimalType,
        v: PetVariant,
        hw: PetHeadwear,
        hx: Float,
        hy: Float,
        isHappy: Boolean,
        isYawn: Boolean,
        t: Float,
        lookX: Float,
        lookY: Float,
        isBlinking: Boolean
    ) {
        if (hw == PetHeadwear.BELL_COLLAR) {
            fill.color = Color.parseColor("#E5484D")
            rect.set((hx - 12f) * u, (hy + 12f) * u, (hx + 11f) * u, (hy + 16.5f) * u)
            canvas.drawRoundRect(rect, 3f * u, 3f * u, fill)
            fill.color = Color.parseColor("#FFD23F")
            canvas.drawCircle((hx + 6f) * u, (hy + 17.5f) * u, 3.2f * u, fill)
            canvas.drawCircle((hx + 6f) * u, (hy + 17.5f) * u, 3.2f * u, outline)
        } else if (hw == PetHeadwear.SCARF) {
            fill.color = Color.parseColor("#E5484D")
            rect.set((hx - 14f) * u, (hy + 11f) * u, (hx + 13f) * u, (hy + 17.5f) * u)
            canvas.drawRoundRect(rect, 4f * u, 4f * u, fill); canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)
            rect.set((hx - 11f) * u, (hy + 16f) * u, (hx - 4f) * u, (hy + 26f) * u)
            canvas.drawRoundRect(rect, 3f * u, 3f * u, fill); canvas.drawRoundRect(rect, 3f * u, 3f * u, outline)
        }

        val perk = if (isHappy) 2.5f else 0f
        drawEars(canvas, u, animal, v, hx, hy, perk, t)

        // Head base
        fill.color = v.c1
        val headW = if (animal == AnimalType.CAPYBARA || animal == AnimalType.FROG || animal == AnimalType.AXOLOTL) 19f else 17f
        val headH = if (animal == AnimalType.CAPYBARA || animal == AnimalType.FROG) 13.5f else 15f
        rect.set((hx - headW) * u, (hy - headH) * u, (hx + headW) * u, (hy + headH) * u)
        canvas.drawRoundRect(rect, 15f * u, 14f * u, fill)
        canvas.drawRoundRect(rect, 15f * u, 14f * u, outline)

        when (animal) {
            AnimalType.RED_PANDA -> {
                fill.color = v.c2
                canvas.drawOval(RectF((hx - 7f) * u, (hy - 5f) * u, (hx + 1f) * u, (hy + 4f) * u), fill)
                canvas.drawOval(RectF((hx + 5f) * u, (hy - 5f) * u, (hx + 13f) * u, (hy + 4f) * u), fill)
                fill.color = v.c3
                canvas.drawCircle((hx - 3f) * u, (hy - 7f) * u, 2.2f * u, fill)
                canvas.drawCircle((hx + 9f) * u, (hy - 7f) * u, 2.2f * u, fill)
            }
            AnimalType.PENGUIN -> {
                fill.color = v.c3
                canvas.drawOval(RectF((hx - 8f) * u, (hy - 6f) * u, (hx + 14f) * u, (hy + 12f) * u), fill)
            }
            AnimalType.HAMSTER -> {
                // Big chubby cheeks!
                fill.color = v.c3
                canvas.drawCircle((hx - 5f) * u, (hy + 5f) * u, 7f * u, fill)
                canvas.drawCircle((hx + 11f) * u, (hy + 5f) * u, 7f * u, fill)
            }
            else -> {}
        }

        if (animal == AnimalType.DOG || animal == AnimalType.FOX || animal == AnimalType.CAPYBARA) {
            fill.color = v.c3
            rect.set((hx - 1f) * u, (hy + 1f) * u, (hx + 19f) * u, (hy + 12f) * u)
            canvas.drawRoundRect(rect, 6f * u, 6f * u, fill)
        } else if (animal != AnimalType.DUCK && animal != AnimalType.PENGUIN && animal != AnimalType.FROG && animal != AnimalType.AXOLOTL) {
            fill.color = v.c3
            canvas.drawCircle((hx + 1.5f) * u, (hy + 7f) * u, 4.4f * u, fill)
            canvas.drawCircle((hx + 8.5f) * u, (hy + 7f) * u, 4.4f * u, fill)
        }

        // Blush
        fill.color = Color.argb(if (isHappy) 170 else 95, 255, 118, 150)
        canvas.drawOval(RectF((hx - 10f) * u, (hy + 3f) * u, (hx - 4f) * u, (hy + 7f) * u), fill)
        canvas.drawOval(RectF((hx + 11f) * u, (hy + 3f) * u, (hx + 16f) * u, (hy + 7f) * u), fill)

        // Eyes
        val e1x = if (animal == AnimalType.FROG) hx - 6f else hx - 2.5f
        val e2x = if (animal == AnimalType.FROG) hx + 9f else hx + 9.5f
        val ey = if (animal == AnimalType.FROG) hy - 13f else hy - 1.5f

        if (hw == PetHeadwear.SHADES) {
            fill.color = Color.parseColor("#111118")
            rect.set((e1x - 5f) * u, (ey - 4f) * u, (e1x + 4.5f) * u, (ey + 4f) * u)
            canvas.drawRoundRect(rect, 2f * u, 2f * u, fill)
            rect.set((e2x - 4.5f) * u, (ey - 4f) * u, (e2x + 5f) * u, (ey + 4f) * u)
            canvas.drawRoundRect(rect, 2f * u, 2f * u, fill)
            stroke.color = Color.parseColor("#111118"); stroke.strokeWidth = 2f * u
            canvas.drawLine((e1x + 4f) * u, (ey - 2f) * u, (e2x - 4f) * u, (ey - 2f) * u, stroke)
        } else if (isHappy) {
            stroke.color = Color.parseColor("#241B17"); stroke.strokeWidth = 2.4f * u
            canvas.drawArc(RectF((e1x - 3.8f) * u, (ey - 2.5f) * u, (e1x + 3.8f) * u, (ey + 3.5f) * u), 195f, 150f, false, stroke)
            canvas.drawArc(RectF((e2x - 3.8f) * u, (ey - 2.5f) * u, (e2x + 3.8f) * u, (ey + 3.5f) * u), 195f, 150f, false, stroke)
        } else if (isBlinking || animal == AnimalType.CAPYBARA) {
            stroke.color = Color.parseColor("#241B17"); stroke.strokeWidth = 2.2f * u
            canvas.drawLine((e1x - 3.5f) * u, ey * u, (e1x + 3.5f) * u, ey * u, stroke)
            canvas.drawLine((e2x - 3.5f) * u, ey * u, (e2x + 3.5f) * u, ey * u, stroke)
        } else {
            val lx = (lookX * 1.4f).coerceIn(-1.4f, 1.4f)
            val ly = (lookY * 1.2f).coerceIn(-1.2f, 1.2f)
            fill.color = v.c5
            canvas.drawCircle((e1x + lx) * u, (ey + ly) * u, 3.4f * u, fill)
            canvas.drawCircle((e2x + lx) * u, (ey + ly) * u, 3.4f * u, fill)
            fill.color = Color.WHITE
            canvas.drawCircle((e1x + lx - 1f) * u, (ey + ly - 1.1f) * u, 1.2f * u, fill)
            canvas.drawCircle((e2x + lx - 1f) * u, (ey + ly - 1.1f) * u, 1.2f * u, fill)
        }

        // Yawning / happy wide mouth or normal nose/beak
        if (isYawn) {
            fill.color = Color.parseColor("#FF6B8B")
            canvas.drawOval(RectF((hx + 2f) * u, (hy + 4f) * u, (hx + 9f) * u, (hy + 11f) * u), fill)
        } else if (animal == AnimalType.DUCK || animal == AnimalType.PENGUIN) {
            fill.color = Color.parseColor("#FF9F1C")
            rect.set((hx + 7f) * u, (hy + 2f) * u, (hx + 20f) * u, (hy + 8f) * u)
            canvas.drawRoundRect(rect, 4f * u, 4f * u, fill); canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)
        } else if (animal == AnimalType.AXOLOTL || animal == AnimalType.FROG) {
            stroke.color = Color.parseColor("#241B17"); stroke.strokeWidth = 1.8f * u
            canvas.drawArc(RectF((hx - 2f) * u, (hy + 1f) * u, (hx + 11f) * u, (hy + 7f) * u), 15f, 150f, false, stroke)
        } else {
            fill.color = if (animal == AnimalType.DOG || animal == AnimalType.FOX || animal == AnimalType.CAPYBARA) Color.parseColor("#2B211D") else v.c4
            val nx = if (animal == AnimalType.DOG || animal == AnimalType.FOX || animal == AnimalType.CAPYBARA) hx + 14f else hx + 5f
            canvas.drawOval(RectF((nx - 2.3f) * u, (hy + 2.5f) * u, (nx + 2.3f) * u, (hy + 5.8f) * u), fill)
        }

        if (animal == AnimalType.CAT || animal == AnimalType.FOX || animal == AnimalType.BUNNY || animal == AnimalType.HAMSTER) {
            stroke.color = Color.argb(120, 40, 35, 45); stroke.strokeWidth = 1.1f * u
            canvas.drawLine((hx - 11f) * u, (hy + 4f) * u, (hx - 19f) * u, (hy + 2f) * u, stroke)
            canvas.drawLine((hx - 11f) * u, (hy + 7f) * u, (hx - 19f) * u, (hy + 8f) * u, stroke)
            canvas.drawLine((hx + 14f) * u, (hy + 4f) * u, (hx + 21f) * u, (hy + 2f) * u, stroke)
            canvas.drawLine((hx + 14f) * u, (hy + 7f) * u, (hx + 21f) * u, (hy + 8f) * u, stroke)
        }

        if (animal == AnimalType.CAPYBARA) drawYuzuOrange(canvas, u, hx - 2f, hy - 14.5f)
        drawHeadwearTop(canvas, u, hw, hx, hy)
    }

    private fun drawHeadwearTop(canvas: Canvas, u: Float, hw: PetHeadwear, hx: Float, hy: Float) {
        when (hw) {
            PetHeadwear.CROWN -> {
                fill.color = Color.parseColor("#FFD23F")
                path.reset()
                path.moveTo((hx - 7f) * u, (hy - 15f) * u)
                path.lineTo((hx - 8f) * u, (hy - 24f) * u)
                path.lineTo((hx - 3f) * u, (hy - 19f) * u)
                path.lineTo(hx * u, (hy - 26f) * u)
                path.lineTo((hx + 3f) * u, (hy - 19f) * u)
                path.lineTo((hx + 8f) * u, (hy - 24f) * u)
                path.lineTo((hx + 7f) * u, (hy - 15f) * u)
                path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
            }
            PetHeadwear.SAKURA -> {
                val cx = hx - 10f; val cy = hy - 11f
                fill.color = Color.parseColor("#FF85A1")
                for (i in 0 until 5) {
                    val a = i * (Math.PI * 2.0 / 5.0)
                    canvas.drawCircle((cx + cos(a).toFloat() * 3.5f) * u, (cy + sin(a).toFloat() * 3.5f) * u, 2.4f * u, fill)
                }
                fill.color = Color.parseColor("#FFD23F")
                canvas.drawCircle(cx * u, cy * u, 1.8f * u, fill)
            }
            PetHeadwear.WITCH_HAT -> {
                fill.color = Color.parseColor("#3B1C63")
                canvas.drawOval(RectF((hx - 15f) * u, (hy - 17f) * u, (hx + 15f) * u, (hy - 11f) * u), fill)
                path.reset()
                path.moveTo((hx - 9f) * u, (hy - 14f) * u); path.lineTo((hx - 2f) * u, (hy - 32f) * u); path.lineTo((hx + 9f) * u, (hy - 14f) * u); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
                fill.color = Color.parseColor("#F59E0B")
                rect.set((hx - 7.5f) * u, (hy - 18f) * u, (hx + 7.5f) * u, (hy - 15f) * u)
                canvas.drawRect(rect, fill)
            }
            PetHeadwear.HEADPHONES -> {
                stroke.color = Color.parseColor("#181820"); stroke.strokeWidth = 3f * u
                canvas.drawArc(RectF((hx - 16f) * u, (hy - 18f) * u, (hx + 16f) * u, (hy + 12f) * u), 190f, 160f, false, stroke)
                fill.color = Color.parseColor("#E5484D")
                canvas.drawRoundRect(RectF((hx - 19f) * u, (hy - 6f) * u, (hx - 13f) * u, (hy + 5f) * u), 3f * u, 3f * u, fill)
                canvas.drawRoundRect(RectF((hx + 13f) * u, (hy - 6f) * u, (hx + 19f) * u, (hy + 5f) * u), 3f * u, 3f * u, fill)
            }
            else -> {}
        }
    }

    private fun drawYuzuOrange(canvas: Canvas, u: Float, cx: Float, cy: Float) {
        fill.color = Color.parseColor("#FF9F1C")
        canvas.drawCircle(cx * u, (cy - 3.5f) * u, 5.2f * u, fill)
        canvas.drawCircle(cx * u, (cy - 3.5f) * u, 5.2f * u, outline)
        fill.color = Color.parseColor("#38B000")
        canvas.drawOval(RectF((cx + 1f) * u, (cy - 11f) * u, (cx + 7f) * u, (cy - 7f) * u), fill)
    }

    fun drawPetHouse(canvas: Canvas, style: HouseStyle, sizePx: Float, animTime: Float, occupants: Int, isHovered: Boolean) {
        val u = sizePx / 100f
        outline.strokeWidth = 2.4f * u

        // Ground shadow
        fill.color = Color.argb(60, 0, 0, 0)
        canvas.drawOval(RectF(8f * u, 87f * u, 92f * u, 96f * u), fill)

        // Chimney smoke puffs (more when occupied!)
        val puffCount = if (occupants > 0) 3 else 1
        for (i in 0 until puffCount) {
            val phase = (animTime * 0.55f + i * 0.33f) % 1f
            val py = (22f - phase * 18f) * u
            val px = (72f + sin(phase * 6f) * 4f) * u
            val alpha = ((1f - phase) * 140).toInt().coerceIn(0, 255)
            fill.color = Color.argb(alpha, 235, 240, 250)
            canvas.drawCircle(px, py, (3f + phase * 4.5f) * u, fill)
        }

        when (style) {
            HouseStyle.MINKA -> {
                // Chimney
                fill.color = Color.parseColor("#4A4458")
                canvas.drawRect(RectF(66f * u, 20f * u, 76f * u, 42f * u), fill)
                // Walls
                fill.color = Color.parseColor("#EFE6D5")
                rect.set(18f * u, 44f * u, 82f * u, 90f * u)
                canvas.drawRoundRect(rect, 5f * u, 5f * u, fill); canvas.drawRoundRect(rect, 5f * u, 5f * u, outline)
                // Curved Japanese tiled roof
                fill.color = if (isHovered) Color.parseColor("#E5484D") else Color.parseColor("#2A2D3B")
                path.reset()
                path.moveTo(6f * u, 48f * u); path.quadTo(50f * u, 28f * u, 50f * u, 18f * u)
                path.quadTo(50f * u, 28f * u, 94f * u, 48f * u); path.lineTo(84f * u, 52f * u); path.lineTo(16f * u, 52f * u); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
            }
            HouseStyle.CABIN -> {
                fill.color = Color.parseColor("#7C4A2D")
                canvas.drawRect(RectF(65f * u, 22f * u, 75f * u, 42f * u), fill)
                fill.color = Color.parseColor("#B87A4B")
                rect.set(18f * u, 45f * u, 82f * u, 90f * u)
                canvas.drawRoundRect(rect, 6f * u, 6f * u, fill); canvas.drawRoundRect(rect, 6f * u, 6f * u, outline)
                fill.color = if (isHovered) Color.parseColor("#D97706") else Color.parseColor("#6E3226")
                path.reset()
                path.moveTo(10f * u, 48f * u); path.lineTo(50f * u, 18f * u); path.lineTo(90f * u, 48f * u); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
            }
            HouseStyle.CYBER_POD -> {
                fill.color = Color.parseColor("#141824")
                rect.set(14f * u, 24f * u, 86f * u, 90f * u)
                canvas.drawRoundRect(rect, 34f * u, 34f * u, fill)
                stroke.color = Color.parseColor("#3CE6B8"); stroke.strokeWidth = 2.6f * u
                canvas.drawRoundRect(rect, 34f * u, 34f * u, stroke)
            }
        }

        // Doorway
        fill.color = if (occupants > 0) Color.parseColor("#1E1A24") else Color.parseColor("#2B2533")
        rect.set(27f * u, 57f * u, 51f * u, 90f * u)
        canvas.drawRoundRect(rect, 12f * u, 12f * u, fill); canvas.drawRoundRect(rect, 12f * u, 12f * u, outline)

        // Glowing warm window when occupied or hovered!
        fill.color = if (occupants > 0 || isHovered) Color.parseColor("#FBBF24") else Color.parseColor("#3B3F54")
        rect.set(57f * u, 58f * u, 74f * u, 74f * u)
        canvas.drawRoundRect(rect, 4f * u, 4f * u, fill); canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)

        // Tiny occupant badge on roof if pets are inside
        if (occupants > 0) {
            fill.color = Color.parseColor("#E5484D")
            canvas.drawCircle(78f * u, 26f * u, 9f * u, fill)
            textPaint.color = Color.WHITE
            textPaint.textSize = 11f * u
            canvas.drawText("$occupants", 78f * u, 30f * u, textPaint)
        }
    }

    fun drawToy(canvas: Canvas, toy: ToyType, sizePx: Float, rotationDeg: Float) {
        val u = sizePx / 100f
        outline.strokeWidth = 3f * u
        canvas.save()
        canvas.rotate(rotationDeg, sizePx * 0.5f, sizePx * 0.5f)
        when (toy) {
            ToyType.LASER -> {
                fill.color = Color.argb(80, 255, 45, 75)
                canvas.drawCircle(50f * u, 50f * u, 32f * u, fill)
                fill.color = Color.parseColor("#FF2A4B")
                canvas.drawCircle(50f * u, 50f * u, 17f * u, fill)
                fill.color = Color.WHITE
                canvas.drawCircle(50f * u, 50f * u, 7f * u, fill)
            }
            ToyType.YARN -> {
                fill.color = Color.parseColor("#FF5C8A")
                canvas.drawCircle(50f * u, 50f * u, 32f * u, fill); canvas.drawCircle(50f * u, 50f * u, 32f * u, outline)
                stroke.color = Color.parseColor("#FFC2D4"); stroke.strokeWidth = 4f * u
                canvas.drawArc(RectF(26f * u, 26f * u, 74f * u, 74f * u), 20f, 130f, false, stroke)
                canvas.drawArc(RectF(26f * u, 26f * u, 74f * u, 74f * u), 190f, 120f, false, stroke)
            }
            ToyType.FISH -> {
                fill.color = Color.parseColor("#38BDF8")
                canvas.drawOval(RectF(26f * u, 32f * u, 84f * u, 68f * u), fill); canvas.drawOval(RectF(26f * u, 32f * u, 84f * u, 68f * u), outline)
                path.reset(); path.moveTo(28f * u, 50f * u); path.lineTo(12f * u, 34f * u); path.lineTo(12f * u, 66f * u); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
                fill.color = Color.WHITE; canvas.drawCircle(68f * u, 46f * u, 4f * u, fill)
            }
            ToyType.BONE -> {
                fill.color = Color.parseColor("#FFF8E8")
                rect.set(25f * u, 40f * u, 75f * u, 60f * u); canvas.drawRoundRect(rect, 8f * u, 8f * u, fill)
                canvas.drawCircle(24f * u, 38f * u, 11f * u, fill); canvas.drawCircle(24f * u, 62f * u, 11f * u, fill)
                canvas.drawCircle(76f * u, 38f * u, 11f * u, fill); canvas.drawCircle(76f * u, 62f * u, 11f * u, fill)
            }
            ToyType.CARROT -> {
                fill.color = Color.parseColor("#FF7B00")
                path.reset(); path.moveTo(22f * u, 78f * u); path.lineTo(62f * u, 26f * u); path.lineTo(76f * u, 40f * u); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
                fill.color = Color.parseColor("#38B000"); canvas.drawCircle(74f * u, 24f * u, 10f * u, fill)
            }
            ToyType.BERRY -> {
                fill.color = Color.parseColor("#EF233C")
                canvas.drawOval(RectF(24f * u, 28f * u, 76f * u, 84f * u), fill); canvas.drawOval(RectF(24f * u, 28f * u, 76f * u, 84f * u), outline)
                fill.color = Color.parseColor("#38B000"); canvas.drawOval(RectF(34f * u, 18f * u, 66f * u, 34f * u), fill)
            }
            ToyType.YUZU -> drawYuzuOrange(canvas, u * 4.5f, 11f, 15f)
        }
        canvas.restore()
    }

    fun drawHeart(canvas: Canvas, cx: Float, cy: Float, s: Float, alpha: Int) {
        fill.color = Color.argb(alpha, 235, 75, 125)
        path.reset()
        path.moveTo(cx, cy + s * 0.45f)
        path.cubicTo(cx - s * 1.15f, cy - s * 0.4f, cx - s * 0.55f, cy - s * 1.25f, cx, cy - s * 0.45f)
        path.cubicTo(cx + s * 0.55f, cy - s * 1.25f, cx + s * 1.15f, cy - s * 0.4f, cx, cy + s * 0.45f)
        canvas.drawPath(path, fill)
    }

    fun drawStar(canvas: Canvas, cx: Float, cy: Float, s: Float, alpha: Int) {
        fill.color = Color.argb(alpha, 255, 210, 63)
        canvas.drawCircle(cx, cy, s * 0.45f, fill)
    }

    fun drawZzz(canvas: Canvas, cx: Float, cy: Float, s: Float, alpha: Int) {
        textPaint.color = Color.argb(alpha, 135, 195, 255)
        textPaint.textSize = s * 1.8f
        canvas.drawText("z", cx, cy, textPaint)
    }
}
