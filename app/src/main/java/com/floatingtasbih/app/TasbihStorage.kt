package com.floatingtasbih.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class TasbihStorage(context: Context) {

    val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        ensureDefaults()
        rollOverDayIfNeeded()
    }

    private fun ensureDefaults() {
        if (!prefs.contains(KEY_AZKAR_JSON)) {
            saveAzkarList(defaultAzkar())
        }
        val list = getAzkarList()
        if (list.isEmpty()) {
            val defaults = defaultAzkar()
            saveAzkarList(defaults)
            prefs.edit().putString(KEY_ACTIVE_DHIKR_ID, defaults.first().id).apply()
        } else if (list.none { it.id == getActiveDhikrId() }) {
            prefs.edit().putString(KEY_ACTIVE_DHIKR_ID, list.first().id).apply()
        }
    }

    private fun todayStamp(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    private fun rollOverDayIfNeeded() {
        val today = todayStamp()
        val stored = prefs.getString(KEY_TODAY_DATE, null)
        if (stored != today) {
            prefs.edit()
                .putString(KEY_TODAY_DATE, today)
                .putInt(KEY_TODAY_COUNT, 0)
                .apply()
        }
    }

    fun getAzkarList(): MutableList<DhikrItem> {
        val raw = prefs.getString(KEY_AZKAR_JSON, null) ?: return mutableListOf()
        val list = mutableListOf<DhikrItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    DhikrItem(
                        id = obj.getString("id"),
                        text = obj.getString("text"),
                        target = obj.optInt("target", 33),
                        totalCount = obj.optInt("totalCount", 0)
                    )
                )
            }
        } catch (_: Exception) {
            return defaultAzkar().toMutableList()
        }
        return list
    }

    private fun saveAzkarList(list: List<DhikrItem>) {
        val arr = JSONArray()
        for (item in list) {
            val obj = JSONObject()
                .put("id", item.id)
                .put("text", item.text)
                .put("target", item.target)
                .put("totalCount", item.totalCount)
            arr.put(obj)
        }
        prefs.edit().putString(KEY_AZKAR_JSON, arr.toString()).apply()
    }

    fun addDhikr(text: String, target: Int): DhikrItem {
        val list = getAzkarList()
        val item = DhikrItem(
            id = "custom_${UUID.randomUUID()}",
            text = text.trim(),
            target = target.coerceAtLeast(0),
            totalCount = 0
        )
        list.add(item)
        saveAzkarList(list)
        setActiveDhikr(item.id)
        return item
    }

    fun deleteDhikr(id: String): Boolean {
        val list = getAzkarList()
        if (list.size <= 1) return false
        val index = list.indexOfFirst { it.id == id }
        if (index == -1) return false
        list.removeAt(index)
        saveAzkarList(list)
        if (getActiveDhikrId() == id) {
            setActiveDhikr(list[index.coerceAtMost(list.lastIndex)].id)
        }
        prefs.edit()
            .remove(KEY_COUNT_PREFIX + id)
            .remove(KEY_ROUND_PREFIX + id)
            .apply()
        return true
    }

    fun restoreDefaultAzkar() {
        val defaults = defaultAzkar()
        saveAzkarList(defaults)
        setActiveDhikr(defaults.first().id)
    }

    fun getActiveDhikrId(): String {
        return prefs.getString(KEY_ACTIVE_DHIKR_ID, null) ?: getAzkarList().first().id
    }

    fun getActiveDhikr(): DhikrItem {
        val list = getAzkarList()
        val activeId = getActiveDhikrId()
        return list.firstOrNull { it.id == activeId } ?: list.first()
    }

    fun setActiveDhikr(id: String) {
        prefs.edit().putString(KEY_ACTIVE_DHIKR_ID, id).apply()
    }

    fun moveDhikr(step: Int): DhikrItem {
        val list = getAzkarList()
        if (list.isEmpty()) return getActiveDhikr()
        val idx = list.indexOfFirst { it.id == getActiveDhikrId() }.coerceAtLeast(0)
        val nextIdx = (idx + step + list.size) % list.size
        val next = list[nextIdx]
        setActiveDhikr(next.id)
        return next
    }

    fun getCurrentCount(dhikrId: String = getActiveDhikrId()): Int {
        return prefs.getInt(KEY_COUNT_PREFIX + dhikrId, 0)
    }

    fun getCurrentRound(dhikrId: String = getActiveDhikrId()): Int {
        return prefs.getInt(KEY_ROUND_PREFIX + dhikrId, 0)
    }

    fun getTodayCount(): Int {
        rollOverDayIfNeeded()
        return prefs.getInt(KEY_TODAY_COUNT, 0)
    }

    fun getAllTimeTotal(): Int {
        return prefs.getInt(KEY_ALL_TIME_TOTAL, 0)
    }

    /**
     * Increments the active dhikr counter by 1.
     * Returns true if a target round was just completed.
     */
    fun increment(): Boolean {
        rollOverDayIfNeeded()
        val list = getAzkarList()
        val activeId = getActiveDhikrId()
        val idx = list.indexOfFirst { it.id == activeId }.takeIf { it >= 0 } ?: 0
        val current = list[idx]

        var newCount = getCurrentCount(current.id) + 1
        var newRound = getCurrentRound(current.id)
        var roundCompleted = false

        // Update per-dhikr lifetime total
        list[idx] = current.copy(totalCount = current.totalCount + 1)
        saveAzkarList(list)

        val editor = prefs.edit()
            .putInt(KEY_TODAY_COUNT, prefs.getInt(KEY_TODAY_COUNT, 0) + 1)
            .putInt(KEY_ALL_TIME_TOTAL, prefs.getInt(KEY_ALL_TIME_TOTAL, 0) + 1)

        if (current.target > 0 && newCount >= current.target) {
            roundCompleted = true
            newRound += 1
            if (isAutoNextEnabled() && list.size > 1) {
                // Save completed count reset for this dhikr, then advance to next
                editor.putInt(KEY_COUNT_PREFIX + current.id, 0)
                editor.putInt(KEY_ROUND_PREFIX + current.id, newRound)
                val next = list[(idx + 1) % list.size]
                editor.putString(KEY_ACTIVE_DHIKR_ID, next.id)
                editor.apply()
                return true
            } else {
                // Keep showing full target momentarily only by resetting cleanly on next tap
                // OR wrap directly after showing round increment
                newCount = 0
                editor.putInt(KEY_COUNT_PREFIX + current.id, newCount)
                editor.putInt(KEY_ROUND_PREFIX + current.id, newRound)
                editor.apply()
                return true
            }
        }

        editor.putInt(KEY_COUNT_PREFIX + current.id, newCount)
        editor.putInt(KEY_ROUND_PREFIX + current.id, newRound)
        editor.apply()
        return roundCompleted
    }

    fun resetCurrent() {
        val activeId = getActiveDhikrId()
        prefs.edit()
            .putInt(KEY_COUNT_PREFIX + activeId, 0)
            .putInt(KEY_ROUND_PREFIX + activeId, 0)
            .apply()
    }

    fun resetAllStats() {
        val list = getAzkarList().map { it.copy(totalCount = 0) }
        saveAzkarList(list)
        prefs.edit()
            .putInt(KEY_TODAY_COUNT, 0)
            .putInt(KEY_ALL_TIME_TOTAL, 0)
            .putString(KEY_TODAY_DATE, todayStamp())
            .apply()
    }

    // Settings
    fun getThemePalette(): ThemePalette = ThemePalette.fromKey(prefs.getString(KEY_THEME, ThemePalette.GOLD.key))
    fun setThemePalette(palette: ThemePalette) {
        prefs.edit().putString(KEY_THEME, palette.key).apply()
    }

    fun getCounterShape(): CounterShape = CounterShape.fromKey(prefs.getString(KEY_COUNTER_SHAPE, CounterShape.CLASSIC.key))
    fun setCounterShape(shape: CounterShape) {
        prefs.edit().putString(KEY_COUNTER_SHAPE, shape.key).apply()
    }

    fun getOverlaySize(): OverlaySize = OverlaySize.fromKey(prefs.getString(KEY_OVERLAY_SIZE, OverlaySize.MEDIUM.key))
    fun setOverlaySize(size: OverlaySize) {
        prefs.edit().putString(KEY_OVERLAY_SIZE, size.key).apply()
    }

    fun getOverlayOpacity(): Int = prefs.getInt(KEY_OVERLAY_OPACITY, 95).coerceIn(40, 100)
    fun setOverlayOpacity(value: Int) {
        prefs.edit().putInt(KEY_OVERLAY_OPACITY, value.coerceIn(40, 100)).apply()
    }

    fun getDefaultFloatingMode(): FloatingMode =
        FloatingMode.fromKey(prefs.getString(KEY_DEFAULT_MODE, FloatingMode.DEVICE.key))
    fun setDefaultFloatingMode(mode: FloatingMode) {
        prefs.edit().putString(KEY_DEFAULT_MODE, mode.key).apply()
    }

    fun isOverlayMinimized(): Boolean = prefs.getBoolean(KEY_OVERLAY_MINIMIZED, false)
    fun setOverlayMinimized(minimized: Boolean) {
        prefs.edit().putBoolean(KEY_OVERLAY_MINIMIZED, minimized).apply()
    }

    fun isOverlayRunning(): Boolean = prefs.getBoolean(KEY_OVERLAY_RUNNING, false)
    fun setOverlayRunning(running: Boolean) {
        prefs.edit().putBoolean(KEY_OVERLAY_RUNNING, running).apply()
    }

    fun isVibrationEnabled(): Boolean = prefs.getBoolean(KEY_VIBRATION, true)
    fun setVibrationEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VIBRATION, enabled).apply()
    }

    fun isSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND, false)
    fun setSoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SOUND, enabled).apply()
    }

    fun isAutoNextEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_NEXT, false)
    fun setAutoNextEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_NEXT, enabled).apply()
    }

    fun isHideAppOnFloatEnabled(): Boolean = prefs.getBoolean(KEY_HIDE_APP_ON_FLOAT, true)
    fun setHideAppOnFloatEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_APP_ON_FLOAT, enabled).apply()
    }

    fun saveOverlayPosition(x: Int, y: Int, forBubble: Boolean) {
        val edit = prefs.edit()
        if (forBubble) {
            edit.putInt(KEY_BUBBLE_X, x).putInt(KEY_BUBBLE_Y, y)
        } else {
            edit.putInt(KEY_CARD_X, x).putInt(KEY_CARD_Y, y)
        }
        edit.apply()
    }

    fun getOverlayX(forBubble: Boolean, fallback: Int): Int =
        prefs.getInt(if (forBubble) KEY_BUBBLE_X else KEY_CARD_X, fallback)

    fun getOverlayY(forBubble: Boolean, fallback: Int): Int =
        prefs.getInt(if (forBubble) KEY_BUBBLE_Y else KEY_CARD_Y, fallback)

    private fun defaultAzkar(): List<DhikrItem> = listOf(
        DhikrItem("subhanallah", "سبحان الله", 33),
        DhikrItem("alhamdulillah", "الحمد لله", 33),
        DhikrItem("allahuakbar", "الله أكبر", 33),
        DhikrItem("istighfar", "أستغفر الله العظيم", 100),
        DhikrItem("tahlil", "لا إله إلا الله وحده لا شريك له", 100),
        DhikrItem("salawat", "اللهم صلِّ وسلِّم على نبينا محمد", 100),
        DhikrItem("subhan_wabihamdih", "سبحان الله وبحمده، سبحان الله العظيم", 100),
        DhikrItem("hawqala", "لا حول ولا قوة إلا بالله", 33)
    )

    companion object {
        const val PREFS_NAME = "floating_tasbih_prefs"

        private const val KEY_AZKAR_JSON = "azkar_json"
        private const val KEY_ACTIVE_DHIKR_ID = "active_dhikr_id"
        private const val KEY_COUNT_PREFIX = "count_"
        private const val KEY_ROUND_PREFIX = "round_"
        private const val KEY_TODAY_DATE = "today_date"
        private const val KEY_TODAY_COUNT = "today_count"
        private const val KEY_ALL_TIME_TOTAL = "all_time_total"

        const val KEY_THEME = "theme_palette"
        const val KEY_COUNTER_SHAPE = "counter_shape"
        const val KEY_OVERLAY_SIZE = "overlay_size"
        const val KEY_OVERLAY_OPACITY = "overlay_opacity"
        const val KEY_DEFAULT_MODE = "default_floating_mode"
        const val KEY_OVERLAY_MINIMIZED = "overlay_minimized"
        const val KEY_OVERLAY_RUNNING = "overlay_running"
        private const val KEY_VIBRATION = "vibration_enabled"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_AUTO_NEXT = "auto_next_enabled"
        private const val KEY_HIDE_APP_ON_FLOAT = "hide_app_on_float"

        private const val KEY_CARD_X = "card_pos_x"
        private const val KEY_CARD_Y = "card_pos_y"
        private const val KEY_BUBBLE_X = "bubble_pos_x"
        private const val KEY_BUBBLE_Y = "bubble_pos_y"
    }
}
