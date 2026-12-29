package com.offline.catpet

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF

enum class PetPose {
    WALK_1,
    WALK_2,
    SIT,
    SLEEP,
    JUMP,
    HAPPY,
    CLIMB_1,
    CLIMB_2
}

object PixelSpriteRenderer {

    private data class CacheKey(val animal: AnimalType, val variant: PetVariant, val pose: PetPose)

    private val spriteCache = HashMap<CacheKey, Bitmap>()
    private val toyCache = HashMap<ToyType, Bitmap>()
    private val outlineColor = Color.parseColor("#1A1721")

    private val pixelPaint = Paint().apply {
        isFilterBitmap = false
        isAntiAlias = false
    }
    private val srcRect = Rect(0, 0, 16, 16)
    private val dstRect = RectF()
    private val uiPaint = Paint().apply { isAntiAlias = false }

    fun drawPet(
        canvas: Canvas,
        animal: AnimalType,
        variant: PetVariant,
        pose: PetPose,
        sizePx: Float,
        facingRight: Boolean,
        rotationDeg: Float = 0f,
        flipVertical: Boolean = false
    ) {
        val bmp = getSpriteBitmap(animal, variant, pose)
        canvas.save()
        if (rotationDeg != 0f) {
            canvas.rotate(rotationDeg, sizePx * 0.5f, sizePx * 0.5f)
        }
        if (flipVertical) {
            canvas.scale(1f, -1f, sizePx * 0.5f, sizePx * 0.5f)
        }
        if (!facingRight) {
            canvas.scale(-1f, 1f, sizePx * 0.5f, sizePx * 0.5f)
        }
        dstRect.set(0f, 0f, sizePx, sizePx)
        canvas.drawBitmap(bmp, srcRect, dstRect, pixelPaint)
        canvas.restore()
    }

    fun drawToy(canvas: Canvas, toy: ToyType, sizePx: Float, rotationDeg: Float) {
        val bmp = toyCache.getOrPut(toy) { buildBitmap(toyGrid(toy), PetVariant.GINGER, toy) }
        canvas.save()
        canvas.rotate(rotationDeg, sizePx * 0.5f, sizePx * 0.5f)
        dstRect.set(0f, 0f, sizePx, sizePx)
        canvas.drawBitmap(bmp, srcRect, dstRect, pixelPaint)
        canvas.restore()
    }

    fun drawPixelHeart(canvas: Canvas, cx: Float, cy: Float, pixelSize: Float, alpha: Int) {
        val grid = arrayOf(
            ".oo..oo.",
            "o44oo44o",
            "o644444o",
            "o444444o",
            ".o4444o.",
            "..o44o..",
            "...oo..."
        )
        drawMiniGrid(canvas, grid, cx, cy, pixelSize, Color.argb(alpha, 255, 82, 130), Color.argb(alpha, 30, 18, 28))
    }

    fun drawPixelStar(canvas: Canvas, cx: Float, cy: Float, pixelSize: Float, alpha: Int) {
        val grid = arrayOf(
            "...4...",
            "..464..",
            "4446444",
            "..444..",
            ".4...4."
        )
        drawMiniGrid(canvas, grid, cx, cy, pixelSize, Color.argb(alpha, 255, 215, 75), Color.argb(alpha, 255, 255, 255))
    }

    fun drawPixelZzz(canvas: Canvas, cx: Float, cy: Float, pixelSize: Float, alpha: Int) {
        val grid = arrayOf(
            "4444",
            "..4.",
            ".4..",
            "4444"
        )
        drawMiniGrid(canvas, grid, cx, cy, pixelSize, Color.argb(alpha, 135, 195, 255), Color.argb(alpha, 255, 255, 255))
    }

