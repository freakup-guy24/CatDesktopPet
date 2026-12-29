package com.offline.catpet

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.Executors

class BoxAwarenessService : AccessibilityService() {

    private val worker = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var lastScanMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        BoxRadar.isServiceConnected = true
        scheduleScan()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val now = System.currentTimeMillis()
        if (now - lastScanMs < 350L) return
        lastScanMs = now
        scheduleScan()
    }

    private fun scheduleScan() {
        mainHandler.post {
            try {
                val windowSnapshot = windows.mapNotNull { w ->
                    val pkg = w.root?.packageName?.toString()
                    if (pkg == packageName) return@mapNotNull null
                    val r = Rect()
                    w.getBoundsInScreen(r)
                    Pair(r, w.root)
                }
                worker.execute {
                    val dm = resources.displayMetrics
                    val density = dm.density
                    val minBoxW = (96 * density).toInt()
                    val minBoxH = (28 * density).toInt()
                    val minTop = (56 * density).toInt()
                    val maxBottom = dm.heightPixels - (52 * density).toInt()
                    val maxFullW = (dm.widthPixels * 0.94f).toInt()
                    val maxFullH = (dm.heightPixels * 0.88f).toInt()

                    val collected = ArrayList<PlatformRect>(24)
                    val tmpRect = Rect()

                    for ((winRect, rootNode) in windowSnapshot) {
                        if (winRect.top >= minTop && winRect.top <= maxBottom &&
                            winRect.width() >= minBoxW && winRect.height() >= minBoxH
                        ) {
                            if (winRect.width() < maxFullW || winRect.height() < maxFullH) {
                                collected.add(PlatformRect(winRect.left, winRect.top, winRect.right, winRect.bottom, true))
                            }
                        }
                        if (rootNode != null) {
                            scanNodes(rootNode, 0, tmpRect, minBoxW, minBoxH, minTop, maxBottom, maxFullW, maxFullH, collected)
                        }
                    }

                    BoxRadar.boxes = collected.distinctBy { "${it.left},${it.top},${it.right}" }.take(26)
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun scanNodes(
        node: AccessibilityNodeInfo,
        depth: Int,
        rect: Rect,
        minW: Int,
        minH: Int,
        minTop: Int,
        maxBottom: Int,
        maxFullW: Int,
        maxFullH: Int,
        out: MutableList<PlatformRect>
    ) {
        if (depth > 5 || out.size >= 26) return
        if (!node.isVisibleToUser) return

        node.getBoundsInScreen(rect)
        val w = rect.width()
        val h = rect.height()
        if (w < minW || h < minH) return

        val cls = node.className?.toString() ?: ""
        val isChatOrBox = cls.contains("EditText") ||
            cls.contains("Toolbar") ||
            cls.contains("RecyclerView") ||
            cls.contains("CardView") ||
            (depth >= 2 && w < maxFullW && h in minH..(maxFullH / 2))

        if (isChatOrBox && rect.top in minTop..maxBottom && (w < maxFullW || h < maxFullH / 2)) {
            out.add(PlatformRect(rect.left, rect.top, rect.right, rect.bottom, false))
        }

        val childCount = node.childCount.coerceAtMost(10)
        for (i in 0 until childCount) {
            val child = node.getChild(i) ?: continue
            scanNodes(child, depth + 1, rect, minW, minH, minTop, maxBottom, maxFullW, maxFullH, out)
        }
    }

    override fun onInterrupt() {
        BoxRadar.boxes = emptyList()
    }

    override fun onDestroy() {
        BoxRadar.isServiceConnected = false
        BoxRadar.boxes = emptyList()
        super.onDestroy()
    }
}
