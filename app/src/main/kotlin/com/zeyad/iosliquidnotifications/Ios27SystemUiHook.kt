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
 * Transforms HyperOS 4 SystemUI notifications (Lock Screen, Notification Shade,
 * and Heads-Up banners) into authentic iOS 27 Liquid Glass cards whenever the
 * "iOS 27" option is selected in Notification shade -> Notification style.
 */
object Ios27SystemUiHook {

    private const val TAG_STYLED_HASH = 0x7F122710

    @Volatile
    private var observerRegistered = false

    @Volatile
    private var cachedEnabled: Boolean? = null

    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        hookExpandableNotificationRow(lpparam.classLoader)
        hookNotificationBackgroundView(lpparam.classLoader)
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

    private fun hookNotificationBackgroundView(cl: ClassLoader) {
        val bgClass = XposedHelpers.findClassIfExists(
            "com.android.systemui.statusbar.notification.row.NotificationBackgroundView",
            cl
        ) ?: return

        try {
            XposedBridge.hookAllMethods(bgClass, "setCustomBackground", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val bgView = param.thisObject as? View ?: return
                    val ctx = bgView.context ?: return
                    if (!isActive(ctx)) return
                    applyGlassBackground(bgView, ctx)
                }
            })
        } catch (_: Throwable) {
        }
    }

    private fun applyGlassBackground(view: View, ctx: Context) {
        try {
            val density = ctx.resources.displayMetrics.density
            val isDark = isDarkMode(ctx)
            val slider = ModulePrefs.glassSlider()
            val radiusDp = ModulePrefs.cornerRadiusDp().toFloat()
            val specular = ModulePrefs.specularRim()

            val stateHash = (if (isDark) 1 else 0) * 10000 + slider * 100 + radiusDp.toInt() + (if (specular) 1 else 0)
            if (view.getTag(TAG_STYLED_HASH) == stateHash && view.background is Ios27GlassCardDrawable) {
                return
            }

            view.background = Ios27GlassCardDrawable(
                density = density,
                isDark = isDark,
                sliderLevel = slider,
                cornerRadiusDp = radiusDp,
                enableSpecularRim = specular
            )
            view.setTag(TAG_STYLED_HASH, stateHash)
            view.clipToOutline = true
            view.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    outline.setRoundRect(0, 0, v.width, v.height, radiusDp * density)
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun styleNotificationRow(row: ViewGroup, ctx: Context) {
        try {
            val density = ctx.resources.displayMetrics.density
            val isDark = isDarkMode(ctx)
            val radiusDp = ModulePrefs.cornerRadiusDp().toFloat()
            val squircleIcons = ModulePrefs.squircleIcons()
            val hideChevron = ModulePrefs.hideChevron()
            val pillActions = ModulePrefs.pillActions()

            // Clip row to iOS 27 continuous 24dp corners
            row.clipToOutline = true
            row.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    outline.setRoundRect(0, 0, v.width, v.height, radiusDp * density)
                }
            }

            val titleColor = if (isDark) Color.parseColor("#FFFFFF") else Color.parseColor("#0F172A")
            val bodyColor = if (isDark) Color.parseColor("#E2E8F0") else Color.parseColor("#334155")
            val timeColor = if (isDark) Color.argb(165, 255, 255, 255) else Color.argb(145, 15, 23, 42)

            val stack = ArrayDeque<View>()
            stack.add(row)
            while (stack.isNotEmpty()) {
                val v = stack.removeFirst()
                val resName = safeResName(ctx, v.id)

                // 1. Style NotificationBackgroundView with iOS 27 Liquid Glass
                if (v.javaClass.simpleName.contains("NotificationBackgroundView", ignoreCase = true) ||
                    resName == "backgroundNormal"
                ) {
                    applyGlassBackground(v, ctx)
                }

                // 2. Hide Android expand chevron when collapsed for clean iOS 27 look
                if (hideChevron && (resName.contains("expand_button") || resName == "expand_button_icon")) {
                    v.visibility = View.GONE
                }

                // 3. Hide redundant Android header bullet separator ("•")
                if (resName.contains("header_text_divider") || resName.contains("time_divider")) {
                    v.visibility = View.GONE
                }

                // 4. iOS 27 38dp Squircle App Icon on left
                if (squircleIcons && v is ImageView && (resName == "icon" || resName == "app_icon")) {
                    styleSquircleIcon(v, density)
                }

                // 5. Typography & iOS 27 hierarchy
                if (v is TextView) {
                    when {
                        resName == "title" || resName == "header_title" || resName == "inbox_text0" -> {
                            v.typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                            v.setTextColor(titleColor)
                            if (resName == "title") v.textSize = 15f
                        }
                        resName == "text" || resName == "big_text" -> {
                            v.setTextColor(bodyColor)
                            v.setLineSpacing(1.5f * density, 1.06f)
                        }
                        resName == "time" || resName == "chronometer" -> {
                            v.textSize = 12f
                            v.setTextColor(timeColor)
                            v.gravity = Gravity.END or Gravity.CENTER_VERTICAL
                        }
                        resName == "app_name_text" -> {
                            v.textSize = 12f
                            v.setTextColor(timeColor)
                        }
                    }
                }

                // 6. Expanded iOS 27 translucent glass pill action buttons
                if (pillActions && v is Button && resName.startsWith("action")) {
                    v.background = Ios27ActionPillDrawable(density, isDark)
                    v.setTextColor(titleColor)
                    v.isAllCaps = false
                    val hPad = (14 * density).toInt()
                    val vPad = (6 * density).toInt()
                    v.setPadding(hPad, vPad, hPad, vPad)
                }

                if (v is ViewGroup) {
                    for (i in 0 until v.childCount) {
                        stack.add(v.getChildAt(i))
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun styleSquircleIcon(iv: ImageView, density: Float) {
        try {
            val targetPx = (38 * density).toInt()
            val lp = iv.layoutParams
            if (lp != null && (lp.width != targetPx || lp.height != targetPx)) {
                lp.width = targetPx
                lp.height = targetPx
                iv.layoutParams = lp
            }
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.clipToOutline = true
            iv.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    outline.setRoundRect(0, 0, v.width, v.height, 9.5f * density)
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun isDarkMode(ctx: Context): Boolean {
        return (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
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