    private fun drawMiniGrid(
        canvas: Canvas,
        grid: Array<String>,
        cx: Float,
        cy: Float,
        px: Float,
        fillCol: Int,
        outCol: Int
    ) {
        val h = grid.size
        val w = grid[0].length
        val startX = cx - (w * px) * 0.5f
        val startY = cy - (h * px) * 0.5f
        for (r in 0 until h) {
            val row = grid[r]
            for (c in 0 until w) {
                val ch = row[c]
                if (ch == '.') continue
                uiPaint.color = when (ch) {
                    'o' -> outCol
                    '6' -> Color.argb(Color.alpha(fillCol), 255, 255, 255)
                    else -> fillCol
                }
                canvas.drawRect(
                    startX + c * px,
                    startY + r * px,
                    startX + (c + 1) * px + 0.5f,
                    startY + (r + 1) * px + 0.5f,
                    uiPaint
                )
            }
        }
    }

    private fun getSpriteBitmap(animal: AnimalType, variant: PetVariant, pose: PetPose): Bitmap {
        val key = CacheKey(animal, variant, pose)
        return spriteCache.getOrPut(key) {
            val grid = spriteGrid(animal, pose)
            buildBitmap(grid, variant, null)
        }
    }

    private fun buildBitmap(grid: Array<String>, v: PetVariant, toy: ToyType?): Bitmap {
        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        for (y in 0 until 16) {
            val row = grid.getOrElse(y) { "................" }
            for (x in 0 until 16) {
                val ch = row.getOrElse(x) { '.' }
                val col = when (ch) {
                    '.' -> Color.TRANSPARENT
                    'o' -> outlineColor
                    '1' -> if (toy != null) toyColor(toy, 1) else v.c1
                    '2' -> if (toy != null) toyColor(toy, 2) else v.c2
                    '3' -> if (toy != null) toyColor(toy, 3) else v.c3
                    '4' -> if (toy != null) toyColor(toy, 4) else v.c4
                    '5' -> v.c5
                    '6' -> Color.WHITE
                    else -> Color.TRANSPARENT
                }
                if (col != Color.TRANSPARENT) bmp.setPixel(x, y, col)
            }
        }
        return bmp
    }

    private fun toyColor(toy: ToyType, idx: Int): Int = when (toy) {
        ToyType.YARN -> when (idx) {
            1 -> Color.parseColor("#FF5C8A")
            2 -> Color.parseColor("#C9184A")
            3 -> Color.parseColor("#FF9EBB")
            else -> Color.WHITE
        }
        ToyType.FISH -> when (idx) {
            1 -> Color.parseColor("#4EA8DE")
            2 -> Color.parseColor("#1D6FA5")
            3 -> Color.parseColor("#CAF0F8")
            else -> Color.parseColor("#FFD166")
        }
        ToyType.BONE -> when (idx) {
            1 -> Color.parseColor("#FFF8E8")
            2 -> Color.parseColor("#D8C9B0")
            else -> Color.WHITE
        }
        ToyType.CARROT -> when (idx) {
            1 -> Color.parseColor("#FF7B00")
            2 -> Color.parseColor("#38B000")
            3 -> Color.parseColor("#FFB703")
            else -> Color.parseColor("#70E000")
        }
        ToyType.BERRY -> when (idx) {
            1 -> Color.parseColor("#EF233C")
            2 -> Color.parseColor("#38B000")
            3 -> Color.parseColor("#FFD166")
            else -> Color.parseColor("#FF8FA3")
        }
    }

