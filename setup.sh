#!/usr/bin/env bash
set -e

mkdir -p .github/workflows app/src/main/res/drawable app/src/main/java/com/offline/catpet

cat << 'EOF' > settings.gradle.kts
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "CatDesktopPet"
include(":app")
EOF

cat << 'EOF' > build.gradle.kts
plugins {
    id("com.android.application") version "8.9.1" apply false
    id("org.jetbrains.kotlin.android") version "2.1.10" apply false
}
EOF

cat << 'EOF' > gradle.properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
EOF

cat << 'EOF' > app/build.gradle.kts
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.offline.catpet"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.offline.catpet"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
}
EOF

cat << 'EOF' > app/src/main/AndroidManifest.xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

    <application
        android:allowBackup="true"
        android:icon="@drawable/ic_cat"
        android:label="Cat Desktop Pet"
        android:supportsRtl="true"
        android:theme="@android:style/Theme.DeviceDefault.DayNight">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:resizeableActivity="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <service
            android:name=".CatPetService"
            android:enabled="true"
            android:exported="false"
            android:foregroundServiceType="specialUse">
            <property
                android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
                android:value="desktop_overlay_pet" />
        </service>
    </application>
</manifest>
EOF

cat << 'EOF' > app/src/main/res/drawable/ic_cat.xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#2A2438"
        android:pathData="M0,0h108v108h-108z" />
    <path
        android:fillColor="#F59E42"
        android:pathData="M28,44 L34,22 L48,36 L60,36 L74,22 L80,44 C84,54 84,74 72,82 C62,88 46,88 36,82 C24,74 24,54 28,44 Z" />
    <path
        android:fillColor="#222222"
        android:pathData="M43,58 a4,4 0 1,0 8,0 a4,4 0 1,0 -8,0 M57,58 a4,4 0 1,0 8,0 a4,4 0 1,0 -8,0" />
    <path
        android:fillColor="#FF8FA3"
        android:pathData="M51,66 L57,66 L54,70 Z" />
</vector>
EOF

cat << 'EOF' > app/src/main/java/com/offline/catpet/CatConfig.kt
package com.offline.catpet

import android.content.Context
import android.graphics.Color

enum class CatCoat(
    val displayName: String,
    val primaryColor: Int,
    val secondaryColor: Int,
    val bellyColor: Int,
    val earInnerColor: Int,
    val eyeColor: Int,
    val stripeColor: Int
) {
    GINGER(
        "Ginger Tabby",
        Color.parseColor("#F59E42"),
        Color.parseColor("#D97724"),
        Color.parseColor("#FFE4C4"),
        Color.parseColor("#FFB5C2"),
        Color.parseColor("#2B2118"),
        Color.parseColor("#C86418")
    ),
    TUXEDO(
        "Tuxedo",
        Color.parseColor("#2A2D34"),
        Color.parseColor("#181A1F"),
        Color.parseColor("#F7F7F7"),
        Color.parseColor("#F4A4B8"),
        Color.parseColor("#6EEB83"),
        Color.parseColor("#181A1F")
    ),
    CALICO(
        "Calico",
        Color.parseColor("#FFFDF9"),
        Color.parseColor("#F28C38"),
        Color.parseColor("#FFFDF9"),
        Color.parseColor("#FFAEC0"),
        Color.parseColor("#3B2B20"),
        Color.parseColor("#383434")
    ),
    VOID(
        "Void Black",
        Color.parseColor("#1E1E26"),
        Color.parseColor("#121218"),
        Color.parseColor("#2C2C38"),
        Color.parseColor("#8E6E82"),
        Color.parseColor("#FFD166"),
        Color.parseColor("#121218")
    ),
    SNOW(
        "Snow White",
        Color.parseColor("#F7F8FC"),
        Color.parseColor("#E3E6F0"),
        Color.parseColor("#FFFFFF"),
        Color.parseColor("#FFADC6"),
        Color.parseColor("#5BC0EB"),
        Color.parseColor("#E3E6F0")
    ),
    SIAMESE(
        "Siamese",
        Color.parseColor("#F3E5D0"),
        Color.parseColor("#5C4033"),
        Color.parseColor("#FAF2E6"),
        Color.parseColor("#D9A79C"),
        Color.parseColor("#4DA6FF"),
        Color.parseColor("#5C4033")
    )
}

