package com.offline.catpet

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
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
import kotlin.math.min

class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var boxStatusText: TextView
    private lateinit var toggleBtn: Button
    private lateinit var permBtn: Button
    private lateinit var squadContainer: LinearLayout
    private lateinit var previewView: PreviewStageView
    private lateinit var settings: PetSettings

    private var selectedAnimal = AnimalType.CAT
    private var selectedVariant = PetVariant.GINGER

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = PetPrefs.load(this)
        selectedAnimal = settings.squad.firstOrNull()?.animal ?: AnimalType.CAT
        selectedVariant = settings.squad.firstOrNull()?.variant ?: PetVariant.GINGER
        setContentView(buildUi())
        refreshButtons()
        refreshSquadChips()
    }

    override fun onResume() {
        super.onResume()
        refreshButtons()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun cardBg(colorHex: String = "#1E1D2B"): GradientDrawable = GradientDrawable().apply {
        setColor(Color.parseColor(colorHex))
        cornerRadius = dp(16).toFloat()
        setStroke(dp(1), Color.parseColor("#323048"))
    }

    private fun pillBg(colorHex: String): GradientDrawable = GradientDrawable().apply {
        setColor(Color.parseColor(colorHex))
        cornerRadius = dp(12).toFloat()
    }

    private fun buildUi(): ScrollView {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#13121C"))
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(28))
        }
        scroll.addView(root)

        // Header
        root.addView(TextView(this).apply {
            text = "Pixel Desktop Pets  v26.0.1"
            textSize = 22f
            setTextColor(Color.WHITE)
        })
        root.addView(TextView(this).apply {
            text = "100% Offline  •  6 Pixel Animals  •  App & Chat Box Jumping"
            textSize = 13f
            setTextColor(Color.parseColor("#A5A3BD"))
            setPadding(0, dp(2), 0, dp(14))
        })

        // Live Preview + Quick Launch Card
        val heroCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg("#1C1B29")
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        root.addView(heroCard)

        previewView = PreviewStageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(110)
            )
            setOnClickListener { triggerHappy() }
        }
        heroCard.addView(previewView)

        statusText = TextView(this).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(10))
        }
        heroCard.addView(statusText)

        permBtn = Button(this).apply {
            text = "1. Grant 'Display over other apps'"
            setTextColor(Color.WHITE)
            background = pillBg("#D97706")
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }
        heroCard.addView(permBtn)

        toggleBtn = Button(this).apply {
            setTextColor(Color.WHITE)
            background = pillBg("#6366F1")
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener {
                if (CatPetService.isRunning) {
                    startService(Intent(this@MainActivity, CatPetService::class.java).setAction(CatPetService.ACTION_STOP))
                    toggleBtn.postDelayed({ refreshButtons() }, 200)
                } else {
                    startPetService()
                }
            }
        }
        heroCard.addView(toggleBtn)

        // Toys & Interactions Card
        val toyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        root.addView(toyRow)

        fun addActionBtn(label: String, bgHex: String, action: String) {
            toyRow.addView(Button(this).apply {
                text = label
                textSize = 13f
                setTextColor(Color.WHITE)
                background = pillBg(bgHex)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(dp(4), 0, dp(4), 0)
                }
                setOnClickListener {
                    if (!CatPetService.isRunning) startPetService()
                    toggleBtn.postDelayed({
                        startService(Intent(this@MainActivity, CatPetService::class.java).setAction(action))
                    }, 180)
                }
            })
        }
        addActionBtn("Drop Toy", "#EC4899", CatPetService.ACTION_DROP_TOY)
        addActionBtn("Feed Snack", "#10B981", CatPetService.ACTION_DROP_SNACK)
        addActionBtn("Party Jump", "#F59E0B", CatPetService.ACTION_PARTY)

        // Animal & Variant Studio Card
        val studioCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        root.addView(studioCard)

        studioCard.addView(TextView(this).apply {
            text = "Choose Pixel Animal & Color Variant"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(8))
        })

        val animals = AnimalType.entries
        val animalSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, animals.map { it.label })
            setSelection(animals.indexOf(selectedAnimal).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    selectedAnimal = animals[pos]
                    previewView.setPet(selectedAnimal, selectedVariant)
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        studioCard.addView(animalSpinner)

        val variants = PetVariant.entries
        val variantSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, variants.map { it.displayName })
            setSelection(variants.indexOf(selectedVariant).coerceAtLeast(0))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    selectedVariant = variants[pos]
                    previewView.setPet(selectedAnimal, selectedVariant)
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        studioCard.addView(variantSpinner)

        val squadBtnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        studioCard.addView(squadBtnRow)

        squadBtnRow.addView(Button(this).apply {
            text = "Set Main Pet"
            setTextColor(Color.WHITE)
            background = pillBg("#4F46E5")
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(0, 0, dp(4), 0)
            }
            setOnClickListener {
                val updated = settings.squad.toMutableList()
                val slot = PetSlot(1, selectedAnimal, selectedVariant)
                if (updated.isEmpty()) updated.add(slot) else updated[0] = slot
                settings = settings.copy(squad = updated)
                saveAndReload()
                refreshSquadChips()
            }
        })

        squadBtnRow.addView(Button(this).apply {
            text = "+ Add Companion (Max 4)"
            setTextColor(Color.WHITE)
            background = pillBg("#0EA5E9")
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(4), 0, 0, 0)
            }
            setOnClickListener {
                if (settings.squad.size < 4) {
                    val nextId = (settings.squad.maxOfOrNull { it.id } ?: 0) + 1
                    val updated = settings.squad + PetSlot(nextId, selectedAnimal, selectedVariant)
                    settings = settings.copy(squad = updated)
                    saveAndReload()
                    refreshSquadChips()
                }
            }
        })

        studioCard.addView(TextView(this).apply {
            text = "Active Desktop Squad (tap a chip to remove):"
            textSize = 13f
            setTextColor(Color.parseColor("#A5A3BD"))
            setPadding(0, dp(12), 0, dp(6))
        })

        squadContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        studioCard.addView(squadContainer)

        // App & Chat Box Jumping Card
        val boxCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        root.addView(boxCard)

        boxCard.addView(TextView(this).apply {
            text = "Jump Over Chat Boxes & App Windows"
            textSize = 16f
            setTextColor(Color.WHITE)
        })

        boxStatusText = TextView(this).apply {
            textSize = 13f
            setPadding(0, dp(4), 0, dp(10))
        }
        boxCard.addView(boxStatusText)

        boxCard.addView(Button(this).apply {
            text = "Open Accessibility Settings ('Pixel Pet Box Awareness')"
            setTextColor(Color.WHITE)
            background = pillBg("#7C3AED")
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        // Physics & Display Settings Card
        val cfgCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        root.addView(cfgCard)

        val sizeLabel = TextView(this).apply {
            text = "Pet Size: ${settings.sizeDp}dp"
            textSize = 15f
            setTextColor(Color.WHITE)
        }
        cfgCard.addView(sizeLabel)
        cfgCard.addView(SeekBar(this).apply {
            max = 88
            progress = settings.sizeDp - 64
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = 64 + p
                    sizeLabel.text = "Pet Size: ${v}dp"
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
            text = "Bottom Taskbar Floor Offset: ${settings.taskbarOffsetDp}dp"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(0, dp(10), 0, 0)
        }
        cfgCard.addView(offsetLabel)
        cfgCard.addView(SeekBar(this).apply {
            max = 140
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
        })

        cfgCard.addView(Switch(this).apply {
            text = "Jump on App Windows & Chat Boxes"
            setTextColor(Color.WHITE)
            isChecked = settings.allowBoxJumping
            setPadding(0, dp(12), 0, dp(4))
            setOnCheckedChangeListener { _, checked ->
                settings = settings.copy(allowBoxJumping = checked)
                saveAndReload()
            }
        })

        cfgCard.addView(Switch(this).apply {
            text = "Climb Screen Side & Top Edges"
            setTextColor(Color.WHITE)
            isChecked = settings.allowClimbing
            setPadding(0, dp(8), 0, dp(4))
            setOnCheckedChangeListener { _, checked ->
                settings = settings.copy(allowClimbing = checked)
                saveAndReload()
            }
        })

        cfgCard.addView(Switch(this).apply {
            text = "Cute 8-Bit Retro Sounds"
            setTextColor(Color.WHITE)
            isChecked = settings.soundEnabled
            setPadding(0, dp(8), 0, dp(4))
            setOnCheckedChangeListener { _, checked ->
                settings = settings.copy(soundEnabled = checked)
                saveAndReload()
            }
        })

        return scroll
    }

    private fun refreshSquadChips() {
        squadContainer.removeAllViews()
        settings.squad.forEachIndexed { idx, slot ->
            val btn = Button(this).apply {
                text = "#${idx + 1}: ${slot.animal.label} (${slot.variant.displayName})" +
                    if (settings.squad.size > 1) "   [Remove]" else ""
                textSize = 13f
                setTextColor(Color.WHITE)
                background = pillBg("#2B2940")
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) }
                setOnClickListener {
                    if (settings.squad.size > 1) {
                        val updated = settings.squad.toMutableList().apply { removeAt(idx) }
                        settings = settings.copy(squad = updated)
                        saveAndReload()
                        refreshSquadChips()
                    }
                }
            }
            squadContainer.addView(btn)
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
        val hasOverlay = Settings.canDrawOverlays(this)
        permBtn.visibility = if (hasOverlay) View.GONE else View.VISIBLE
        toggleBtn.isEnabled = hasOverlay
        if (!hasOverlay) {
            statusText.text = "Overlay permission required to draw pets on desktop"
            statusText.setTextColor(Color.parseColor("#F87171"))
            toggleBtn.text = "Spawn Pixel Pets"
        } else if (CatPetService.isRunning) {
            statusText.text = "Active! ${settings.squad.size} pixel pet(s) roaming your desktop"
            statusText.setTextColor(Color.parseColor("#34D399"))
            toggleBtn.text = "Stop / Hide Pets"
        } else {
            statusText.text = "Ready! Tap below to spawn your pixel squad"
            statusText.setTextColor(Color.parseColor("#A5A3BD"))
            toggleBtn.text = "Spawn Pixel Pets"
        }

        if (BoxRadar.isServiceConnected) {
            boxStatusText.text = "ACTIVE: Detecting app windows & chat boxes (${BoxRadar.boxes.size} boxes tracked)"
            boxStatusText.setTextColor(Color.parseColor("#34D399"))
        } else {
            boxStatusText.text = "Optional: Turn ON 'Pixel Pet Box Awareness' in Accessibility so pets can jump onto WhatsApp chat boxes & open windows."
            boxStatusText.setTextColor(Color.parseColor("#FBBF24"))
        }
    }

    private class PreviewStageView(context: Context) : View(context) {
        private var animal = AnimalType.CAT
        private var variant = PetVariant.GINGER
        private var tick = 0
        private var happyUntil = 0L
        private val handler = Handler(Looper.getMainLooper())
        private val floorPaint = Paint().apply { color = Color.parseColor("#2E2C42") }

        private val ticker = object : Runnable {
            override fun run() {
                tick++
                invalidate()
                handler.postDelayed(this, 180L)
            }
        }

        init {
            handler.post(ticker)
        }

        fun setPet(a: AnimalType, v: PetVariant) {
            animal = a
            variant = v
            invalidate()
        }

        fun triggerHappy() {
            happyUntil = System.currentTimeMillis() + 1200L
            PetSoundEngine.playPet()
            invalidate()
        }

        override fun onDetachedFromWindow() {
            handler.removeCallbacks(ticker)
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val s = min(width, height) * 0.85f
            canvas.drawRect(0f, height - 8f, width.toFloat(), height.toFloat(), floorPaint)
            val pose = when {
                System.currentTimeMillis() < happyUntil -> PetPose.HAPPY
                tick % 6 == 4 || tick % 6 == 5 -> PetPose.SIT
                tick % 2 == 0 -> PetPose.WALK_1
                else -> PetPose.WALK_2
            }
            canvas.save()
            canvas.translate((width - s) * 0.5f, (height - s) * 0.5f)
            PixelSpriteRenderer.drawPet(canvas, animal, variant, pose, s, facingRight = true)
            canvas.restore()
        }
    }
}