    private fun toyGrid(toy: ToyType): Array<String> = when (toy) {
        ToyType.YARN -> arrayOf(
            "................",
            "................",
            "....oooooo......",
            "...o311121o.....",
            "..o13121121o....",
            "..o11312211o....",
            "..o21131112o....",
            "..o12211311o....",
            "...o112113o.....",
            "....oooooo..oo..",
            ".........oooo1o.",
            "............oo..",
            "................",
            "................",
            "................",
            "................"
        )
        ToyType.FISH -> arrayOf(
            "................",
            "................",
            "................",
            "......ooooo.....",
            ".oo..o11111o....",
            "o21oo1133151o...",
            "o211113311111o..",
            "o21oo1111114o...",
            ".oo..o22222o....",
            "......ooooo.....",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................"
        )
        ToyType.BONE -> arrayOf(
            "................",
            "................",
            "................",
            "..oo........oo..",
            ".o11o......o11o.",
            ".o111oooooo111o.",
            "..o1111111111o..",
            ".o122oooooo221o.",
            ".o22o......o22o.",
            "..oo........oo..",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................"
        )
        ToyType.CARROT -> arrayOf(
            "................",
            ".........oo.oo..",
            "........o24oo4o.",
            ".......ooo242o..",
            "......o111ooo...",
            ".....o13111o....",
            "....o11131o.....",
            "...o11111o......",
            "..o13111o.......",
            "..o111o.........",
            "..oooo..........",
            "................",
            "................",
            "................",
            "................",
            "................"
        )
        ToyType.BERRY -> arrayOf(
            "................",
            "......oooo......",
            ".....o2222o.....",
            "....oo1111oo....",
            "...o13111311o...",
            "...o11113111o...",
            "...o11311131o...",
            "....o111111o....",
            ".....o1311o.....",
            "......oooo......",
            "................",
            "................",
            "................",
            "................",
            "................",
            "................"
        )
    }

    private fun spriteGrid(animal: AnimalType, pose: PetPose): Array<String> = when (animal) {
        AnimalType.CAT -> catGrid(pose)
        AnimalType.DOG -> dogGrid(pose)
        AnimalType.FOX -> foxGrid(pose)
        AnimalType.BUNNY -> bunnyGrid(pose)
        AnimalType.DUCK -> duckGrid(pose)
        AnimalType.PANDA -> pandaGrid(pose)
    }

    private fun catGrid(pose: PetPose): Array<String> = when (pose) {
        PetPose.WALK_1 -> arrayOf(
            "................",
            ".......o....o...",
            "......o1o..o1o..",
            ".oo...o14oo41o..",
            "o11o..o111111o..",
            "o1o...o161116o..",
            ".o1o..o151415o..",
            "..o1ooo133331o..",
            "..o122111331o...",
            "..o121111111o...",
            "..o11111111o....",
            "...o1111111o....",
            "...o1o...o1o....",
            "...o3o...o3o....",
            "...ooo...ooo....",
            "................"
        )
        PetPose.WALK_2 -> arrayOf(
            "................",
            ".......o....o...",
            "..oo..o1o..o1o..",
            ".o11o.o14oo41o..",
            ".o1o..o111111o..",
            "..o1o.o161116o..",
            "..o1o.o151415o..",
            "..o1ooo133331o..",
            "..o122111331o...",
            "..o121111111o...",
            "..o11111111o....",
            "...o1111111o....",
            "..o1o.....o1o...",
            "..o3o.....o3o...",
            "..ooo.....ooo...",
            "................"
        )
        PetPose.HAPPY -> arrayOf(
            "................",
            ".......o....o...",
            "..oo..o1o..o1o..",
            ".o11o.o14oo41o..",
            ".o1o..o111111o..",
            "..o1o.o1o111oo..",
            "..o1o.o411414o..",
            "..o1ooo133331o..",
            "..o122111331o...",
            "..o111111111o...",
            "...o1111111o....",
            "...o1o...o1o....",
            "...o3o...o3o....",
            "...ooo...ooo....",
            "................",
            "................"
        )
        PetPose.SIT -> arrayOf(
            "................",
            "......o....o....",
            ".....o1o..o1o...",
            ".....o14oo41o...",
            ".....o111111o...",
            ".....o161116o...",
            ".....o151415o...",
            "......o13331o...",
            "....oo113331o...",
            "..oo11213331o...",
            ".o11o1213331o...",
            ".o1o.o111111o...",
            "..ooo11o1oo1o...",
            "....o33o3oo3o...",
            "....ooooooooo...",
            "................"
        )
        PetPose.SLEEP -> arrayOf(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "........o...o...",
            "....oooo1o.o1o..",
            "..oo122111o11o..",
            ".o11221111111o..",
            ".o111111o11o1o..",
            ".o11111111141o..",
            ".o22211111111o..",
            "..oooooooooooo..",
            "................",
            "................"
        )
        PetPose.JUMP -> arrayOf(
            ".......o....o...",
            "......o1o..o1o..",
            ".oo...o14oo41o..",
            "o11o..o111111o..",
            ".o1o..o161116o..",
            "..o1o.o151415o..",
            "..o1ooo133331o..",
            "..o122111331o...",
            "..o111111111o...",
            ".o1o......o1o...",
            ".o3o.......o3o..",
            ".ooo.......ooo..",
            "................",
            "................",
            "................",
            "................"
        )
        PetPose.CLIMB_1 -> arrayOf(
            ".....o....o.....",
            "....o1o..o1o....",
            "....o14oo41o....",
            "....o111111o....",
            "...oo111111oo...",
            "..o3112222111o..",
            "..ooo122221ooo..",
            "....o111111o....",
            "....o111111o....",
            "...o11111111o...",
            "...o3o1111o3o...",
            "...ooo.oo.ooo...",
            ".......o1o......",
            ".......o1o......",
            "........oo......",
            "................"
        )
        PetPose.CLIMB_2 -> arrayOf(
            ".....o....o.....",
            "....o1o..o1o....",
            "....o14oo41o....",
            "....o111111o....",
            "....o111111oo...",
            "...oo12222113o..",
            "..o31122221ooo..",
            "..ooo111111o....",
            "....o111111o....",
            "...o11111111o...",
            "...o1o1111o1o...",
            "...ooo.oo.ooo...",
            "......o1o.......",
            "......o1o.......",
            "......oo........",
            "................"
        )
    }

