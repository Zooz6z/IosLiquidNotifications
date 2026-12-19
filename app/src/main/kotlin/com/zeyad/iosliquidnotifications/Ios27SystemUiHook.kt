package com.zeyad.iosliquidnotifications

import android.content.Context
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * HyperLight-friendly iOS 27 Notification Styler for HyperOS 4 SystemUI:
 * - Preserves HyperLight's native GPU Liquid Glass blur underneath (NEVER paints opaque white!)
 * - Adds crisp 24dp continuous squircle corners + iOS 27 optical specular rim foreground overlay
 * - Auto-detects light/dark text luminance so text & action buttons NEVER vanish
 * - Squircle-clips ONLY the primary app icon (fixes overlapping badge/icon bug)
 * - Clean iOS 27 typography: 14.5sp semi-bold title, 13.5sp regular body, 12sp top-right timestamp
 */
object Ios27SystemUiHook {

    private const val TAG_RIM_HASH = 0x7F122710

    @Volatile
    private var observerRegistered = false

    @Volatile
    private var cachedEnabled: Boolean? = null

    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        hookExpandableNotificationRow(lpparam.classLoader)
    }

    private fun ensureObserver(context: Context) {
        if (observerRegistered) return
        synchronized(this) {
            if (observerRegistered) return
            try {
                val appCtx = context.applicationContext ?: context
                cachedEnabled = ModulePrefs.isIos27StyleActive(appCtx)
                appCtx.contentResolver.registerContentObserver(
                    Settings.Global.getUriFor(ModulePrefs.GLOBAL_KEY_IOS27_STYLE),
                    false,
                    object : ContentObserver(Handler(Looper.getMainLooper())) {
                        override fun onChange(selfChange: Boolean) {
                            cachedEnabled = ModulePrefs.isIos27StyleActive(appCtx)
                        }
                    }
                )
                observerRegistered = true
            } catch (_: Throwable) {
            }
        }
    }

    private fun isActive(context: Context): Boolean {
        ensureObserver(context)
        return cachedEnabled ?: ModulePrefs.isIos27StyleActive(context)
    }

    private fun hookExpandableNotificationRow(cl: ClassLoader) {
        val rowClass = XposedHelpers.findClassIfExists(
            "com.android.systemui.statusbar.notification.row.ExpandableNotificationRow",
            cl
        ) ?: return

        val restyleHook = object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val row = param.thisObject as? ViewGroup ?: return
                val ctx = row.context ?: return
                if (!isActive(ctx)) return
                styleNotificationRow(row, ctx)
            }
        }

        for (method in listOf("onFinishInflate", "onNotificationUpdated", "updateBackgroundColors")) {
            try {
                XposedBridge.hookAllMethods(rowClass, method, restyleHook)
            } catch (_: Throwable) {
            }
        }
    }

    private fun styleNotificationRow(row: ViewGroup, ctx: Context) {
        try {
            val density = ctx.resources.displayMetrics.density
            val radiusDp = ModulePrefs.cornerRadiusDp().toFloat()
            val slider = ModulePrefs.glassSlider()
            val squircleIcons = ModulePrefs.squircleIcons()
            val hideChevron = ModulePrefs.hideChevron()
            val pillActions = ModulePrefs.pillActions()
            val specular = ModulePrefs.specularRim()

            // Clip outer row cleanly to iOS 27 24dp continuous radius
            row.clipToOutline = true
            row.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    outline.setRoundRect(0, 0, v.width, v.height, radiusDp * density)
                }
            }

            // Detect whether this notification card actually uses light text (dark glass) or dark text
            val detectedDarkSurface = detectDarkSurface(row, ctx)

            // Apply transparent-center iOS 27 specular rim as FOREGROUND (leaves HyperLight GPU blur untouched!)
            val rimHash = (if (detectedDarkSurface) 1 else 0) * 10000 + slider * 100 +
                radiusDp.toInt() + (if (specular) 1 else 0)
            if (row.getTag(TAG_RIM_HASH) != rimHash || row.foreground !is Ios27GlassRimOverlayDrawable) {
                row.foreground = Ios27GlassRimOverlayDrawable(
                    density = density,
                    isDarkSurface = detectedDarkSurface,
                    sliderLevel = slider,
                    cornerRadiusDp = radiusDp,
                    enableSpecularRim = specular
                )
                row.setTag(TAG_RIM_HASH, rimHash)
            }

            // Collect icons first so we NEVER enlarge a small overlay badge on top of a primary icon
            val candidateIcons = mutableListOf<Pair<ImageView, String>>()

            val stack = ArrayDeque<View>()
            stack.add(row)
            while (stack.isNotEmpty()) {
                val v = stack.removeFirst()
                val resName = safeResName(ctx, v.id)

                // 1. Hide Android expand chevron for clean iOS 27 look
                if (hideChevron && (resName.contains("expand_button") || resName == "expand_button_icon")) {
                    v.visibility = View.GONE
                }

                // 2. Hide redundant Android header bullet separator ("•")
                if (resName.contains("header_text_divider") || resName.contains("time_divider")) {
                    v.visibility = View.GONE
                }

                // 3. Collect icon views for smart single-icon squircle framing
                if (squircleIcons && v is ImageView && v.visibility == View.VISIBLE &&
                    (resName == "icon" || resName == "app_icon" || resName == "miui_app_icon" || resName == "right_icon")
                ) {
                    candidateIcons.add(v to resName)
                }

                // 4. Clean iOS 27 typography — preserve HyperLight's adaptive text color!
                if (v is TextView) {
                    when (resName) {
                        "title", "header_title" -> {
                            v.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                            v.textSize = 14.5f
                        }
                        "text", "big_text", "inbox_text0", "inbox_text1" -> {
                            // Force crisp regular weight (fixes overly bold body text)
                            v.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                            v.textSize = 13.5f
                            v.setLineSpacing(1.2f * density, 1.05f)
                        }
                        "time", "chronometer" -> {
                            v.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                            v.textSize = 12f
                            v.gravity = Gravity.END or Gravity.CENTER_VERTICAL
                        }
                        "app_name_text" -> {
                            v.typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                            v.textSize = 12f
                        }
                    }
                }

                // 5. Adaptive translucent iOS 27 pill action buttons (checks actual text brightness!)
                if (pillActions && v is Button && resName.startsWith("action")) {
                    val isLightText = isColorLight(v.currentTextColor)
                    v.background = Ios27ActionPillDrawable(density, lightTextOnDarkPill = isLightText)
                    v.isAllCaps = false
                    v.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    val hPad = (14 * density).toInt()
                    val vPad = (5 * density).toInt()
                    v.setPadding(hPad, vPad, hPad, vPad)
                }

                if (v is ViewGroup) {
                    for (i in 0 until v.childCount) {
                        stack.add(v.getChildAt(i))
                    }
                }
            }

            // Smart squircle icon framing: only clip icons that are actual app icons (>= 24dp),
            // never upscale tiny overlay badges that cause double-icon overlap!
            if (squircleIcons && candidateIcons.isNotEmpty()) {
                val minAppIconPx = (24 * density).toInt()
                for ((iv, name) in candidateIcons) {
                    if (name == "right_icon") continue
                    val w = iv.layoutParams?.width ?: iv.width
                    val h = iv.layoutParams?.height ?: iv.height
                    if (w >= minAppIconPx && h >= minAppIconPx) {
                        clipSquircle(iv, density)
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun clipSquircle(iv: ImageView, density: Float) {
        try {
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.clipToOutline = true
            iv.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    val r = (v.width.coerceAtMost(v.height) * 0.26f).coerceAtLeast(8f * density)
                    outline.setRoundRect(0, 0, v.width, v.height, r)
                }
            }
        } catch (_: Throwable) {
        }
    }

    /**
     * Checks actual title/body text luminance inside the notification row so dark-glass
     * notifications (like HyperLight on Lock Screen/Shade) are detected accurately even
     * when the system theme is Light Mode.
     */
    private fun detectDarkSurface(row: ViewGroup, ctx: Context): Boolean {
        try {
            val stack = ArrayDeque<View>()
            stack.add(row)
            while (stack.isNotEmpty()) {
                val v = stack.removeFirst()
                if (v is TextView && v.visibility == View.VISIBLE && !v.text.isNullOrBlank()) {
                    val name = safeResName(ctx, v.id)
                    if (name == "title" || name == "text" || name == "header_title") {
                        return isColorLight(v.currentTextColor)
                    }
                }
                if (v is ViewGroup) {
                    for (i in 0 until v.childCount) stack.add(v.getChildAt(i))
                }
            }
        } catch (_: Throwable) {
        }
        return (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

    private fun isColorLight(color: Int): Boolean {
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        val luma = (0.299 * r + 0.587 * g + 0.114 * b)
        return luma > 150.0
    }

    private fun safeResName(ctx: Context, id: Int): String {
        if (id == View.NO_ID || id == 0) return ""
        return try {
            ctx.resources.getResourceEntryName(id)
        } catch (_: Throwable) {
            ""
        }
    }
}
