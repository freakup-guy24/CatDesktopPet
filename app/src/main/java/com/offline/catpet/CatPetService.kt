package com.offline.catpet

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Choreographer
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import androidx.core.app.NotificationCompat
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class CatPetService : Service(), Choreographer.FrameCallback {

    companion object {
        const val ACTION_START = "com.offline.catpet.START"
        const val ACTION_STOP = "com.offline.catpet.STOP"
        const val ACTION_RELOAD = "com.offline.catpet.RELOAD"
        const val ACTION_DROP_TOY = "com.offline.catpet.DROP_TOY"
        const val ACTION_DROP_SNACK = "com.offline.catpet.DROP_SNACK"
        const val ACTION_LASER = "com.offline.catpet.LASER"
        const val ACTION_PARTY = "com.offline.catpet.PARTY"
        const val ACTION_NAP_ALL = "com.offline.catpet.NAP_ALL"
        const val ACTION_CALL_HOME = "com.offline.catpet.CALL_HOME"
        const val ACTION_RELEASE_HOME = "com.offline.catpet.RELEASE_HOME"
        const val ACTION_TOGGLE_STYLE = "com.offline.catpet.TOGGLE_STYLE"

        private const val CHANNEL_ID = "cat_pet_channel"
        private const val NOTIFICATION_ID = 1042

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private var settings = PetSettings()
    private val pets = mutableListOf<DesktopPetView>()
    private val petParams = HashMap<DesktopPetView, WindowManager.LayoutParams>()

    private var houseView: PetHouseOverlayView? = null
    private var houseParams: WindowManager.LayoutParams? = null

    private var toyView: ToyOverlayView? = null
    private var toyParams: WindowManager.LayoutParams? = null

    private var quickMenuView: LinearLayout? = null
    private val menuHandler = Handler(Looper.getMainLooper())
    private val dismissMenuRunnable = Runnable { dismissQuickMenu() }

    private var minX = 0f
    private var maxX = 1080f
    private var minY = 0f
    private var maxY = 720f
    private var screenW = 1080
    private var petSizePx = 192
    private var houseSizePx = 220
    private var toySizePx = 96

    private var loopRunning = false
    private var lastFrameNs = 0L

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
                if (isRunning) syncInPlace()
                return START_STICKY
            }
            ACTION_DROP_TOY -> {
                if (isRunning) spawnToy(ToyType.YARN)
                return START_STICKY
            }
            ACTION_LASER -> {
                if (isRunning) spawnToy(ToyType.LASER)
                return START_STICKY
            }
            ACTION_DROP_SNACK -> {
                if (isRunning) spawnToy(ToyType.entries.filter { it.isSnack }.random())
                return START_STICKY
            }
            ACTION_PARTY -> {
                if (isRunning) triggerParty()
                return START_STICKY
            }
            ACTION_NAP_ALL -> {
                if (isRunning) {
                    pets.forEach { p ->
                        p.goingHome = false
                        if (p.insideHouse) releasePetFromHouse(p)
                        p.vx = 0f
                        p.state = PetState.SLEEP
                        p.stateTimer = 12f
                    }
                }
                return START_STICKY
            }
            ACTION_CALL_HOME -> {
                if (isRunning) callAllPetsHome()
                return START_STICKY
            }
            ACTION_RELEASE_HOME -> {
                if (isRunning) releaseAllPetsFromHouse()
                return START_STICKY
            }
            ACTION_TOGGLE_STYLE -> {
                settings = PetPrefs.load(this)
                val next = if (settings.renderStyle == RenderStyle.HD_SMOOTH) RenderStyle.PIXEL_RETRO else RenderStyle.HD_SMOOTH
                settings = settings.copy(renderStyle = next)
                PetPrefs.save(this, settings)
                if (isRunning) syncInPlace()
                return START_STICKY
            }
            else -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundWithNotification()
                syncInPlace()
                startLoop()
                isRunning = true
                return START_STICKY
            }
        }
    }

    private fun startForegroundWithNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Ryoku Desktop Pets",
            NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Keeps your desktop pets active" }
        nm.createNotificationChannel(channel)

        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val laserIntent = PendingIntent.getService(
            this, 1, Intent(this, CatPetService::class.java).setAction(ACTION_LASER),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val homeIntent = PendingIntent.getService(
            this, 2, Intent(this, CatPetService::class.java).setAction(ACTION_CALL_HOME),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 3, Intent(this, CatPetService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_cat)
            .setContentTitle("Ryoku Pets active")
            .setContentText("Tap corner house to call pets home; right-click pets for menu")
            .setContentIntent(openIntent)
            .addAction(0, "Laser", laserIntent)
            .addAction(0, "Home", homeIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun syncInPlace() {
        settings = PetPrefs.load(this)
        PetSoundEngine.enabled = settings.soundEnabled
        petSizePx = dpToPx(settings.sizeDp)
        houseSizePx = dpToPx((settings.sizeDp * 1.15f).roundToInt().coerceIn(88, 175))
        toySizePx = dpToPx((settings.sizeDp * 0.44f).roundToInt().coerceIn(34, 66))
        refreshBounds()

        // 1. Sync Corner Pet House
        if (settings.houseEnabled) {
            ensureHouseShown()
        } else {
            removeHouse()
            pets.forEach { if (it.insideHouse) releasePetFromHouse(it) }
        }

        // 2. Sync Pets IN PLACE (never reset existing pets' positions!)
        val desiredIds = settings.squad.map { it.id }.toSet()
        val toRemove = pets.filter { it.slot.id !in desiredIds }
        for (v in toRemove) {
            if (v.isAttachedToWindow) windowManager.removeViewImmediate(v)
            pets.remove(v)
            petParams.remove(v)
        }

        val existingById = pets.associateBy { it.slot.id }
        settings.squad.forEachIndexed { idx, slot ->
            val existing = existingById[slot.id]
            if (existing != null) {
                existing.slot = slot
                existing.renderStyle = settings.renderStyle
                existing.showNameplate = settings.showNameplates
                val lp = petParams[existing]
                if (lp != null && (lp.width != petSizePx || lp.height != petSizePx)) {
                    lp.width = petSizePx
                    lp.height = petSizePx
                    if (existing.isAttachedToWindow) windowManager.updateViewLayout(existing, lp)
                }
                existing.posX = existing.posX.coerceIn(minX, maxX)
                existing.posY = existing.posY.coerceIn(minY, maxY)
                updateViewPos(existing, existing.posX.toInt(), existing.posY.toInt())
            } else {
                spawnSinglePet(slot, idx)
            }
        }
    }

    private fun spawnSinglePet(slot: PetSlot, idx: Int) {
        val view = DesktopPetView(
            context = this,
            slot = slot,
            onTap = { pet ->
                dismissQuickMenu()
                pet.happyTimer = 1.6f
                repeat(3) { pet.spawnParticle(0) }
                PetSoundEngine.playPet()
                if (pet.state == PetState.SLEEP || pet.state == PetState.YAWN) {
                    pet.state = PetState.WAVE
                    pet.stateTimer = 1.8f
                }
            },
            onDoubleTap = { pet ->
                dismissQuickMenu()
                pet.happyTimer = 2.0f
                repeat(3) { pet.spawnParticle(1) }
                PetSoundEngine.playJump()
                pet.standingBox = null
                pet.goingHome = false
                pet.state = PetState.ZOOMIES
                pet.stateTimer = 3.2f
                pet.vx = if (pet.facingRight) 360f else -360f
                pet.vy = -450f
            },
            onSecondaryAction = { pet -> showQuickMenuFor(pet) },
            onDragStart = { pet ->
                dismissQuickMenu()
                pet.standingBox = null
                pet.goingHome = false
                pet.state = PetState.DRAGGED
                pet.vx = 0f
                pet.vy = 0f
            },
            onDragMove = { pet, nx, ny ->
                pet.posX = nx.coerceIn(minX, maxX)
                pet.posY = ny.coerceIn(minY, maxY)
                updateViewPos(pet, pet.posX.toInt(), pet.posY.toInt())
            },
            onDragEnd = { pet, tvx, tvy ->
                pet.vx = tvx
                pet.vy = tvy
                pet.state = PetState.FALLING
            }
        )
        view.renderStyle = settings.renderStyle
        view.showNameplate = settings.showNameplates

        // Spawn gracefully out of the Pet House (or bottom-right floor), NOT over top-left UI!
        val hv = houseView
        if (hv != null) {
            view.posX = (hv.posX - petSizePx * 0.2f - idx * 35f).coerceIn(minX, maxX)
            view.posY = maxY
            view.state = PetState.FALLING
            view.vy = -260f - idx * 40f
            view.vx = -120f - Random.nextFloat() * 80f
            view.facingRight = false
        } else {
            view.posX = (maxX - 60f - idx * 90f).coerceIn(minX, maxX)
            view.posY = maxY
            view.state = PetState.WALK_FLOOR
            view.vx = -115f
            view.facingRight = false
        }

        val lp = WindowManager.LayoutParams(
            petSizePx,
            petSizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = view.posX.toInt()
            y = view.posY.toInt()
        }
        pets.add(view)
        petParams[view] = lp
        windowManager.addView(view, lp)
    }

    private fun ensureHouseShown() {
        val houseMaxX = max(minX, maxX + petSizePx - houseSizePx)
        val houseY = max(minY, maxY + petSizePx - houseSizePx)
        val existing = houseView
        if (existing != null) {
            existing.houseStyle = settings.houseStyle
            val lp = houseParams
            if (lp != null) {
                lp.width = houseSizePx
                lp.height = houseSizePx
                existing.posX = (minX + (houseMaxX - minX) * settings.houseXRatio).coerceIn(minX, houseMaxX)
                existing.posY = houseY
                lp.x = existing.posX.toInt()
                lp.y = existing.posY.toInt()
                if (existing.isAttachedToWindow) windowManager.updateViewLayout(existing, lp)
            }
            return
        }

        val hv = PetHouseOverlayView(
            context = this,
            houseStyle = settings.houseStyle,
            onTapHouse = {
                val anyInside = pets.any { it.insideHouse }
                if (anyInside) {
                    releaseAllPetsFromHouse()
                } else {
                    callAllPetsHome()
                }
            },
            onSecondaryHouse = {
                showHouseMenu()
            },
            onDragHouse = { nx ->
                val maxHX = max(minX, maxX + petSizePx - houseSizePx)
                val clamped = nx.coerceIn(minX, maxHX)
                val ratio = if (maxHX > minX) (clamped - minX) / (maxHX - minX) else 0.9f
                settings = settings.copy(houseXRatio = ratio)
                PetPrefs.save(this, settings)
                houseView?.let { v ->
                    v.posX = clamped
                    houseParams?.let { lp ->
                        lp.x = clamped.toInt()
                        if (v.isAttachedToWindow) windowManager.updateViewLayout(v, lp)
                    }
                }
            }
        )
        hv.posX = (minX + (houseMaxX - minX) * settings.houseXRatio).coerceIn(minX, houseMaxX)
        hv.posY = houseY

        val lp = WindowManager.LayoutParams(
            houseSizePx,
            houseSizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = hv.posX.toInt()
            y = hv.posY.toInt()
        }
        houseView = hv
        houseParams = lp
        windowManager.addView(hv, lp)
    }

    private fun removeHouse() {
        houseView?.let { v ->
            if (v.isAttachedToWindow) windowManager.removeViewImmediate(v)
        }
        houseView = null
        houseParams = null
    }

    private fun callAllPetsHome() {
        if (houseView == null) return
        PetSoundEngine.playGreet()
        for (p in pets) {
            if (!p.insideHouse) {
                p.goingHome = true
                p.standingBox = null
                p.state = PetState.WALK_FLOOR
            }
        }
    }

    private fun releaseAllPetsFromHouse() {
        PetSoundEngine.playJump()
        pets.forEachIndexed { idx, p ->
            if (p.insideHouse || p.goingHome) {
                releasePetFromHouse(p, idx)
            }
        }
    }

    private fun releasePetFromHouse(p: DesktopPetView, idx: Int = 0) {
        p.insideHouse = false
        p.goingHome = false
        p.visibility = View.VISIBLE
        val hv = houseView
        if (hv != null) {
            p.posX = (hv.posX - petSizePx * 0.25f).coerceIn(minX, maxX)
            p.posY = maxY
        }
        p.state = PetState.FALLING
        p.vy = -320f - idx * 45f
        p.vx = (if (p.posX > (minX + maxX) * 0.5f) -1f else 1f) * (140f + idx * 30f)
        p.facingRight = p.vx > 0f
        p.happyTimer = 1.2f
        p.spawnParticle(0)
        updateViewPos(p, p.posX.toInt(), p.posY.toInt())
    }

    private fun spawnToy(type: ToyType) {
        removeToy()
        releaseAllPetsFromHouse()
        val tv = ToyOverlayView(this, type).apply {
            posX = (minX + maxX) * 0.5f + (Random.nextFloat() - 0.5f) * 200f
            posY = if (type == ToyType.LASER) (minY + maxY) * 0.6f else minY + 90f
            vx = (if (Random.nextBoolean()) 1f else -1f) * (170f + Random.nextFloat() * 130f)
            vy = -120f
            lifeLeft = if (type == ToyType.LASER) 15f else 18f
        }
        val lp = WindowManager.LayoutParams(
            toySizePx,
            toySizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = tv.posX.toInt()
            y = tv.posY.toInt()
        }
        toyView = tv
        toyParams = lp
        windowManager.addView(tv, lp)
        PetSoundEngine.playJump()
    }

    private fun removeToy() {
        toyView?.let { v ->
            if (v.isAttachedToWindow) windowManager.removeViewImmediate(v)
        }
        toyView = null
        toyParams = null
    }

    private fun triggerParty() {
        releaseAllPetsFromHouse()
        PetSoundEngine.playGreet()
        for (p in pets) {
            p.happyTimer = 2.5f
            repeat(3) { p.spawnParticle(1) }
            p.standingBox = null
            p.state = PetState.ZOOMIES
            p.stateTimer = 3.0f
            p.vx = (if (Random.nextBoolean()) 1f else -1f) * (280f + Random.nextFloat() * 120f)
            p.vy = -440f - Random.nextFloat() * 120f
        }
    }

    private fun showHouseMenu() {
        val hv = houseView ?: return
        showMenuContainer(hv.posX, hv.posY) { addBtn ->
            addBtn("Call Home", true) { callAllPetsHome() }
            addBtn("Release", false) { releaseAllPetsFromHouse() }
            addBtn("Switch House", false) {
                val styles = HouseStyle.entries
                val next = styles[(styles.indexOf(settings.houseStyle) + 1) % styles.size]
                settings = settings.copy(houseStyle = next)
                PetPrefs.save(this, settings)
                syncInPlace()
            }
            addBtn("Studio", false) {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    private fun showQuickMenuFor(pet: DesktopPetView) {
        showMenuContainer(pet.posX, pet.posY) { addBtn ->
            addBtn("Laser", true) { spawnToy(ToyType.LASER) }
            addBtn("Toy", false) { spawnToy(ToyType.YARN) }
            addBtn("Snack", false) { spawnToy(ToyType.entries.filter { it.isSnack }.random()) }
            addBtn(if (settings.renderStyle == RenderStyle.HD_SMOOTH) "Pixel" else "HD", false) {
                val next = if (settings.renderStyle == RenderStyle.HD_SMOOTH) RenderStyle.PIXEL_RETRO else RenderStyle.HD_SMOOTH
                settings = settings.copy(renderStyle = next)
                PetPrefs.save(this, settings)
                syncInPlace()
            }
            addBtn("Nap", false) {
                pet.vx = 0f; pet.state = PetState.SLEEP; pet.stateTimer = 10f
            }
            addBtn("Dance", false) {
                pet.happyTimer = 2.5f; repeat(3) { pet.spawnParticle(1) }
                pet.state = PetState.DANCE; pet.stateTimer = 3.2f; PetSoundEngine.playGreet()
            }
            addBtn("Studio", false) {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    private fun showMenuContainer(
        anchorX: Float,
        anchorY: Float,
        populate: ((String, Boolean, () -> Unit) -> Unit) -> Unit
    ) {
        dismissQuickMenu()
        val t = settings.uiTheme
        val pad = dpToPx(6)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(t.surfaceHex))
                cornerRadius = dpToPx(14).toFloat()
                setStroke(dpToPx(1), Color.parseColor(t.borderHex))
            }
        }

        val addBtn: (String, Boolean, () -> Unit) -> Unit = { label, accent, onClick ->
            val btn = Button(this).apply {
                text = label
                textSize = 11f
                setTextColor(Color.parseColor(if (accent) "#FFFFFF" else t.inkHex))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (accent) t.accentHex else t.surfaceAltHex))
                    cornerRadius = dpToPx(9).toFloat()
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dpToPx(32)
                ).apply { setMargins(dpToPx(2), 0, dpToPx(2), 0) }
                setPadding(dpToPx(8), 0, dpToPx(8), 0)
                minWidth = 0
                minimumWidth = 0
                setOnClickListener {
                    dismissQuickMenu()
                    onClick()
                }
            }
            container.addView(btn)
        }

        populate(addBtn)

        container.measure(
            View.MeasureSpec.makeMeasureSpec(screenW, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(dpToPx(60), View.MeasureSpec.AT_MOST)
        )
        val mw = container.measuredWidth.coerceAtLeast(dpToPx(140))
        val mh = container.measuredHeight.coerceAtLeast(dpToPx(44))
        val menuX = (anchorX + petSizePx * 0.5f - mw * 0.5f).toInt()
            .coerceIn(minX.toInt() + dpToPx(8), max(minX.toInt() + dpToPx(8), screenW - mw - dpToPx(8)))
        val menuY = (anchorY - mh - dpToPx(8)).toInt().coerceAtLeast(minY.toInt() + dpToPx(8))

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = menuX
            y = menuY
        }

        quickMenuView = container
        windowManager.addView(container, lp)
        menuHandler.postDelayed(dismissMenuRunnable, 4800L)
    }

    private fun dismissQuickMenu() {
        menuHandler.removeCallbacks(dismissMenuRunnable)
        quickMenuView?.let { v ->
            if (v.isAttachedToWindow) windowManager.removeViewImmediate(v)
        }
        quickMenuView = null
    }

    private fun refreshBounds() {
        val extraBottomPx = dpToPx(settings.taskbarOffsetDp)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.maximumWindowMetrics
            val bounds = metrics.bounds
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            screenW = bounds.width()
            minX = insets.left.toFloat()
            minY = insets.top.toFloat()
            maxX = max(minX, (bounds.width() - insets.right - petSizePx).toFloat())
            maxY = max(minY, (bounds.height() - insets.bottom - extraBottomPx - petSizePx).toFloat())
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            screenW = dm.widthPixels
            minX = 0f
            minY = dpToPx(24).toFloat()
            maxX = max(0f, (dm.widthPixels - petSizePx).toFloat())
            maxY = max(minY, (dm.heightPixels - extraBottomPx - petSizePx).toFloat())
        }
    }

    private fun startLoop() {
        if (loopRunning) return
        loopRunning = true
        lastFrameNs = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun stopLoop() {
        loopRunning = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!loopRunning) return
        val dt = if (lastFrameNs == 0L) 0.016f
        else ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = frameTimeNanos

        val boxes = if (settings.allowBoxJumping && BoxRadar.isServiceConnected) BoxRadar.boxes else emptyList()

        stepToy(dt, boxes)
        for (pet in pets) {
            stepPet(pet, dt, boxes)
            if (!pet.insideHouse) pet.invalidate()
        }
        separateOverlappingPets(dt)
        checkInterPetGreetings()

        houseView?.let { hv ->
            hv.animTime += dt
            hv.occupants = pets.count { it.insideHouse }
            hv.invalidate()
        }

        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun stepToy(dt: Float, boxes: List<PlatformRect>) {
        val tv = toyView ?: return
        val lp = toyParams ?: return
        tv.lifeLeft -= dt
        if (tv.lifeLeft <= 0f) {
            removeToy()
            return
        }

        val toyMaxX = max(minX, maxX + petSizePx - toySizePx)
        val toyMaxY = max(minY, maxY + petSizePx - toySizePx)

        if (tv.toyType == ToyType.LASER) {
            tv.laserPhase += dt
            val wSpan = (toyMaxX - minX) * 0.42f
            val hSpan = (toyMaxY - minY) * 0.35f
            val cx = (minX + toyMaxX) * 0.5f
            val cy = minY + (toyMaxY - minY) * 0.62f
            tv.posX = (cx + sin(tv.laserPhase * 1.4f) * wSpan).coerceIn(minX, toyMaxX)
            tv.posY = (cy + cos(tv.laserPhase * 2.1f) * hSpan).coerceIn(minY, toyMaxY)
        } else {
            val prevBottom = tv.posY + toySizePx
            tv.vy += 1550f * dt
            tv.posX += tv.vx * dt
            tv.posY += tv.vy * dt
            tv.rotDeg = (tv.rotDeg + tv.vx * dt * 0.6f) % 360f

            if (tv.posX <= minX) {
                tv.posX = minX
                tv.vx = abs(tv.vx) * 0.85f
            } else if (tv.posX >= toyMaxX) {
                tv.posX = toyMaxX
                tv.vx = -abs(tv.vx) * 0.85f
            }

            if (tv.vy > 0f) {
                val centerX = tv.posX + toySizePx * 0.5f
                val newBottom = tv.posY + toySizePx
                for (b in boxes) {
                    if (centerX >= b.left && centerX <= b.right && prevBottom <= b.top + 18 && newBottom >= b.top) {
                        tv.posY = (b.top - toySizePx).toFloat()
                        if (abs(tv.vy) > 150f) {
                            tv.vy = -tv.vy * 0.52f
                            PetSoundEngine.playBounce()
                        } else {
                            tv.vy = 0f
                        }
                        tv.vx *= 0.96f
                        break
                    }
                }
            }

            if (tv.posY >= toyMaxY) {
                tv.posY = toyMaxY
                if (abs(tv.vy) > 160f) {
                    tv.vy = -tv.vy * 0.55f
                    PetSoundEngine.playBounce()
                } else {
                    tv.vy = 0f
                }
                tv.vx *= 0.96f
            }
        }

        lp.x = tv.posX.toInt()
        lp.y = tv.posY.toInt()
        if (tv.isAttachedToWindow) windowManager.updateViewLayout(tv, lp)
        tv.invalidate()
    }

    private fun stepPet(pet: DesktopPetView, dt: Float, boxes: List<PlatformRect>) {
        pet.animTime += dt
        if (pet.happyTimer > 0f) pet.happyTimer = max(0f, pet.happyTimer - dt)
        if (pet.greetCooldown > 0f) pet.greetCooldown = max(0f, pet.greetCooldown - dt)
        pet.blinkTimer -= dt
        if (pet.blinkTimer < -0.14f) pet.blinkTimer = 2.4f + Random.nextFloat() * 3.5f

        val it = pet.particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life += dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            if (p.life >= p.maxLife) it.remove()
        }

        if (pet.insideHouse) return

        val speedScale = max(0.85f, petSizePx / 200f)
        val hv = houseView

        // Walking home to Corner Pet House
        if (pet.goingHome && hv != null && pet.state != PetState.DRAGGED) {
            val doorX = (hv.posX + houseSizePx * 0.35f - petSizePx * 0.5f).coerceIn(minX, maxX)
            val dx = doorX - pet.posX
            if (abs(dx) < petSizePx * 0.35f && abs(pet.posY - maxY) < petSizePx * 0.4f) {
                pet.insideHouse = true
                pet.goingHome = false
                pet.visibility = View.INVISIBLE
                PetSoundEngine.playPet()
                return
            } else if (pet.state == PetState.WALK_FLOOR || pet.state == PetState.SIT || pet.state == PetState.SLEEP) {
                pet.standingBox = null
                pet.state = PetState.WALK_FLOOR
                pet.vx = (if (dx >= 0f) 1f else -1f) * 230f * speedScale
                pet.facingRight = dx >= 0f
            }
        }

        val activeToy = toyView
        if (activeToy != null && !pet.goingHome && pet.state != PetState.DRAGGED) {
            val petCx = pet.posX + petSizePx * 0.5f
            val petCy = pet.posY + petSizePx * 0.6f
            val toyCx = activeToy.posX + toySizePx * 0.5f
            val toyCy = activeToy.posY + toySizePx * 0.5f
            if (abs(petCx - toyCx) < petSizePx * 0.45f && abs(petCy - toyCy) < petSizePx * 0.45f) {
                if (activeToy.toyType.isSnack) {
                    removeToy()
                    pet.happyTimer = 2.0f
                    repeat(4) { pet.spawnParticle(0) }
                    pet.state = PetState.DANCE
                    pet.stateTimer = 2.2f
                    PetSoundEngine.playEat()
                } else if (activeToy.toyType == ToyType.LASER) {
                    pet.happyTimer = 0.4f
                    if (Random.nextFloat() < dt * 4f) pet.spawnParticle(1)
                } else {
                    activeToy.vx = (if (petCx < toyCx) 1f else -1f) * (240f + Random.nextFloat() * 140f)
                    activeToy.vy = -380f - Random.nextFloat() * 150f
                    pet.happyTimer = 0.8f
                    pet.spawnParticle(1)
                    PetSoundEngine.playBounce()
                }
            } else if (pet.state == PetState.SIT || pet.state == PetState.SLEEP || pet.state == PetState.WALK_FLOOR) {
                pet.state = PetState.WALK_FLOOR
                val dir = if (toyCx > petCx) 1f else -1f
                pet.vx = dir * (if (activeToy.toyType == ToyType.LASER) 295f else 240f) * speedScale
                pet.facingRight = dir > 0f
                if (toyCy < petCy - petSizePx * 0.45f && pet.vy == 0f && Random.nextFloat() < dt * 2.5f) {
                    pet.standingBox = null
                    pet.state = PetState.FALLING
                    pet.vy = -660f * speedScale
                    pet.vx = dir * 230f * speedScale
                    PetSoundEngine.playJump()
                }
            }
        }

        var moved = false

        when (pet.state) {
            PetState.DRAGGED -> {}

            PetState.FALLING -> {
                val prevBottom = pet.posY + petSizePx
                val g = 1700f * speedScale
                pet.vy += g * dt
                pet.posX += pet.vx * dt
                pet.posY += pet.vy * dt
                pet.vx *= 0.988f

                if (pet.posX <= minX) {
                    pet.posX = minX
                    if (settings.allowClimbing && Random.nextFloat() < 0.32f && pet.posY < maxY - 40f) {
                        pet.state = PetState.CLIMB_LEFT
                        pet.vy = -115f * speedScale
                        pet.stateTimer = 3f + Random.nextFloat() * 3.5f
                    } else {
                        pet.vx = abs(pet.vx) * 0.6f
                    }
                } else if (pet.posX >= maxX) {
                    pet.posX = maxX
                    if (settings.allowClimbing && Random.nextFloat() < 0.32f && pet.posY < maxY - 40f) {
                        pet.state = PetState.CLIMB_RIGHT
                        pet.vy = -115f * speedScale
                        pet.stateTimer = 3f + Random.nextFloat() * 3.5f
                    } else {
                        pet.vx = -abs(pet.vx) * 0.6f
                    }
                }

                var landedOnBox: PlatformRect? = null
                if (pet.vy > 0f && boxes.isNotEmpty() && !pet.goingHome) {
                    val footX = pet.posX + petSizePx * 0.5f
                    val newBottom = pet.posY + petSizePx
                    for (b in boxes) {
                        if (footX >= b.left + 8 && footX <= b.right - 8 &&
                            prevBottom <= b.top + 24 && newBottom >= b.top &&
                            b.top - petSizePx >= minY + 12
                        ) {
                            landedOnBox = b
                            break
                        }
                    }
                }

                if (landedOnBox != null) {
                    pet.posY = (landedOnBox.top - petSizePx).toFloat()
                    pet.vy = 0f
                    pet.standingBox = landedOnBox
                    pet.state = PetState.WALK_FLOOR
                    pet.stateTimer = 3.5f + Random.nextFloat() * 4f
                    if (abs(pet.vx) < 40f) {
                        pet.vx = (if (pet.facingRight) 1f else -1f) * 115f * speedScale
                    }
                } else if (pet.posY >= maxY) {
                    pet.posY = maxY
                    pet.vy = 0f
                    pet.standingBox = null
                    pet.state = PetState.WALK_FLOOR
                    pet.stateTimer = 3.5f + Random.nextFloat() * 4f
                    if (abs(pet.vx) < 35f) {
                        pet.vx = (if (pet.facingRight) 1f else -1f) * (100f + Random.nextFloat() * 55f) * speedScale
                    }
                } else if (pet.posY < minY) {
                    pet.posY = minY
                    pet.vy = 40f
                }
                moved = true
            }

            PetState.WALK_FLOOR -> {
                val box = pet.standingBox
                if (box != null) {
                    val footX = pet.posX + petSizePx * 0.5f
                    val stillValid = boxes.any { it.left == box.left && it.top == box.top && it.right == box.right }
                    if (!stillValid || footX < box.left - 4 || footX > box.right + 4) {
                        pet.standingBox = null
                        pet.state = PetState.FALLING
                        pet.vy = 20f
                    } else {
                        pet.posY = (box.top - petSizePx).toFloat()
                    }
                } else {
                    pet.posY = maxY
                }

                pet.posX += pet.vx * dt
                pet.facingRight = pet.vx >= 0f
                pet.stateTimer -= dt

                // Smart projectile jump onto higher chat box / app window!
                if (boxes.isNotEmpty() && activeToy == null && !pet.goingHome && Random.nextFloat() < dt * 0.58f) {
                    val footX = pet.posX + petSizePx * 0.5f
                    val curY = pet.posY + petSizePx
                    val target = boxes.firstOrNull { b ->
                        b.top < curY - 30 && b.top > curY - petSizePx * 2.8f &&
                            abs((b.left + b.right) * 0.5f - footX) < petSizePx * 2.5f &&
                            b.top - petSizePx >= minY + 16
                    }
                    if (target != null) {
                        val dh = (curY - target.top) + 38f
                        val g = 1700f * speedScale
                        pet.standingBox = null
                        pet.state = PetState.FALLING
                        val targetCx = (target.left + target.right) * 0.5f
                        pet.vx = (if (targetCx > footX) 1f else -1f) * 195f * speedScale
                        pet.vy = -sqrt(2f * g * dh)
                        pet.facingRight = pet.vx >= 0f
                        PetSoundEngine.playJump()
                    }
                }

                if (pet.posX <= minX) {
                    pet.posX = minX
                    if (settings.allowClimbing && !pet.goingHome && Random.nextFloat() < 0.52f) {
                        pet.standingBox = null
                        pet.state = PetState.CLIMB_LEFT
                        pet.vy = -(95f + Random.nextFloat() * 40f) * speedScale
                        pet.stateTimer = 3f + Random.nextFloat() * 4f
                    } else {
                        pet.vx = abs(pet.vx)
                        pet.facingRight = true
                    }
                } else if (pet.posX >= maxX) {
                    pet.posX = maxX
                    if (settings.allowClimbing && !pet.goingHome && Random.nextFloat() < 0.52f) {
                        pet.standingBox = null
                        pet.state = PetState.CLIMB_RIGHT
                        pet.vy = -(95f + Random.nextFloat() * 40f) * speedScale
                        pet.stateTimer = 3f + Random.nextFloat() * 4f
                    } else {
                        pet.vx = -abs(pet.vx)
                        pet.facingRight = false
                    }
                } else if (pet.stateTimer <= 0f && activeToy == null && !pet.goingHome) {
                    val roll = Random.nextFloat()
                    when {
                        roll < 0.24f -> {
                            pet.state = PetState.SIT; pet.stateTimer = 3f + Random.nextFloat() * 3.5f; pet.vx = 0f
                        }
                        roll < 0.36f -> {
                            pet.state = PetState.GROOM; pet.stateTimer = 2.6f; pet.vx = 0f
                        }
                        roll < 0.46f -> {
                            pet.state = PetState.YAWN; pet.stateTimer = 1.6f; pet.vx = 0f
                        }
                        roll < 0.56f -> {
                            pet.state = PetState.SLEEP; pet.stateTimer = 5f + Random.nextFloat() * 6f; pet.vx = 0f
                        }
                        roll < 0.68f && pet.standingBox != null -> {
                            pet.standingBox = null; pet.state = PetState.FALLING; pet.vy = -260f * speedScale; PetSoundEngine.playJump()
                        }
                        else -> {
                            val dir = if (Random.nextBoolean()) 1f else -1f
                            pet.vx = dir * (95f + Random.nextFloat() * 65f) * speedScale
                            pet.stateTimer = 3f + Random.nextFloat() * 4.5f
                        }
                    }
                }
                moved = true
            }

            PetState.ZOOMIES -> {
                pet.vy += 1550f * speedScale * dt
                pet.posX += pet.vx * dt
                pet.posY += pet.vy * dt
                pet.spinDeg = if (pet.posY < maxY - 12f) (pet.spinDeg + 460f * dt) % 360f else 0f

                if (pet.posY >= maxY) {
                    pet.posY = maxY
                    pet.spinDeg = 0f
                    pet.vy = if (Random.nextFloat() < 0.35f) -320f * speedScale else 0f
                }
                if (pet.posX <= minX) {
                    pet.posX = minX; pet.vx = abs(pet.vx)
                } else if (pet.posX >= maxX) {
                    pet.posX = maxX; pet.vx = -abs(pet.vx)
                }
                pet.facingRight = pet.vx >= 0f
                pet.stateTimer -= dt
                if (pet.stateTimer <= 0f && pet.posY >= maxY - 3f) {
                    pet.posY = maxY; pet.vy = 0f; pet.spinDeg = 0f
                    pet.state = PetState.SIT; pet.stateTimer = 2.2f
                }
                moved = true
            }

            PetState.DANCE, PetState.WAVE -> {
                pet.stateTimer -= dt
                if (Random.nextFloat() < dt * 2.0f) pet.spawnParticle(if (pet.state == PetState.DANCE) 1 else 0)
                if (pet.stateTimer <= 0f) {
                    pet.state = PetState.WALK_FLOOR
                    pet.vx = (if (pet.facingRight) 1f else -1f) * 115f * speedScale
                    pet.stateTimer = 4f
                }
            }

            PetState.GROOM, PetState.YAWN -> {
                pet.stateTimer -= dt
                if (pet.stateTimer <= 0f) {
                    if (pet.state == PetState.YAWN) {
                        pet.state = PetState.SLEEP; pet.stateTimer = 6f
                    } else {
                        pet.state = PetState.SIT; pet.stateTimer = 2.5f
                    }
                }
            }

            PetState.SIT -> {
                pet.stateTimer -= dt
                if (pet.stateTimer <= 0f) {
                    if (Random.nextFloat() < 0.32f) {
                        pet.state = PetState.YAWN; pet.stateTimer = 1.5f
                    } else {
                        pet.state = PetState.WALK_FLOOR
                        val dir = if (Random.nextBoolean()) 1f else -1f
                        pet.vx = dir * (95f + Random.nextFloat() * 55f) * speedScale
                        pet.stateTimer = 4f + Random.nextFloat() * 4f
                    }
                }
            }

            PetState.SLEEP -> {
                pet.stateTimer -= dt
                if (Random.nextFloat() < dt * 0.9f) pet.spawnParticle(2)
                if (pet.stateTimer <= 0f) {
                    pet.state = PetState.YAWN
                    pet.stateTimer = 1.3f
                }
            }

            PetState.CLIMB_LEFT -> {
                pet.posX = minX
                pet.posY += pet.vy * dt
                pet.stateTimer -= dt
                if (pet.posY <= minY) {
                    pet.posY = minY; pet.state = PetState.WALK_CEILING
                    pet.vx = (95f + Random.nextFloat() * 45f) * speedScale; pet.facingRight = true; pet.stateTimer = 3.5f + Random.nextFloat() * 4f
                } else if (pet.posY >= maxY) {
                    pet.posY = maxY; pet.state = PetState.WALK_FLOOR; pet.vx = 110f * speedScale; pet.stateTimer = 4f
                } else if (pet.stateTimer <= 0f) {
                    if (Random.nextFloat() < 0.38f) {
                        pet.state = PetState.FALLING; pet.vx = (150f + Random.nextFloat() * 140f) * speedScale; pet.vy = -120f * speedScale
                    } else {
                        pet.vy = if (pet.vy < 0f) 90f * speedScale else -105f * speedScale; pet.stateTimer = 2.5f + Random.nextFloat() * 3f
                    }
                }
                moved = true
            }

            PetState.CLIMB_RIGHT -> {
                pet.posX = maxX
                pet.posY += pet.vy * dt
                pet.stateTimer -= dt
                if (pet.posY <= minY) {
                    pet.posY = minY; pet.state = PetState.WALK_CEILING
                    pet.vx = -(95f + Random.nextFloat() * 45f) * speedScale; pet.facingRight = false; pet.stateTimer = 3.5f + Random.nextFloat() * 4f
                } else if (pet.posY >= maxY) {
                    pet.posY = maxY; pet.state = PetState.WALK_FLOOR; pet.vx = -110f * speedScale; pet.stateTimer = 4f
                } else if (pet.stateTimer <= 0f) {
                    if (Random.nextFloat() < 0.38f) {
                        pet.state = PetState.FALLING; pet.vx = -(150f + Random.nextFloat() * 140f) * speedScale; pet.vy = -120f * speedScale
                    } else {
                        pet.vy = if (pet.vy < 0f) 90f * speedScale else -105f * speedScale; pet.stateTimer = 2.5f + Random.nextFloat() * 3f
                    }
                }
                moved = true
            }

            PetState.WALK_CEILING -> {
                pet.posY = minY
                pet.posX += pet.vx * dt
                pet.facingRight = pet.vx >= 0f
                pet.stateTimer -= dt
                if (pet.posX <= minX) {
                    pet.posX = minX; pet.state = PetState.CLIMB_LEFT; pet.vy = 100f * speedScale; pet.stateTimer = 3f
                } else if (pet.posX >= maxX) {
                    pet.posX = maxX; pet.state = PetState.CLIMB_RIGHT; pet.vy = 100f * speedScale; pet.stateTimer = 3f
                } else if (pet.stateTimer <= 0f) {
                    pet.state = PetState.FALLING; pet.vy = 40f
                }
                moved = true
            }
        }

        if (moved) updateViewPos(pet, pet.posX.toInt(), pet.posY.toInt())
    }

    private fun separateOverlappingPets(dt: Float) {
        if (pets.size < 2) return
        val minGap = petSizePx * 0.45f
        for (i in 0 until pets.size) {
            val a = pets[i]
            if (a.insideHouse || a.goingHome || a.state == PetState.DRAGGED) continue
            for (j in i + 1 until pets.size) {
                val b = pets[j]
                if (b.insideHouse || b.goingHome || b.state == PetState.DRAGGED) continue
                val dx = a.posX - b.posX
                val dy = a.posY - b.posY
                if (abs(dx) < minGap && abs(dy) < petSizePx * 0.25f) {
                    val push = (if (dx >= 0f) 1f else -1f) * 65f * dt
                    a.posX = (a.posX + push).coerceIn(minX, maxX)
                    b.posX = (b.posX - push).coerceIn(minX, maxX)
                    updateViewPos(a, a.posX.toInt(), a.posY.toInt())
                    updateViewPos(b, b.posX.toInt(), b.posY.toInt())
                }
            }
        }
    }

    private fun checkInterPetGreetings() {
        if (pets.size < 2) return
        for (i in 0 until pets.size) {
            val a = pets[i]
            if (a.insideHouse || a.goingHome || a.greetCooldown > 0f || a.state != PetState.WALK_FLOOR) continue
            for (j in i + 1 until pets.size) {
                val b = pets[j]
                if (b.insideHouse || b.goingHome || b.greetCooldown > 0f || b.state != PetState.WALK_FLOOR) continue
                if (abs(a.posX - b.posX) < petSizePx * 0.65f && abs(a.posY - b.posY) < petSizePx * 0.35f) {
                    a.greetCooldown = 11f
                    b.greetCooldown = 11f
                    a.happyTimer = 1.4f
                    b.happyTimer = 1.4f
                    a.facingRight = b.posX > a.posX
                    b.facingRight = a.posX > b.posX
                    a.state = PetState.WAVE
                    b.state = PetState.WAVE
                    a.stateTimer = 1.7f
                    b.stateTimer = 1.7f
                    a.spawnParticle(0)
                    b.spawnParticle(0)
                    PetSoundEngine.playGreet()
                }
            }
        }
    }

    private fun updateViewPos(view: DesktopPetView, x: Int, y: Int) {
        val lp = petParams[view] ?: return
        if (lp.x != x || lp.y != y) {
            lp.x = x
            lp.y = y
            if (view.isAttachedToWindow) windowManager.updateViewLayout(view, lp)
        }
    }

    private fun clearAllPets() {
        for (v in pets) {
            if (v.isAttachedToWindow) windowManager.removeViewImmediate(v)
        }
        pets.clear()
        petParams.clear()
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).roundToInt().coerceAtLeast(1)

    override fun onDestroy() {
        isRunning = false
        stopLoop()
        dismissQuickMenu()
        removeToy()
        removeHouse()
        clearAllPets()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