    private fun dogGrid(pose: PetPose): Array<String> = when (pose) {
        PetPose.WALK_1 -> arrayOf(
            "................",
            ".......o...o....",
            "......o2o.o2o...",
            "..oo..o11o11o...",
            ".o13o.o111111o..",
            ".o1o..o161115oo.",
            "..o1o.o1511333o.",
            "..o1ooo11333o4o.",
            "..o111114444oo..",
            "..o121113331o...",
            "..o11111111o....",
            "...o1111111o....",
            "...o1o...o1o....",
            "...o3o...o3o....",
            "...ooo...ooo....",
            "................"
        )
        PetPose.WALK_2 -> arrayOf(
            "................",
            ".......o...o....",
            "...oo.o2o.o2o...",
            "..o13oo11o11o...",
            "..o1o.o111111o..",
            "..o1o.o161115oo.",
            "..o1o.o1511333o.",
            "..o1ooo11333o4o.",
            "..o111114444oo..",
            "..o121113331o...",
            "..o11111111o....",
            "...o1111111o....",
            "..o1o.....o1o...",
            "..o3o.....o3o...",
            "..ooo.....ooo...",
            "................"
        )
        PetPose.HAPPY -> arrayOf(
            "................",
            ".......o...o....",
            "...oo.o2o.o2o...",
            "..o13oo11o11o...",
            "..o1o.o111111o..",
            "..o1o.o1o111ooo.",
            "..o1o.o4111333o.",
            "..o1ooo11333o4o.",
            "..o111114444oo..",
            "..o111113331o...",
            "...o1111111o....",
            "...o1o...o1o....",
            "...o3o...o3o....",
            "...ooo...ooo....",
            "................",
            "................"
        )
        PetPose.SIT -> arrayOf(
            "................",
            "......o...o.....",
            ".....o2o.o2o....",
            ".....o11o11o....",
            ".....o111111o...",
            ".....o161115oo..",
            ".....o1511333o..",
            "......o11333oo..",
            "...oo.o44441o...",
            "..o13oo13331o...",
            "..o1o.o13331o...",
            "...oooo11111o...",
            "....o11o1oo1o...",
            "....o33o3oo3o...",
            "....ooooooooo...",
            "................"
        )
        PetPose.SLEEP -> arrayOf(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "........o..o....",
            "....oooo2oo2o...",
            "..oo111111111o..",
            ".o131111111111o.",
            ".o111111o1o333o.",
            ".o11111111333oo.",
            "..o2211111111o..",
            "...ooooooooooo..",
            "................",
            "................"
        )
        PetPose.JUMP -> arrayOf(
            ".......o...o....",
            "......o2o.o2o...",
            "..oo..o11o11o...",
            ".o13o.o111111o..",
            "..o1o.o161115oo.",
            "..o1o.o1511333o.",
            "..o1ooo11333o4o.",
            "..o111114444oo..",
            "..o111113331o...",
            ".o1o......o1o...",
            ".o3o.......o3o..",
            ".ooo.......ooo..",
            "................",
            "................",
            "................",
            "................"
        )
        PetPose.CLIMB_1 -> catGrid(PetPose.CLIMB_1)
        PetPose.CLIMB_2 -> catGrid(PetPose.CLIMB_2)
    }

