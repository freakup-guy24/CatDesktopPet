package com.offline.catpet

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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

class CatPetService : Service(), Choreographer.FrameCallback, SensorEventListener {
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
        const val ACTION_WATER_REMIND = "com.offline.catpet.WATER_REMIND"
        const val ACTION_TEST_MISCHIEF = "com.offline.catpet.TEST_MISCHIEF"
        private const val CHANNEL_ID = "cat_pet_channel"
        private const val NOTIFICATION_ID = 1042
        @Volatile var isRunning: Boolean = false; private set
    }

    private lateinit var windowManager: WindowManager
    private var sensorManager: SensorManager? = null
    private var settings = PetSettings()
    private val pets = mutableListOf<DesktopPetView>()
    private val petParams = HashMap<DesktopPetView, WindowManager.LayoutParams>()
    private var houseView: PetHouseOverlayView? = null; private var houseParams: WindowManager.LayoutParams? = null
    private var toyView: ToyOverlayView? = null; private var toyParams: WindowManager.LayoutParams? = null
    private var quickMenuView: LinearLayout? = null
    private val menuHandler = Handler(Looper.getMainLooper())
    private val dismissMenuRunnable = Runnable { dismissQuickMenu() }

    private var minX = 0f; private var maxX = 1080f; private var minY = 0f; private var maxY = 720f
    private var screenW = 1080; private var petSizePx = 192; private var houseSizePx = 220; private var toySizePx = 96
    private var loopRunning = false; private var lastFrameNs = 0L
    private var waterTimerSec = 0f; private var eyeTimerSec = 0f; private var mischiefTimerSec = 25f; private var appCtrlCooldownSec = 90f

    override fun onCreate() { super.onCreate(); windowManager = getSystemService(WINDOW_SERVICE) as WindowManager; registerStepSensor() }
    private fun registerStepSensor() {
        try {
            sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
            sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let { sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        } catch (_: Exception) {}
    }
    override fun onSensorChanged(ev: SensorEvent?) {
        if (ev?.sensor?.type == Sensor.TYPE_STEP_COUNTER) ev.values.firstOrNull()?.toInt()?.let { WellbeingManager.recordHardwareStepTotal(this, it) }
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            ACTION_RELOAD -> { if (isRunning) syncInPlace(); return START_STICKY }
            ACTION_DROP_TOY -> { if (isRunning) spawnToy(ToyType.YARN); return START_STICKY }
            ACTION_LASER -> { if (isRunning) spawnToy(ToyType.LASER); return START_STICKY }
            ACTION_DROP_SNACK -> { if (isRunning) spawnToy(ToyType.entries.filter { it.isSnack }.random()); return START_STICKY }
            ACTION_PARTY -> { if (isRunning) triggerParty(); return START_STICKY }
            ACTION_NAP_ALL -> { if (isRunning) pets.forEach { p -> p.goingHome = false; if (p.insideHouse) releasePetFromHouse(p); p.vx = 0f; p.state = PetState.SLEEP; p.stateTimer = 12f }; return START_STICKY }
            ACTION_CALL_HOME -> { if (isRunning) callAllPetsHome(); return START_STICKY }
            ACTION_RELEASE_HOME -> { if (isRunning) releaseAllPetsFromHouse(); return START_STICKY }
            ACTION_WATER_REMIND -> { if (isRunning) triggerWaterReminder(); return START_STICKY }
            ACTION_TEST_MISCHIEF -> { if (isRunning) performMischief(forceAppAction = settings.allowAppControl); return START_STICKY }
            else -> {
                if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
                startForegroundWithNotification(); syncInPlace(); startLoop(); isRunning = true; return START_STICKY
            }
        }
    }

    private fun startForegroundWithNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Ryoku Desktop Pets", NotificationManager.IMPORTANCE_LOW))
        val openI = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val waterI = PendingIntent.getService(this, 1, Intent(this, CatPetService::class.java).setAction(ACTION_WATER_REMIND), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val laserI = PendingIntent.getService(this, 2, Intent(this, CatPetService::class.java).setAction(ACTION_LASER), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stopI = PendingIntent.getService(this, 3, Intent(this, CatPetService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = NotificationCompat.Builder(this, CHANNEL_ID).setSmallIcon(R.drawable.ic_cat)
            .setContentTitle("Ryoku Pets active").setContentText("Hydration & wellbeing guard running offline")
            .setContentIntent(openI).addAction(0, "Water?", waterI).addAction(0, "Laser", laserI).addAction(0, "Stop", stopI).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(NOTIFICATION_ID, notif)
    }

    private fun syncInPlace() {
        settings = PetPrefs.load(this); PetSoundEngine.enabled = settings.soundEnabled
        petSizePx = dpToPx(settings.sizeDp); houseSizePx = dpToPx((settings.sizeDp * 1.15f).roundToInt().coerceIn(88, 175)); toySizePx = dpToPx((settings.sizeDp * 0.44f).roundToInt().coerceIn(34, 66))
        refreshBounds()
        if (settings.houseEnabled) ensureHouseShown() else { removeHouse(); pets.forEach { if (it.insideHouse) releasePetFromHouse(it) } }
        val desired = settings.squad.map { it.id }.toSet()
        for (v in pets.filter { it.slot.id !in desired }) { if (v.isAttachedToWindow) windowManager.removeViewImmediate(v); pets.remove(v); petParams.remove(v) }
        val byId = pets.associateBy { it.slot.id }
        settings.squad.forEachIndexed { idx, slot ->
            val ex = byId[slot.id]
            if (ex != null) {
                ex.slot = slot; ex.renderStyle = settings.renderStyle; ex.pixelResolution = settings.pixelResolution; ex.showNameplate = settings.showNameplates
                petParams[ex]?.let { lp -> if (lp.width != petSizePx || lp.height != petSizePx) { lp.width = petSizePx; lp.height = petSizePx; if (ex.isAttachedToWindow) windowManager.updateViewLayout(ex, lp) } }
                ex.posX = ex.posX.coerceIn(minX, maxX); ex.posY = ex.posY.coerceIn(minY, maxY); updateViewPos(ex, ex.posX.toInt(), ex.posY.toInt())
            } else spawnSinglePet(slot, idx)
        }
    }

    private fun spawnSinglePet(slot: PetSlot, idx: Int) {
        val view = DesktopPetView(this, slot,
            onTap = { pet ->
                dismissQuickMenu()
                if (pet.isWaterPrompt) {
                    val ml = WellbeingManager.addWater(this, 250)
                    pet.showBubble("+250ml! (${String.format("%.1f", ml / 1000f)}/${String.format("%.1f", settings.waterGoalMl / 1000f)}L)", 3.5f, false)
                    pet.happyTimer = 2.0f; repeat(4) { pet.spawnParticle(0) }; PetSoundEngine.playEat()
                } else {
                    pet.happyTimer = 1.6f; repeat(3) { pet.spawnParticle(0) }; PetSoundEngine.playPet()
                    if (pet.state == PetState.SLEEP || pet.state == PetState.YAWN) { pet.state = PetState.WAVE; pet.stateTimer = 1.8f }
                }
            },
            onDoubleTap = { pet ->
                dismissQuickMenu(); pet.happyTimer = 2.0f; repeat(3) { pet.spawnParticle(1) }; PetSoundEngine.playJump()
                pet.standingBox = null; pet.goingHome = false; pet.state = PetState.ZOOMIES; pet.stateTimer = 3.2f
                pet.vx = if (pet.facingRight) 360f else -360f; pet.vy = -450f
            },
            onSecondaryAction = { pet -> showQuickMenuFor(pet) },
            onDragStart = { pet -> dismissQuickMenu(); pet.standingBox = null; pet.goingHome = false; pet.state = PetState.DRAGGED; pet.vx = 0f; pet.vy = 0f },
            onDragMove = { pet, nx, ny -> pet.posX = nx.coerceIn(minX, maxX); pet.posY = ny.coerceIn(minY, maxY); updateViewPos(pet, pet.posX.toInt(), pet.posY.toInt()) },
            onDragEnd = { pet, tvx, tvy -> pet.vx = tvx; pet.vy = tvy; pet.state = PetState.FALLING }
        ).apply { renderStyle = settings.renderStyle; pixelResolution = settings.pixelResolution; showNameplate = settings.showNameplates }

        val hv = houseView
        if (hv != null) { view.posX = (hv.posX - petSizePx * 0.2f - idx * 35f).coerceIn(minX, maxX); view.posY = maxY; view.state = PetState.FALLING; view.vy = -260f - idx * 40f; view.vx = -120f - Random.nextFloat() * 80f; view.facingRight = false }
        else { view.posX = (maxX - 60f - idx * 90f).coerceIn(minX, maxX); view.posY = maxY; view.state = PetState.WALK_FLOOR; view.vx = -115f; view.facingRight = false }

        val lp = WindowManager.LayoutParams(petSizePx, petSizePx, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = view.posX.toInt(); y = view.posY.toInt() }
        pets.add(view); petParams[view] = lp; windowManager.addView(view, lp)
    }

    private fun triggerWaterReminder() {
        releaseAllPetsFromHouse(); val pet = pets.firstOrNull() ?: return
        val ml = WellbeingManager.getWaterToday(this)
        pet.showBubble("Water! Tap +250ml (${String.format("%.1f", ml / 1000f)}/${String.format("%.1f", settings.waterGoalMl / 1000f)}L)", 9.0f, true)
        pet.happyTimer = 1.4f; pet.state = PetState.WAVE; pet.stateTimer = 2.6f; PetSoundEngine.playGreet()
    }
    private fun triggerEyeReminder() {
        val pet = pets.lastOrNull() ?: return; if (pet.insideHouse) return
        WellbeingManager.addBreakCompleted(this); pet.showBubble("20-20-20! Rest eyes!", 6.0f, false); pet.state = PetState.WAVE; pet.stateTimer = 2.2f; PetSoundEngine.playPet()
    }
    private fun performMischief(forceAppAction: Boolean = false) {
        if (pets.isEmpty() || settings.mischiefLevel == MischiefLevel.OFF) return
        val pet = pets.filter { !it.insideHouse && it.state != PetState.DRAGGED }.randomOrNull() ?: return
        pet.showBubble(listOf("pet me >:3", "my turn on pc!", "boop!!", "pay attention 2 me", "climb climb", "im blocking u lol", "stretch ur back!").random(), 4.2f)
        repeat(3) { pet.spawnParticle(3) }
        when (settings.mischiefLevel) {
            MischiefLevel.GENTLE -> { pet.state = PetState.WAVE; pet.stateTimer = 1.8f; PetSoundEngine.playPet() }
            MischiefLevel.PLAYFUL -> {
                pet.standingBox = null; pet.state = PetState.FALLING; pet.posX = (minX + maxX) * (0.3f + Random.nextFloat() * 0.4f)
                pet.vy = -520f; pet.vx = (if (Random.nextBoolean()) 1f else -1f) * 160f; PetSoundEngine.playJump()
            }
            MischiefLevel.CHAOS -> {
                pet.standingBox = null; pet.state = PetState.ZOOMIES; pet.stateTimer = 2.5f; pet.vx = (if (Random.nextBoolean()) 1f else -1f) * 320f; pet.vy = -420f; PetSoundEngine.playJump()
                val acc = BoxRadar.activeService
                if (acc != null && settings.allowAppControl && (forceAppAction || appCtrlCooldownSec <= 0f)) {
                    appCtrlCooldownSec = 150f
                    when (Random.nextInt(3)) {
                        0 -> { pet.showBubble("oops hit Back! :P", 3.5f); acc.triggerBack() }
                        1 -> { pet.showBubble("closed app! >:3", 3.5f); acc.triggerHome() }
                        else -> { pet.showBubble("pulled notifications!", 3.5f); acc.triggerShade() }
                    }
                }
            }
            MischiefLevel.OFF -> {}
        }
    }

    private fun ensureHouseShown() {
        val houseMaxX = max(minX, maxX + petSizePx - houseSizePx); val houseY = max(minY, maxY + petSizePx - houseSizePx)
        val existing = houseView
        if (existing != null) {
            existing.houseStyle = settings.houseStyle
            houseParams?.let { lp -> lp.width = houseSizePx; lp.height = houseSizePx; existing.posX = (minX + (houseMaxX - minX) * settings.houseXRatio).coerceIn(minX, houseMaxX); existing.posY = houseY; lp.x = existing.posX.toInt(); lp.y = existing.posY.toInt(); if (existing.isAttachedToWindow) windowManager.updateViewLayout(existing, lp) }
            return
        }
        val hv = PetHouseOverlayView(this, settings.houseStyle,
            onTapHouse = { if (pets.any { it.insideHouse }) releaseAllPetsFromHouse() else callAllPetsHome() },
            onSecondaryHouse = { showHouseMenu() },
            onDragHouse = { nx ->
                val mhx = max(minX, maxX + petSizePx - houseSizePx); val cl = nx.coerceIn(minX, mhx)
                settings = settings.copy(houseXRatio = if (mhx > minX) (cl - minX) / (mhx - minX) else 0.9f); PetPrefs.save(this, settings)
                houseView?.let { v -> v.posX = cl; houseParams?.let { lp -> lp.x = cl.toInt(); if (v.isAttachedToWindow) windowManager.updateViewLayout(v, lp) } }
            }
        ).apply { posX = (minX + (houseMaxX - minX) * settings.houseXRatio).coerceIn(minX, houseMaxX); posY = houseY }
        val lp = WindowManager.LayoutParams(houseSizePx, houseSizePx, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = hv.posX.toInt(); y = hv.posY.toInt() }
        houseView = hv; houseParams = lp; windowManager.addView(hv, lp)
    }
    private fun removeHouse() { houseView?.let { if (it.isAttachedToWindow) windowManager.removeViewImmediate(it) }; houseView = null; houseParams = null }
    private fun callAllPetsHome() { if (houseView == null) return; PetSoundEngine.playGreet(); for (p in pets) if (!p.insideHouse) { p.goingHome = true; p.standingBox = null; p.state = PetState.WALK_FLOOR } }
    private fun releaseAllPetsFromHouse() { PetSoundEngine.playJump(); pets.forEachIndexed { idx, p -> if (p.insideHouse || p.goingHome) releasePetFromHouse(p, idx) } }
    private fun releasePetFromHouse(p: DesktopPetView, idx: Int = 0) {
        p.insideHouse = false; p.goingHome = false; p.visibility = View.VISIBLE
        houseView?.let { hv -> p.posX = (hv.posX - petSizePx * 0.25f).coerceIn(minX, maxX); p.posY = maxY }
        p.state = PetState.FALLING; p.vy = -320f - idx * 45f; p.vx = (if (p.posX > (minX + maxX) * 0.5f) -1f else 1f) * (140f + idx * 30f)
        p.facingRight = p.vx > 0f; p.happyTimer = 1.2f; p.spawnParticle(0); updateViewPos(p, p.posX.toInt(), p.posY.toInt())
    }
    private fun spawnToy(type: ToyType) {
        removeToy(); releaseAllPetsFromHouse()
        val tv = ToyOverlayView(this, type).apply {
            posX = (minX + maxX) * 0.5f + (Random.nextFloat() - 0.5f) * 200f; posY = if (type == ToyType.LASER) (minY + maxY) * 0.6f else minY + 90f
            vx = (if (Random.nextBoolean()) 1f else -1f) * (170f + Random.nextFloat() * 130f); vy = -120f; lifeLeft = if (type == ToyType.LASER) 15f else 18f
        }
        val lp = WindowManager.LayoutParams(toySizePx, toySizePx, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = tv.posX.toInt(); y = tv.posY.toInt() }
        toyView = tv; toyParams = lp; windowManager.addView(tv, lp); PetSoundEngine.playJump()
    }
    private fun removeToy() { toyView?.let { if (it.isAttachedToWindow) windowManager.removeViewImmediate(it) }; toyView = null; toyParams = null }
    private fun triggerParty() {
        releaseAllPetsFromHouse(); PetSoundEngine.playGreet()
        for (p in pets) { p.happyTimer = 2.5f; repeat(3) { p.spawnParticle(1) }; p.standingBox = null; p.state = PetState.ZOOMIES; p.stateTimer = 3.0f; p.vx = (if (Random.nextBoolean()) 1f else -1f) * (280f + Random.nextFloat() * 120f); p.vy = -440f - Random.nextFloat() * 120f }
    }
    private fun showHouseMenu() {
        val hv = houseView ?: return
        showMenuContainer(hv.posX, hv.posY) { addBtn ->
            addBtn("Call Home", true) { callAllPetsHome() }; addBtn("Release", false) { releaseAllPetsFromHouse() }
            addBtn("Switch House", false) { val s = HouseStyle.entries; settings = settings.copy(houseStyle = s[(s.indexOf(settings.houseStyle) + 1) % s.size]); PetPrefs.save(this, settings); syncInPlace() }
            addBtn("Studio", false) { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    private fun showQuickMenuFor(pet: DesktopPetView) {
        showMenuContainer(pet.posX, pet.posY) { addBtn ->
            addBtn("Laser", true) { spawnToy(ToyType.LASER) }; addBtn("Snack", false) { spawnToy(ToyType.entries.filter { it.isSnack }.random()) }
            addBtn("+250ml", false) { WellbeingManager.addWater(this, 250); pet.showBubble("Hydrated!", 2.8f); PetSoundEngine.playEat() }
            addBtn(if (settings.renderStyle == RenderStyle.HD_SMOOTH) "${settings.pixelResolution}x Px" else "HD", false) {
                val nx = if (settings.renderStyle == RenderStyle.HD_SMOOTH) RenderStyle.PIXEL_CUSTOM else RenderStyle.HD_SMOOTH
                settings = settings.copy(renderStyle = nx); PetPrefs.save(this, settings); syncInPlace()
            }
            addBtn("Mischief", false) { performMischief(forceAppAction = settings.allowAppControl) }
            addBtn("Studio", false) { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
    private fun showMenuContainer(anchorX: Float, anchorY: Float, populate: ((String, Boolean, () -> Unit) -> Unit) -> Unit) {
        dismissQuickMenu(); val t = settings.uiTheme; val pad = dpToPx(6)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply { setColor(Color.parseColor(t.surfaceHex)); cornerRadius = dpToPx(14).toFloat(); setStroke(dpToPx(1), Color.parseColor(t.borderHex)) }
        }
        val addBtn: (String, Boolean, () -> Unit) -> Unit = { lbl, acc, onClick ->
            container.addView(Button(this).apply {
                text = lbl; textSize = 11f; setTextColor(Color.parseColor(if (acc) "#FFFFFF" else t.inkHex))
                background = GradientDrawable().apply { setColor(Color.parseColor(if (acc) t.accentHex else t.surfaceAltHex)); cornerRadius = dpToPx(9).toFloat() }
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dpToPx(32)).apply { setMargins(dpToPx(2), 0, dpToPx(2), 0) }
                setPadding(dpToPx(8), 0, dpToPx(8), 0); minWidth = 0; minimumWidth = 0; setOnClickListener { dismissQuickMenu(); onClick() }
            })
        }
        populate(addBtn)
        container.measure(View.MeasureSpec.makeMeasureSpec(screenW, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(dpToPx(60), View.MeasureSpec.AT_MOST))
        val mw = container.measuredWidth.coerceAtLeast(dpToPx(140)); val mh = container.measuredHeight.coerceAtLeast(dpToPx(44))
        val mx = (anchorX + petSizePx * 0.5f - mw * 0.5f).toInt().coerceIn(minX.toInt() + dpToPx(8), max(minX.toInt() + dpToPx(8), screenW - mw - dpToPx(8)))
        val my = (anchorY - mh - dpToPx(8)).toInt().coerceAtLeast(minY.toInt() + dpToPx(8))
        val lp = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = mx; y = my }
        quickMenuView = container; windowManager.addView(container, lp); menuHandler.postDelayed(dismissMenuRunnable, 4800L)
    }
    private fun dismissQuickMenu() { menuHandler.removeCallbacks(dismissMenuRunnable); quickMenuView?.let { if (it.isAttachedToWindow) windowManager.removeViewImmediate(it) }; quickMenuView = null }

    private fun refreshBounds() {
        val eb = dpToPx(settings.taskbarOffsetDp)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val m = windowManager.maximumWindowMetrics; val b = m.bounds; val ins = m.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            screenW = b.width(); minX = ins.left.toFloat(); minY = ins.top.toFloat()
            maxX = max(minX, (b.width() - ins.right - petSizePx).toFloat()); maxY = max(minY, (b.height() - ins.bottom - eb - petSizePx).toFloat())
        } else {
            val dm = DisplayMetrics(); @Suppress("DEPRECATION") windowManager.defaultDisplay.getRealMetrics(dm)
            screenW = dm.widthPixels; minX = 0f; minY = dpToPx(24).toFloat(); maxX = max(0f, (dm.widthPixels - petSizePx).toFloat()); maxY = max(minY, (dm.heightPixels - eb - petSizePx).toFloat())
        }
    }
    private fun startLoop() { if (!loopRunning) { loopRunning = true; lastFrameNs = 0L; Choreographer.getInstance().postFrameCallback(this) } }
    private fun stopLoop() { loopRunning = false; Choreographer.getInstance().removeFrameCallback(this) }

    override fun doFrame(frameTimeNanos: Long) {
        if (!loopRunning) return
        val dt = if (lastFrameNs == 0L) 0.016f else ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = frameTimeNanos
        waterTimerSec += dt; if (waterTimerSec >= settings.waterReminderMins * 60f) { waterTimerSec = 0f; triggerWaterReminder() }
        eyeTimerSec += dt; if (eyeTimerSec >= settings.eyeBreakMins * 60f) { eyeTimerSec = 0f; triggerEyeReminder() }
        if (appCtrlCooldownSec > 0f) appCtrlCooldownSec -= dt
        if (settings.mischiefLevel != MischiefLevel.OFF) {
            mischiefTimerSec -= dt
            if (mischiefTimerSec <= 0f) {
                mischiefTimerSec = when (settings.mischiefLevel) { MischiefLevel.GENTLE -> 55f; MischiefLevel.PLAYFUL -> 35f; MischiefLevel.CHAOS -> 25f; MischiefLevel.OFF -> 999f } + Random.nextFloat() * 25f
                performMischief(false)
            }
        }
        val boxes = if (settings.allowBoxJumping && BoxRadar.isServiceConnected) BoxRadar.boxes else emptyList()
        stepToy(dt, boxes)
        for (pet in pets) { stepPet(pet, dt, boxes); if (!pet.insideHouse) pet.invalidate() }
        separateOverlappingPets(dt); checkInterPetGreetings()
        houseView?.let { it.animTime += dt; it.occupants = pets.count { p -> p.insideHouse }; it.invalidate() }
        Choreographer.getInstance().postFrameCallback(this)
    }

    private fun stepToy(dt: Float, boxes: List<PlatformRect>) {
        val tv = toyView ?: return; val lp = toyParams ?: return; tv.lifeLeft -= dt; if (tv.lifeLeft <= 0f) { removeToy(); return }
        val tmx = max(minX, maxX + petSizePx - toySizePx); val tmy = max(minY, maxY + petSizePx - toySizePx)
        if (tv.toyType == ToyType.LASER) {
            tv.laserPhase += dt; tv.posX = ((minX + tmx) * 0.5f + sin(tv.laserPhase * 1.4f) * (tmx - minX) * 0.42f).coerceIn(minX, tmx)
            tv.posY = (minY + (tmy - minY) * 0.62f + cos(tv.laserPhase * 2.1f) * (tmy - minY) * 0.35f).coerceIn(minY, tmy)
        } else {
            val pb = tv.posY + toySizePx; tv.vy += 1550f * dt; tv.posX += tv.vx * dt; tv.posY += tv.vy * dt; tv.rotDeg = (tv.rotDeg + tv.vx * dt * 0.6f) % 360f
            if (tv.posX <= minX) { tv.posX = minX; tv.vx = abs(tv.vx) * 0.85f } else if (tv.posX >= tmx) { tv.posX = tmx; tv.vx = -abs(tv.vx) * 0.85f }
            if (tv.vy > 0f) {
                val cx = tv.posX + toySizePx * 0.5f; val nb = tv.posY + toySizePx
                for (b in boxes) if (cx >= b.left && cx <= b.right && pb <= b.top + 18 && nb >= b.top) { tv.posY = (b.top - toySizePx).toFloat(); if (abs(tv.vy) > 150f) { tv.vy = -tv.vy * 0.52f; PetSoundEngine.playBounce() } else tv.vy = 0f; tv.vx *= 0.96f; break }
            }
            if (tv.posY >= tmy) { tv.posY = tmy; if (abs(tv.vy) > 160f) { tv.vy = -tv.vy * 0.55f; PetSoundEngine.playBounce() } else tv.vy = 0f; tv.vx *= 0.96f }
        }
        lp.x = tv.posX.toInt(); lp.y = tv.posY.toInt(); if (tv.isAttachedToWindow) windowManager.updateViewLayout(tv, lp); tv.invalidate()
    }

    private fun stepPet(pet: DesktopPetView, dt: Float, boxes: List<PlatformRect>) {
        pet.animTime += dt; if (pet.happyTimer > 0f) pet.happyTimer = max(0f, pet.happyTimer - dt); if (pet.greetCooldown > 0f) pet.greetCooldown = max(0f, pet.greetCooldown - dt)
        if (pet.speechTimer > 0f) { pet.speechTimer -= dt; if (pet.speechTimer <= 0f) { pet.speechText = null; pet.isWaterPrompt = false } }
        pet.blinkTimer -= dt; if (pet.blinkTimer < -0.14f) pet.blinkTimer = 2.4f + Random.nextFloat() * 3.5f
        val it = pet.particles.iterator(); while (it.hasNext()) { val p = it.next(); p.life += dt; p.x += p.vx * dt; p.y += p.vy * dt; if (p.life >= p.maxLife) it.remove() }
        if (pet.insideHouse) return
        val ss = max(0.85f, petSizePx / 200f); val hv = houseView
        if (pet.goingHome && hv != null && pet.state != PetState.DRAGGED) {
            val doorX = (hv.posX + houseSizePx * 0.35f - petSizePx * 0.5f).coerceIn(minX, maxX); val dx = doorX - pet.posX
            if (abs(dx) < petSizePx * 0.35f && abs(pet.posY - maxY) < petSizePx * 0.4f) { pet.insideHouse = true; pet.goingHome = false; pet.visibility = View.INVISIBLE; PetSoundEngine.playPet(); return }
            else if (pet.state == PetState.WALK_FLOOR || pet.state == PetState.SIT || pet.state == PetState.SLEEP) { pet.standingBox = null; pet.state = PetState.WALK_FLOOR; pet.vx = (if (dx >= 0f) 1f else -1f) * 230f * ss; pet.facingRight = dx >= 0f }
        }
        val toy = toyView
        if (toy != null && !pet.goingHome && pet.state != PetState.DRAGGED) {
            val px = pet.posX + petSizePx * 0.5f; val py = pet.posY + petSizePx * 0.6f; val tx = toy.posX + toySizePx * 0.5f; val ty = toy.posY + toySizePx * 0.5f
            if (abs(px - tx) < petSizePx * 0.45f && abs(py - ty) < petSizePx * 0.45f) {
                if (toy.toyType.isSnack) { removeToy(); pet.happyTimer = 2.0f; repeat(4) { pet.spawnParticle(0) }; pet.state = PetState.DANCE; pet.stateTimer = 2.2f; PetSoundEngine.playEat() }
                else if (toy.toyType == ToyType.LASER) { pet.happyTimer = 0.4f; if (Random.nextFloat() < dt * 4f) pet.spawnParticle(1) }
                else { toy.vx = (if (px < tx) 1f else -1f) * (240f + Random.nextFloat() * 140f); toy.vy = -380f - Random.nextFloat() * 150f; pet.happyTimer = 0.8f; pet.spawnParticle(1); PetSoundEngine.playBounce() }
            } else if (pet.state == PetState.SIT || pet.state == PetState.SLEEP || pet.state == PetState.WALK_FLOOR) {
                pet.state = PetState.WALK_FLOOR; val d = if (tx > px) 1f else -1f; pet.vx = d * (if (toy.toyType == ToyType.LASER) 295f else 240f) * ss; pet.facingRight = d > 0f
                if (ty < py - petSizePx * 0.45f && pet.vy == 0f && Random.nextFloat() < dt * 2.5f) { pet.standingBox = null; pet.state = PetState.FALLING; pet.vy = -660f * ss; pet.vx = d * 230f * ss; PetSoundEngine.playJump() }
            }
        }
        var moved = false
        when (pet.state) {
            PetState.DRAGGED -> {}
            PetState.FALLING -> {
                val pb = pet.posY + petSizePx; pet.vy += 1700f * ss * dt; pet.posX += pet.vx * dt; pet.posY += pet.vy * dt; pet.vx *= 0.988f
                if (pet.posX <= minX) { pet.posX = minX; if (settings.allowClimbing && Random.nextFloat() < 0.32f && pet.posY < maxY - 40f) { pet.state = PetState.CLIMB_LEFT; pet.vy = -115f * ss; pet.stateTimer = 3f + Random.nextFloat() * 3.5f } else pet.vx = abs(pet.vx) * 0.6f }
                else if (pet.posX >= maxX) { pet.posX = maxX; if (settings.allowClimbing && Random.nextFloat() < 0.32f && pet.posY < maxY - 40f) { pet.state = PetState.CLIMB_RIGHT; pet.vy = -115f * ss; pet.stateTimer = 3f + Random.nextFloat() * 3.5f } else pet.vx = -abs(pet.vx) * 0.6f }
                var landed: PlatformRect? = null
                if (pet.vy > 0f && boxes.isNotEmpty() && !pet.goingHome) {
                    val fx = pet.posX + petSizePx * 0.5f; val nb = pet.posY + petSizePx
                    for (b in boxes) if (fx >= b.left + 8 && fx <= b.right - 8 && pb <= b.top + 24 && nb >= b.top && b.top - petSizePx >= minY + 12) { landed = b; break }
                }
                if (landed != null) {
                    pet.posY = (landed.top - petSizePx).toFloat(); pet.vy = 0f; pet.standingBox = landed; pet.state = PetState.WALK_FLOOR; pet.stateTimer = 3.5f + Random.nextFloat() * 4f
                    if (abs(pet.vx) < 40f) pet.vx = (if (pet.facingRight) 1f else -1f) * 115f * ss
                    if (settings.mischiefLevel != MischiefLevel.OFF && Random.nextFloat() < 0.45f) pet.spawnParticle(3)
                } else if (pet.posY >= maxY) {
                    pet.posY = maxY; pet.vy = 0f; pet.standingBox = null; pet.state = PetState.WALK_FLOOR; pet.stateTimer = 3.5f + Random.nextFloat() * 4f
                    if (abs(pet.vx) < 35f) pet.vx = (if (pet.facingRight) 1f else -1f) * (100f + Random.nextFloat() * 55f) * ss
                } else if (pet.posY < minY) { pet.posY = minY; pet.vy = 40f }
                moved = true
            }
            PetState.WALK_FLOOR -> {
                val box = pet.standingBox
                if (box != null) {
                    val fx = pet.posX + petSizePx * 0.5f
                    if (!boxes.any { it.left == box.left && it.top == box.top && it.right == box.right } || fx < box.left - 4 || fx > box.right + 4) { pet.standingBox = null; pet.state = PetState.FALLING; pet.vy = 20f }
                    else pet.posY = (box.top - petSizePx).toFloat()
                } else pet.posY = maxY
                pet.posX += pet.vx * dt; pet.facingRight = pet.vx >= 0f; pet.stateTimer -= dt
                if (boxes.isNotEmpty() && toy == null && !pet.goingHome && Random.nextFloat() < dt * 0.58f) {
                    val fx = pet.posX + petSizePx * 0.5f; val cy = pet.posY + petSizePx
                    val tgt = boxes.firstOrNull { b -> b.top < cy - 30 && b.top > cy - petSizePx * 2.8f && abs((b.left + b.right) * 0.5f - fx) < petSizePx * 2.5f && b.top - petSizePx >= minY + 16 }
                    if (tgt != null) {
                        pet.standingBox = null; pet.state = PetState.FALLING
                        pet.vx = (if ((tgt.left + tgt.right) * 0.5f > fx) 1f else -1f) * 195f * ss; pet.vy = -sqrt(2f * 1700f * ss * ((cy - tgt.top) + 38f)); pet.facingRight = pet.vx >= 0f; PetSoundEngine.playJump()
                    }
                }
                if (pet.posX <= minX) { pet.posX = minX; if (settings.allowClimbing && !pet.goingHome && Random.nextFloat() < 0.52f) { pet.standingBox = null; pet.state = PetState.CLIMB_LEFT; pet.vy = -(95f + Random.nextFloat() * 40f) * ss; pet.stateTimer = 3f + Random.nextFloat() * 4f } else { pet.vx = abs(pet.vx); pet.facingRight = true } }
                else if (pet.posX >= maxX) { pet.posX = maxX; if (settings.allowClimbing && !pet.goingHome && Random.nextFloat() < 0.52f) { pet.standingBox = null; pet.state = PetState.CLIMB_RIGHT; pet.vy = -(95f + Random.nextFloat() * 40f) * ss; pet.stateTimer = 3f + Random.nextFloat() * 4f } else { pet.vx = -abs(pet.vx); pet.facingRight = false } }
                else if (pet.stateTimer <= 0f && toy == null && !pet.goingHome) {
                    val r = Random.nextFloat()
                    when {
                        r < 0.24f -> { pet.state = PetState.SIT; pet.stateTimer = 3f + Random.nextFloat() * 3.5f; pet.vx = 0f }
                        r < 0.36f -> { pet.state = PetState.GROOM; pet.stateTimer = 2.6f; pet.vx = 0f }
                        r < 0.46f -> { pet.state = PetState.YAWN; pet.stateTimer = 1.6f; pet.vx = 0f }
                        r < 0.56f -> { pet.state = PetState.SLEEP; pet.stateTimer = 5f + Random.nextFloat() * 6f; pet.vx = 0f }
                        r < 0.68f && pet.standingBox != null -> { pet.standingBox = null; pet.state = PetState.FALLING; pet.vy = -260f * ss; PetSoundEngine.playJump() }
                        else -> { pet.vx = (if (Random.nextBoolean()) 1f else -1f) * (95f + Random.nextFloat() * 65f) * ss; pet.stateTimer = 3f + Random.nextFloat() * 4.5f }
                    }
                }
                moved = true
            }
            PetState.ZOOMIES -> {
                pet.vy += 1550f * ss * dt; pet.posX += pet.vx * dt; pet.posY += pet.vy * dt; pet.spinDeg = if (pet.posY < maxY - 12f) (pet.spinDeg + 460f * dt) % 360f else 0f
                if (pet.posY >= maxY) { pet.posY = maxY; pet.spinDeg = 0f; pet.vy = if (Random.nextFloat() < 0.35f) -320f * ss else 0f }
                if (pet.posX <= minX) { pet.posX = minX; pet.vx = abs(pet.vx) } else if (pet.posX >= maxX) { pet.posX = maxX; pet.vx = -abs(pet.vx) }
                pet.facingRight = pet.vx >= 0f; pet.stateTimer -= dt; if (pet.stateTimer <= 0f && pet.posY >= maxY - 3f) { pet.posY = maxY; pet.vy = 0f; pet.spinDeg = 0f; pet.state = PetState.SIT; pet.stateTimer = 2.2f }
                moved = true
            }
            PetState.DANCE, PetState.WAVE -> { pet.stateTimer -= dt; if (Random.nextFloat() < dt * 2f) pet.spawnParticle(if (pet.state == PetState.DANCE) 1 else 0); if (pet.stateTimer <= 0f) { pet.state = PetState.WALK_FLOOR; pet.vx = (if (pet.facingRight) 1f else -1f) * 115f * ss; pet.stateTimer = 4f } }
            PetState.GROOM, PetState.YAWN -> { pet.stateTimer -= dt; if (pet.stateTimer <= 0f) { if (pet.state == PetState.YAWN) { pet.state = PetState.SLEEP; pet.stateTimer = 6f } else { pet.state = PetState.SIT; pet.stateTimer = 2.5f } } }
            PetState.SIT -> { pet.stateTimer -= dt; if (pet.stateTimer <= 0f) { if (Random.nextFloat() < 0.32f) { pet.state = PetState.YAWN; pet.stateTimer = 1.5f } else { pet.state = PetState.WALK_FLOOR; pet.vx = (if (Random.nextBoolean()) 1f else -1f) * (95f + Random.nextFloat() * 55f) * ss; pet.stateTimer = 4f + Random.nextFloat() * 4f } } }
            PetState.SLEEP -> { pet.stateTimer -= dt; if (Random.nextFloat() < dt * 0.9f) pet.spawnParticle(2); if (pet.stateTimer <= 0f) { pet.state = PetState.YAWN; pet.stateTimer = 1.3f } }
            PetState.CLIMB_LEFT -> {
                pet.posX = minX; pet.posY += pet.vy * dt; pet.stateTimer -= dt; if (settings.mischiefLevel != MischiefLevel.OFF && Random.nextFloat() < dt * 1.4f) pet.spawnParticle(3)
                if (pet.posY <= minY) { pet.posY = minY; pet.state = PetState.WALK_CEILING; pet.vx = (95f + Random.nextFloat() * 45f) * ss; pet.facingRight = true; pet.stateTimer = 3.5f + Random.nextFloat() * 4f }
                else if (pet.posY >= maxY) { pet.posY = maxY; pet.state = PetState.WALK_FLOOR; pet.vx = 110f * ss; pet.stateTimer = 4f }
                else if (pet.stateTimer <= 0f) { if (Random.nextFloat() < 0.38f) { pet.state = PetState.FALLING; pet.vx = (150f + Random.nextFloat() * 140f) * ss; pet.vy = -120f * ss } else { pet.vy = if (pet.vy < 0f) 90f * ss else -105f * ss; pet.stateTimer = 2.5f + Random.nextFloat() * 3f } }
                moved = true
            }
            PetState.CLIMB_RIGHT -> {
                pet.posX = maxX; pet.posY += pet.vy * dt; pet.stateTimer -= dt; if (settings.mischiefLevel != MischiefLevel.OFF && Random.nextFloat() < dt * 1.4f) pet.spawnParticle(3)
                if (pet.posY <= minY) { pet.posY = minY; pet.state = PetState.WALK_CEILING; pet.vx = -(95f + Random.nextFloat() * 45f) * ss; pet.facingRight = false; pet.stateTimer = 3.5f + Random.nextFloat() * 4f }
                else if (pet.posY >= maxY) { pet.posY = maxY; pet.state = PetState.WALK_FLOOR; pet.vx = -110f * ss; pet.stateTimer = 4f }
                else if (pet.stateTimer <= 0f) { if (Random.nextFloat() < 0.38f) { pet.state = PetState.FALLING; pet.vx = -(150f + Random.nextFloat() * 140f) * ss; pet.vy = -120f * ss } else { pet.vy = if (pet.vy < 0f) 90f * ss else -105f * ss; pet.stateTimer = 2.5f + Random.nextFloat() * 3f } }
                moved = true
            }
            PetState.WALK_CEILING -> {
                pet.posY = minY; pet.posX += pet.vx * dt; pet.facingRight = pet.vx >= 0f; pet.stateTimer -= dt
                if (pet.posX <= minX) { pet.posX = minX; pet.state = PetState.CLIMB_LEFT; pet.vy = 100f * ss; pet.stateTimer = 3f }
                else if (pet.posX >= maxX) { pet.posX = maxX; pet.state = PetState.CLIMB_RIGHT; pet.vy = 100f * ss; pet.stateTimer = 3f }
                else if (pet.stateTimer <= 0f) { pet.state = PetState.FALLING; pet.vy = 40f }
                moved = true
            }
        }
        if (moved) updateViewPos(pet, pet.posX.toInt(), pet.posY.toInt())
    }

    private fun separateOverlappingPets(dt: Float) {
        if (pets.size < 2) return
        val minGap = petSizePx * 0.45f
        for (i in 0 until pets.size) {
            val a = pets[i]; if (a.insideHouse || a.goingHome || a.state == PetState.DRAGGED) continue
            for (j in i + 1 until pets.size) {
                val b = pets[j]; if (b.insideHouse || b.goingHome || b.state == PetState.DRAGGED) continue
                val dx = a.posX - b.posX; val dy = a.posY - b.posY
                if (abs(dx) < minGap && abs(dy) < petSizePx * 0.25f) {
                    val push = (if (dx >= 0f) 1f else -1f) * 65f * dt
                    a.posX = (a.posX + push).coerceIn(minX, maxX); b.posX = (b.posX - push).coerceIn(minX, maxX)
                    updateViewPos(a, a.posX.toInt(), a.posY.toInt()); updateViewPos(b, b.posX.toInt(), b.posY.toInt())
                }
            }
        }
    }

    private fun checkInterPetGreetings() {
        if (pets.size < 2) return
        for (i in 0 until pets.size) {
            val a = pets[i]; if (a.insideHouse || a.goingHome || a.greetCooldown > 0f || a.state != PetState.WALK_FLOOR) continue
            for (j in i + 1 until pets.size) {
                val b = pets[j]; if (b.insideHouse || b.goingHome || b.greetCooldown > 0f || b.state != PetState.WALK_FLOOR) continue
                if (abs(a.posX - b.posX) < petSizePx * 0.65f && abs(a.posY - b.posY) < petSizePx * 0.35f) {
                    a.greetCooldown = 11f; b.greetCooldown = 11f; a.happyTimer = 1.4f; b.happyTimer = 1.4f
                    a.facingRight = b.posX > a.posX; b.facingRight = a.posX > b.posX; a.state = PetState.WAVE; b.state = PetState.WAVE
                    a.stateTimer = 1.7f; b.stateTimer = 1.7f; a.spawnParticle(0); b.spawnParticle(0); PetSoundEngine.playGreet()
                }
            }
        }
    }

    private fun updateViewPos(v: DesktopPetView, x: Int, y: Int) { petParams[v]?.let { lp -> if (lp.x != x || lp.y != y) { lp.x = x; lp.y = y; if (v.isAttachedToWindow) windowManager.updateViewLayout(v, lp) } } }
    private fun clearAllPets() { for (v in pets) if (v.isAttachedToWindow) windowManager.removeViewImmediate(v); pets.clear(); petParams.clear() }
    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).roundToInt().coerceAtLeast(1)

    override fun onDestroy() {
        isRunning = false; stopLoop(); dismissQuickMenu(); removeToy(); removeHouse(); clearAllPets()
        try { sensorManager?.unregisterListener(this) } catch (_: Exception) {}
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
