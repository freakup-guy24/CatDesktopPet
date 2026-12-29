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