    private fun foxGrid(pose: PetPose): Array<String> = when (pose) {
        PetPose.WALK_1 -> arrayOf(
            "......o....o....",
            ".....o2o..o2o...",
            ".....o14oo41o...",
            ".oo..o111111o...",
            "o33o.o161116o...",
            "o311oo151115o...",
            ".o111o133343o...",
            "..o11oo13331o...",
            "..o11111331o....",
            "..o11111111o....",
            "...o111111o.....",
            "...o2o..o2o.....",
            "...o2o..o2o.....",
            "...ooo..ooo.....",
            "................",
            "................"
        )
        PetPose.WALK_2 -> arrayOf(
            "......o....o....",
            ".....o2o..o2o...",
            ".....o14oo41o...",
            "..oo.o111111o...",
            ".o33oo161116o...",
            ".o311o151115o...",
            "..o11o133343o...",
            "..o11oo13331o...",
            "..o11111331o....",
            "..o11111111o....",
            "...o111111o.....",
            "..o2o....o2o....",
            "..o2o....o2o....",
            "..ooo....ooo....",
            "................",
            "................"
        )
        PetPose.HAPPY -> arrayOf(
            "......o....o....",
            ".....o2o..o2o...",
            ".....o14oo41o...",
            "..oo.o111111o...",
            ".o33oo1o111oo...",
            ".o311o433343o...",
            "..o11oo13331o...",
            "..o11111331o....",
            "...o111111o.....",
            "...o2o..o2o.....",
            "...o2o..o2o.....",
            "...ooo..ooo.....",
            "................",
            "................",
            "................",
            "................"
        )
        PetPose.SIT -> arrayOf(
            ".....o....o.....",
            "....o2o..o2o....",
            "....o14oo41o....",
            "....o111111o....",
            "....o161116o....",
            "....o151115o....",
            ".....o33343o....",
            "..oo..o3331o....",
            ".o33o.o1331o....",
            ".o311oo1331o....",
            "..o11111111o....",
            "...o111o1oo2o...",
            "....o22o2oo2o...",
            "....ooooooooo...",
            "................",
            "................"
        )
        PetPose.SLEEP -> arrayOf(
            "................",
            "................",
            "................",
            "................",
            "................",
            ".......o...o....",
            "...oooo2o.o2o...",
            ".oo331111o11o...",
            "o331111111111o..",
            "o311111o11o33o..",
            ".o11111111134o..",
            "..oooooooooooo..",
            "................",
            "................",
            "................",
            "................"
        )
        PetPose.JUMP -> arrayOf(
            "......o....o....",
            ".....o2o..o2o...",
            ".....o14oo41o...",
            ".oo..o111111o...",
            "o33o.o161116o...",
            ".o11oo151115o...",
            "..o11o133343o...",
            "..o11111331o....",
            "..o1111111o.....",
            ".o2o.....o2o....",
            ".ooo.....ooo....",
            "................",
            "................",
            "................",
            "................",
            "................"
        )
        PetPose.CLIMB_1 -> catGrid(PetPose.CLIMB_1)
        PetPose.CLIMB_2 -> catGrid(PetPose.CLIMB_2)
    }