data class CatSettings(
    val coat: CatCoat = CatCoat.GINGER,
    val sizeDp: Int = 104,
    val allowClimbing: Boolean = true,
    val taskbarOffsetDp: Int = 0
)

object CatPrefs {
    private const val PREFS_NAME = "cat_pet_prefs"
    private const val KEY_COAT = "coat"
    private const val KEY_SIZE_DP = "size_dp"
    private const val KEY_CLIMBING = "climbing"
    private const val KEY_OFFSET_DP = "offset_dp"

    fun load(context: Context): CatSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val coatName = prefs.getString(KEY_COAT, CatCoat.GINGER.name) ?: CatCoat.GINGER.name
        val coat = CatCoat.entries.firstOrNull { it.name == coatName } ?: CatCoat.GINGER
        return CatSettings(
            coat = coat,
            sizeDp = prefs.getInt(KEY_SIZE_DP, 104).coerceIn(72, 160),
            allowClimbing = prefs.getBoolean(KEY_CLIMBING, true),
            taskbarOffsetDp = prefs.getInt(KEY_OFFSET_DP, 0).coerceIn(0, 120)
        )
    }

    fun save(context: Context, settings: CatSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COAT, settings.coat.name)
            .putInt(KEY_SIZE_DP, settings.sizeDp)
            .putBoolean(KEY_CLIMBING, settings.allowClimbing)
            .putInt(KEY_OFFSET_DP, settings.taskbarOffsetDp)
            .apply()
    }
}
EOF

cat << 'EOF' > app/src/main/java/com/offline/catpet/CatOverlayView.kt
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
EOF

cat << 'EOF' > app/src/main/java/com/offline/catpet/CatPetService.kt
package com.offline.catpet

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import kotlin.math.roundToInt

class CatPetService : Service() {

