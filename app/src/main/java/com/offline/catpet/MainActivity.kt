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