    private fun bunnyGrid(pose: PetPose): Array<String> = when (pose) {
        PetPose.WALK_1, PetPose.JUMP -> arrayOf(
            ".......oo..oo...",
            "......o14oo14o..",
            "......o14oo14o..",
            "......o11oo11o..",
            "......o111111o..",
            ".....o1161116o..",
            ".....o1151415o..",
            "..oo..o113331o..",
            ".o33o.o11133o...",
            ".o33oo111111o...",
            "..oo1111111o....",
            "...o1111111o....",
            "...o1o...o1o....",
            "...o33o..o33o...",
            "...oooo..oooo...",
            "................"
        )
        PetPose.WALK_2 -> arrayOf(
            "................",
            ".......oo..oo...",
            "......o14oo14o..",
            "......o14oo14o..",
            "......o11oo11o..",
            "......o111111o..",
            ".....o1161116o..",
            "..oo.o1151415o..",
            ".o33oo1113331o..",
            ".o33oo111133o...",
            "..oo11111111o...",
            "...o1111111o....",
            "..o1o.....o1o...",
            "..o33o....o33o..",
            "..oooo....oooo..",
            "................"
        )
        PetPose.HAPPY -> arrayOf(
            ".......oo..oo...",
            "......o14oo14o..",
            "......o14oo14o..",
            "......o11oo11o..",
            "......o111111o..",
            ".....o11o111oo..",
            "..oo.o1411414o..",
            ".o33oo1113331o..",
            ".o33oo111133o...",
            "..oo1111111o....",
            "...o1o...o1o....",
            "...o33o..o33o...",
            "...oooo..oooo...",
            "................",
            "................",
            "................"
        )
        PetPose.SIT -> arrayOf(
            "......oo..oo....",
            ".....o14oo14o...",
            ".....o14oo14o...",
            ".....o11oo11o...",
            ".....o111111o...",
            "....o1161116o...",
            "....o1151415o...",
            ".....o113331o...",
            "..oo..o11331o...",
            ".o33oo111331o...",
            ".o33oo111111o...",
            "..ooo1111111o...",
            "...o33o1oo1o3o..",
            "...ooooooooooo..",
            "................",
            "................"
        )
        PetPose.SLEEP -> arrayOf(
            "................",
            "................",
            "................",
            "................",
            "................",
            "........oooo....",
            "......oo1441o...",
            "...oooo111111o..",
            ".oo3111111111o..",
            "o33o11111o114o..",
            ".oo1111111111o..",
            "..oooooooooooo..",
            "................",
            "................",
            "................",
            "................"
        )
        PetPose.CLIMB_1 -> catGrid(PetPose.CLIMB_1)
        PetPose.CLIMB_2 -> catGrid(PetPose.CLIMB_2)
    }

    private fun duckGrid(pose: PetPose): Array<String> = when (pose) {
        PetPose.WALK_1, PetPose.HAPPY, PetPose.JUMP -> arrayOf(
            "................",
            ".......ooo......",
            "......o111o.....",
            ".....o11111o....",
            ".....o11611o....",
            ".....o11511ooo..",
            ".....o11141444o.",
            "..oo..o1111ooo..",
            ".o11oo11111o....",
            ".o122211131o....",
            "..o1221111o.....",
            "...o11111o......",
            "....o4o.o4o.....",
            "....o44o44o.....",
            "....ooooooo.....",
            "................"
        )
        PetPose.WALK_2 -> arrayOf(
            "................",
            "................",
            ".......ooo......",
            "......o111o.....",
            ".....o11111o....",
            ".....o11611o....",
            ".....o11511ooo..",
            ".....o11141444o.",
            "..oo..o1111ooo..",
            ".o11oo11111o....",
            ".o122211131o....",
            "..o1221111o.....",
            "...o11111o......",
            "...o4o...o4o....",
            "...o44o..o44o...",
            "...oooo..oooo..."
        )
        PetPose.SIT -> arrayOf(
            "................",
            "......ooo.......",
            ".....o111o......",
            "....o11111o.....",
            "....o11611o.....",
            "....o11511ooo...",
            "....o11111444o..",
            ".....o1111ooo...",
            "..oo..o1111o....",
            ".o11oo12211o....",
            ".o111122211o....",
            "..o1111111o.....",
            "...ooooooo......",
            "................",
            "................",
            "................"
        )
        PetPose.SLEEP -> arrayOf(
            "................",
            "................",
            "................",
            "................",
            "................",
            "................",
            "......oooo......",
            "....oo1111o.....",
            "..oo111o111ooo..",
            ".o112211111444o.",
            ".o112211111ooo..",
            "..ooooooooooo...",
            "................",
            "................",
            "................",
            "................"
        )
        PetPose.CLIMB_1 -> catGrid(PetPose.CLIMB_1)
        PetPose.CLIMB_2 -> catGrid(PetPose.CLIMB_2)
    }