    companion object {
        const val ACTION_START = "com.offline.catpet.START"
        const val ACTION_STOP = "com.offline.catpet.STOP"
        const val ACTION_RELOAD = "com.offline.catpet.RELOAD"
        private const val CHANNEL_ID = "cat_pet_channel"
        private const val NOTIFICATION_ID = 1042

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private var catView: CatOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RELOAD -> {
                applySettings()
                return START_STICKY
            }
            else -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundWithNotification()
                ensureOverlayShown()
                applySettings()
                isRunning = true
                return START_STICKY
            }
        }
    }

    private fun startForegroundWithNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Desktop Cat Pet",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps your offline cat pet active on the desktop"
        }
        nm.createNotificationChannel(channel)

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, CatPetService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_cat)
            .setContentTitle("Cat Desktop Pet is active")
            .setContentText("Hover, click, drag, or right-click your cat!")
            .setContentIntent(openIntent)
            .addAction(0, "Stop Pet", stopIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureOverlayShown() {
        if (catView != null) return

        val settings = CatPrefs.load(this)
        val sizePx = dpToPx(settings.sizeDp)

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 220
            y = 180
        }

        val view = CatOverlayView(this) { newX, newY ->
            val lp = layoutParams ?: return@CatOverlayView
            val attachedView = catView ?: return@CatOverlayView
            if (lp.x != newX || lp.y != newY) {
                lp.x = newX
                lp.y = newY
                if (attachedView.isAttachedToWindow) {
                    windowManager.updateViewLayout(attachedView, lp)
                }
            }
        }

        catView = view
        layoutParams = params
        windowManager.addView(view, params)
        updatePlayBounds(view, sizePx, settings.taskbarOffsetDp)
        view.startLoop()
    }

    private fun applySettings() {
        val view = catView ?: return
        val lp = layoutParams ?: return
        val settings = CatPrefs.load(this)
        val sizePx = dpToPx(settings.sizeDp)

        if (lp.width != sizePx || lp.height != sizePx) {
            lp.width = sizePx
            lp.height = sizePx
            if (view.isAttachedToWindow) {
                windowManager.updateViewLayout(view, lp)
            }
        }
        view.updateSettings(settings)
        updatePlayBounds(view, sizePx, settings.taskbarOffsetDp)
    }

    private fun updatePlayBounds(view: CatOverlayView, sizePx: Int, extraBottomDp: Int) {
        val extraBottomPx = dpToPx(extraBottomDp)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.maximumWindowMetrics
            val bounds = metrics.bounds
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            view.updateBounds(
                left = insets.left,
                top = insets.top,
                right = bounds.width() - insets.right,
                bottom = bounds.height() - insets.bottom - extraBottomPx,
                viewSizePx = sizePx
            )
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            view.updateBounds(
                left = 0,
                top = dpToPx(24),
                right = dm.widthPixels,
                bottom = dm.heightPixels - extraBottomPx,
                viewSizePx = sizePx
            )
        }
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).roundToInt().coerceAtLeast(1)

    override fun onDestroy() {
        isRunning = false
        catView?.let { v ->
            v.stopLoop()
            if (v.isAttachedToWindow) {
                windowManager.removeViewImmediate(v)
            }
        }
        catView = null
        layoutParams = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
EOF

cat << 'EOF' > app/src/main/java/com/offline/catpet/MainActivity.kt
package com.offline.catpet

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var toggleBtn: Button
    private lateinit var permBtn: Button
    private lateinit var settings: CatSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = CatPrefs.load(this)
        setContentView(buildUi())
        refreshButtons()
    }

    override fun onResume() {
        super.onResume()
        refreshButtons()
    }

    private fun buildUi(): ScrollView {
        val pad = (20 * resources.displayMetrics.density).toInt()
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        scroll.addView(root)

        val title = TextView(this).apply {
            text = "Cat Desktop Pet (Offline)"
            textSize = 22f
            setPadding(0, 0, 0, pad / 2)
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "Mouse Hover: Eyes follow cursor\nLeft Click / Tap: Pet (hearts)\nDouble Click: Zoomies!\nClick & Drag: Pick up & toss\nRight Click: Sit / Sleep / Walk"
            textSize = 14f
            setPadding(0, 0, 0, pad)
        }
        root.addView(subtitle)

        statusText = TextView(this).apply {
            textSize = 15f
            setPadding(0, 0, 0, pad / 2)
        }
        root.addView(statusText)

        permBtn = Button(this).apply {
            text = "1. Grant 'Display over other apps'"
            setOnClickListener {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }
        root.addView(permBtn)

        toggleBtn = Button(this).apply {
            setOnClickListener {
                if (CatPetService.isRunning) {
                    startService(Intent(this@MainActivity, CatPetService::class.java).setAction(CatPetService.ACTION_STOP))
                    toggleBtn.postDelayed({ refreshButtons() }, 200)
                } else {
                    startCatService()
                }
            }
        }
        root.addView(toggleBtn)

        root.addView(TextView(this).apply {
            text = "Cat Coat Style"
            textSize = 16f
            setPadding(0, pad, 0, 8)
        })

        val coats = CatCoat.entries
        val coatSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                coats.map { it.displayName }
            )
            setSelection(coats.indexOf(settings.coat).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: android.view.View?, pos: Int, id: Long) {
                    if (settings.coat != coats[pos]) {
                        settings = settings.copy(coat = coats[pos])
                        saveAndReload()
                    }
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }
        root.addView(coatSpinner)

        val sizeLabel = TextView(this).apply {
            text = "Cat Size: ${settings.sizeDp}dp"
            textSize = 16f
            setPadding(0, pad, 0, 6)
        }
        root.addView(sizeLabel)

        val sizeSeek = SeekBar(this).apply {
            max = 88
            progress = settings.sizeDp - 72
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val dp = 72 + p
                    sizeLabel.text = "Cat Size: ${dp}dp"
                    if (fromUser) {
                        settings = settings.copy(sizeDp = dp)
                        saveAndReload()
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(sizeSeek)

        val offsetLabel = TextView(this).apply {
            text = "Bottom Taskbar Floor Offset: ${settings.taskbarOffsetDp}dp"
            textSize = 16f
            setPadding(0, pad, 0, 6)
        }
        root.addView(offsetLabel)

        val offsetSeek = SeekBar(this).apply {
            max = 100
            progress = settings.taskbarOffsetDp
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    offsetLabel.text = "Bottom Taskbar Floor Offset: ${p}dp"
                    if (fromUser) {
                        settings = settings.copy(taskbarOffsetDp = p)
                        saveAndReload()
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        root.addView(offsetSeek)

        val climbSwitch = Switch(this).apply {
            text = "Allow Side & Top Screen Climbing"
            textSize = 16f
            isChecked = settings.allowClimbing
            setPadding(0, pad, 0, pad)
            gravity = Gravity.CENTER_VERTICAL
            setOnCheckedChangeListener { _, checked ->
                settings = settings.copy(allowClimbing = checked)
                saveAndReload()
            }
        }
        root.addView(climbSwitch)

        return scroll
    }

    private fun saveAndReload() {
        CatPrefs.save(this, settings)
        if (CatPetService.isRunning) {
            startService(Intent(this, CatPetService::class.java).setAction(CatPetService.ACTION_RELOAD))
        }
    }

    private fun startCatService() {
        if (!Settings.canDrawOverlays(this)) {
            refreshButtons()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
        val intent = Intent(this, CatPetService::class.java).setAction(CatPetService.ACTION_START)
        startForegroundService(intent)
        toggleBtn.postDelayed({ refreshButtons() }, 250)
    }

    private fun refreshButtons() {
        val hasOverlay = Settings.canDrawOverlays(this)
        permBtn.visibility = if (hasOverlay) android.view.View.GONE else android.view.View.VISIBLE
        toggleBtn.isEnabled = hasOverlay
        if (!hasOverlay) {
            statusText.text = "Status: Overlay permission required"
            statusText.setTextColor(Color.parseColor("#E06C75"))
            toggleBtn.text = "Spawn Cat on Desktop"
        } else if (CatPetService.isRunning) {
            statusText.text = "Status: Cat is roaming your desktop!"
            statusText.setTextColor(Color.parseColor("#98C379"))
            toggleBtn.text = "Hide / Stop Cat"
        } else {
            statusText.text = "Status: Ready"
            statusText.setTextColor(Color.GRAY)
            toggleBtn.text = "Spawn Cat on Desktop"
        }
    }
}
EOF

cat << 'EOF' > .github/workflows/build-apk.yml
name: Build Cat Desktop Pet APK
on:
  workflow_dispatch:
  push:
    branches: [ main ]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'
      - uses: android-actions/setup-android@v3
        with:
          packages: "platform-tools platforms;android-35 build-tools;35.0.0"
      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.11.1'
      - name: Build Debug APK
        run: gradle assembleDebug --no-daemon
      - name: Upload APK
        uses: actions/upload-artifact@v4
        with:
          name: CatDesktopPet-apk
          path: app/build/outputs/apk/debug/app-debug.apk
EOF

rm -f setup.sh
git add .
git -c user.name="freakup-guy24" -c user.email="freakup-guy24@users.noreply.github.com" commit -m "Add Cat Desktop Pet app" || true
git push
echo "ALL DONE! Go to your GitHub Actions tab now!"