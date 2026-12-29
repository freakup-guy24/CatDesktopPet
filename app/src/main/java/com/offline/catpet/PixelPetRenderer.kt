package com.offline.catpet

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF

object PixelPetRenderer {

    private enum class PxPose { WALK_1, WALK_2, SIT, SLEEP, JUMP, HAPPY, CLIMB_1, CLIMB_2 }
    private data class Key(val animal: AnimalType, val variant: PetVariant, val pose: PxPose)

    private val cache = HashMap<Key, Bitmap>()
    private val outlineCol = Color.parseColor("#181520")
    private val pixelPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val accentPaint = Paint().apply { isAntiAlias = false }
    private val src = Rect(0, 0, 16, 16)
    private val dst = RectF()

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
        rotationDeg: Float = 0f,
        flipVertical: Boolean = false
    ) {
        val pxPose = when (pose) {
            PetPose.HAPPY, PetPose.WAVE -> PxPose.HAPPY
            PetPose.SLEEP -> PxPose.SLEEP
            PetPose.SIT, PetPose.GROOM -> PxPose.SIT
            PetPose.JUMP, PetPose.POUNCE -> PxPose.JUMP
            PetPose.CLIMB -> if ((animTime * 6f).toInt() % 2 == 0) PxPose.CLIMB_1 else PxPose.CLIMB_2
            else -> if ((animTime * 7f).toInt() % 2 == 0) PxPose.WALK_1 else PxPose.WALK_2
        }

        val bmp = cache.getOrPut(Key(animal, variant, pxPose)) { buildBitmap(animal, variant, pxPose) }
        canvas.save()
        if (rotationDeg != 0f) canvas.rotate(rotationDeg, sizePx * 0.5f, sizePx * 0.5f)
        if (flipVertical) canvas.scale(1f, -1f, sizePx * 0.5f, sizePx * 0.5f)
        if (!facingRight) canvas.scale(-1f, 1f, sizePx * 0.5f, sizePx * 0.5f)

        dst.set(0f, 0f, sizePx, sizePx)
        canvas.drawBitmap(bmp, src, dst, pixelPaint)

        // Crisp pixel outfit & headwear overlays
        val p = sizePx / 16f
        if (outfit != PetOutfit.NONE && pxPose != PxPose.CLIMB_1 && pxPose != PxPose.CLIMB_2) {
            accentPaint.color = when (outfit) {
                PetOutfit.HOODIE -> Color.parseColor("#E5484D")
                PetOutfit.OVERALLS -> Color.parseColor("#3B82F6")
                PetOutfit.WIZARD_CAPE -> Color.parseColor("#5B21B6")
                PetOutfit.RIBBON_VEST -> Color.parseColor("#181820")
                PetOutfit.SWEATER -> Color.parseColor("#10B981")
                PetOutfit.NINJA -> Color.parseColor("#E5484D")
                PetOutfit.NONE -> Color.TRANSPARENT
            }
            val topRow = if (pxPose == PxPose.SLEEP) 10f else 8.5f
            canvas.drawRect(3.5f * p, topRow * p, 10.5f * p, (topRow + 2.5f) * p, accentPaint)
        }
        when (headwear) {
            PetHeadwear.CROWN -> {
                accentPaint.color = Color.parseColor("#FFD23F")
                canvas.drawRect(8f * p, 0.5f * p, 12f * p, 2f * p, accentPaint)
            }
            PetHeadwear.WITCH_HAT -> {
                accentPaint.color = Color.parseColor("#3B1C63")
                canvas.drawRect(7f * p, 1f * p, 13f * p, 2.5f * p, accentPaint)
                canvas.drawRect(8.5f * p, 0f, 11.5f * p, 1.5f * p, accentPaint)
            }
            PetHeadwear.SHADES -> {
                if (pxPose != PxPose.SLEEP) {
                    accentPaint.color = Color.parseColor("#111118")
                    canvas.drawRect(7.5f * p, 5f * p, 13.5f * p, 6.8f * p, accentPaint)
                }
            }
            PetHeadwear.BELL_COLLAR, PetHeadwear.SCARF -> {
                accentPaint.color = Color.parseColor("#E5484D")
                canvas.drawRect(7f * p, 7f * p, 12f * p, 8.3f * p, accentPaint)
            }
            PetHeadwear.SAKURA -> {
                accentPaint.color = Color.parseColor("#FF85A1")
                canvas.drawRect(7.5f * p, 2.5f * p, 9.5f * p, 4.5f * p, accentPaint)
            }
            PetHeadwear.HEADPHONES -> {
                accentPaint.color = Color.parseColor("#E5484D")
                canvas.drawRect(6.5f * p, 4.5f * p, 8f * p, 7f * p, accentPaint)
                canvas.drawRect(12.5f * p, 4.5f * p, 14f * p, 7f * p, accentPaint)
            }
            PetHeadwear.NONE -> {}
        }

        canvas.restore()
    }

    private fun buildBitmap(animal: AnimalType, v: PetVariant, pose: PxPose): Bitmap {
        val grid = getGrid(animal, pose)
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        for (y in 0 until 16) {
            val row = grid.getOrElse(y) { "................" }
            for (x in 0 until 16) {
                val ch = row.getOrElse(x) { '.' }
                val col = when (ch) {
                    '.' -> Color.TRANSPARENT
                    'o' -> outlineCol
                    '1' -> v.c1
                    '2' -> v.c2
                    '3' -> v.c3
                    '4' -> v.c4
                    '5' -> v.c5
                    '6' -> Color.WHITE
                    '7' -> Color.parseColor("#FF9F1C")
                    '8' -> Color.parseColor("#38B000")
                    else -> Color.TRANSPARENT
                }
                if (col != Color.TRANSPARENT) bmp.setPixel(x, y, col)
            }
        }
        return bmp
    }

    private fun getGrid(animal: AnimalType, pose: PxPose): Array<String> = when (animal) {
        AnimalType.CAT, AnimalType.HAMSTER -> catLike(pose)
        AnimalType.DOG, AnimalType.FOX -> dogFoxLike(pose)
        AnimalType.BUNNY -> bunnyGrid(pose)
        AnimalType.DUCK, AnimalType.PENGUIN -> birdGrid(pose)
        AnimalType.CAPYBARA -> capyGrid(pose)
        AnimalType.AXOLOTL, AnimalType.FROG -> axoFrogGrid(pose, animal == AnimalType.AXOLOTL)
        AnimalType.RED_PANDA, AnimalType.DRAGON -> pandaDragonGrid(pose, animal == AnimalType.DRAGON)
    }

    private fun catLike(pose: PxPose): Array<String> = when (pose) {
        PxPose.WALK_1 -> arrayOf(
            "................",".......o....o...","......o1o..o1o..",".oo...o14oo41o..",
            "o11o..o111111o..","o1o...o161116o..",".o1o..o151415o..","..o1ooo133331o..",
            "..o122111331o...","..o121111111o...","..o11111111o....","...o1111111o....",
            "...o1o...o1o....","...o3o...o3o....","...ooo...ooo....","................"
        )
        PxPose.WALK_2 -> arrayOf(
            "................",".......o....o...","..oo..o1o..o1o..",".o11o.o14oo41o..",
            ".o1o..o111111o..","..o1o.o161116o..","..o1o.o151415o..","..o1ooo133331o..",
            "..o122111331o...","..o121111111o...","..o11111111o....","...o1111111o....",
            "..o1o.....o1o...","..o3o.....o3o...","..ooo.....ooo...","................"
        )
        PxPose.HAPPY -> arrayOf(
            "................",".......o....o...","..oo..o1o..o1o..",".o11o.o14oo41o..",
            ".o1o..o111111o..","..o1o.o1o111oo..","..o1o.o411414o..","..o1ooo133331o..",
            "..o122111331o...","..o111111111o...","...o1111111o....","...o1o...o1o....",
            "...o3o...o3o....","...ooo...ooo....","................","................"
        )
        PxPose.SIT -> arrayOf(
            "................","......o....o....",".....o1o..o1o...",".....o14oo41o...",
            ".....o111111o...",".....o161116o...",".....o151415o...","......o13331o...",
            "....oo113331o...","..oo11213331o...",".o11o1213331o...",".o1o.o111111o...",
            "..ooo11o1oo1o...","....o33o3oo3o...","....ooooooooo...","................"
        )
        PxPose.SLEEP -> arrayOf(
            "................","................","................","................",
            "................","................","........o...o...","....oooo1o.o1o..",
            "..oo122111o11o..",".o11221111111o..",".o111111o11o1o..",".o11111111141o..",
            ".o22211111111o..","..oooooooooooo..","................","................"
        )
        PxPose.JUMP -> arrayOf(
            ".......o....o...","......o1o..o1o..",".oo...o14oo41o..","o11o..o111111o..",
            ".o1o..o161116o..","..o1o.o151415o..","..o1ooo133331o..","..o122111331o...",
            "..o111111111o...",".o1o......o1o...",".o3o.......o3o..",".ooo.......ooo..",
            "................","................","................","................"
        )
        PxPose.CLIMB_1 -> arrayOf(
            ".....o....o.....","....o1o..o1o....","....o14oo41o....","....o111111o....",
            "...oo111111oo...","..o3112222111o..","..ooo122221ooo..","....o111111o....",
            "....o111111o....","...o11111111o...","...o3o1111o3o...","...ooo.oo.ooo...",
            ".......o1o......",".......o1o......","........oo......","................"
        )
        PxPose.CLIMB_2 -> arrayOf(
            ".....o....o.....","....o1o..o1o....","....o14oo41o....","....o111111o....",
            "....o111111oo...","...oo12222113o..","..o31122221ooo..","..ooo111111o....",
            "....o111111o....","...o11111111o...","...o1o1111o1o...","...ooo.oo.ooo...",
            "......o1o.......","......o1o.......","......oo........","................"
        )
    }

    private fun dogFoxLike(pose: PxPose): Array<String> = when (pose) {
        PxPose.WALK_1 -> arrayOf(
            "................",".......o...o....","......o2o.o2o...","..oo..o11o11o...",
            ".o13o.o111111o..",".o1o..o161115oo.","..o1o.o1511333o.","..o1ooo11333o2o.",
            "..o111114444oo..","..o121113331o...","..o11111111o....","...o1111111o....",
            "...o1o...o1o....","...o3o...o3o....","...ooo...ooo....","................"
        )
        PxPose.WALK_2 -> arrayOf(
            "................",".......o...o....","...oo.o2o.o2o...","..o13oo11o11o...",
            "..o1o.o111111o..","..o1o.o161115oo.","..o1o.o1511333o.","..o1ooo11333o2o.",
            "..o111114444oo..","..o121113331o...","..o11111111o....","...o1111111o....",
            "..o1o.....o1o...","..o3o.....o3o...","..ooo.....ooo...","................"
        )
        PxPose.CLIMB_1, PxPose.CLIMB_2 -> catLike(pose)
        else -> dogFoxLike(PxPose.WALK_1)
    }

    private fun bunnyGrid(pose: PxPose): Array<String> = when (pose) {
        PxPose.WALK_2 -> arrayOf(
            "................",".......oo..oo...","......o14oo14o..","......o14oo14o..",
            "......o11oo11o..","......o111111o..",".....o1161116o..","..oo.o1151415o..",
            ".o33oo1113331o..",".o33oo111133o...","..oo11111111o...","...o1111111o....",
            "..o1o.....o1o...","..o33o....o33o..","..oooo....oooo..","................"
        )
        PxPose.CLIMB_1, PxPose.CLIMB_2 -> catLike(pose)
        else -> arrayOf(
            ".......oo..oo...","......o14oo14o..","......o14oo14o..","......o11oo11o..",
            "......o111111o..",".....o1161116o..",".....o1151415o..","..oo..o113331o..",
            ".o33o.o11133o...",".o33oo111111o...","..oo1111111o....","...o1111111o....",
            "...o1o...o1o....","...o33o..o33o...","...oooo..oooo...","................"
        )
    }

    private fun birdGrid(pose: PxPose): Array<String> = when (pose) {
        PxPose.CLIMB_1, PxPose.CLIMB_2 -> catLike(pose)
        else -> arrayOf(
            "................",".......ooo......","......o111o.....",".....o11111o....",
            ".....o11611o....",".....o11511ooo..",".....o11141777o.","..oo..o1111ooo..",
            ".o11oo11111o....",".o122211131o....","..o1221111o.....","...o11111o......",
            "....o7o.o7o.....","....o77o77o.....","....ooooooo.....","................"
        )
    }

    private fun capyGrid(pose: PxPose): Array<String> = when (pose) {
        PxPose.CLIMB_1, PxPose.CLIMB_2 -> catLike(pose)
        else -> arrayOf(
            ".........88.....","........o77o....","........o77o....",".......oooooo...",
            "......o111111o..",".....o111o1o11o.",".....o11111133o.","..oo.o11111132o.",
            ".o11oo1111111oo.",".o1111111331o...","..o111111331o...","...o1111111o....",
            "...o2o...o2o....","...o2o...o2o....","...ooo...ooo....","................"
        )
    }

    private fun axoFrogGrid(pose: PxPose, isAxo: Boolean): Array<String> = when (pose) {
        PxPose.CLIMB_1, PxPose.CLIMB_2 -> catLike(pose)
        else -> if (isAxo) arrayOf(
            "................","....4.......4...","...4o1111111o4..","..4.o1111111o.4.",
            "....o1611116o...","....o1541145o...",".....o11oo1o....",".oo..o11331o....",
            "o21oo111331o....",".o211111111o....","..o1111111o.....","...o1o..o1o.....",
            "...o1o..o1o.....","...ooo..ooo.....","................","................"
        ) else arrayOf(
            "................",".....ooo..ooo...","....o161oo161o..","....o15111151o..",
            "....o11111111o..","....o14oooo41o..","...oo1133331o...","..o111133331o...",
            "..o111113311o...","...o1111111o....","...o1o...o1o....","..o44o...o44o...",
            "..oooo...oooo...","................","................","................"
        )
    }

    private fun pandaDragonGrid(pose: PxPose, isDragon: Boolean): Array<String> = when (pose) {
        PxPose.CLIMB_1, PxPose.CLIMB_2 -> catLike(pose)
        else -> if (isDragon) arrayOf(
            "......7....7....",".....o7o..o7o...","......o1111o....","..7..o161116o...",
            ".77o.o151115oo..","..o2oo1111114o..","...o22113331o...",".o22o111331o....",
            ".o2o.o11111o....","..o..o1111o.....",".....o1o.o1o....",".....o2o.o2o....",
            ".....ooo.ooo....","................","................","................"
        ) else arrayOf(
            "......oo...oo...",".....o22o.o22o..",".....o211o112o..","....o11111111o..",
            "....o12611126o..","....o12514125o..","..oo.o1133311o..",".o22oo1222221o..",
            ".o211o1133311o..","..o111113331o...","...o1111111o....","...o2o...o2o....",
            "...o2o...o2o....","...ooo...ooo....","................","................"
        )
    }
}
