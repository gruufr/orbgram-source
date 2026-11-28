package com.exteragram.messenger.badges

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import org.telegram.ui.ActionBar.Theme

/**
 * OrbGram status badges (shapes from orbgram-badges/, chosen 26.11.2026):
 *  - [BETA]: β in a rounded square, colors from a hue next to the theme accent ("secondary" color);
 *  - [SUPPORT]: heart in a "cookie" (9-bump scallop), colors from the theme accent;
 *  - [STAFF]: the OrbGram support account (orbgram-badges/orbgram-support-badge.png, variant [STAFF_VARIANT]).
 * Shapes are fixed; colors follow the current Telegram theme (light / dark, any accent) on every draw.
 */
class OrbStatusBadgeDrawable(val kind: Int) : Drawable() {

    companion object {
        const val BETA = 1
        const val SUPPORT = 2
        const val STAFF = 3
        /** The official OrbGram channel: the arrow from the app icon in a "cookie" (chosen 28.11.2026). */
        const val OFFICIAL = 4

        // the arrow of orbgram-logo (512 box); its area center (216.6, 215.8) goes to the badge center
        private const val ARROW_512 = "M146 193 L259 156 C270 153 280 163 276 175 L239 287 C235 298 220 298 215 288 " +
            "C207 272 198 253 186 242 C174 231 160 225 145 218 C134 212 135 197 146 193 Z"
        private const val ARROW_SCALE = 0.36f
        private val officialArrow96: Path by lazy {
            PathParser.createPathFromPathData(ARROW_512).apply {
                transform(Matrix().apply {
                    setScale(ARROW_SCALE, ARROW_SCALE)
                    postTranslate(48f - 216.6f * ARROW_SCALE, 48f - 215.8f * ARROW_SCALE)
                })
            }
        }

        /** Support-account badge: 1 = shield + headset, 2 = "sunny" + wrench, 3 = message bubble + check. */
        const val STAFF_VARIANT = 2

        // staff shapes are in a 24 x 24 box (scaled x4); glyphs are Material icons (Apache 2.0)
        private const val SHIELD_24 = "M12 1.6 C12.4 1.6 12.8 1.7 13.2 1.85 L19.6 4.3 C20.4 4.6 20.9 5.35 20.9 6.2 V11.2 " +
            "C20.9 16.3 17.3 20.6 12.6 22.3 C12.2 22.45 11.8 22.45 11.4 22.3 C6.7 20.6 3.1 16.3 3.1 11.2 V6.2 " +
            "C3.1 5.35 3.6 4.6 4.4 4.3 L10.8 1.85 C11.2 1.7 11.6 1.6 12 1.6 Z"
        private const val HEADSET_24 = "M12 1c-4.97 0-9 4.03-9 9v7c0 1.66 1.34 3 3 3h3v-8H5v-2c0-3.87 3.13-7 7-7s7 3.13 7 7v2h-4v8h4v1h-7v2h6" +
            "c1.66 0 3-1.34 3-3V10c0-4.97-4.03-9-9-9z"
        private const val WRENCH_24 = "M22.7 19l-9.1-9.1c.9-2.3.4-5-1.5-6.9-2-2-5-2.4-7.4-1.3L9 6 6 9 1.6 4.7C.4 7.1.9 10.1 2.9 12.1" +
            "c1.9 1.9 4.6 2.4 6.9 1.5l9.1 9.1c.4.4 1 .4 1.4 0l2.3-2.3c.5-.4.5-1.1.1-1.4z"
        private const val BUBBLE_24 = "M7 2.5 H17 C19.5 2.5 21.5 4.5 21.5 7 V14 C21.5 16.5 19.5 18.5 17 18.5 H10.5 L6.6 21.6 " +
            "C6.1 22 5.4 21.6 5.4 21 V18.3 C3.8 17.6 2.5 16 2.5 14 V7 C2.5 4.5 4.5 2.5 7 2.5 Z"
        private const val CHECK_24 = "M8.2 10.6 L10.9 13.3 L15.9 8.3"
        private const val CHECK_STROKE_96 = 2.1f * 4f

        private fun path24(d: String, scale: Float = 4f, dx: Float = 0f, dy: Float = 0f): Path =
            PathParser.createPathFromPathData(d).apply {
                transform(Matrix().apply { setScale(scale, scale); postTranslate(dx, dy) })
            }

        /** Material 3 "sunny" shape: a soft 8-point burst. */
        private fun sunny96(): Path {
            val p = Path()
            val steps = 240
            for (i in 0 until steps) {
                val t = 2.0 * Math.PI * i / steps
                val r = 40.8 * (1 - 0.085) + 40.8 * 0.085 * Math.cos(8 * t)
                val x = (48 + r * Math.cos(t - Math.PI / 2)).toFloat()
                val y = (48 + r * Math.sin(t - Math.PI / 2)).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            return p
        }

        private val staffBack96: Path by lazy {
            when (STAFF_VARIANT) {
                2 -> sunny96()
                3 -> path24(BUBBLE_24)
                else -> path24(SHIELD_24)
            }
        }
        private val staffFront96: Path by lazy {
            when (STAFF_VARIANT) {
                2 -> path24(WRENCH_24, 2f, 24f, 24f)              // 0.5 of the badge, centered
                3 -> path24(CHECK_24)
                else -> path24(HEADSET_24, 2.16f, 22.08f, 19.68f) // 0.54 of the badge, a bit up
            }
        }
        private val staffFrontIsStroke get() = STAFF_VARIANT == 3

        // all paths are in a 96 x 96 box
        private const val COOKIE = "M48.0 0.0 C53.3 -0.0 58.1 7.5 63.8 9.9 C69.5 12.2 78.2 10.3 81.9 14.1 C85.7 17.8 83.8 26.5 86.1 32.2 " +
            "C88.5 37.9 96.0 42.7 96.0 48.0 C96.0 53.3 88.5 58.1 86.1 63.8 C83.8 69.5 85.7 78.2 81.9 81.9 C78.2 85.7 69.5 83.8 63.8 86.1 " +
            "C58.1 88.5 53.3 96.0 48.0 96.0 C42.7 96.0 37.9 88.5 32.2 86.1 C26.5 83.8 17.8 85.7 14.1 81.9 C10.3 78.2 12.2 69.5 9.9 63.8 " +
            "C7.5 58.1 0.0 53.3 0.0 48.0 C-0.0 42.7 7.5 37.9 9.9 32.2 C12.2 26.5 10.3 17.8 14.1 14.1 C17.8 10.3 26.5 12.2 32.2 9.9 " +
            "C37.9 7.5 42.7 0.0 48.0 0.0 Z"
        private const val HEART = "M12 21.35L10.55 20.03C5.4 15.36 2 12.28 2 8.5C2 5.42 4.42 3 7.5 3C9.24 3 10.91 3.81 12 5.09" +
            "C13.09 3.81 14.76 3 16.5 3C19.58 3 22 5.42 22 8.5C22 12.28 18.6 15.36 13.45 20.04Z"
        private const val BETA_GLYPH = "M8 21V8C8 5 10 3 12.5 3C15 3 16 5 16 7.2C16 9.5 14.5 11 12 11C15 11 17 13 17 15.5" +
            "C17 18 15 20 12.5 20C10.5 20 9 19 8 17.5"

        private val cookie96: Path by lazy { PathParser.createPathFromPathData(COOKIE) }
        private val heart96: Path by lazy {
            PathParser.createPathFromPathData(HEART).apply {
                transform(Matrix().apply { setScale(2.6f, 2.616f); postTranslate(16.8f, 16.152f) })
            }
        }
        private val beta96: Path by lazy {
            PathParser.createPathFromPathData(BETA_GLYPH).apply {
                transform(Matrix().apply { setScale(3.3333f, 2.8889f); postTranslate(6.333f, 13.333f) })
            }
        }
        private const val BETA_STROKE_96 = 2.35f * 3.1f   // stroke of the β in the 96 box
        private const val SQUARE_RADIUS_96 = 30f

        /** Tone of [color] with the given HSL lightness (and saturation cap), like Material "tonal" colors. */
        private fun tone(color: Int, lightness: Float, hueShift: Float = 0f, maxSat: Float = 1f): Int {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(color, hsl)
            hsl[0] = (hsl[0] + hueShift + 360f) % 360f
            hsl[1] = minOf(hsl[1], maxSat)
            hsl[2] = lightness
            return ColorUtils.HSLToColor(hsl)
        }
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val back = Path()
    private val front = Path()
    private val matrix = Matrix()
    private val rect = RectF()
    private val lastBounds = Rect()
    private var scale = 1f
    private var alpha = 255

    private fun rebuild(b: Rect) {
        lastBounds.set(b)
        // a small margin, so the shape never touches the edge of its slot
        val size = minOf(b.width(), b.height()) * 11f / 12f
        scale = size / 96f
        val left = b.exactCenterX() - size / 2f
        val top = b.exactCenterY() - size / 2f
        matrix.setScale(scale, scale)
        matrix.postTranslate(left, top)
        back.reset()
        front.reset()
        if (kind == SUPPORT) {
            cookie96.transform(matrix, back)
            heart96.transform(matrix, front)
        } else if (kind == STAFF) {
            staffBack96.transform(matrix, back)
            staffFront96.transform(matrix, front)
        } else if (kind == OFFICIAL) {
            cookie96.transform(matrix, back)
            officialArrow96.transform(matrix, front)
        } else {
            rect.set(left, top, left + size, top + size)
            back.addRoundRect(rect, SQUARE_RADIUS_96 * scale, SQUARE_RADIUS_96 * scale, Path.Direction.CW)
            beta96.transform(matrix, front)
        }
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        if (b != lastBounds) rebuild(b)

        val accent = Theme.getColor(Theme.key_featuredStickers_addButton)
        val dark = Theme.isCurrentThemeDark()
        val hsl = FloatArray(3).also { ColorUtils.colorToHSL(accent, it) }
        val grey = hsl[1] < 0.12f     // black-and-white themes: no hue to take

        val backColor: Int
        val frontColor: Int
        if (kind == SUPPORT || kind == STAFF || kind == OFFICIAL) {
            if (grey) {
                backColor = if (dark) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
                frontColor = if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            } else if (dark) {
                backColor = tone(accent, 0.80f)
                frontColor = tone(accent, 0.18f)
            } else {
                backColor = tone(accent, 0.33f)
                frontColor = 0xFFFFFFFF.toInt()
            }
        } else {
            val shift = if (grey) 0f else 60f
            val sat = if (grey) 0f else 0.85f
            if (dark) {
                backColor = tone(accent, if (grey) 0.28f else 0.32f, shift, if (grey) 0f else 0.22f)
                frontColor = tone(accent, 0.91f, shift, sat)
            } else {
                backColor = tone(accent, if (grey) 0.82f else 0.92f, shift, sat)
                frontColor = tone(accent, 0.13f, shift, if (grey) 0f else 0.4f)
            }
        }

        fill.color = backColor
        fill.alpha = alpha
        canvas.drawPath(back, fill)
        val frontStroke = kind == BETA || (kind == STAFF && staffFrontIsStroke)
        if (!frontStroke) {
            fill.color = frontColor
            fill.alpha = alpha
            canvas.drawPath(front, fill)
        } else {
            stroke.color = frontColor
            stroke.alpha = alpha
            stroke.strokeWidth = (if (kind == BETA) BETA_STROKE_96 else CHECK_STROKE_96) * scale
            canvas.drawPath(front, stroke)
        }
    }

    // No own size (-1): the badge takes the size of the slot it is put in (name rows use less than 24 dp).

    override fun setAlpha(alpha: Int) {
        this.alpha = alpha
        invalidateSelf()
    }

    // The badge keeps its own (theme) colors, tint from the host view is ignored.
    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
