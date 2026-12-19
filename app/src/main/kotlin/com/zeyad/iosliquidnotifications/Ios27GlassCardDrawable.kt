package com.zeyad.iosliquidnotifications

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable

/**
 * Authentic iOS 27 Liquid Glass notification surface:
 * - Continuous 24dp squircle corners
 * - Continuous Clear (0) -> Default (50) -> Tinted (100) optical frost curve
 * - iOS 27 darkened outer edge + brighter inner specular rim highlight
 */
class Ios27GlassCardDrawable(
    private val density: Float,
    private val isDark: Boolean,
    private val sliderLevel: Int = 50, // 0 = Clear, 50 = Default, 100 = Tinted
    private val cornerRadiusDp: Float = 24f,
    private val enableSpecularRim: Boolean = true
) : Drawable() {

    private val rect = RectF()
    private val innerRect = RectF()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val outerDarkEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    private val innerSpecularPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.15f * density
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return

        val inset = 0.6f * density
        rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
        val radius = (cornerRadiusDp * density).coerceAtMost(rect.height() * 0.48f)

        val t = (sliderLevel.coerceIn(0, 100)) / 100f

        // Base frosted glass body calibrated to iOS 27 Clear -> Default -> Tinted range
        val fillColor = if (isDark) {
            // Dark mode: 0 -> 0x721C1E26, 50 -> 0xAD1E2028, 100 -> 0xE61C1D24
            val alpha = (114 + (t * 116)).toInt().coerceIn(90, 235)
            Color.argb(alpha, 28, 30, 38)
        } else {
            // Light mode: 0 -> 0x8CF6F8FC, 50 -> 0xCCF7F9FC, 100 -> 0xF2FFFFFF
            val alpha = (140 + (t * 102)).toInt().coerceIn(120, 244)
            Color.argb(alpha, 248, 250, 253)
        }
        fillPaint.color = fillColor
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        // Subtle optical depth sheen (top-left brighter refraction, bottom-right calmer)
        val sheenTopAlpha = if (isDark) (34 - t * 14).toInt().coerceIn(12, 40) else (88 - t * 30).toInt().coerceIn(36, 95)
        val sheenMidAlpha = if (isDark) 6 else 18
        val sheenBottomAlpha = if (isDark) 14 else 10
        sheenPaint.shader = LinearGradient(
            rect.left, rect.top, rect.right, rect.bottom,
            intArrayOf(
                Color.argb(sheenTopAlpha, 255, 255, 255),
                Color.argb(sheenMidAlpha, 255, 255, 255),
                if (isDark) Color.argb(sheenBottomAlpha, 0, 0, 0) else Color.argb(sheenBottomAlpha, 210, 224, 245)
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rect, radius, radius, sheenPaint)

        if (enableSpecularRim) {
            // iOS 27 darkened outer separation edge
            outerDarkEdgePaint.color = if (isDark) {
                Color.argb(110, 0, 0, 0)
            } else {
                Color.argb(42, 15, 23, 42)
            }
            canvas.drawRoundRect(rect, radius, radius, outerDarkEdgePaint)

            // iOS 27 bright inner specular rim highlight
            val innerInset = 1.35f * density
            innerRect.set(
                b.left + innerInset,
                b.top + innerInset,
                b.right - innerInset,
                b.bottom - innerInset
            )
            val innerRadius = (radius - 0.8f * density).coerceAtLeast(4f)
            innerSpecularPaint.shader = LinearGradient(
                innerRect.left, innerRect.top, innerRect.right, innerRect.bottom,
                intArrayOf(
                    if (isDark) Color.argb(128, 255, 255, 255) else Color.argb(225, 255, 255, 255),
                    if (isDark) Color.argb(28, 255, 255, 255) else Color.argb(85, 255, 255, 255),
                    if (isDark) Color.argb(72, 255, 255, 255) else Color.argb(165, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(innerRect, innerRadius, innerRadius, innerSpecularPaint)
        }
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * Translucent iOS 27 Liquid Glass pill for expanded notification action buttons.
 */
class Ios27ActionPillDrawable(
    private val density: Float,
    private val isDark: Boolean
) : Drawable() {

    private val rect = RectF()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.9f * density
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return
        val inset = 1f * density
        rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset)
        val radius = rect.height() * 0.5f

        fillPaint.color = if (isDark) Color.argb(58, 255, 255, 255) else Color.argb(30, 15, 23, 42)
        rimPaint.color = if (isDark) Color.argb(72, 255, 255, 255) else Color.argb(46, 255, 255, 255)
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRoundRect(rect, radius, radius, rimPaint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * Mini preview card drawn inside HyperOS Settings -> Notification shade -> Notification style
 * matching HyperOS's Classic & Android blue-gradient preview tiles, featuring two iOS 27
 * Liquid Glass stacked notification mockups.
 */
class Ios27SettingsPreviewDrawable(
    private val density: Float,
    var selected: Boolean
) : Drawable() {

    private val outerRect = RectF()
    private val cardRect = RectF()
    private val glassRect = RectF()
    private val iconRect = RectF()
    private val barRect = RectF()

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glassFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val glassRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f * density
    }
    private val contentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.width() <= 0 || b.height() <= 0) return

        val ringGap = 4.5f * density
        val corner = 18f * density

        if (selected) {
            ringPaint.color = Color.parseColor("#0D84FF")
            ringPaint.strokeWidth = 2.4f * density
            val ringInset = 1.4f * density
            outerRect.set(
                b.left + ringInset,
                b.top + ringInset,
                b.right - ringInset,
                b.bottom - ringInset
            )
            canvas.drawRoundRect(outerRect, corner + 3f * density, corner + 3f * density, ringPaint)
        }

        cardRect.set(
            b.left + ringGap,
            b.top + ringGap,
            b.right - ringGap,
            b.bottom - ringGap
        )

        // Match HyperOS blue-sky preview gradient
        bgPaint.shader = LinearGradient(
            cardRect.left, cardRect.top, cardRect.left, cardRect.bottom,
            intArrayOf(
                Color.parseColor("#3574F8"),
                Color.parseColor("#4795FB"),
                Color.parseColor("#6AC1FF")
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(cardRect, corner, corner, bgPaint)

        val w = cardRect.width()
        val h = cardRect.height()
        val padH = w * 0.08f

        // 1st iOS 27 Liquid Glass notification mockup
        val n1Top = cardRect.top + h * 0.20f
        val n1Height = h * 0.25f
        drawMiniIosNotification(
            canvas,
            cardRect.left + padH,
            n1Top,
            cardRect.right - padH,
            n1Top + n1Height,
            twoLines = false
        )

        // Stacked depth peek behind 2nd notification (classic iOS 27 stack)
        val n2Top = n1Top + n1Height + h * 0.07f
        val n2Height = h * 0.27f
        glassFillPaint.color = Color.argb(56, 255, 255, 255)
        glassRect.set(
            cardRect.left + padH * 1.65f,
            n2Top + n2Height - 3f * density,
            cardRect.right - padH * 1.65f,
            n2Top + n2Height + 5.5f * density
        )
        canvas.drawRoundRect(glassRect, 8f * density, 8f * density, glassFillPaint)

        // 2nd iOS 27 Liquid Glass notification mockup
        drawMiniIosNotification(
            canvas,
            cardRect.left + padH,
            n2Top,
            cardRect.right - padH,
            n2Top + n2Height,
            twoLines = true
        )
    }

    private fun drawMiniIosNotification(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        twoLines: Boolean
    ) {
        val h = bottom - top
        val r = h * 0.36f
        glassRect.set(left, top, right, bottom)

        // Frosted Liquid Glass fill + bright specular rim
        glassFillPaint.color = Color.argb(92, 255, 255, 255)
        canvas.drawRoundRect(glassRect, r, r, glassFillPaint)

        glassRimPaint.shader = LinearGradient(
            left, top, right, bottom,
            intArrayOf(
                Color.argb(215, 255, 255, 255),
                Color.argb(70, 255, 255, 255),
                Color.argb(155, 255, 255, 255)
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(glassRect, r, r, glassRimPaint)

        // Left iOS squircle app icon
        val iconSize = h * 0.58f
        val iconLeft = left + h * 0.22f
        val iconTop = top + (h - iconSize) * 0.5f
        iconRect.set(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
        contentPaint.color = Color.argb(175, 255, 255, 255)
        canvas.drawRoundRect(iconRect, iconSize * 0.28f, iconSize * 0.28f, contentPaint)

        // Bold title pill + top-right timestamp dot (NO Android expand chevron!)
        val textLeft = iconRect.right + h * 0.18f
        val textRight = right - h * 0.24f
        val textW = (textRight - textLeft).coerceAtLeast(10f)
        val barH = (h * 0.14f).coerceAtLeast(2.4f * density)

        val titleTop = if (twoLines) top + h * 0.22f else top + h * 0.27f
        contentPaint.color = Color.argb(235, 255, 255, 255)
        barRect.set(textLeft, titleTop, textLeft + textW * 0.46f, titleTop + barH)
        canvas.drawRoundRect(barRect, barH * 0.5f, barH * 0.5f, contentPaint)

        // Top-right timestamp capsule
        val tsW = (textW * 0.16f).coerceAtLeast(6f * density)
        contentPaint.color = Color.argb(145, 255, 255, 255)
        barRect.set(textRight - tsW, titleTop + barH * 0.1f, textRight, titleTop + barH * 0.9f)
        canvas.drawRoundRect(barRect, barH * 0.5f, barH * 0.5f, contentPaint)

        // Message body lines
        val body1Top = titleTop + barH + h * 0.14f
        contentPaint.color = Color.argb(165, 255, 255, 255)
        barRect.set(textLeft, body1Top, textLeft + textW * 0.90f, body1Top + barH * 0.85f)
        canvas.drawRoundRect(barRect, barH * 0.5f, barH * 0.5f, contentPaint)

        if (twoLines) {
            val body2Top = body1Top + barH + h * 0.10f
            barRect.set(textLeft, body2Top, textLeft + textW * 0.66f, body2Top + barH * 0.85f)
            canvas.drawRoundRect(barRect, barH * 0.5f, barH * 0.5f, contentPaint)
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
