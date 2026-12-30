package com.offline.catpet

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlin.math.max
import kotlin.math.min

class MainActivity : Activity() {
    private enum class Tab(val title: String) { STUDIO("01 STUDIO"), WELLBEING("02 WELLBEING"), MISCHIEF("03 MISCHIEF"), SYSTEM("04 SYSTEM") }

    private var activeTab = Tab.STUDIO
    private var statusText: TextView? = null; private var topStatusDot: TextView? = null; private var styleToggleBtn: Button? = null
    private var boxStatusText: TextView? = null; private var toggleBtn: Button? = null; private var permBtn: Button? = null
    private var squadContainer: LinearLayout? = null; private var previewView: PreviewStageView? = null; private var nameInput: EditText? = null
    private var waterSummaryText: TextView? = null; private var waterBarFill: View? = null
    private var stepsSummaryText: TextView? = null; private var screenTimeSummaryText: TextView? = null
    private lateinit var settings: PetSettings

    private var selectedAnimal = AnimalType.CAT; private var selectedVariant = PetVariant.GINGER
    private var selectedOutfit = PetOutfit.NONE; private var selectedHeadwear = PetHeadwear.BELL_COLLAR
    private val pollHandler = Handler(Looper.getMainLooper())
    private val pollRunnable = object : Runnable {
        override fun run() { refreshButtons(); if (activeTab == Tab.WELLBEING) refreshWellbeingCards(); pollHandler.postDelayed(this, 600L) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); settings = PetPrefs.load(this)
        settings.squad.firstOrNull()?.let { selectedAnimal = it.animal; selectedVariant = it.variant; selectedOutfit = it.outfit; selectedHeadwear = it.headwear }
        rebuildScreen()
    }
    override fun onResume() { super.onResume(); refreshButtons(); if (activeTab == Tab.WELLBEING) refreshWellbeingCards(); pollHandler.post(pollRunnable) }
    override fun onPause() { pollHandler.removeCallbacks(pollRunnable); super.onPause() }
    private fun rebuildScreen() { setContentView(buildUi()); refreshButtons(); refreshSquadChips(); if (activeTab == Tab.WELLBEING) refreshWellbeingCards() }
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun lithicCard(t: UiTheme) = GradientDrawable().apply { setColor(Color.parseColor(t.surfaceHex)); cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.parseColor(t.borderHex)) }
    private fun pill(bg: String, border: String? = null, r: Int = 9) = GradientDrawable().apply { setColor(Color.parseColor(bg)); cornerRadius = dp(r).toFloat(); if (border != null) setStroke(dp(1), Color.parseColor(border)) }
    private fun monoTag(txt: String, t: UiTheme) = TextView(this).apply { text = txt; textSize = 11f; typeface = Typeface.MONOSPACE; letterSpacing = 0.08f; setTextColor(Color.parseColor(t.mutedHex)); setPadding(0, 0, 0, dp(6)) }

    private fun buildUi(): LinearLayout {
        val t = settings.uiTheme
        val outer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor(t.bgHex)); isFocusableInTouchMode = true }
        val topWrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(14), dp(18), dp(8)) }
        outer.addView(topWrap)

        val topBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = lithicCard(t); setPadding(dp(14), dp(10), dp(14), dp(10)) }
        topWrap.addView(topBar)
        topBar.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(this@MainActivity).apply { text = "力 RYOKU • PETS"; textSize = 17f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.inkHex)) })
            addView(TextView(this@MainActivity).apply { text = "v26.0.5 // HD & ${settings.pixelResolution}x PIXEL + WELLBEING"; textSize = 10.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.mutedHex)) })
        })

        styleToggleBtn = Button(this).apply {
            text = if (settings.renderStyle == RenderStyle.HD_SMOOTH) "HD SMOOTH" else "${settings.pixelResolution}x PIXEL"
            textSize = 11f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.inkHex)); background = pill(t.surfaceAltHex, t.borderHex, 99)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30)).apply { rightMargin = dp(8) }
            setPadding(dp(10), 0, dp(10), 0); minWidth = 0; minimumWidth = 0
            setOnClickListener {
                val nx = if (settings.renderStyle == RenderStyle.HD_SMOOTH) RenderStyle.PIXEL_CUSTOM else RenderStyle.HD_SMOOTH
                settings = settings.copy(renderStyle = nx); text = if (nx == RenderStyle.HD_SMOOTH) "HD SMOOTH" else "${settings.pixelResolution}x PIXEL"
                previewView?.setStyle(nx, settings.pixelResolution); saveAndReload()
            }
        }
        topBar.addView(styleToggleBtn)
        topStatusDot = TextView(this).apply { textSize = 11f; typeface = Typeface.MONOSPACE; setPadding(dp(10), dp(5), dp(10), dp(5)) }
        topBar.addView(topStatusDot)

        val tabRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) } }
        topWrap.addView(tabRow)
        for (tab in Tab.entries) {
            val sel = tab == activeTab
            tabRow.addView(Button(this).apply {
                text = tab.title; textSize = 11f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(if (sel) "#FFFFFF" else t.mutedHex))
                background = pill(if (sel) t.accentHex else t.surfaceHex, t.borderHex, 8)
                layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f).apply { setMargins(dp(3), 0, dp(3), 0) }; setPadding(dp(4), 0, dp(4), 0); minWidth = 0; minimumWidth = 0
                setOnClickListener { if (activeTab != tab) { activeTab = tab; rebuildScreen() } }
            })
        }

        val scroll = ScrollView(this).apply { descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f) }
        outer.addView(scroll)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(4), dp(18), dp(28)); isFocusableInTouchMode = true }
        scroll.addView(body)

        statusText = null; permBtn = null; toggleBtn = null; squadContainer = null; previewView = null; nameInput = null
        waterSummaryText = null; waterBarFill = null; stepsSummaryText = null; screenTimeSummaryText = null; boxStatusText = null

        when (activeTab) {
            Tab.STUDIO -> buildStudioTab(body, t)
            Tab.WELLBEING -> buildWellbeingTab(body, t)
            Tab.MISCHIEF -> buildMischiefTab(body, t)
            Tab.SYSTEM -> buildSystemTab(body, t)
        }
        outer.requestFocus()
        return outer
    }

    private fun buildStudioTab(root: LinearLayout, t: UiTheme) {
        val isWide = resources.configuration.screenWidthDp >= 720
        val grid = LinearLayout(this).apply { orientation = if (isWide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL }
        root.addView(grid)
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = if (isWide) LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8) } else LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT) }
        val right = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = if (isWide) LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(8) } else LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) } }
        grid.addView(left); grid.addView(right)

        val stageCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = lithicCard(t); setPadding(dp(16), dp(14), dp(16), dp(16)) }
        left.addView(stageCard); stageCard.addView(monoTag("01 // INTERACTIVE STAGE (HOVER OR TAP)", t))
        previewView = PreviewStageView(this, t).apply {
            setStyle(settings.renderStyle, settings.pixelResolution); setPet(selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(142))
        }
        stageCard.addView(previewView)
        statusText = TextView(this).apply { textSize = 12f; typeface = Typeface.MONOSPACE; gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(8)) }
        stageCard.addView(statusText)
        permBtn = Button(this).apply {
            text = "GRANT OVERLAY PERMISSION"; textSize = 12f; typeface = Typeface.MONOSPACE; setTextColor(Color.WHITE); background = pill("#D97706")
            setOnClickListener { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
        }
        stageCard.addView(permBtn)
        toggleBtn = Button(this).apply {
            textSize = 13f; typeface = Typeface.MONOSPACE; setTextColor(Color.WHITE); background = pill(t.accentHex)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
            setOnClickListener {
                if (CatPetService.isRunning) { startService(Intent(this@MainActivity, CatPetService::class.java).setAction(CatPetService.ACTION_STOP)); postDelayed({ refreshButtons() }, 220) }
                else startPetService()
            }
        }
        stageCard.addView(toggleBtn)

        val pxCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = lithicCard(t); setPadding(dp(16), dp(14), dp(16), dp(14)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) } }
        left.addView(pxCard); pxCard.addView(monoTag("02 // PIXEL & RENDER RESOLUTION", t))
        val pxLabel = TextView(this).apply { text = "Pixel Grid Size: ${settings.pixelResolution}x${settings.pixelResolution}"; textSize = 12.5f; setTextColor(Color.parseColor(t.inkHex)) }
        pxCard.addView(pxLabel)
        val presetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6); bottomMargin = dp(6) } }
        pxCard.addView(presetRow)
        val pxSeek = SeekBar(this).apply {
            max = 104; progress = settings.pixelResolution - 24
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) {
                    val v = 24 + p; pxLabel.text = "Pixel Grid Size: ${v}x${v}"
                    if (u) { settings = settings.copy(renderStyle = RenderStyle.PIXEL_CUSTOM, pixelResolution = v); styleToggleBtn?.text = "${v}x PIXEL"; previewView?.setStyle(RenderStyle.PIXEL_CUSTOM, v); saveAndReload() }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        for ((lbl, resVal) in listOf("HD" to 0, "32x" to 32, "64x" to 64, "128x" to 128)) {
            presetRow.addView(Button(this).apply {
                text = lbl; textSize = 11f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.inkHex)); background = pill(t.surfaceAltHex, t.borderHex, 8)
                layoutParams = LinearLayout.LayoutParams(0, dp(32), 1f).apply { setMargins(dp(2), 0, dp(2), 0) }
                setOnClickListener {
                    if (resVal == 0) { settings = settings.copy(renderStyle = RenderStyle.HD_SMOOTH); styleToggleBtn?.text = "HD SMOOTH"; previewView?.setStyle(RenderStyle.HD_SMOOTH, settings.pixelResolution) }
                    else { settings = settings.copy(renderStyle = RenderStyle.PIXEL_CUSTOM, pixelResolution = resVal); pxSeek.progress = resVal - 24; styleToggleBtn?.text = "${resVal}x PIXEL"; previewView?.setStyle(RenderStyle.PIXEL_CUSTOM, resVal) }
                    saveAndReload()
                }
            })
        }
        pxCard.addView(pxSeek)

        val actCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = lithicCard(t); setPadding(dp(16), dp(14), dp(16), dp(14)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) } }
        left.addView(actCard); actCard.addView(monoTag("03 // TOYS & CORNER HOUSE", t))
        fun addActRow(items: List<Triple<String, String, String>>) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) } }
            for ((lbl, bg, act) in items) row.addView(Button(this).apply {
                text = lbl; textSize = 11f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(if (bg == t.surfaceAltHex) t.inkHex else "#FFFFFF")); background = pill(bg, t.borderHex)
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { setMargins(dp(3), 0, dp(3), 0) }
                setOnClickListener { if (!CatPetService.isRunning) startPetService(); postDelayed({ startService(Intent(this@MainActivity, CatPetService::class.java).setAction(act)) }, 180) }
            })
            actCard.addView(row)
        }
        addActRow(listOf(Triple("LASER", t.accentHex, CatPetService.ACTION_LASER), Triple("YARN", t.surfaceAltHex, CatPetService.ACTION_DROP_TOY), Triple("SNACK", t.goodHex, CatPetService.ACTION_DROP_SNACK)))
        addActRow(listOf(Triple("PARTY", t.surfaceAltHex, CatPetService.ACTION_PARTY), Triple("CALL HOME", t.surfaceAltHex, CatPetService.ACTION_CALL_HOME), Triple("RELEASE", t.surfaceAltHex, CatPetService.ACTION_RELEASE_HOME)))

        val studioCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = lithicCard(t); setPadding(dp(16), dp(14), dp(16), dp(16)) }
        right.addView(studioCard); studioCard.addView(monoTag("04 // COMPANION STUDIO", t))
        studioCard.addView(TextView(this).apply { text = "Pet Name"; textSize = 12f; setTextColor(Color.parseColor(t.mutedHex)) })
        val nameRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4); bottomMargin = dp(8) } }
        studioCard.addView(nameRow)
        val ni = EditText(this).apply {
            setText(settings.squad.firstOrNull()?.name ?: selectedAnimal.defaultName); hint = "Pet name..."; setTextColor(Color.parseColor(t.inkHex)); setHintTextColor(Color.parseColor(t.mutedHex))
            textSize = 14f; inputType = InputType.TYPE_CLASS_TEXT; background = pill(t.surfaceAltHex, t.borderHex, 8); setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) }; clearFocus()
        }
        nameInput = ni; nameRow.addView(ni)
        val rnd = listOf("Mochi", "Kuro", "Yuzu", "Boba", "Pabu", "Chonk", "Lottie", "Sora", "Nori", "Tofu")
        nameRow.addView(Button(this).apply { text = "RANDOM"; textSize = 11f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.inkHex)); background = pill(t.surfaceAltHex, t.borderHex, 8); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36)); setPadding(dp(10), 0, dp(10), 0); setOnClickListener { ni.setText(rnd.random()) } })

        fun addPick(lbl: String, items: List<String>, idx: Int, onPick: (Int) -> Unit) {
            studioCard.addView(TextView(this).apply { text = lbl; textSize = 12f; setTextColor(Color.parseColor(t.mutedHex)); setPadding(0, dp(6), 0, dp(2)) })
            studioCard.addView(Spinner(this).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, items); setSelection(idx.coerceAtLeast(0))
                onItemSelectedListener = object : AdapterView.OnItemSelectedListener { override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = onPick(pos); override fun onNothingSelected(p: AdapterView<*>?) {} }
            })
        }
        val an = AnimalType.entries; addPick("Species (12)", an.map { it.label }, an.indexOf(selectedAnimal)) { selectedAnimal = an[it]; previewView?.setPet(selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear) }
        val vr = PetVariant.entries; addPick("Coat Skin (16)", vr.map { it.displayName }, vr.indexOf(selectedVariant)) { selectedVariant = vr[it]; previewView?.setPet(selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear) }
        val ou = PetOutfit.entries; addPick("Outfit / Clothes", ou.map { it.label }, ou.indexOf(selectedOutfit)) { selectedOutfit = ou[it]; previewView?.setPet(selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear) }
        val hw = PetHeadwear.entries; addPick("Headwear & Collar", hw.map { it.label }, hw.indexOf(selectedHeadwear)) { selectedHeadwear = hw[it]; previewView?.setPet(selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear) }

        val sbRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) } }
        studioCard.addView(sbRow)
        sbRow.addView(Button(this).apply {
            text = "UPDATE #1"; textSize = 12f; typeface = Typeface.MONOSPACE; setTextColor(Color.WHITE); background = pill(t.accentHex)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(4) }
            setOnClickListener {
                val nm = ni.text.toString().trim().ifBlank { selectedAnimal.defaultName }; val upd = settings.squad.toMutableList()
                val sl = PetSlot(1, nm, selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear)
                if (upd.isEmpty()) upd.add(sl) else upd[0] = sl; settings = settings.copy(squad = upd); saveAndReload(); refreshSquadChips()
            }
        })
        sbRow.addView(Button(this).apply {
            text = "+ ADD PET (5)"; textSize = 12f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.inkHex)); background = pill(t.surfaceAltHex, t.borderHex)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { leftMargin = dp(4) }
            setOnClickListener {
                if (settings.squad.size < 5) {
                    val nm = ni.text.toString().trim().ifBlank { selectedAnimal.defaultName }; val nid = (settings.squad.maxOfOrNull { it.id } ?: 0) + 1
                    settings = settings.copy(squad = settings.squad + PetSlot(nid, nm, selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear)); saveAndReload(); refreshSquadChips()
                }
            }
        })
        studioCard.addView(TextView(this).apply { text = "Active Squad (tap to remove)"; textSize = 11.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.mutedHex)); setPadding(0, dp(12), 0, dp(4)) })
        squadContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; studioCard.addView(squadContainer)
    }

    private fun buildWellbeingTab(root: LinearLayout, t: UiTheme) {
        val wCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = lithicCard(t); setPadding(dp(16), dp(14), dp(16), dp(16)) }
        root.addView(wCard); wCard.addView(monoTag("01 // DAILY HYDRATION (DEFAULT 3.0 LITERS)", t))
        waterSummaryText = TextView(this).apply { textSize = 14f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.inkHex)) }; wCard.addView(waterSummaryText)

        val barTrack = LinearLayout(this).apply { background = pill(t.surfaceAltHex, t.borderHex, 99); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(14)).apply { topMargin = dp(8); bottomMargin = dp(10) } }
        wCard.addView(barTrack)
        waterBarFill = View(this).apply { background = pill("#38BDF8", null, 99); layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT) }; barTrack.addView(waterBarFill)

        val wRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }; wCard.addView(wRow)
        for ((lbl, ml) in listOf("+200ml" to 200, "+350ml" to 350, "+500ml" to 500, "-100ml" to -100)) {
            wRow.addView(Button(this).apply {
                text = lbl; textSize = 11.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(if (ml > 0) "#FFFFFF" else t.mutedHex))
                background = pill(if (ml > 0) "#0284C7" else t.surfaceAltHex, t.borderHex, 8); layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { setMargins(dp(3), 0, dp(3), 0) }
                setOnClickListener { WellbeingManager.addWater(this@MainActivity, ml); refreshWellbeingCards() }
            })
        }
        val gLbl = TextView(this).apply { text = "Goal: ${String.format("%.1f", settings.waterGoalMl / 1000f)} L • Remind every ${settings.waterReminderMins} min"; textSize = 12f; setTextColor(Color.parseColor(t.mutedHex)); setPadding(0, dp(10), 0, dp(4)) }
        wCard.addView(gLbl)
        wCard.addView(SeekBar(this).apply {
            max = 40; progress = (settings.waterGoalMl - 1000) / 100
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) { val g = 1000 + p * 100; gLbl.text = "Goal: ${String.format("%.1f", g / 1000f)} L • Remind every ${settings.waterReminderMins} min"; if (u) { settings = settings.copy(waterGoalMl = g); saveAndReload(); refreshWellbeingCards() } }
                override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })
        wCard.addView(Button(this).apply {
            text = "TEST PET WATER REMINDER ON DESKTOP"; textSize = 11.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.WHITE); background = pill(t.accentHex)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            setOnClickListener { if (!CatPetService.isRunning) startPetService(); postDelayed({ startService(Intent(this@MainActivity, CatPetService::class.java).setAction(CatPetService.ACTION_WATER_REMIND)) }, 200) }
        })

        val sCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = lithicCard(t); setPadding(dp(16), dp(14), dp(16), dp(16)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) } }
        root.addView(sCard); sCard.addView(monoTag("02 // DAILY STEPS & 7-DAY AVERAGE", t))
        stepsSummaryText = TextView(this).apply { textSize = 13.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.inkHex)) }; sCard.addView(stepsSummaryText)
        val stRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) } }; sCard.addView(stRow)
        for ((lbl, st) in listOf("+500 Steps" to 500, "+1500 Steps" to 1500, "Grant Sensor" to 0)) {
            stRow.addView(Button(this).apply {
                text = lbl; textSize = 11f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.inkHex)); background = pill(t.surfaceAltHex, t.borderHex, 8)
                layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f).apply { setMargins(dp(3), 0, dp(3), 0) }
                setOnClickListener {
                    if (st == 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ActivityCompat.requestPermissions(this@MainActivity, arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), 102)
                    else if (st > 0) { WellbeingManager.addManualSteps(this@MainActivity, st); refreshWellbeingCards() }
                }
            })
        }

        val scCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = lithicCard(t); setPadding(dp(16), dp(14), dp(16), dp(16)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) } }
        root.addView(scCard); scCard.addView(monoTag("03 // SCREEN TIME, TOP APPS & EYE BREAKS", t))
        screenTimeSummaryText = TextView(this).apply { textSize = 12.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.inkHex)) }; scCard.addView(screenTimeSummaryText)
        scCard.addView(Button(this).apply {
            text = "GRANT / OPEN USAGE ACCESS (OFFLINE)"; textSize = 11.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.inkHex)); background = pill(t.surfaceAltHex, t.borderHex)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
            setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        })
    }

    private fun buildMischiefTab(root: LinearLayout, t: UiTheme) {
        val mCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = lithicCard(t); setPadding(dp(16), dp(14), dp(16), dp(16)) }
        root.addView(mCard); mCard.addView(monoTag("01 // PET MISCHIEF & DISTURBANCE MODE", t))
        mCard.addView(TextView(this).apply { text = "Pets tease you while climbing UI, leave pawprints, pop up quotes, or (in Chaos mode) playfully hit Back / Home!"; textSize = 13f; setTextColor(Color.parseColor(t.mutedHex)); setPadding(0, 0, 0, dp(10)) })
        val lvls = MischiefLevel.entries
        mCard.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, lvls.map { "${it.label} — ${it.desc}" }); setSelection(lvls.indexOf(settings.mischiefLevel).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener { override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { if (settings.mischiefLevel != lvls[pos]) { settings = settings.copy(mischiefLevel = lvls[pos]); saveAndReload() } }; override fun onNothingSelected(p: AdapterView<*>?) {} }
        })
        mCard.addView(Switch(this).apply {
            text = "Allow Pet Phone Control (Back / Home / Shade in Chaos Mode)"; textSize = 13.5f; setTextColor(Color.parseColor(t.inkHex)); isChecked = settings.allowAppControl; setPadding(0, dp(12), 0, dp(6))
            setOnCheckedChangeListener { _, c -> settings = settings.copy(allowAppControl = c); saveAndReload() }
        })
        mCard.addView(Button(this).apply {
            text = "TRIGGER MISCHIEF PRANK NOW"; textSize = 12f; typeface = Typeface.MONOSPACE; setTextColor(Color.WHITE); background = pill(t.accentHex)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
            setOnClickListener { if (!CatPetService.isRunning) startPetService(); postDelayed({ startService(Intent(this@MainActivity, CatPetService::class.java).setAction(CatPetService.ACTION_TEST_MISCHIEF)) }, 200) }
        })
        val bCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = lithicCard(t); setPadding(dp(16), dp(14), dp(16), dp(14)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) } }
        root.addView(bCard); bCard.addView(monoTag("02 // ACCESSIBILITY BOX RADAR & CONTROL", t))
        boxStatusText = TextView(this).apply { textSize = 12.5f; setPadding(0, 0, 0, dp(10)) }; bCard.addView(boxStatusText)
        bCard.addView(Button(this).apply { text = "CONFIGURE ACCESSIBILITY ('RYOKU PET BOX AWARENESS')"; textSize = 11.5f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(t.inkHex)); background = pill(t.surfaceAltHex, t.borderHex); setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } })
    }

    private fun buildSystemTab(root: LinearLayout, t: UiTheme) {
        val tCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = lithicCard(t); setPadding(dp(16), dp(14), dp(16), dp(14)) }
        root.addView(tCard); tCard.addView(monoTag("01 // RYOKU UI THEME SKIN", t))
        val ts = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }; tCard.addView(ts)
        val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }; ts.addView(strip)
        for (th in UiTheme.entries) {
            val act = th == t
            strip.addView(Button(this).apply {
                text = if (act) "• ${th.label}" else th.label; textSize = 11f; typeface = Typeface.MONOSPACE; setTextColor(Color.parseColor(if (act) "#FFFFFF" else t.mutedHex))
                background = pill(if (act) t.accentHex else t.surfaceAltHex, t.borderHex, 8); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(32)).apply { setMargins(0, 0, dp(6), 0) }
                setPadding(dp(10), 0, dp(10), 0); minWidth = 0; minimumWidth = 0; setOnClickListener { settings = settings.copy(uiTheme = th); saveAndReload(); rebuildScreen() }
            })
        }
        val cfg = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = lithicCard(t); setPadding(dp(16), dp(14), dp(16), dp(16)); layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) } }
        root.addView(cfg); cfg.addView(monoTag("02 // PET HOUSE, SCALE & PHYSICS", t))
        val hs = HouseStyle.entries; cfg.addView(TextView(this).apply { text = "Corner Pet House Style"; textSize = 12f; setTextColor(Color.parseColor(t.mutedHex)) })
        cfg.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, hs.map { it.label }); setSelection(hs.indexOf(settings.houseStyle).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener { override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { if (settings.houseStyle != hs[pos]) { settings = settings.copy(houseStyle = hs[pos]); saveAndReload() } }; override fun onNothingSelected(p: AdapterView<*>?) {} }
        })
        val sLbl = TextView(this).apply { text = "Pet Scale: ${settings.sizeDp}dp"; textSize = 13f; setTextColor(Color.parseColor(t.inkHex)); setPadding(0, dp(8), 0, 0) }; cfg.addView(sLbl)
        cfg.addView(SeekBar(this).apply { max = 96; progress = settings.sizeDp - 68; setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) { val v = 68 + p; sLbl.text = "Pet Scale: ${v}dp"; if (u) { settings = settings.copy(sizeDp = v); saveAndReload() } }; override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {} }) })
        val oLbl = TextView(this).apply { text = "Taskbar Floor Offset: ${settings.taskbarOffsetDp}dp"; textSize = 13f; setTextColor(Color.parseColor(t.inkHex)); setPadding(0, dp(8), 0, 0) }; cfg.addView(oLbl)
        cfg.addView(SeekBar(this).apply { max = 140; progress = settings.taskbarOffsetDp; setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener { override fun onProgressChanged(sb: SeekBar?, p: Int, u: Boolean) { oLbl.text = "Taskbar Floor Offset: ${p}dp"; if (u) { settings = settings.copy(taskbarOffsetDp = p); saveAndReload() } }; override fun onStartTrackingTouch(sb: SeekBar?) {}; override fun onStopTrackingTouch(sb: SeekBar?) {} }) })
        fun addTog(lbl: String, chk: Boolean, fn: (Boolean) -> Unit) { cfg.addView(Switch(this).apply { text = lbl; textSize = 13.5f; setTextColor(Color.parseColor(t.inkHex)); isChecked = chk; setPadding(0, dp(8), 0, dp(2)); setOnCheckedChangeListener { _, c -> fn(c) } }) }
        addTog("Show Interactable Corner Pet House", settings.houseEnabled) { settings = settings.copy(houseEnabled = it); saveAndReload() }
        addTog("Always Show Pet Nameplates", settings.showNameplates) { settings = settings.copy(showNameplates = it); saveAndReload() }
        addTog("Jump on App Windows & Chat Boxes", settings.allowBoxJumping) { settings = settings.copy(allowBoxJumping = it); saveAndReload() }
        addTog("Climb Screen Edges & Top Bar", settings.allowClimbing) { settings = settings.copy(allowClimbing = it); saveAndReload() }
        addTog("Retro Chimes & Sound Effects", settings.soundEnabled) { settings = settings.copy(soundEnabled = it); saveAndReload() }
    }

    private fun refreshWellbeingCards() {
        val snap = WellbeingManager.getSnapshot(this)
        val wL = String.format("%.2f", snap.waterTodayMl / 1000f); val gL = String.format("%.1f", settings.waterGoalMl / 1000f); val avgL = String.format("%.2f", snap.waterAvg7dMl / 1000f)
        waterSummaryText?.text = "Today: ${snap.waterTodayMl} ml ($wL / $gL L)  •  7d Avg: $avgL L"
        waterBarFill?.let { fv ->
            val parent = fv.parent as? View ?: return@let
            val applyWidth = { val pw = parent.width; if (pw > 0) { val frac = (snap.waterTodayMl.toFloat() / max(1, settings.waterGoalMl)).coerceIn(0f, 1f); fv.layoutParams = fv.layoutParams.apply { width = (pw * frac).toInt() }; fv.requestLayout() } }
            if (parent.width > 0) applyWidth() else parent.post { applyWidth() }
        }
        val sensorInfo = if (snap.hasHardwareStepSensor) "Hardware Step Sensor Active" else "No hardware step sensor on PC (manual log)"
        stepsSummaryText?.text = "Today: ${snap.stepsToday} steps  •  7d Avg: ${snap.stepsAvg7d} steps/day\n$sensorInfo"
        screenTimeSummaryText?.text = if (!snap.hasUsagePermission) {
            "Usage Access not granted yet. Tap below to view local Screen Time & Top Apps.\nEye Breaks Today: ${snap.breaksToday}"
        } else {
            val h = snap.screenMinutesToday / 60; val m = snap.screenMinutesToday % 60
            val ah = snap.screenAvg7dMinutes / 60; val am = snap.screenAvg7dMinutes % 60
            val apps = if (snap.topAppsToday.isEmpty()) "No app stats yet today" else snap.topAppsToday.joinToString("\n") { "  • ${it.appName}: ${it.minutes}m" }
            "Today: ${h}h ${m}m  •  7d Avg: ${ah}h ${am}m/day  •  Eye Breaks: ${snap.breaksToday}\nTop Apps Today:\n$apps"
        }
    }

    private fun refreshSquadChips() {
        val sc = squadContainer ?: return; val t = settings.uiTheme; sc.removeAllViews()
        settings.squad.forEachIndexed { idx, sl ->
            val out = if (sl.outfit == PetOutfit.NONE) "" else " • ${sl.outfit.label}"
            sc.addView(Button(this).apply {
                text = "0${idx + 1} // ${sl.name} (${sl.animal.label} • ${sl.variant.displayName}$out)" + if (settings.squad.size > 1) "  [×]" else ""
                textSize = 11.5f; typeface = Typeface.MONOSPACE; gravity = Gravity.START or Gravity.CENTER_VERTICAL; setTextColor(Color.parseColor(t.inkHex))
                background = pill(t.surfaceAltHex, t.borderHex, 8); setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(5) }
                setOnClickListener { if (settings.squad.size > 1) { settings = settings.copy(squad = settings.squad.toMutableList().apply { removeAt(idx) }); saveAndReload(); refreshSquadChips() } }
            })
        }
    }

    private fun saveAndReload() {
        PetPrefs.save(this, settings)
        if (CatPetService.isRunning) startService(Intent(this, CatPetService::class.java).setAction(CatPetService.ACTION_RELOAD))
    }

    private fun startPetService() {
        if (!Settings.canDrawOverlays(this)) { refreshButtons(); return }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
        startForegroundService(Intent(this, CatPetService::class.java).setAction(CatPetService.ACTION_START))
        topStatusDot?.postDelayed({ refreshButtons() }, 250)
    }

    private fun refreshButtons() {
        val t = settings.uiTheme; val ok = Settings.canDrawOverlays(this)
        permBtn?.visibility = if (ok) View.GONE else View.VISIBLE; toggleBtn?.isEnabled = ok
        if (!ok) {
            statusText?.text = "PERMISSION REQUIRED // OVERLAY"; statusText?.setTextColor(Color.parseColor("#E5484D")); toggleBtn?.text = "SPAWN DESKTOP SQUAD"
            topStatusDot?.text = "● LOCKED"; topStatusDot?.setTextColor(Color.parseColor("#E5484D")); topStatusDot?.background = pill(t.surfaceAltHex, t.borderHex, 99)
        } else if (CatPetService.isRunning) {
            statusText?.text = "ONLINE // ${settings.squad.size} ACTIVE ON DESKTOP"; statusText?.setTextColor(Color.parseColor(t.goodHex)); toggleBtn?.text = "HIDE DESKTOP SQUAD"
            topStatusDot?.text = "● LIVE"; topStatusDot?.setTextColor(Color.parseColor(t.goodHex)); topStatusDot?.background = pill(t.surfaceAltHex, t.goodHex, 99)
        } else {
            statusText?.text = "STANDBY // READY TO SPAWN"; statusText?.setTextColor(Color.parseColor(t.mutedHex)); toggleBtn?.text = "SPAWN DESKTOP SQUAD"
            topStatusDot?.text = "○ IDLE"; topStatusDot?.setTextColor(Color.parseColor(t.mutedHex)); topStatusDot?.background = pill(t.surfaceAltHex, t.borderHex, 99)
        }
        boxStatusText?.let { b ->
            if (BoxRadar.isServiceConnected) { b.text = "ONLINE // Tracking ${BoxRadar.boxes.size} boxes • Foreground: ${BoxRadar.currentPkg.substringAfterLast('.')}"; b.setTextColor(Color.parseColor(t.goodHex)) }
            else { b.text = "OFFLINE // Enable 'Ryoku Pet Box Awareness' in Accessibility for app-box jumping & Chaos phone control."; b.setTextColor(Color.parseColor(t.mutedHex)) }
        }
    }

    private class PreviewStageView(context: Context, theme: UiTheme) : View(context) {
        private var animal = AnimalType.CAT; private var variant = PetVariant.GINGER; private var outfit = PetOutfit.NONE; private var hw = PetHeadwear.BELL_COLLAR
        private var style = RenderStyle.HD_SMOOTH; private var pxRes = 64; private var animTime = 0f; private var happyUntil = 0L; private var lx = 0f; private var ly = 0f
        private val h = Handler(Looper.getMainLooper())
        private val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(theme.surfaceAltHex) }
        private val lnP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(theme.borderHex) }
        private val tick = object : Runnable { override fun run() { animTime += 0.032f; invalidate(); h.postDelayed(this, 32L) } }
        init {
            h.post(tick)
            setOnGenericMotionListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> { lx = ((ev.x / max(1, width)) - 0.5f) * 2f; ly = ((ev.y / max(1, height)) - 0.45f) * 2f; true }
                    MotionEvent.ACTION_HOVER_EXIT -> { lx = 0f; ly = 0f; true }
                    else -> false
                }
            }
            setOnClickListener { happyUntil = System.currentTimeMillis() + 1400L; PetSoundEngine.playPet() }
        }
        fun setStyle(s: RenderStyle, res: Int) { style = s; pxRes = res; invalidate() }
        fun setPet(a: AnimalType, v: PetVariant, o: PetOutfit, h2: PetHeadwear) { animal = a; variant = v; outfit = o; hw = h2; invalidate() }
        override fun onDetachedFromWindow() { h.removeCallbacks(tick); super.onDetachedFromWindow() }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas); val r = 12f * resources.displayMetrics.density
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, bgP); canvas.drawLine(0f, height - 10f, width.toFloat(), height - 10f, lnP)
            val s = min(width, height) * 0.86f; val hap = System.currentTimeMillis() < happyUntil
            val pose = if (hap) PetPose.HAPPY else if ((animTime.toInt() % 6) == 5) PetPose.SIT else PetPose.WALK
            canvas.save(); canvas.translate((width - s) * 0.5f, (height - s) * 0.5f)
            if (style == RenderStyle.PIXEL_CUSTOM) PixelQuantizer.drawPixelizedPet(canvas, pxRes, animal, variant, outfit, hw, pose, s, true, animTime, lx, ly, (animTime % 3.4f) > 3.25f, 0f, false)
            else HdPetRenderer.drawPet(canvas, animal, variant, outfit, hw, pose, s, true, animTime, lx, ly, (animTime % 3.4f) > 3.25f)
            if (hap) HdPetRenderer.drawHeart(canvas, s * 0.72f, s * 0.22f, s * 0.06f, 230)
            canvas.restore()
        }
    }
}
