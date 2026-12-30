package com.offline.catpet

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.Process
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class AppUsageEntry(val appName: String, val minutes: Int)
data class WellbeingSnapshot(
    val waterTodayMl: Int, val waterAvg7dMl: Int, val stepsToday: Int, val stepsAvg7d: Int,
    val hasHardwareStepSensor: Boolean, val hasUsagePermission: Boolean,
    val screenMinutesToday: Int, val screenAvg7dMinutes: Int, val topAppsToday: List<AppUsageEntry>, val breaksToday: Int
)

object WellbeingManager {
    private const val PREFS = "ryoku_wellbeing_prefs"
    private val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun todayKey(): String = dayFmt.format(Date())
    private fun pastDayKeys(days: Int): List<String> = Calendar.getInstance().let { cal ->
        List(days) { dayFmt.format(cal.time).also { cal.add(Calendar.DAY_OF_YEAR, -1) } }
    }

    fun getWaterToday(c: Context): Int = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("water_${todayKey()}", 0)
    fun addWater(c: Context, deltaMl: Int): Int {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); val k = "water_${todayKey()}"
        return max(0, p.getInt(k, 0) + deltaMl).also { p.edit().putInt(k, it).apply() }
    }
    fun addBreakCompleted(c: Context): Int {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); val k = "breaks_${todayKey()}"
        return (p.getInt(k, 0) + 1).also { p.edit().putInt(k, it).apply() }
    }
    fun addManualSteps(c: Context, delta: Int): Int {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); val k = "steps_${todayKey()}"
        return max(0, p.getInt(k, 0) + delta).also { p.edit().putInt(k, it).apply() }
    }
    fun recordHardwareStepTotal(c: Context, sensorSteps: Int) {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); val prev = p.getInt("last_hw_total", -1)
        val k = "steps_${todayKey()}"; val cur = p.getInt(k, 0)
        val delta = if (prev in 0..sensorSteps) (sensorSteps - prev) else 0
        p.edit().putInt("last_hw_total", sensorSteps).putInt(k, cur + delta).apply()
    }
    fun hasUsageStatsPermission(c: Context): Boolean {
        val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        else { @Suppress("DEPRECATION") ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) }
        return mode == AppOpsManager.MODE_ALLOWED
    }
    fun getSnapshot(c: Context): WellbeingSnapshot {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); val today = todayKey(); val keys = pastDayKeys(7)
        val wToday = p.getInt("water_$today", 0)
        val wDays = keys.map { p.getInt("water_$it", 0) }.filter { it > 0 }
        val wAvg = if (wDays.isEmpty()) wToday else wDays.sum() / wDays.size
        val sToday = p.getInt("steps_$today", 0)
        val sDays = keys.map { p.getInt("steps_$it", 0) }.filter { it > 0 }
        val sAvg = if (sDays.isEmpty()) sToday else sDays.sum() / sDays.size
        val hasStep = (c.getSystemService(Context.SENSOR_SERVICE) as SensorManager).getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
        val breaks = p.getInt("breaks_$today", 0); val hasUsage = hasUsageStatsPermission(c)
        var minsToday = 0; var avg7d = 0; var topApps = emptyList<AppUsageEntry>()
        if (hasUsage) {
            try {
                val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val cal = Calendar.getInstance(); val now = cal.timeInMillis
                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis; val pm = c.packageManager
                val entries = ArrayList<AppUsageEntry>(); var totalMs = 0L
                for ((pkg, st) in usm.queryAndAggregateUsageStats(start, now)) {
                    val fg = st.totalTimeInForeground
                    if (fg >= 60_000L && pkg != c.packageName) {
                        totalMs += fg
                        val lbl = try { @Suppress("DEPRECATION") pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (_: PackageManager.NameNotFoundException) { pkg.substringAfterLast('.') }
                        entries.add(AppUsageEntry(lbl, (fg / 60_000L).toInt()))
                    }
                }
                minsToday = (totalMs / 60_000L).toInt(); topApps = entries.sortedByDescending { it.minutes }.take(4)
                val week = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start - 6L * 86400_000L, now)
                var wMs = 0L; val days = HashSet<String>()
                for (u in week) if (u.totalTimeInForeground >= 60_000L && u.packageName != c.packageName) { wMs += u.totalTimeInForeground; days.add(dayFmt.format(Date(u.firstTimeStamp))) }
                avg7d = ((wMs / 60_000L) / max(1, days.size)).toInt()
            } catch (_: Exception) {}
        }
        return WellbeingSnapshot(wToday, wAvg, sToday, sAvg, hasStep, hasUsage, minsToday, avg7d, topApps, breaks)
    }
}
