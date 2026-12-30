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
    @Volatile private var lastScanMs = 0L

    override fun onServiceConnected() { super.onServiceConnected(); BoxRadar.isServiceConnected = true; BoxRadar.activeService = this; scheduleScan() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event?.packageName?.toString()?.let { if (it != packageName && it != "com.android.systemui") BoxRadar.currentPkg = it }
        val now = System.currentTimeMillis()
        if (now - lastScanMs < 350L) return
        lastScanMs = now; scheduleScan()
    }
    fun triggerBack() = mainHandler.post { performGlobalAction(GLOBAL_ACTION_BACK) }
    fun triggerHome() = mainHandler.post { performGlobalAction(GLOBAL_ACTION_HOME) }
    fun triggerShade() = mainHandler.post { performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) }

    private fun scheduleScan() {
        mainHandler.post {
            try {
                val snap = windows.mapNotNull { w ->
                    if (w.root?.packageName?.toString() == packageName) return@mapNotNull null
                    Rect().also { w.getBoundsInScreen(it) } to w.root
                }
                worker.execute {
                    val dm = resources.displayMetrics; val d = dm.density
                    val minW = (96 * d).toInt(); val minH = (28 * d).toInt()
                    val minT = (56 * d).toInt(); val maxB = dm.heightPixels - (52 * d).toInt()
                    val maxFW = (dm.widthPixels * 0.94f).toInt(); val maxFH = (dm.heightPixels * 0.88f).toInt()
                    val out = ArrayList<PlatformRect>(24); val r = Rect()
                    for ((wr, root) in snap) {
                        if (wr.top in minT..maxB && wr.width() >= minW && wr.height() >= minH && (wr.width() < maxFW || wr.height() < maxFH)) {
                            out.add(PlatformRect(wr.left, wr.top, wr.right, wr.bottom, true))
                        }
                        if (root != null) scanNodes(root, 0, r, minW, minH, minT, maxB, maxFW, maxFH, out)
                    }
                    BoxRadar.boxes = out.distinctBy { "${it.left},${it.top},${it.right}" }.take(26)
                }
            } catch (_: Exception) {}
        }
    }

    private fun scanNodes(n: AccessibilityNodeInfo, depth: Int, r: Rect, minW: Int, minH: Int, minT: Int, maxB: Int, maxFW: Int, maxFH: Int, out: MutableList<PlatformRect>) {
        if (depth > 5 || out.size >= 26 || !n.isVisibleToUser) return
        n.getBoundsInScreen(r); val w = r.width(); val h = r.height()
        if (w < minW || h < minH) return
        val cls = n.className?.toString() ?: ""
        val isBox = cls.contains("EditText") || cls.contains("Toolbar") || cls.contains("RecyclerView") || cls.contains("CardView") || (depth >= 2 && w < maxFW && h in minH..(maxFH / 2))
        if (isBox && r.top in minT..maxB && (w < maxFW || h < maxFH / 2)) out.add(PlatformRect(r.left, r.top, r.right, r.bottom, false))
        for (i in 0 until n.childCount.coerceAtMost(10)) n.getChild(i)?.let { scanNodes(it, depth + 1, r, minW, minH, minT, maxB, maxFW, maxFH, out) }
    }

    override fun onInterrupt() { BoxRadar.isServiceConnected = false; BoxRadar.activeService = null; BoxRadar.boxes = emptyList() }
    override fun onDestroy() { BoxRadar.isServiceConnected = false; BoxRadar.activeService = null; BoxRadar.boxes = emptyList(); super.onDestroy() }
}