    private fun pandaGrid(pose: PetPose): Array<String> = when (pose) {
        PetPose.WALK_1 -> arrayOf(
            "................",
            "......oo...oo...",
            ".....o22o.o22o..",
            ".....o211o112o..",
            "....o11111111o..",
            "....o12611126o..",
            "....o12514125o..",
            "..oo.o1133311o..",
            ".o22oo1222221o..",
            ".o211o1133311o..",
            "..o111113331o...",
            "...o1111111o....",
            "...o2o...o2o....",
            "...o2o...o2o....",
            "...ooo...ooo....",
            "................"
        )
        PetPose.WALK_2 -> arrayOf(
            "................",
            "......oo...oo...",
            ".....o22o.o22o..",
            ".....o211o112o..",
            "....o11111111o..",
            "....o12611126o..",
            "....o12514125o..",
            "..oo.o1133311o..",
            ".o22oo1222221o..",
            ".o211o1133311o..",
            "..o111113331o...",
            "...o1111111o....",
            "..o2o.....o2o...",
            "..o2o.....o2o...",
            "..ooo.....ooo...",
            "................"
        )
        PetPose.HAPPY -> arrayOf(
            "......oo...oo...",
            ".....o22o.o22o..",
            ".....o211o112o..",
            "....o11111111o..",
            "....o12o1112oo..",
            "....o14114114o..",
            "..oo.o1133311o..",
            ".o22oo1222221o..",
            ".o211o1133311o..",
            "..o11111111o....",
            "...o2o...o2o....",
            "...o2o...o2o....",
            "...ooo...ooo....",
            "................",
            "................",
            "................"
        )
        PetPose.SIT -> arrayOf(
            ".....oo...oo....",
            "....o22o.o22o...",
            "....o211o112o...",
            "...o11111111o...",
            "...o12611126o...",
            "...o12514125o...",
            "....o1133311o...",
            "...oo2222222o...",
            "..o2o1133311o...",
            "..oo.o133311o...",
            ".....o111111o...",
            "....o22o1oo22o..",
            "....o22o2oo22o..",
            "....oooooooooo..",
            "................",
            "................"
        )
        PetPose.SLEEP -> arrayOf(
            "................",
            "................",
            "................",
            "................",
            "................",
            "......oo...oo...",
            "....oo22o.o22o..",
            "..oo111111111o..",
            ".o2211112o12oo..",
            ".o21111111411o..",
            ".o11112221111o..",
            "..oooooooooooo..",
            "................",
            "................",
            "................",
            "................"
        )
        PetPose.JUMP -> arrayOf(
            "......oo...oo...",
            ".....o22o.o22o..",
            ".....o211o112o..",
            "....o11111111o..",
            "....o12611126o..",
            "....o12514125o..",
            "..oo.o1133311o..",
            ".o22oo1222221o..",
            ".o1111113331o...",
            ".o2o......o2o...",
            ".ooo......ooo...",
            "................",
            "................",
            "................",
            "................",
            "................"
        )
        PetPose.CLIMB_1 -> catGrid(PetPose.CLIMB_1)
        PetPose.CLIMB_2 -> catGrid(PetPose.CLIMB_2)
    }
}
