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
    DANCE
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
        accessory: PetAccessory,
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
        outline.strokeWidth = 2.1f * u

        canvas.save()
        if (rotationDeg != 0f) canvas.rotate(rotationDeg, sizePx * 0.5f, sizePx * 0.5f)
        if (flipVertical) canvas.scale(1f, -1f, sizePx * 0.5f, sizePx * 0.5f)
        if (!facingRight) canvas.scale(-1f, 1f, sizePx * 0.5f, sizePx * 0.5f)

        when (pose) {
            PetPose.SLEEP -> drawSleeping(canvas, u, animal, variant, accessory, animTime)
            PetPose.SIT -> drawSitting(canvas, u, animal, variant, accessory, animTime, lookX, lookY, isBlinking)
            else -> drawActive(canvas, u, animal, variant, accessory, pose, animTime, lookX, lookY, isBlinking)
        }

        canvas.restore()
    }

    private fun drawActive(
        canvas: Canvas,
        u: Float,
        animal: AnimalType,
        v: PetVariant,
        acc: PetAccessory,
        pose: PetPose,
        t: Float,
        lookX: Float,
        lookY: Float,
        isBlinking: Boolean
    ) {
        val walkSpeed = if (pose == PetPose.DANCE) 14f else 10.5f
        val isMoving = pose == PetPose.WALK || pose == PetPose.CLIMB || pose == PetPose.DANCE
        val bob = if (isMoving) abs(sin(t * walkSpeed)) * 2.3f else if (pose == PetPose.JUMP) -3f else 0f
        val leg = when (pose) {
            PetPose.JUMP -> 6.5f
            PetPose.CLIMB -> sin(t * 11f) * 6.5f
            PetPose.WALK, PetPose.DANCE -> sin(t * walkSpeed) * 6.8f
            else -> 0f
        }

        // 1. Tail behind body
        drawTail(canvas, u, animal, v, 27f, 64f - bob, t, pose == PetPose.HAPPY || pose == PetPose.DANCE)

        // 2. Far-side legs
        fill.color = v.c2
        drawPawLeg(canvas, u, 33f - leg * 0.85f, 70f - bob, 7.2f, 17f, v.c3, animal == AnimalType.DUCK || animal == AnimalType.PENGUIN, v.c4)
        drawPawLeg(canvas, u, 57f + leg * 0.85f, 70f - bob, 7.2f, 17f, v.c3, animal == AnimalType.DUCK || animal == AnimalType.PENGUIN, v.c4)

        // 3. Body
        val bodyLeft = if (animal == AnimalType.PENGUIN || animal == AnimalType.DUCK) 30f else 26f
        val bodyTop = if (animal == AnimalType.CAPYBARA) 50f else 52f
        val bodyRight = 68f
        val bodyBottom = 77f
        fill.color = v.c1
        rect.set(bodyLeft * u, (bodyTop - bob) * u, bodyRight * u, (bodyBottom - bob) * u)
        canvas.drawRoundRect(rect, 14f * u, 14f * u, fill)
        canvas.drawRoundRect(rect, 14f * u, 14f * u, outline)

        // Coat patches / wings / belly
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

        // 4. Near-side legs
        fill.color = v.c1
        drawPawLeg(canvas, u, 36f + leg, 71f - bob, 7.6f, 17.5f, v.c3, animal == AnimalType.DUCK || animal == AnimalType.PENGUIN, v.c4)
        drawPawLeg(canvas, u, 54f - leg, 71f - bob, 7.6f, 17.5f, v.c3, animal == AnimalType.DUCK || animal == AnimalType.PENGUIN, v.c4)

        // 5. Head & Accessory
        val hx = if (animal == AnimalType.CAPYBARA) 62f else 63f
        val hy = 44f - bob
        drawHead(canvas, u, animal, v, acc, hx, hy, pose == PetPose.HAPPY || pose == PetPose.DANCE, t, lookX, lookY, isBlinking)
    }

    private fun drawSitting(
        canvas: Canvas,
        u: Float,
        animal: AnimalType,
        v: PetVariant,
        acc: PetAccessory,
        t: Float,
        lookX: Float,
        lookY: Float,
        isBlinking: Boolean
    ) {
        val breathe = sin(t * 2.5f) * 0.9f
        drawTail(canvas, u, animal, v, 31f, 75f, t, false)

        fill.color = v.c1
        rect.set(30f * u, (49f + breathe * 0.4f) * u, 68f * u, 86f * u)
        canvas.drawRoundRect(rect, 18f * u, 18f * u, fill)
        canvas.drawRoundRect(rect, 18f * u, 18f * u, outline)

        fill.color = v.c3
        rect.set(45f * u, 57f * u, 66f * u, 84f * u)
        canvas.drawRoundRect(rect, 11f * u, 11f * u, fill)

        // Tucked front paws
        fill.color = if (animal == AnimalType.DUCK || animal == AnimalType.PENGUIN) v.c4 else v.c3
        rect.set(47f * u, 77f * u, 54.5f * u, 88f * u)
        canvas.drawRoundRect(rect, 4f * u, 4f * u, fill)
        canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)
        rect.set(56.5f * u, 77f * u, 64f * u, 88f * u)
        canvas.drawRoundRect(rect, 4f * u, 4f * u, fill)
        canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)

        drawHead(canvas, u, animal, v, acc, 56f, 40f + breathe * 0.5f, false, t, lookX, lookY, isBlinking)
    }

    private fun drawSleeping(
        canvas: Canvas,
        u: Float,
        animal: AnimalType,
        v: PetVariant,
        acc: PetAccessory,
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

        // Curled tail
        stroke.color = v.c2
        stroke.strokeWidth = 6f * u
        path.reset()
        path.moveTo(27f * u, 78f * u)
        path.quadTo(44f * u, 92f * u, 65f * u, 84f * u)
        canvas.drawPath(path, stroke)

        val hx = 63f
        val hy = 61f - breathe * 0.6f
        drawEars(canvas, u, animal, v, hx, hy, 0f)

        fill.color = v.c1
        canvas.drawCircle(hx * u, hy * u, 14.5f * u, fill)
        canvas.drawCircle(hx * u, hy * u, 14.5f * u, outline)

        if (animal == AnimalType.CAPYBARA) drawYuzuOrange(canvas, u, hx - 2f, hy - 14.5f)
        if (acc == PetAccessory.CROWN) drawCrown(canvas, u, hx, hy - 15f)
        if (acc == PetAccessory.SAKURA) drawSakura(canvas, u, hx - 9f, hy - 11f)

        stroke.color = Color.parseColor("#241B18")
        stroke.strokeWidth = 2.1f * u
        canvas.drawArc(RectF((hx - 2f) * u, (hy - 1f) * u, (hx + 4f) * u, (hy + 4f) * u), 15f, 150f, false, stroke)
        canvas.drawArc(RectF((hx + 6f) * u, (hy - 1f) * u, (hx + 12f) * u, (hy + 4f) * u), 15f, 150f, false, stroke)
    }

    private fun drawTail(canvas: Canvas, u: Float, animal: AnimalType, v: PetVariant, bx: Float, by: Float, t: Float, excited: Boolean) {
        val wag = sin(t * (if (excited) 13f else 5.5f)) * 7f
        when (animal) {
            AnimalType.BUNNY -> {
                fill.color = v.c3
                canvas.drawCircle((bx - 2f) * u, (by + 4f) * u, 5.5f * u, fill)
                canvas.drawCircle((bx - 2f) * u, (by + 4f) * u, 5.5f * u, outline)
            }
            AnimalType.CAPYBARA, AnimalType.PENGUIN -> {
                // Tiny stub tail
                fill.color = v.c2
                canvas.drawCircle((bx - 1f) * u, (by + 5f) * u, 3.5f * u, fill)
            }
            AnimalType.FOX, AnimalType.RED_PANDA -> {
                // Extra lush bushy tail with cream tip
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
                // Curled Shiba tail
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

    private fun drawPawLeg(canvas: Canvas, u: Float, x: Float, y: Float, w: Float, h: Float, pawCol: Int, isWebbed: Boolean, webCol: Int) {
        rect.set(x * u, y * u, (x + w) * u, (y + h) * u)
        canvas.drawRoundRect(rect, 4f * u, 4f * u, fill)
        canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)
        fill.color = if (isWebbed) webCol else pawCol
        canvas.drawOval(RectF((x - 0.5f) * u, (y + h - 5f) * u, (x + w + 2.2f) * u, (y + h + 0.5f) * u), fill)
    }

    private fun drawEars(canvas: Canvas, u: Float, animal: AnimalType, v: PetVariant, hx: Float, hy: Float, perk: Float) {
        when (animal) {
            AnimalType.BUNNY -> {
                fill.color = v.c1
                val leftR = RectF((hx - 12f) * u, (hy - 36f - perk) * u, (hx - 4f) * u, (hy - 10f) * u)
                val rightR = RectF((hx + 3f) * u, (hy - 37f - perk) * u, (hx + 11f) * u, (hy - 10f) * u)
                canvas.drawRoundRect(leftR, 4f * u, 4f * u, fill); canvas.drawRoundRect(leftR, 4f * u, 4f * u, outline)
                canvas.drawRoundRect(rightR, 4f * u, 4f * u, fill); canvas.drawRoundRect(rightR, 4f * u, 4f * u, outline)
                fill.color = v.c4
                canvas.drawRoundRect(RectF((hx - 10f) * u, (hy - 33f - perk) * u, (hx - 6f) * u, (hy - 14f) * u), 2f * u, 2f * u, fill)
                canvas.drawRoundRect(RectF((hx + 5f) * u, (hy - 34f - perk) * u, (hx + 9f) * u, (hy - 14f) * u), 2f * u, 2f * u, fill)
            }
            AnimalType.RED_PANDA, AnimalType.CAPYBARA -> {
                val r = if (animal == AnimalType.CAPYBARA) 4.2f else 5.5f
                fill.color = if (animal == AnimalType.RED_PANDA) v.c2 else v.c1
                canvas.drawCircle((hx - 11f) * u, (hy - 12f - perk * 0.4f) * u, r * u, fill)
                canvas.drawCircle((hx - 11f) * u, (hy - 12f - perk * 0.4f) * u, r * u, outline)
                canvas.drawCircle((hx + 10f) * u, (hy - 12f - perk * 0.4f) * u, r * u, fill)
                canvas.drawCircle((hx + 10f) * u, (hy - 12f - perk * 0.4f) * u, r * u, outline)
            }
            AnimalType.DUCK, AnimalType.PENGUIN -> {
                // Cute head tuft feather
                fill.color = v.c1
                path.reset()
                path.moveTo((hx - 2f) * u, (hy - 14f) * u)
                path.quadTo((hx - 6f) * u, (hy - 22f) * u, (hx + 2f) * u, (hy - 18f) * u)
                path.close()
                canvas.drawPath(path, fill)
                canvas.drawPath(path, outline)
            }
            else -> {
                val earTop = hy - (if (animal == AnimalType.FOX) 26f else 23f) - perk
                fill.color = if (animal == AnimalType.FOX || animal == AnimalType.SIAMESE.defaultVariant.let { v == PetVariant.SIAMESE }) v.c2 else v.c1
                path.reset()
                path.moveTo((hx - 14f) * u, (hy - 6f) * u)
                path.lineTo((hx - 15f) * u, earTop * u)
                path.lineTo((hx - 3f) * u, (hy - 13f) * u)
                path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)

                path.reset()
                path.moveTo((hx + 3f) * u, (hy - 13f) * u)
                path.lineTo((hx + 13f) * u, earTop * u)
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
                path.lineTo((hx + 11f) * u, (earTop + 4.5f) * u)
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
        acc: PetAccessory,
        hx: Float,
        hy: Float,
        isHappy: Boolean,
        t: Float,
        lookX: Float,
        lookY: Float,
        isBlinking: Boolean
    ) {
        // Collar / Scarf around neck BEFORE head
        if (acc == PetAccessory.BELL_COLLAR) {
            fill.color = Color.parseColor("#E5484D")
            rect.set((hx - 12f) * u, (hy + 12f) * u, (hx + 11f) * u, (hy + 16.5f) * u)
            canvas.drawRoundRect(rect, 3f * u, 3f * u, fill)
            fill.color = Color.parseColor("#FFD23F")
            canvas.drawCircle((hx + 6f) * u, (hy + 17.5f) * u, 3.2f * u, fill)
            canvas.drawCircle((hx + 6f) * u, (hy + 17.5f) * u, 3.2f * u, outline)
        } else if (acc == PetAccessory.SCARF) {
            fill.color = Color.parseColor("#E5484D")
            rect.set((hx - 14f) * u, (hy + 11f) * u, (hx + 13f) * u, (hy + 17.5f) * u)
            canvas.drawRoundRect(rect, 4f * u, 4f * u, fill)
            canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)
            rect.set((hx - 11f) * u, (hy + 16f) * u, (hx - 4f) * u, (hy + 26f) * u)
            canvas.drawRoundRect(rect, 3f * u, 3f * u, fill)
            canvas.drawRoundRect(rect, 3f * u, 3f * u, outline)
        }

        val perk = if (isHappy) 2.5f else 0f
        drawEars(canvas, u, animal, v, hx, hy, perk)

        // Head shape
        fill.color = v.c1
        val headW = if (animal == AnimalType.CAPYBARA) 19f else 17f
        val headH = if (animal == AnimalType.CAPYBARA) 14f else 15f
        rect.set((hx - headW) * u, (hy - headH) * u, (hx + headW) * u, (hy + headH) * u)
        canvas.drawRoundRect(rect, 15f * u, 14f * u, fill)
        canvas.drawRoundRect(rect, 15f * u, 14f * u, outline)

        // Special face markings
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
            else -> {}
        }

        // Snout / Cheeks
        if (animal == AnimalType.DOG || animal == AnimalType.FOX || animal == AnimalType.CAPYBARA) {
            fill.color = v.c3
            rect.set((hx - 1f) * u, (hy + 1f) * u, (hx + 19f) * u, (hy + 12f) * u)
            canvas.drawRoundRect(rect, 6f * u, 6f * u, fill)
        } else if (animal != AnimalType.DUCK && animal != AnimalType.PENGUIN) {
            fill.color = v.c3
            canvas.drawCircle((hx + 1.5f) * u, (hy + 7f) * u, 4.4f * u, fill)
            canvas.drawCircle((hx + 8.5f) * u, (hy + 7f) * u, 4.4f * u, fill)
        }

        // Blush
        fill.color = Color.argb(if (isHappy) 170 else 95, 255, 118, 150)
        canvas.drawOval(RectF((hx - 10f) * u, (hy + 3f) * u, (hx - 4f) * u, (hy + 7f) * u), fill)
        canvas.drawOval(RectF((hx + 11f) * u, (hy + 3f) * u, (hx + 16f) * u, (hy + 7f) * u), fill)

        // Eyes
        val e1x = hx - 2.5f
        val e2x = hx + 9.5f
        val ey = hy - 1.5f
        if (acc == PetAccessory.SHADES) {
            fill.color = Color.parseColor("#111118")
            rect.set((e1x - 5f) * u, (ey - 4f) * u, (e1x + 4.5f) * u, (ey + 4f) * u)
            canvas.drawRoundRect(rect, 2f * u, 2f * u, fill)
            rect.set((e2x - 4.5f) * u, (ey - 4f) * u, (e2x + 5f) * u, (ey + 4f) * u)
            canvas.drawRoundRect(rect, 2f * u, 2f * u, fill)
            stroke.color = Color.parseColor("#111118")
            stroke.strokeWidth = 2f * u
            canvas.drawLine((e1x + 4f) * u, (ey - 2f) * u, (e2x - 4f) * u, (ey - 2f) * u, stroke)
        } else if (isHappy) {
            stroke.color = Color.parseColor("#241B17")
            stroke.strokeWidth = 2.4f * u
            canvas.drawArc(RectF((e1x - 3.8f) * u, (ey - 2.5f) * u, (e1x + 3.8f) * u, (ey + 3.5f) * u), 195f, 150f, false, stroke)
            canvas.drawArc(RectF((e2x - 3.8f) * u, (ey - 2.5f) * u, (e2x + 3.8f) * u, (ey + 3.5f) * u), 195f, 150f, false, stroke)
        } else if (isBlinking || animal == AnimalType.CAPYBARA) {
            stroke.color = Color.parseColor("#241B17")
            stroke.strokeWidth = 2.2f * u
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

        // Nose or Beak
        if (animal == AnimalType.DUCK || animal == AnimalType.PENGUIN) {
            fill.color = Color.parseColor("#FF9F1C")
            rect.set((hx + 7f) * u, (hy + 2f) * u, (hx + 20f) * u, (hy + 8f) * u)
            canvas.drawRoundRect(rect, 4f * u, 4f * u, fill)
            canvas.drawRoundRect(rect, 4f * u, 4f * u, outline)
        } else {
            fill.color = if (animal == AnimalType.DOG || animal == AnimalType.FOX || animal == AnimalType.CAPYBARA) Color.parseColor("#2B211D") else v.c4
            val nx = if (animal == AnimalType.DOG || animal == AnimalType.FOX || animal == AnimalType.CAPYBARA) hx + 14f else hx + 5f
            canvas.drawOval(RectF((nx - 2.3f) * u, (hy + 2.5f) * u, (nx + 2.3f) * u, (hy + 5.8f) * u), fill)
        }

        // Whiskers for Cat/Fox/Bunny
        if (animal == AnimalType.CAT || animal == AnimalType.FOX || animal == AnimalType.BUNNY) {
            stroke.color = Color.argb(120, 40, 35, 45)
            stroke.strokeWidth = 1.1f * u
            canvas.drawLine((hx - 11f) * u, (hy + 4f) * u, (hx - 19f) * u, (hy + 2f) * u, stroke)
            canvas.drawLine((hx - 11f) * u, (hy + 7f) * u, (hx - 19f) * u, (hy + 8f) * u, stroke)
            canvas.drawLine((hx + 14f) * u, (hy + 4f) * u, (hx + 21f) * u, (hy + 2f) * u, stroke)
            canvas.drawLine((hx + 14f) * u, (hy + 7f) * u, (hx + 21f) * u, (hy + 8f) * u, stroke)
        }

        // Capybara's signature Yuzu orange on head!
        if (animal == AnimalType.CAPYBARA) {
            drawYuzuOrange(canvas, u, hx - 2f, hy - 14.5f)
        }

        // Hats / Accessories on top of head
        if (acc == PetAccessory.CROWN) drawCrown(canvas, u, hx, hy - 15f)
        if (acc == PetAccessory.SAKURA) drawSakura(canvas, u, hx - 10f, hy - 11f)
    }

    private fun drawYuzuOrange(canvas: Canvas, u: Float, cx: Float, cy: Float) {
        fill.color = Color.parseColor("#FF9F1C")
        canvas.drawCircle(cx * u, (cy - 3.5f) * u, 5.2f * u, fill)
        canvas.drawCircle(cx * u, (cy - 3.5f) * u, 5.2f * u, outline)
        fill.color = Color.parseColor("#38B000")
        canvas.drawOval(RectF((cx + 1f) * u, (cy - 11f) * u, (cx + 7f) * u, (cy - 7f) * u), fill)
    }

    private fun drawCrown(canvas: Canvas, u: Float, cx: Float, cy: Float) {
        fill.color = Color.parseColor("#FFD23F")
        path.reset()
        path.moveTo((cx - 7f) * u, cy * u)
        path.lineTo((cx - 8f) * u, (cy - 9f) * u)
        path.lineTo((cx - 3f) * u, (cy - 4f) * u)
        path.lineTo(cx * u, (cy - 11f) * u)
        path.lineTo((cx + 3f) * u, (cy - 4f) * u)
        path.lineTo((cx + 8f) * u, (cy - 9f) * u)
        path.lineTo((cx + 7f) * u, cy * u)
        path.close()
        canvas.drawPath(path, fill)
        canvas.drawPath(path, outline)
    }

    private fun drawSakura(canvas: Canvas, u: Float, cx: Float, cy: Float) {
        fill.color = Color.parseColor("#FF85A1")
        for (i in 0 until 5) {
            val a = i * (Math.PI * 2.0 / 5.0)
            canvas.drawCircle((cx + cos(a).toFloat() * 3.5f) * u, (cy + sin(a).toFloat() * 3.5f) * u, 2.4f * u, fill)
        }
        fill.color = Color.parseColor("#FFD23F")
        canvas.drawCircle(cx * u, cy * u, 1.8f * u, fill)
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
                canvas.drawCircle(50f * u, 50f * u, 32f * u, fill)
                canvas.drawCircle(50f * u, 50f * u, 32f * u, outline)
                stroke.color = Color.parseColor("#FFC2D4")
                stroke.strokeWidth = 4f * u
                canvas.drawArc(RectF(26f * u, 26f * u, 74f * u, 74f * u), 20f, 130f, false, stroke)
                canvas.drawArc(RectF(26f * u, 26f * u, 74f * u, 74f * u), 190f, 120f, false, stroke)
            }
            ToyType.FISH -> {
                fill.color = Color.parseColor("#38BDF8")
                canvas.drawOval(RectF(26f * u, 32f * u, 84f * u, 68f * u), fill)
                canvas.drawOval(RectF(26f * u, 32f * u, 84f * u, 68f * u), outline)
                path.reset()
                path.moveTo(28f * u, 50f * u); path.lineTo(12f * u, 34f * u); path.lineTo(12f * u, 66f * u); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
                fill.color = Color.WHITE
                canvas.drawCircle(68f * u, 46f * u, 4f * u, fill)
            }
            ToyType.BONE -> {
                fill.color = Color.parseColor("#FFF8E8")
                rect.set(25f * u, 40f * u, 75f * u, 60f * u)
                canvas.drawRoundRect(rect, 8f * u, 8f * u, fill)
                canvas.drawCircle(24f * u, 38f * u, 11f * u, fill); canvas.drawCircle(24f * u, 62f * u, 11f * u, fill)
                canvas.drawCircle(76f * u, 38f * u, 11f * u, fill); canvas.drawCircle(76f * u, 62f * u, 11f * u, fill)
            }
            ToyType.CARROT -> {
                fill.color = Color.parseColor("#FF7B00")
                path.reset()
                path.moveTo(22f * u, 78f * u); path.lineTo(62f * u, 26f * u); path.lineTo(76f * u, 40f * u); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, outline)
                fill.color = Color.parseColor("#38B000")
                canvas.drawCircle(74f * u, 24f * u, 10f * u, fill)
            }
            ToyType.BERRY -> {
                fill.color = Color.parseColor("#EF233C")
                canvas.drawOval(RectF(24f * u, 28f * u, 76f * u, 84f * u), fill)
                canvas.drawOval(RectF(24f * u, 28f * u, 76f * u, 84f * u), outline)
                fill.color = Color.parseColor("#38B000")
                canvas.drawOval(RectF(34f * u, 18f * u, 66f * u, 34f * u), fill)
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
