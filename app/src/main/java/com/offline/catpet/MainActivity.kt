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

    private lateinit var statusText: TextView
    private lateinit var topStatusDot: TextView
    private lateinit var styleToggleBtn: Button
    private lateinit var boxStatusText: TextView
    private lateinit var toggleBtn: Button
    private lateinit var permBtn: Button
    private lateinit var squadContainer: LinearLayout
    private lateinit var previewView: PreviewStageView
    private lateinit var nameInput: EditText
    private lateinit var settings: PetSettings

    private var selectedAnimal = AnimalType.CAT
    private var selectedVariant = PetVariant.GINGER
    private var selectedOutfit = PetOutfit.NONE
    private var selectedHeadwear = PetHeadwear.BELL_COLLAR

    private val pollHandler = Handler(Looper.getMainLooper())
    private val pollRunnable = object : Runnable {
        override fun run() {
            refreshButtons()
            pollHandler.postDelayed(this, 450L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = PetPrefs.load(this)
        val first = settings.squad.firstOrNull()
        selectedAnimal = first?.animal ?: AnimalType.CAT
        selectedVariant = first?.variant ?: PetVariant.GINGER
        selectedOutfit = first?.outfit ?: PetOutfit.NONE
        selectedHeadwear = first?.headwear ?: PetHeadwear.BELL_COLLAR
        rebuildScreen()
    }

    override fun onResume() {
        super.onResume()
        refreshButtons()
        pollHandler.post(pollRunnable)
    }

    override fun onPause() {
        pollHandler.removeCallbacks(pollRunnable)
        super.onPause()
    }

    private fun rebuildScreen() {
        setContentView(buildUi())
        refreshButtons()
        refreshSquadChips()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun lithicCard(t: UiTheme, alt: Boolean = false): GradientDrawable = GradientDrawable().apply {
        setColor(Color.parseColor(if (alt) t.surfaceAltHex else t.surfaceHex))
        cornerRadius = dp(12).toFloat()
        setStroke(dp(1), Color.parseColor(t.borderHex))
    }

    private fun pill(bgHex: String, borderHex: String? = null, radiusDp: Int = 9): GradientDrawable = GradientDrawable().apply {
        setColor(Color.parseColor(bgHex))
        cornerRadius = dp(radiusDp).toFloat()
        if (borderHex != null) setStroke(dp(1), Color.parseColor(borderHex))
    }

    private fun monoTag(text: String, t: UiTheme): TextView = TextView(this).apply {
        this.text = text
        textSize = 11f
        typeface = Typeface.MONOSPACE
        letterSpacing = 0.08f
        setTextColor(Color.parseColor(t.mutedHex))
        setPadding(0, 0, 0, dp(6))
    }

    private fun buildUi(): LinearLayout {
        val t = settings.uiTheme
        val isWide = resources.configuration.screenWidthDp >= 720

        // Outer container keeps Top Bar pinned permanently at the top!
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(t.bgHex))
            isFocusableInTouchMode = true
        }

        // PINNED Ryoku Top Bar
        val topBarWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(10))
        }
        outer.addView(topBarWrap)

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = lithicCard(t)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        topBarWrap.addView(topBar)

        val brandCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        topBar.addView(brandCol)

        brandCol.addView(TextView(this).apply {
            text = "力 RYOKU • PETS"
            textSize = 17f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(t.inkHex))
        })
        brandCol.addView(TextView(this).apply {
            text = "v26.0.4  //  12 SPECIES • HOUSE • CLOTHES"
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(t.mutedHex))
        })

        // Live Render Style Switch (HD Smooth <-> Pixel 16-bit)
        styleToggleBtn = Button(this).apply {
            text = settings.renderStyle.label.uppercase()
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(t.inkHex))
            background = pill(t.surfaceAltHex, t.borderHex, 99)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30)).apply {
                rightMargin = dp(8)
            }
            setPadding(dp(10), 0, dp(10), 0)
            minWidth = 0; minimumWidth = 0
            setOnClickListener {
                val next = if (settings.renderStyle == RenderStyle.HD_SMOOTH) RenderStyle.PIXEL_RETRO else RenderStyle.HD_SMOOTH
                settings = settings.copy(renderStyle = next)
                styleToggleBtn.text = next.label.uppercase()
                previewView.setStyle(next)
                saveAndReload()
            }
        }
        topBar.addView(styleToggleBtn)

        topStatusDot = TextView(this).apply {
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }
        topBar.addView(topStatusDot)

        // Theme Skin Strip
        val themeScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        topBarWrap.addView(themeScroll)

        val themeStrip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        themeScroll.addView(themeStrip)

        for (theme in UiTheme.entries) {
            val active = theme == t
            themeStrip.addView(Button(this).apply {
                text = if (active) "• ${theme.label}" else theme.label
                textSize = 11f
                typeface = Typeface.MONOSPACE
                setTextColor(Color.parseColor(if (active) "#FFFFFF" else t.mutedHex))
                background = pill(if (active) t.accentHex else t.surfaceHex, t.borderHex, 8)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(30)).apply {
                    setMargins(0, 0, dp(6), 0)
                }
                setPadding(dp(10), 0, dp(10), 0)
                minWidth = 0; minimumWidth = 0
                setOnClickListener {
                    if (settings.uiTheme != theme) {
                        settings = settings.copy(uiTheme = theme)
                        saveAndReload()
                        rebuildScreen()
                    }
                }
            })
        }

        // Scrollable Bento Grid Body
        val scroll = ScrollView(this).apply {
            descendantFocusability = ViewGroup.FOCUS_BEFORE_DESCENDANTS
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        outer.addView(scroll)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(4), dp(20), dp(28))
            isFocusableInTouchMode = true
        }
        scroll.addView(root)

        val grid = LinearLayout(this).apply {
            orientation = if (isWide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        }
        root.addView(grid)

        val leftCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = if (isWide) {
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8) }
            } else {
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }
        }
        val rightCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = if (isWide) {
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(8) }
            } else {
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
            }
        }
        grid.addView(leftCol)
        grid.addView(rightCol)

        // LEFT 01 // STAGE
        val stageCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = lithicCard(t)
            setPadding(dp(16), dp(14), dp(16), dp(16))
        }
        leftCol.addView(stageCard)
        stageCard.addView(monoTag("01 // INTERACTIVE STAGE (HOVER OR TAP)", t))

        previewView = PreviewStageView(this, t).apply {
            setStyle(settings.renderStyle)
            setPet(selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(136))
        }
        stageCard.addView(previewView)

        statusText = TextView(this).apply {
            textSize = 12.5f
            typeface = Typeface.MONOSPACE
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(10))
        }
        stageCard.addView(statusText)

        permBtn = Button(this).apply {
            text = "GRANT OVERLAY PERMISSION"
            textSize = 12.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.WHITE)
            background = pill("#D97706")
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        }
        stageCard.addView(permBtn)

        toggleBtn = Button(this).apply {
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.WHITE)
            background = pill(t.accentHex)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
            setOnClickListener {
                if (CatPetService.isRunning) {
                    startService(Intent(this@MainActivity, CatPetService::class.java).setAction(CatPetService.ACTION_STOP))
                    toggleBtn.postDelayed({ refreshButtons() }, 220)
                } else {
                    startPetService()
                }
            }
        }
        stageCard.addView(toggleBtn)

        // LEFT 02 // INTERACTIONS & PET HOUSE
        val actCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = lithicCard(t)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        leftCol.addView(actCard)
        actCard.addView(monoTag("02 // TOYS, LASER & PET HOUSE", t))

        fun addActionRow(items: List<Triple<String, String, String>>) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
            }
            for ((label, bg, action) in items) {
                row.addView(Button(this).apply {
                    text = label
                    textSize = 11.5f
                    typeface = Typeface.MONOSPACE
                    setTextColor(Color.parseColor(if (bg == t.surfaceAltHex) t.inkHex else "#FFFFFF"))
                    background = pill(bg, t.borderHex)
                    layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { setMargins(dp(3), 0, dp(3), 0) }
                    setOnClickListener {
                        if (!CatPetService.isRunning) startPetService()
                        toggleBtn.postDelayed({
                            startService(Intent(this@MainActivity, CatPetService::class.java).setAction(action))
                        }, 180)
                    }
                })
            }
            actCard.addView(row)
        }

        addActionRow(
            listOf(
                Triple("LASER", t.accentHex, CatPetService.ACTION_LASER),
                Triple("YARN", t.surfaceAltHex, CatPetService.ACTION_DROP_TOY),
                Triple("SNACK", t.goodHex, CatPetService.ACTION_DROP_SNACK)
            )
        )
        addActionRow(
            listOf(
                Triple("PARTY", t.surfaceAltHex, CatPetService.ACTION_PARTY),
                Triple("CALL HOME", t.surfaceAltHex, CatPetService.ACTION_CALL_HOME),
                Triple("RELEASE", t.surfaceAltHex, CatPetService.ACTION_RELEASE_HOME)
            )
        )

        // LEFT 03 // BOX RADAR
        val boxCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = lithicCard(t)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        leftCol.addView(boxCard)
        boxCard.addView(monoTag("03 // APP & CHAT BOX RADAR", t))

        boxStatusText = TextView(this).apply {
            textSize = 12.5f
            setPadding(0, 0, 0, dp(10))
        }
        boxCard.addView(boxStatusText)

        boxCard.addView(Button(this).apply {
            text = "CONFIGURE BOX AWARENESS"
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(t.inkHex))
            background = pill(t.surfaceAltHex, t.borderHex)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })

        // RIGHT 04 // COMPANION STUDIO (Name, 12 Species, 16 Skins, 7 Outfits, 8 Headwear)
        val studioCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = lithicCard(t)
            setPadding(dp(16), dp(14), dp(16), dp(16))
        }
        rightCol.addView(studioCard)
        studioCard.addView(monoTag("04 // COMPANION STUDIO", t))

        studioCard.addView(TextView(this).apply {
            text = "Pet Name"
            textSize = 12f
            setTextColor(Color.parseColor(t.mutedHex))
        })
        val nameRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4); bottomMargin = dp(8) }
        }
        studioCard.addView(nameRow)

        nameInput = EditText(this).apply {
            setText(settings.squad.firstOrNull()?.name ?: selectedAnimal.defaultName)
            hint = "Enter pet name..."
            setTextColor(Color.parseColor(t.inkHex))
            setHintTextColor(Color.parseColor(t.mutedHex))
            textSize = 14f
            inputType = InputType.TYPE_CLASS_TEXT
            background = pill(t.surfaceAltHex, t.borderHex, 8)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(6)
            }
            clearFocus()
        }
        nameRow.addView(nameInput)

        val randomNames = listOf("Mochi", "Kuro", "Yuzu", "Boba", "Pabu", "Chonk", "Lottie", "Sora", "Nori", "Tofu")
        nameRow.addView(Button(this).apply {
            text = "RANDOM"
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(t.inkHex))
            background = pill(t.surfaceAltHex, t.borderHex, 8)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36))
            setPadding(dp(10), 0, dp(10), 0)
            setOnClickListener { nameInput.setText(randomNames.random()) }
        })

        fun addPicker(label: String, items: List<String>, initialIdx: Int, onPick: (Int) -> Unit) {
            studioCard.addView(TextView(this).apply {
                text = label
                textSize = 12f
                setTextColor(Color.parseColor(t.mutedHex))
                setPadding(0, dp(6), 0, dp(2))
            })
            studioCard.addView(Spinner(this).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, items)
                setSelection(initialIdx.coerceAtLeast(0))
                onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = onPick(pos)
                    override fun onNothingSelected(p: AdapterView<*>?) {}
                }
            })
        }

        val animals = AnimalType.entries
        addPicker("Species (12 Animals)", animals.map { it.label }, animals.indexOf(selectedAnimal)) { pos ->
            selectedAnimal = animals[pos]
            previewView.setPet(selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear)
        }

        val variants = PetVariant.entries
        addPicker("Coat Skin (16 Palettes)", variants.map { it.displayName }, variants.indexOf(selectedVariant)) { pos ->
            selectedVariant = variants[pos]
            previewView.setPet(selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear)
        }

        val outfits = PetOutfit.entries
        addPicker("Outfit / Clothes", outfits.map { it.label }, outfits.indexOf(selectedOutfit)) { pos ->
            selectedOutfit = outfits[pos]
            previewView.setPet(selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear)
        }

        val headwears = PetHeadwear.entries
        addPicker("Headwear & Collar", headwears.map { it.label }, headwears.indexOf(selectedHeadwear)) { pos ->
            selectedHeadwear = headwears[pos]
            previewView.setPet(selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear)
        }

        val squadBtns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        studioCard.addView(squadBtns)

        squadBtns.addView(Button(this).apply {
            text = "UPDATE #1"
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.WHITE)
            background = pill(t.accentHex)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { rightMargin = dp(4) }
            setOnClickListener {
                val nm = nameInput.text.toString().trim().ifBlank { selectedAnimal.defaultName }
                val updated = settings.squad.toMutableList()
                val slot = PetSlot(1, nm, selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear)
                if (updated.isEmpty()) updated.add(slot) else updated[0] = slot
                settings = settings.copy(squad = updated)
                saveAndReload()
                refreshSquadChips()
            }
        })

        squadBtns.addView(Button(this).apply {
            text = "+ ADD PET (MAX 5)"
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(t.inkHex))
            background = pill(t.surfaceAltHex, t.borderHex)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply { leftMargin = dp(4) }
            setOnClickListener {
                if (settings.squad.size < 5) {
                    val nm = nameInput.text.toString().trim().ifBlank { selectedAnimal.defaultName }
                    val nextId = (settings.squad.maxOfOrNull { it.id } ?: 0) + 1
                    val updated = settings.squad + PetSlot(nextId, nm, selectedAnimal, selectedVariant, selectedOutfit, selectedHeadwear)
                    settings = settings.copy(squad = updated)
                    saveAndReload()
                    refreshSquadChips()
                }
            }
        })

        studioCard.addView(TextView(this).apply {
            text = "Active Squad (tap a pet to remove)"
            textSize = 11.5f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor(t.mutedHex))
            setPadding(0, dp(12), 0, dp(4))
        })

        squadContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        studioCard.addView(squadContainer)

        // RIGHT 05 // SYSTEM, HOUSE & PHYSICS
        val cfgCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = lithicCard(t)
            setPadding(dp(16), dp(14), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        rightCol.addView(cfgCard)
        cfgCard.addView(monoTag("05 // HOUSE, DISPLAY & PHYSICS", t))

        val houseStyles = HouseStyle.entries
        cfgCard.addView(TextView(this).apply {
            text = "Corner Pet House Style"
            textSize = 12f
            setTextColor(Color.parseColor(t.mutedHex))
        })
        cfgCard.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, houseStyles.map { it.label })
            setSelection(houseStyles.indexOf(settings.houseStyle).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    if (settings.houseStyle != houseStyles[pos]) {
                        settings = settings.copy(houseStyle = houseStyles[pos])
                        saveAndReload()
                    }
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        })

        val sizeLabel = TextView(this).apply {
            text = "Pet Scale: ${settings.sizeDp}dp"
            textSize = 13f
            setTextColor(Color.parseColor(t.inkHex))
            setPadding(0, dp(8), 0, 0)
        }
        cfgCard.addView(sizeLabel)
        cfgCard.addView(SeekBar(this).apply {
            max = 96
            progress = settings.sizeDp - 68
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = 68 + p
                    sizeLabel.text = "Pet Scale: ${v}dp"
                    if (fromUser) {
                        settings = settings.copy(sizeDp = v)
                        saveAndReload()
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        val offsetLabel = TextView(this).apply {
            text = "Taskbar Floor Offset: ${settings.taskbarOffsetDp}dp"
            textSize = 13f
            setTextColor(Color.parseColor(t.inkHex))
            setPadding(0, dp(8), 0, 0)
        }
        cfgCard.addView(offsetLabel)
        cfgCard.addView(SeekBar(this).apply {
            max = 140
            progress = settings.taskbarOffsetDp
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    offsetLabel.text = "Taskbar Floor Offset: ${p}dp"
                    if (fromUser) {
                        settings = settings.copy(taskbarOffsetDp = p)
                        saveAndReload()
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        fun addToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
            cfgCard.addView(Switch(this).apply {
                text = label
                textSize = 13.5f
                setTextColor(Color.parseColor(t.inkHex))
                isChecked = checked
                setPadding(0, dp(8), 0, dp(2))
                setOnCheckedChangeListener { _, c -> onChange(c) }
            })
        }

        addToggle("Show Interactable Corner Pet House", settings.houseEnabled) {
            settings = settings.copy(houseEnabled = it); saveAndReload()
        }
        addToggle("Always Show Pet Nameplates", settings.showNameplates) {
            settings = settings.copy(showNameplates = it); saveAndReload()
        }
        addToggle("Jump on App Windows & Chat Boxes", settings.allowBoxJumping) {
            settings = settings.copy(allowBoxJumping = it); saveAndReload()
        }
        addToggle("Climb Screen Edges & Top Bar", settings.allowClimbing) {
            settings = settings.copy(allowClimbing = it); saveAndReload()
        }
        addToggle("Retro Chimes & Sound Effects", settings.soundEnabled) {
            settings = settings.copy(soundEnabled = it); saveAndReload()
        }

        outer.requestFocus()
        return outer
    }

    private fun refreshSquadChips() {
        val t = settings.uiTheme
        squadContainer.removeAllViews()
        settings.squad.forEachIndexed { idx, slot ->
            val outfitStr = if (slot.outfit == PetOutfit.NONE) "" else " • ${slot.outfit.label}"
            squadContainer.addView(Button(this).apply {
                text = "0${idx + 1} // ${slot.name} (${slot.animal.label} • ${slot.variant.displayName}$outfitStr)" +
                    if (settings.squad.size > 1) "  [×]" else ""
                textSize = 11.5f
                typeface = Typeface.MONOSPACE
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setTextColor(Color.parseColor(t.inkHex))
                background = pill(t.surfaceAltHex, t.borderHex, 8)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(5) }
                setOnClickListener {
                    if (settings.squad.size > 1) {
                        val updated = settings.squad.toMutableList().apply { removeAt(idx) }
                        settings = settings.copy(squad = updated)
                        saveAndReload()
                        refreshSquadChips()
                    }
                }
            })
        }
    }

    private fun saveAndReload() {
        PetPrefs.save(this, settings)
        if (CatPetService.isRunning) {
            startService(Intent(this, CatPetService::class.java).setAction(CatPetService.ACTION_RELOAD))
        }
    }

    private fun startPetService() {
        if (!Settings.canDrawOverlays(this)) {
            refreshButtons()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
        startForegroundService(Intent(this, CatPetService::class.java).setAction(CatPetService.ACTION_START))
        toggleBtn.postDelayed({ refreshButtons() }, 250)
    }

    private fun refreshButtons() {
        val t = settings.uiTheme
        val hasOverlay = Settings.canDrawOverlays(this)
        permBtn.visibility = if (hasOverlay) View.GONE else View.VISIBLE
        toggleBtn.isEnabled = hasOverlay

        if (!hasOverlay) {
            statusText.text = "PERMISSION REQUIRED // OVERLAY"
            statusText.setTextColor(Color.parseColor("#E5484D"))
            toggleBtn.text = "SPAWN DESKTOP SQUAD"
            topStatusDot.text = "● LOCKED"
            topStatusDot.setTextColor(Color.parseColor("#E5484D"))
            topStatusDot.background = pill(t.surfaceAltHex, t.borderHex, 99)
        } else if (CatPetService.isRunning) {
            statusText.text = "ONLINE // ${settings.squad.size} ACTIVE ON DESKTOP"
            statusText.setTextColor(Color.parseColor(t.goodHex))
            toggleBtn.text = "HIDE DESKTOP SQUAD"
            topStatusDot.text = "● LIVE"
            topStatusDot.setTextColor(Color.parseColor(t.goodHex))
            topStatusDot.background = pill(t.surfaceAltHex, t.goodHex, 99)
        } else {
            statusText.text = "STANDBY // READY TO SPAWN"
            statusText.setTextColor(Color.parseColor(t.mutedHex))
            toggleBtn.text = "SPAWN DESKTOP SQUAD"
            topStatusDot.text = "○ IDLE"
            topStatusDot.setTextColor(Color.parseColor(t.mutedHex))
            topStatusDot.background = pill(t.surfaceAltHex, t.borderHex, 99)
        }

        if (BoxRadar.isServiceConnected) {
            boxStatusText.text = "ONLINE // Tracking ${BoxRadar.boxes.size} window & chat box edges"
            boxStatusText.setTextColor(Color.parseColor(t.goodHex))
        } else {
            boxStatusText.text = "OFFLINE // Enable 'Ryoku Pet Box Awareness' in Accessibility to jump onto WhatsApp chat boxes & open windows."
            boxStatusText.setTextColor(Color.parseColor(t.mutedHex))
        }
    }

    private class PreviewStageView(context: Context, theme: UiTheme) : View(context) {
        private var animal = AnimalType.CAT
        private var variant = PetVariant.GINGER
        private var outfit = PetOutfit.NONE
        private var hw = PetHeadwear.BELL_COLLAR
        private var style = RenderStyle.HD_SMOOTH
        private var animTime = 0f
        private var happyUntil = 0L
        private var lookX = 0f
        private var lookY = 0f
        private val handler = Handler(Looper.getMainLooper())
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(theme.surfaceAltHex) }
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(theme.borderHex) }

        private val ticker = object : Runnable {
            override fun run() {
                animTime += 0.032f
                invalidate()
                handler.postDelayed(this, 32L)
            }
        }

        init {
            handler.post(ticker)
            setOnGenericMotionListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                        lookX = ((ev.x / max(1, width)) - 0.5f) * 2f
                        lookY = ((ev.y / max(1, height)) - 0.45f) * 2f
                        true
                    }
                    MotionEvent.ACTION_HOVER_EXIT -> {
                        lookX = 0f; lookY = 0f; true
                    }
                    else -> false
                }
            }
            setOnClickListener {
                happyUntil = System.currentTimeMillis() + 1400L
                PetSoundEngine.playPet()
            }
        }

        fun setStyle(s: RenderStyle) {
            style = s
            invalidate()
        }

        fun setPet(a: AnimalType, v: PetVariant, o: PetOutfit, h: PetHeadwear) {
            animal = a; variant = v; outfit = o; hw = h
            invalidate()
        }

        override fun onDetachedFromWindow() {
            handler.removeCallbacks(ticker)
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val r = 12f * resources.displayMetrics.density
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, bgPaint)
            canvas.drawLine(0f, height - 10f, width.toFloat(), height - 10f, linePaint)

            val s = min(width, height) * 0.86f
            val happy = System.currentTimeMillis() < happyUntil
            val pose = if (happy) PetPose.HAPPY else if ((animTime.toInt() % 6) == 5) PetPose.SIT else PetPose.WALK
            val blink = (animTime % 3.4f) > 3.25f

            canvas.save()
            canvas.translate((width - s) * 0.5f, (height - s) * 0.5f)
            if (style == RenderStyle.PIXEL_RETRO) {
                PixelPetRenderer.drawPet(canvas, animal, variant, outfit, hw, pose, s, facingRight = true, animTime = animTime)
            } else {
                HdPetRenderer.drawPet(canvas, animal, variant, outfit, hw, pose, s, facingRight = true, animTime = animTime, lookX = lookX, lookY = lookY, isBlinking = blink)
            }
            if (happy) HdPetRenderer.drawHeart(canvas, s * 0.72f, s * 0.22f, s * 0.06f, 230)
            canvas.restore()
        }
    }
}
