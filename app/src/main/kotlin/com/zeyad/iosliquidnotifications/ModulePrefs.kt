package com.zeyad.iosliquidnotifications

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import de.robv.android.xposed.XSharedPreferences

/**
 * Dual-channel preference bridge:
 * 1. Settings.Global ("zeyad_ios27_notif_style") for instant, zero-reboot sync
 *    between HyperOS Settings (3rd card) and SystemUI.
 * 2. XSharedPreferences for fine-grained iOS 27 Liquid Glass customization
 *    from the companion app (slider, squircle icons, chevron, pill actions).
 */
object ModulePrefs {

    const val PKG = "com.zeyad.iosliquidnotifications"
    const val PREFS_NAME = "ios27_notif_prefs"

    const val GLOBAL_KEY_IOS27_STYLE = "zeyad_ios27_notif_style"

    const val KEY_ENABLED = "ios27_enabled"
    const val KEY_GLASS_SLIDER = "ios27_glass_slider" // 0 = Clear, 50 = Default, 100 = Tinted
    const val KEY_SQUIRCLE_ICONS = "ios27_squircle_icons"
    const val KEY_HIDE_CHEVRON = "ios27_hide_chevron"
    const val KEY_PILL_ACTIONS = "ios27_pill_actions"
    const val KEY_SPECULAR_RIM = "ios27_specular_rim"
    const val KEY_CORNER_RADIUS_DP = "ios27_corner_radius_dp"

    @Volatile
    private var xPrefs: XSharedPreferences? = null

    @Volatile
    private var lastReloadMs: Long = 0L

    private fun getXPrefs(): XSharedPreferences? {
        val now = SystemClock.uptimeMillis()
        var p = xPrefs
        if (p == null) {
            p = try {
                XSharedPreferences(PKG, PREFS_NAME).apply {
                    makeWorldReadable()
                }
            } catch (_: Throwable) {
                null
            }
            xPrefs = p
            lastReloadMs = now
        } else if (now - lastReloadMs > 1200L) {
            try {
                p.reload()
            } catch (_: Throwable) {
            }
            lastReloadMs = now
        }
        return p
    }

    fun getBool(key: String, defaultValue: Boolean): Boolean {
        return try {
            val p = getXPrefs()
            if (p != null && p.file.canRead()) {
                p.getBoolean(key, defaultValue)
            } else {
                defaultValue
            }
        } catch (_: Throwable) {
            defaultValue
        }
    }

    fun getInt(key: String, defaultValue: Int): Int {
        return try {
            val p = getXPrefs()
            if (p != null && p.file.canRead()) {
                p.getInt(key, defaultValue)
            } else {
                defaultValue
            }
        } catch (_: Throwable) {
            defaultValue
        }
    }

    /**
     * Checks live Settings.Global first (written immediately by Settings' 3rd card),
     * falling back to XSharedPreferences if unset (-1).
     */
    fun isIos27StyleActive(context: Context?): Boolean {
        if (context != null) {
            try {
                val globalVal = Settings.Global.getInt(
                    context.contentResolver,
                    GLOBAL_KEY_IOS27_STYLE,
                    -1
                )
                if (globalVal == 1) return true
                if (globalVal == 0) return false
            } catch (_: Throwable) {
            }
        }
        return getBool(KEY_ENABLED, true)
    }

    fun setIos27StyleGlobal(context: Context, active: Boolean): Boolean {
        return try {
            Settings.Global.putInt(
                context.contentResolver,
                GLOBAL_KEY_IOS27_STYLE,
                if (active) 1 else 0
            )
        } catch (_: Throwable) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun openWritablePrefs(context: Context): Pair<SharedPreferences, Boolean> {
        return try {
            val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE)
            sp to true
        } catch (_: Throwable) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) to false
        }
    }

    fun glassSlider(): Int = getInt(KEY_GLASS_SLIDER, 50).coerceIn(0, 100)
    fun squircleIcons(): Boolean = getBool(KEY_SQUIRCLE_ICONS, true)
    fun hideChevron(): Boolean = getBool(KEY_HIDE_CHEVRON, true)
    fun pillActions(): Boolean = getBool(KEY_PILL_ACTIONS, true)
    fun specularRim(): Boolean = getBool(KEY_SPECULAR_RIM, true)
    fun cornerRadiusDp(): Int = getInt(KEY_CORNER_RADIUS_DP, 24).coerceIn(16, 30)
}
